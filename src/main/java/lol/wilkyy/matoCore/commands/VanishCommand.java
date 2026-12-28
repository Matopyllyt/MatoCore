package lol.wilkyy.matoCore.commands;

import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import lol.wilkyy.matoCore.utils.TabTag;
import lol.wilkyy.matoCore.utils.VanishStore;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static lol.wilkyy.matoCore.utils.Msg.p;

/**
 * /vanish: hides you, also in the player list, from everyone without "matocore.vanish.see".
 * Those players see a leave line when you hide and a join line when you come back.
 * The hidden player has a boss bar, and staff who see them also see a tag in the player list.
 * It stays on after a rejoin, and on every server: see VanishStore.
 */
public final class VanishCommand implements Listener {

    private static final String SEE = "matocore.vanish.see";
    /** The usual mark that other plugins look for. */
    private static final String METADATA = "vanished";
    /** Kusitaisto puts this on players who turned join and leave lines off. A fake line has to respect it too. */
    private static final NamespacedKey LINES_OFF = new NamespacedKey("kusitaisto", "join_messages_off");

    private final JavaPlugin plugin;
    private final VanishStore store;
    /** Those who are vanished and on this server now. */
    private final Set<UUID> vanished = new HashSet<>();
    private final BossBar bar;
    /** Whether real joins on this server use Minecraft's own line, not a game's. */
    private boolean vanillaLines;

    public VanishCommand(JavaPlugin plugin) {
        this.plugin = plugin;
        this.store = new VanishStore(plugin);
        this.bar = BossBar.bossBar(Msg.get("vanish-boss-bar"), 1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        // Again and again for the tag: see TabTag.
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (isVanished(player)) {
                    TabTag.show(player, Msg.raw("tab-vanished"));
                }
            }
        }, 20L, 20L);
    }

    public void register(Commands registrar) {
        registrar.register(Commands.literal("vanish")
                .requires(CommandUtil.permission("vanish"))
                .executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    if (self == null) {
                        return 0;
                    }
                    boolean on = !isVanished(self);
                    if (on) {
                        vanished.add(self.getUniqueId());
                    } else {
                        vanished.remove(self.getUniqueId());
                    }
                    store.save(self, on);
                    apply(self, on);
                    fakeLine(self, on);
                    Msg.send(self, on ? "vanish-on" : "vanish-off");
                    return 1;
                })
                .build(), "Piilottaa sinut pelaajilta");
    }

    public boolean isVanished(Player player) {
        return vanished.contains(player.getUniqueId());
    }

    private void apply(Player player, boolean vanished) {
        player.setCollidable(!vanished);
        player.setSleepingIgnored(vanished);
        if (vanished) {
            player.setMetadata(METADATA, new FixedMetadataValue(plugin, true));
            player.showBossBar(bar);
            TabTag.show(player, Msg.raw("tab-vanished"));
        } else {
            player.removeMetadata(METADATA, plugin);
            player.hideBossBar(bar);
            TabTag.remove(player);
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(player)) {
                continue;
            }
            if (vanished && !viewer.hasPermission(SEE)) {
                viewer.hidePlayer(plugin, player);
            } else {
                viewer.showPlayer(plugin, player);
            }
        }
    }

    /** Has to look just like the real line, or it gives the player away. Staff who can see them don't get it. */
    private void fakeLine(Player about, boolean leaving) {
        Component line;
        if (vanillaLines) {
            Component name = PaperAdventure.asAdventure(((CraftPlayer) about).getHandle().getDisplayName());
            line = Component.translatable(leaving ? "multiplayer.player.left" : "multiplayer.player.joined",
                    NamedTextColor.YELLOW, name);
        } else {
            line = Msg.get(leaving ? "vanish-leave" : "vanish-join", p("player", about.getName()));
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(about) && !viewer.hasPermission(SEE)
                    && !viewer.getPersistentDataContainer().has(LINES_OFF, PersistentDataType.BYTE)) {
                viewer.sendMessage(line);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        // The games set their own line before this. Null says nothing about the style.
        if (event.joinMessage() != null) {
            vanillaLines = event.joinMessage() instanceof TranslatableComponent line
                    && line.key().startsWith("multiplayer.player.joined");
        }
        if (!joined.hasPermission(SEE)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(joined) && isVanished(other)) {
                    joined.hidePlayer(plugin, other);
                }
            }
        }
        if (store.load(joined)) {
            vanished.add(joined.getUniqueId());
            apply(joined, true);
            event.joinMessage(null);
            tellStaff(joined, "staff-joined");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent event) {
        if (isVanished(event.getPlayer())) {
            event.quitMessage(null);
            tellStaff(event.getPlayer(), "staff-left");
        }
    }

    /** After everyone else has seen the quit. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuitDone(PlayerQuitEvent event) {
        vanished.remove(event.getPlayer().getUniqueId());
    }

    private static void tellStaff(Player about, String key) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(about) && viewer.hasPermission(SEE)) {
                Msg.send(viewer, key, p("player", about.getName()));
            }
        }
    }

    // ------------------------------------------------------------------ what would give a hidden player away

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        if (isVanished(event.getPlayer())) {
            event.deathMessage(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (isVanished(event.getPlayer())) {
            event.message(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player player && isVanished(player)) {
            event.setCancelled(true);
        }
    }

    /** Pressure plates, tripwires and farmland. */
    @EventHandler
    public void onStep(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL && isVanished(event.getPlayer())) {
            event.setCancelled(true);
        }
    }
}
