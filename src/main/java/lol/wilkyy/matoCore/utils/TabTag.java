package lol.wilkyy.matoCore.utils;

import me.neznamy.tab.api.TabAPI;
import me.neznamy.tab.api.TabPlayer;
import me.neznamy.tab.api.tablist.TabListFormatManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * A tag after a player's name in the player list, and a grey name for those who are AFK. Each works without the other.
 * The TAB plugin owns those names when it is installed.
 */
public final class TabTag {

    private TabTag() {
    }

    /** Safe to call again and again: TAB loads players a moment after they join, and forgets tags when it reloads. */
    public static void show(Player player, String tag) {
        if (Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            Tab.show(player, tag);
        } else {
            player.playerListName(player.displayName().append(MiniMessage.miniMessage().deserialize(tag)));
        }
    }

    public static void remove(Player player) {
        if (Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            Tab.remove(player);
        } else {
            player.playerListName(null);
        }
    }

    /** "tab-afk". Leaves the rank and what else is around the name. Call it again and again, as {@link #show}. */
    public static void grey(Player player) {
        if (Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            Tab.rename(player, Msg.raw("tab-afk"));
        } else if (player.playerListName().equals(player.displayName())) {
            player.playerListName(Msg.get("tab-afk", Msg.p("name", player.getName())));
        }
    }

    public static void notGrey(Player player) {
        if (Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            Tab.rename(player, null);
        } else {
            player.playerListName(null);
        }
    }

    /** On its own, so the server never looks for TAB's classes when TAB isn't there. */
    private static final class Tab {

        static void show(Player player, String tag) {
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            TabListFormatManager names = TabAPI.getInstance().getTabListFormatManager();
            if (names == null || tabPlayer == null || !tabPlayer.isLoaded()) {
                return;
            }
            // After the suffix from TAB's own config, which can be a rank.
            String suffix = names.getOriginalRawSuffix(tabPlayer) + tag;
            if (!suffix.equals(names.getCustomSuffix(tabPlayer))) {
                names.setSuffix(tabPlayer, suffix);
            }
        }

        /** {@code format} has the name as &lt;name&gt;. Null: back to normal. */
        static void rename(Player player, String format) {
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            TabListFormatManager names = TabAPI.getInstance().getTabListFormatManager();
            if (names == null || tabPlayer == null || !tabPlayer.isLoaded()) {
                return;
            }
            String name = format == null ? null : format.replace("<name>", names.getOriginalRawName(tabPlayer));
            if (!Objects.equals(name, names.getCustomName(tabPlayer))) {
                names.setName(tabPlayer, name);
            }
        }

        static void remove(Player player) {
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            TabListFormatManager names = TabAPI.getInstance().getTabListFormatManager();
            if (names != null && tabPlayer != null && tabPlayer.isLoaded()) {
                names.setSuffix(tabPlayer, null);
            }
        }
    }
}
