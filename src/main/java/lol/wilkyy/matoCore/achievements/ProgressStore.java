package lol.wilkyy.matoCore.achievements;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.MetaNode;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Saves achievements where vanish is saved too: with LuckPerms in the database that all servers share,
 * without it on this server only.
 */
final class ProgressStore {

    private final JavaPlugin plugin;

    ProgressStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** For a player who is joining: LuckPerms has just read them from the database. */
    Progress load(Player player) {
        Progress progress = new Progress();
        if (shared()) {
            Shared.load(player, progress);
            return progress;
        }
        PersistentDataContainer data = player.getPersistentDataContainer();
        for (NamespacedKey key : data.getKeys()) {
            if (key.getNamespace().equals(new NamespacedKey(plugin, "x").getNamespace()) && data.has(key, PersistentDataType.LONG)) {
                progress.read(key.getKey(), data.get(key, PersistentDataType.LONG));
            }
        }
        return progress;
    }

    /** Saves what changed. The result is only for waiting: it never fails. */
    CompletableFuture<Void> save(Player player, Progress progress) {
        if (progress.unsaved.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        Set<String> names = new HashSet<>(progress.unsaved);
        progress.unsaved.clear();
        if (shared()) {
            return Shared.save(plugin, player, progress, names);
        }
        for (String name : names) {
            NamespacedKey key = new NamespacedKey(plugin, name);
            Long value = progress.saved(name);
            if (value == null) {
                player.getPersistentDataContainer().remove(key);
            } else {
                player.getPersistentDataContainer().set(key, PersistentDataType.LONG, value);
            }
        }
        return CompletableFuture.completedFuture(null);
    }

    private static boolean shared() {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    private static final class Shared {

        private static final String PREFIX = "matocore-";

        static void load(Player player, Progress progress) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                return;
            }
            for (MetaNode node : user.getNodes(NodeType.META)) {
                if (node.getMetaKey().startsWith(PREFIX)) {
                    try {
                        progress.read(node.getMetaKey().substring(PREFIX.length()), Long.parseLong(node.getMetaValue()));
                    } catch (NumberFormatException e) {
                        // Not ours ("matocore-vanished"), or edited by hand.
                    }
                }
            }
        }

        static CompletableFuture<Void> save(JavaPlugin plugin, Player player, Progress progress, Set<String> names) {
            LuckPerms luckPerms = LuckPermsProvider.get();
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                progress.unsaved.addAll(names);
                return CompletableFuture.completedFuture(null);
            }
            Set<String> keys = new HashSet<>();
            names.forEach(name -> keys.add(PREFIX + name));
            user.data().clear(node -> node instanceof MetaNode meta && keys.contains(meta.getMetaKey()));
            for (String name : names) {
                Long value = progress.saved(name);
                if (value != null) {
                    user.data().add(MetaNode.builder(PREFIX + name, String.valueOf(value)).build());
                }
            }
            return luckPerms.getUserManager().saveUser(user).exceptionally(error -> {
                plugin.getLogger().log(Level.WARNING, "Could not save achievements for " + player.getName(), error);
                if (plugin.isEnabled()) {
                    Bukkit.getScheduler().runTask(plugin, () -> progress.unsaved.addAll(names)); // tried again when the player leaves
                }
                return null;
            });
        }
    }
}
