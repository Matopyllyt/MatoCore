package lol.wilkyy.matoCore.utils;

import me.neznamy.tab.api.TabAPI;
import me.neznamy.tab.api.TabPlayer;
import me.neznamy.tab.api.tablist.TabListFormatManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** A tag after a player's name in the player list. The TAB plugin owns those names when it is installed. */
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

        static void remove(Player player) {
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            TabListFormatManager names = TabAPI.getInstance().getTabListFormatManager();
            if (names != null && tabPlayer != null && tabPlayer.isLoaded()) {
                names.setSuffix(tabPlayer, null);
            }
        }
    }
}
