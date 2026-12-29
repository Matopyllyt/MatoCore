package lol.wilkyy.matoCore.settings;

import lol.wilkyy.matoCore.utils.Msg;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeEqualityPredicate;
import net.luckperms.api.node.types.MetaNode;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * Saves the settings that every server has where vanish is saved too: with LuckPerms in the database that all
 * servers share, without it on this server only. A game's own settings are always saved on its server only.
 */
final class SettingStore {

    /** The games had these settings themselves, before they were shared. */
    private static final String[] OLD_OWNERS = {"kusitaisto", "ruudukkotaisto"};

    private final JavaPlugin plugin;

    SettingStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** For a player who is joining: LuckPerms has just read them from the database. */
    void load(Player player) {
        for (Setting setting : Setting.values()) {
            if (!setting.everywhere()) {
                continue;
            }
            if (shared()) {
                Shared.load(player, setting);
            }
            if (takeOld(player, setting) && setting.isOn(player)) {
                set(player, setting, false);
            }
        }
    }

    void set(Player player, Setting setting, boolean on) {
        setting.set(player, on);
        if (setting.everywhere() && shared()) {
            Shared.save(plugin, player, setting, on);
        }
    }

    /** Whether the player had turned it off in a game. Moved over once. */
    private static boolean takeOld(Player player, Setting setting) {
        boolean off = false;
        for (String owner : OLD_OWNERS) {
            NamespacedKey key = setting.keyOf(owner);
            if (player.getPersistentDataContainer().has(key)) {
                player.getPersistentDataContainer().remove(key);
                off = true;
            }
        }
        return off;
    }

    private static boolean shared() {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    private static final class Shared {

        /** Meta and not a permission: "matocore.*" would give a permission to a whole rank. */
        private static MetaNode off(Setting setting) {
            return MetaNode.builder("matocore-setting-" + setting.id, "off").build();
        }

        /** Copies it to the player's data here, where the other plugins read it. */
        static void load(Player player, Setting setting) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                setting.set(player, !user.data().contains(off(setting), NodeEqualityPredicate.EXACT).asBoolean());
            }
        }

        static void save(JavaPlugin plugin, Player player, Setting setting, boolean on) {
            LuckPerms luckPerms = LuckPermsProvider.get();
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                failed(plugin, player, null);
                return;
            }
            if ((on ? user.data().remove(off(setting)) : user.data().add(off(setting))).wasSuccessful()) {
                luckPerms.getUserManager().saveUser(user).whenComplete((done, error) -> {
                    if (error != null) {
                        failed(plugin, player, error);
                    }
                });
            }
        }

        private static void failed(JavaPlugin plugin, Player player, Throwable error) {
            plugin.getLogger().log(Level.WARNING, "Could not save settings for " + player.getName(), error);
            Msg.send(player, "setting-not-saved");
        }
    }
}
