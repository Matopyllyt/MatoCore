package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /invsee &lt;player&gt;: their real inventory (not armor and offhand), so changes show at once.
 * Moving items needs "matocore.invsee.edit".
 */
public final class InvseeCommand implements Listener {

    /** Who is looking -> whose inventory. */
    private final Map<UUID, UUID> viewing = new HashMap<>();

    public void register(Commands registrar) {
        registrar.register(Commands.literal("invsee")
                .requires(CommandUtil.permission("invsee"))
                .then(CommandUtil.playerArgument().executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    return self == null ? 0 : open(self, CommandUtil.player(ctx));
                }))
                .build(), "Avaa pelaajan tavaraluettelon");
    }

    private int open(Player self, Player target) {
        if (self.equals(target)) {
            Msg.send(self, "invsee-self");
            return 0;
        }
        if (self.openInventory(target.getInventory()) == null) {
            Msg.send(self, "failed");
            return 0;
        }
        viewing.put(self.getUniqueId(), target.getUniqueId()); // after opening, which closes the previous one
        return 1;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onClick(InventoryClickEvent event) {
        if (viewing.containsKey(event.getWhoClicked().getUniqueId())
                && !event.getWhoClicked().hasPermission("matocore.invsee.edit")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(InventoryDragEvent event) {
        if (viewing.containsKey(event.getWhoClicked().getUniqueId())
                && !event.getWhoClicked().hasPermission("matocore.invsee.edit")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        viewing.remove(event.getPlayer().getUniqueId());
    }

    // The inventory of a player who left or died is no longer the real one. Taking items from it would copy them.

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        closeViewersOf(event.getPlayer());
        viewing.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        closeViewersOf(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRespawn(PlayerRespawnEvent event) {
        closeViewersOf(event.getPlayer());
    }

    private void closeViewersOf(Player target) {
        for (Map.Entry<UUID, UUID> entry : List.copyOf(viewing.entrySet())) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null && entry.getValue().equals(target.getUniqueId())) {
                viewer.closeInventory();
            }
        }
    }
}
