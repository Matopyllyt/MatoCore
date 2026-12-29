package lol.wilkyy.matoCore.trims;

import lol.wilkyy.matoCore.utils.Msg;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.MetaNode;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/**
 * Saves the trims where the settings are saved too: with LuckPerms in the database that all servers share,
 * without it on this server only. The player's own data here always has the ones in use.
 */
final class TrimStore {

    /** What a player picked for one armour piece. Either half can be missing (null). */
    record Choice(String pattern, String material) {

        static final Choice NONE = new Choice(null, null);

        boolean isEmpty() {
            return pattern == null && material == null;
        }

        /** "minecraft:flow minecraft:lapis", with "-" for a missing half. */
        String text() {
            return (pattern == null ? "-" : pattern) + " " + (material == null ? "-" : material);
        }

        static Choice of(String text) {
            String[] parts = text == null ? new String[0] : text.split(" ");
            return parts.length != 2 ? NONE
                    : new Choice(parts[0].equals("-") ? null : parts[0], parts[1].equals("-") ? null : parts[1]);
        }
    }

    private final JavaPlugin plugin;

    TrimStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** For a player who is joining: LuckPerms has just read them from the database. */
    void load(Player player, Collection<String> pieces) {
        if (shared()) {
            Shared.load(player, pieces);
        }
    }

    static Choice get(Player player, String piece) {
        return Choice.of(player.getPersistentDataContainer().get(key(piece), PersistentDataType.STRING));
    }

    void set(Player player, Map<String, Choice> changes) {
        changes.forEach((piece, choice) -> setHere(player, piece, choice));
        if (shared()) {
            Shared.save(plugin, player, changes);
        }
    }

    private static void setHere(Player player, String piece, Choice choice) {
        if (choice.isEmpty()) {
            player.getPersistentDataContainer().remove(key(piece));
        } else {
            player.getPersistentDataContainer().set(key(piece), PersistentDataType.STRING, choice.text());
        }
    }

    private static NamespacedKey key(String piece) {
        return new NamespacedKey("matocore", "trim_" + piece);
    }

    private static boolean shared() {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    private static final class Shared {

        private static String metaKey(String piece) {
            return "matocore-trim-" + piece;
        }

        private static List<MetaNode> nodes(User user, String piece) {
            return user.data().toCollection().stream().filter(NodeType.META::matches).map(NodeType.META::cast)
                    .filter(node -> node.getMetaKey().equals(metaKey(piece))).toList();
        }

        static void load(Player player, Collection<String> pieces) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                return;
            }
            for (String piece : pieces) {
                List<MetaNode> nodes = nodes(user, piece);
                setHere(player, piece, nodes.isEmpty() ? Choice.NONE : Choice.of(nodes.getFirst().getMetaValue()));
            }
        }

        static void save(JavaPlugin plugin, Player player, Map<String, Choice> changes) {
            LuckPerms luckPerms = LuckPermsProvider.get();
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                failed(plugin, player, null);
                return;
            }
            changes.forEach((piece, choice) -> {
                nodes(user, piece).forEach(user.data()::remove);
                if (!choice.isEmpty()) {
                    user.data().add(MetaNode.builder(metaKey(piece), choice.text()).build());
                }
            });
            luckPerms.getUserManager().saveUser(user).whenComplete((done, error) -> {
                if (error != null) {
                    failed(plugin, player, error);
                }
            });
        }

        private static void failed(JavaPlugin plugin, Player player, Throwable error) {
            plugin.getLogger().log(Level.WARNING, "Could not save trims for " + player.getName(), error);
            Msg.send(player, "setting-not-saved");
        }
    }
}
