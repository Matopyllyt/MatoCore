package lol.wilkyy.matoCore.afk;

import io.papermc.paper.event.player.AsyncChatEvent;
import lol.wilkyy.matoCore.utils.TabTag;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Players who do nothing for a while are AFK, and their name is grey until they do something. Only what they do
 * themselves counts: not water, a vehicle, a hit or a teleport. "afk-minutes" in config.yml is how long it takes.
 */
public final class Afk implements Listener {

    private static final int CHECK_TICKS = 5;
    private static final float LOOKED = 0.01f;

    private static Afk afk;

    private final JavaPlugin plugin;
    private final Consumer<Player> onChange;
    private final long limit;
    private final Map<UUID, Watch> watches = new ConcurrentHashMap<>();

    /** @param onChange for what else shows it, such as the name above the player */
    public Afk(JavaPlugin plugin, Consumer<Player> onChange) {
        this.plugin = plugin;
        this.onChange = onChange;
        limit = (long) (plugin.getConfig().getDouble("afk-minutes") * 60_000_000_000L);
        afk = this;
        if (limit > 0) {
            Bukkit.getScheduler().runTaskTimer(plugin, () -> Bukkit.getOnlinePlayers().forEach(this::check), CHECK_TICKS, CHECK_TICKS);
        }
    }

    /** For other plugins, from any thread. False for someone who isn't on this server. */
    public static boolean isAfk(UUID player) {
        Watch watch = afk == null ? null : afk.watches.get(player);
        return watch != null && watch.afk;
    }

    private static final class Watch {
        volatile long last = System.nanoTime();
        volatile boolean afk;
        /** Where they looked at the last check. */
        boolean hasLook;
        float yaw;
        float pitch;
        /** What moves their view with it: a vehicle, or the one they spectate. */
        Entity carrier;
    }

    private void check(Player player) {
        Watch watch = watch(player);
        if (looked(player, watch) || isMoving(player.getCurrentInput())) {
            active(player);
        } else if (!watch.afk && System.nanoTime() - watch.last > limit) {
            watch.afk = true;
            onChange.accept(player);
        }
        if (watch.afk) {
            TabTag.grey(player); // again and again: see there
        }
    }

    /** Not from move events: the server leaves out small looks. */
    private static boolean looked(Player player, Watch watch) {
        Entity carrier = player.getSpectatorTarget() == null ? player.getVehicle() : player.getSpectatorTarget();
        Location now = player.getLocation();
        boolean looked = watch.hasLook && carrier == watch.carrier && player.getSpectatorTarget() == null
                // A vehicle turns its rider, but only sideways
                && (Math.abs(now.getPitch() - watch.pitch) > LOOKED
                || carrier == null && Math.abs(Location.normalizeYaw(now.getYaw() - watch.yaw)) > LOOKED);
        watch.hasLook = true;
        watch.yaw = now.getYaw();
        watch.pitch = now.getPitch();
        watch.carrier = carrier;
        return looked;
    }

    /** Held down. Not sneaking or sprinting: those can stay on without a hand on the keyboard. */
    private static boolean isMoving(Input input) {
        return input.isForward() || input.isBackward() || input.isLeft() || input.isRight() || input.isJump();
    }

    private void active(Player player) {
        Watch watch = watch(player);
        watch.last = System.nanoTime();
        if (!watch.afk) {
            return;
        }
        if (Bukkit.isPrimaryThread()) {
            back(player, watch);
        } else {
            Bukkit.getScheduler().runTask(plugin, () -> back(player, watch));
        }
    }

    private void back(Player player, Watch watch) {
        if (watch.afk && player.isOnline()) {
            watch.afk = false;
            TabTag.notGrey(player);
            onChange.accept(player);
        }
    }

    private Watch watch(Player player) {
        return watches.computeIfAbsent(player.getUniqueId(), id -> new Watch());
    }

    private void forgetLook(Player player) {
        watch(player).hasLook = false;
    }

    // ---- What they do. First of all, and also what other plugins cancel ----

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        watches.put(event.getPlayer().getUniqueId(), new Watch());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        watches.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onKey(PlayerInputEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL) { // water can carry someone over a pressure plate
            active(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwing(PlayerAnimationEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        active((Player) event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        active((Player) event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClose(InventoryCloseEvent event) {
        if (event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
            active((Player) event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSlot(PlayerItemHeldEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onFly(PlayerToggleFlightEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSign(SignChangeEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBook(PlayerEditBookEvent event) {
        active(event.getPlayer());
    }

    // ---- These turn the view, but the player didn't ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        forgetLook(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        forgetLook(event.getPlayer());
    }
}
