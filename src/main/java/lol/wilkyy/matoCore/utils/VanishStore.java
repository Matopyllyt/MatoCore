package lol.wilkyy.matoCore.utils;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.data.DataMutateResult;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeEqualityPredicate;
import net.luckperms.api.node.types.MetaNode;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * Remembers who is vanished. With LuckPerms it is saved with the player's rank, in the database that all
 * servers share, so it follows the player. Without LuckPerms each server remembers its own.
 */
public final class VanishStore {

    private final JavaPlugin plugin;
    private final NamespacedKey key;

    public VanishStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "vanished");
    }

    /** For a player who is joining: LuckPerms has just read them from the database. */
    public boolean load(Player player) {
        boolean here = player.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
        if (!shared()) {
            return here;
        }
        if (here) {
            // Saved on this server before vanish was shared. Move it over, once.
            player.getPersistentDataContainer().remove(key);
            Shared.save(plugin, player, true);
        }
        return Shared.load(player);
    }

    public void save(Player player, boolean vanished) {
        if (shared()) {
            Shared.save(plugin, player, vanished);
        } else if (vanished) {
            player.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        } else {
            player.getPersistentDataContainer().remove(key);
        }
    }

    private static boolean shared() {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    private static final class Shared {

        /** Meta and not a permission: "matocore.*" would give a permission to a whole rank. */
        private static final MetaNode VANISHED = MetaNode.builder("matocore-vanished", "true").build();

        static boolean load(Player player) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            return user != null && user.data().contains(VANISHED, NodeEqualityPredicate.EXACT).asBoolean();
        }

        static void save(JavaPlugin plugin, Player player, boolean vanished) {
            LuckPerms luckPerms = LuckPermsProvider.get();
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                failed(plugin, player, null);
                return;
            }
            DataMutateResult changed = vanished ? user.data().add(VANISHED) : user.data().remove(VANISHED);
            if (changed.wasSuccessful()) {
                luckPerms.getUserManager().saveUser(user).whenComplete((done, error) -> {
                    if (error != null) {
                        failed(plugin, player, error);
                    }
                });
            }
        }

        private static void failed(JavaPlugin plugin, Player player, Throwable error) {
            plugin.getLogger().log(Level.WARNING, "Could not save vanish for " + player.getName(), error);
            Msg.send(player, "vanish-not-saved");
        }
    }
}
