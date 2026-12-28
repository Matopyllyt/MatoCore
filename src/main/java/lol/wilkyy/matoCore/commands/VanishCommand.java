package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import lol.wilkyy.matoCore.utils.TabTag;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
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

import static lol.wilkyy.matoCore.utils.Msg.p;

/**
 * /vanish: hides you, also in the player list, from everyone without "matocore.vanish.see".
 * The hidden player has a boss bar, and staff who see them also see a tag in the player list.
 * It is saved with the player, so it stays on after a rejoin. Each server has its own.
 */
public final class VanishCommand implements Listener {

    private static final String SEE = "matocore.vanish.see";
    /** The usual mark that other plugins look for. */
    private static final String METADATA = "vanished";

    private final JavaPlugin plugin;
    private final NamespacedKey key;
    private final BossBar bar;

    public VanishCommand(JavaPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "vanished");
        this.bar = BossBar.bossBar(Msg.get("vanish-bar"), 1f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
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
                        self.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
                    } else {
                        self.getPersistentDataContainer().remove(key);
                    }
                    apply(self, on);
                    Msg.send(self, on ? "vanish-on" : "vanish-off");
                    return 1;
                })
                .build(), "Piilottaa sinut pelaajilta");
    }

    private boolean isVanished(Player player) {
        return player.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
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

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        if (!joined.hasPermission(SEE)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(joined) && isVanished(other)) {
                    joined.hidePlayer(plugin, other);
                }
            }
        }
        if (isVanished(joined)) {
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
