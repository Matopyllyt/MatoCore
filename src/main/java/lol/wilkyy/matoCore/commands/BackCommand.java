package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** /back: to where you were before the last teleport or death. Used twice, it brings you back again. */
public final class BackCommand implements Listener {

    private final Map<UUID, Location> places = new HashMap<>();

    public void register(Commands registrar) {
        registrar.register(Commands.literal("back")
                .requires(CommandUtil.permission("back"))
                .executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    return self == null ? 0 : back(self);
                })
                .build(), "Palaa edelliseen paikkaan");
    }

    private int back(Player player) {
        Location place = places.get(player.getUniqueId());
        if (place == null || !place.isWorldLoaded()) {
            Msg.send(player, "back-none");
            return 0;
        }
        if (!player.teleport(place, TeleportCause.COMMAND)) {
            Msg.send(player, "failed");
            return 0;
        }
        Msg.send(player, "back");
        return 1;
    }

    /** Commands and plugins only: not ender pearls, portals and so on. A step, like /center, doesn't count. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getWorld().equals(to.getWorld()) && from.distanceSquared(to) < 2) {
            return;
        }
        if (event.getCause() == TeleportCause.COMMAND || event.getCause() == TeleportCause.PLUGIN) {
            places.put(event.getPlayer().getUniqueId(), from.clone());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        places.put(event.getPlayer().getUniqueId(), event.getPlayer().getLocation());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        places.remove(event.getPlayer().getUniqueId());
    }
}
