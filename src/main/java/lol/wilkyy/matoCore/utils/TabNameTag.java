package lol.wilkyy.matoCore.utils;

import me.clip.placeholderapi.PlaceholderAPI;
import me.neznamy.tab.api.TabAPI;
import me.neznamy.tab.api.TabPlayer;
import me.neznamy.tab.api.nametag.NameTagManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.regex.Pattern;

/**
 * The name tag that TAB makes: the rank and the name on one line, or what a game puts in place of the rank. The name's
 * colour is the last one before it. A game's colour means something, as a bounty's does.
 */
public final class TabNameTag {

    /** TAB's own placeholder, in its groups.yml. */
    private static final String RANK = "%luckperms-prefix%";
    private static final Pattern HEX = Pattern.compile("<?[&§]?#([0-9a-fA-F]{6})>?");
    private static final Pattern NAMED = Pattern.compile("[&§]([0-9a-fA-F])");
    private static final Pattern STYLE = Pattern.compile("[&§][k-orK-OR]");

    private TabNameTag() {
    }

    /** The name with what TAB has before it, but without the rank. {@code color}: when a game has none for it. */
    public static Component name(Player player, TextColor color) {
        String prefix = isTabOn() ? Tab.prefix(player).replace(RANK, "") : "";
        if (prefix.contains("%") && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            prefix = Placeholders.fill(player, prefix);
        }
        return MiniMessage.miniMessage().deserialize("<" + color.asHexString() + ">" + toMiniMessage(prefix) + "<name>",
                Placeholder.unparsed("name", player.getName()));
    }

    /** Safe to call again and again: TAB loads players a moment after they join, and forgets this when it reloads. */
    public static void setHidden(Player player, boolean hidden) {
        if (isTabOn()) {
            Tab.setHidden(player, hidden);
        }
    }

    private static String toMiniMessage(String text) {
        text = HEX.matcher(text).replaceAll("<#$1>");
        text = NAMED.matcher(text).replaceAll(code -> "<" + color(code.group(1).charAt(0)) + ">");
        return STYLE.matcher(text).replaceAll("");
    }

    private static NamedTextColor color(char code) {
        return switch (Character.toLowerCase(code)) {
            case '0' -> NamedTextColor.BLACK;
            case '1' -> NamedTextColor.DARK_BLUE;
            case '2' -> NamedTextColor.DARK_GREEN;
            case '3' -> NamedTextColor.DARK_AQUA;
            case '4' -> NamedTextColor.DARK_RED;
            case '5' -> NamedTextColor.DARK_PURPLE;
            case '6' -> NamedTextColor.GOLD;
            case '7' -> NamedTextColor.GRAY;
            case '8' -> NamedTextColor.DARK_GRAY;
            case '9' -> NamedTextColor.BLUE;
            case 'a' -> NamedTextColor.GREEN;
            case 'b' -> NamedTextColor.AQUA;
            case 'c' -> NamedTextColor.RED;
            case 'd' -> NamedTextColor.LIGHT_PURPLE;
            case 'e' -> NamedTextColor.YELLOW;
            default -> NamedTextColor.WHITE;
        };
    }

    private static boolean isTabOn() {
        return Bukkit.getPluginManager().isPluginEnabled("TAB");
    }

    /** On its own, so the server never looks for TAB's classes when TAB isn't there. */
    private static final class Tab {

        static String prefix(Player player) {
            NameTagManager names = TabAPI.getInstance().getNameTagManager();
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            if (!NameTagColor.Tab.isReady(names, tabPlayer)) {
                return "";
            }
            String custom = names.getCustomPrefix(tabPlayer);
            // A colour of our own is for the glow around the player
            return custom == null || NameTagColor.Tab.isOurs(names, tabPlayer) ? names.getOriginalRawPrefix(tabPlayer) : custom;
        }

        static void setHidden(Player player, boolean hidden) {
            NameTagManager names = TabAPI.getInstance().getNameTagManager();
            TabPlayer tabPlayer = TabAPI.getInstance().getPlayer(player.getUniqueId());
            if (!NameTagColor.Tab.isReady(names, tabPlayer) || names.hasHiddenNameTag(tabPlayer) == hidden) {
                return;
            }
            if (hidden) {
                names.hideNameTag(tabPlayer);
            } else {
                names.showNameTag(tabPlayer);
            }
        }
    }

    /** The same for PlaceholderAPI. */
    private static final class Placeholders {

        static String fill(Player player, String text) {
            return PlaceholderAPI.setPlaceholders(player, text);
        }
    }
}
