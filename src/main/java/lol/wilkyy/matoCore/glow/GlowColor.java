package lol.wilkyy.matoCore.glow;

import me.neznamy.tab.api.TabAPI;
import me.neznamy.tab.api.TabPlayer;
import me.neznamy.tab.api.nametag.NameTagManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Gives a glow the colour of the player's rank, or the nearest of the sixteen that Minecraft has for glows. A glow takes
 * the colour of the name above the player, and TAB owns those names: so the name has the colour too while it glows.
 * Without TAB or LuckPerms glows are white, and on Ruudukkotaisto too: it sets those names all the time, for its teams.
 */
final class GlowColor {

    private GlowColor() {
    }

    /** Safe to call again and again: TAB loads players a moment after they join, and forgets this when it reloads. */
    static void show(Player player) {
        if (Bukkit.getPluginManager().isPluginEnabled("TAB") && Bukkit.getPluginManager().isPluginEnabled("LuckPerms")
                && !Bukkit.getPluginManager().isPluginEnabled("ruudukkotaisto")) {
            NamedTextColor color = Rank.color(player);
            if (color == null) {
                Tab.remove(player);
            } else {
                Tab.show(player, color);
            }
        }
    }

    static void remove(Player player) {
        if (Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            Tab.remove(player);
        }
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    private static final class Rank {

        /** The last colour in the prefix. Null when it has none. */
        static NamedTextColor color(Player player) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            String prefix = user == null ? null : user.getCachedData().getMetaData().getPrefix();
            TextColor last = null;
            if (prefix != null) {
                for (Component part : MiniMessage.miniMessage().deserialize(prefix).iterable(ComponentIteratorType.DEPTH_FIRST)) {
                    last = part.color() == null ? last : part.color();
                }
            }
            return last == null ? null : NamedTextColor.nearestTo(last);
        }
    }

    /** On its own, as above. */
    private static final class Tab {

        static void show(Player player, NamedTextColor color) {
            NameTagManager names = TabAPI.getInstance().getNameTagManager();
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            if (!isReady(names, tabPlayer)) {
                return;
            }
            // TAB takes the colour from the end of the prefix, as a legacy code
            String code = LegacyComponentSerializer.legacyAmpersand().serialize(Component.text("x", color)).substring(0, 2);
            String prefix = names.getOriginalRawPrefix(tabPlayer) + code;
            String now = names.getCustomPrefix(tabPlayer);
            if (now == null || isOurs(names, tabPlayer) && !now.equals(prefix)) {
                names.setPrefix(tabPlayer, prefix);
            }
        }

        static void remove(Player player) {
            NameTagManager names = TabAPI.getInstance().getNameTagManager();
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            if (isReady(names, tabPlayer) && isOurs(names, tabPlayer)) {
                names.setPrefix(tabPlayer, null);
            }
        }

        /** {@code names} is null when name tags are off in TAB's config. */
        private static boolean isReady(NameTagManager names, TabPlayer tabPlayer) {
            if (names == null || tabPlayer == null || !tabPlayer.isLoaded()) {
                return false;
            }
            try {
                return names.getOriginalRawPrefix(tabPlayer) != null;
            } catch (NullPointerException e) {
                return false; // TAB calls a player loaded a moment before the name tag is, and has no way to ask for that
            }
        }

        /** Not when another plugin has given the player a prefix. */
        private static boolean isOurs(NameTagManager names, TabPlayer tabPlayer) {
            String now = names.getCustomPrefix(tabPlayer);
            String original = names.getOriginalRawPrefix(tabPlayer);
            return now != null && now.startsWith(original) && now.substring(original.length()).matches("&[0-9a-f]");
        }
    }
}
