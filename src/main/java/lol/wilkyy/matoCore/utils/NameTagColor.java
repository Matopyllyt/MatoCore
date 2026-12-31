package lol.wilkyy.matoCore.utils;

import me.neznamy.tab.api.TabAPI;
import me.neznamy.tab.api.TabPlayer;
import me.neznamy.tab.api.nametag.NameTagManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * The colour of the name above a player, one of the sixteen that Minecraft has for it. A glow has the same colour.
 * TAB owns those names, so nothing happens without it. Nor on Ruudukkotaisto: it sets those names all the time, for its teams.
 */
public final class NameTagColor {

    private NameTagColor() {
    }

    /**
     * {@code color} null: back to normal. Safe to call again and again: TAB loads players a moment after they join, and
     * forgets this when it reloads.
     */
    public static void set(Player player, NamedTextColor color) {
        if (!Bukkit.getPluginManager().isPluginEnabled("TAB") || Bukkit.getPluginManager().isPluginEnabled("ruudukkotaisto")) {
            return;
        }
        if (color == null) {
            Tab.remove(player);
        } else {
            Tab.show(player, color);
        }
    }

    /** On its own, so the server never looks for TAB's classes when TAB isn't there. */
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
