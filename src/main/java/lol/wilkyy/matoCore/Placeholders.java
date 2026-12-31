package lol.wilkyy.matoCore;

import lol.wilkyy.matoCore.afk.Afk;
import lol.wilkyy.matoCore.levels.Levels;
import lol.wilkyy.matoCore.playtime.PlaytimeTop;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.OfflinePlayer;

/**
 * For holograms and sidebars.
 * <ul>
 * <li>Levels, only the number: %matocore_level% is the network level and %matocore_level_kusitaisto% a game's.
 * <li>%matocore_afk% is true or false.
 * <li>The playtime leaderboard's lines: %matocore_playtime_1% is the first row, %matocore_playtime_2% the next one,
 * %matocore_playtime_updated% is when it was read and %matocore_playtime_own% is the reader's own rank.
 * </ul>
 * Only touch this class when PlaceholderAPI is there.
 */
final class Placeholders extends PlaceholderExpansion {

    private static final String AFK = "afk";
    private static final String BOARD = "playtime_";
    private static final String LEVEL = "level";
    private static final String GAME_LEVEL = "level_";
    private static final String UNKNOWN = "–";

    private final PlaytimeTop top;

    Placeholders(PlaytimeTop top) {
        this.top = top;
    }

    @Override
    public String getIdentifier() {
        return "matocore";
    }

    @Override
    public String getAuthor() {
        return "wilkyy";
    }

    @Override
    public String getVersion() {
        return "1";
    }

    /** Stay registered when PlaceholderAPI reloads. */
    @Override
    public boolean persist() {
        return true;
    }

    /** Null when it isn't one of ours. */
    @Override
    public String onRequest(OfflinePlayer reader, String name) {
        if (name.equals(AFK)) {
            return String.valueOf(reader != null && Afk.isAfk(reader.getUniqueId()));
        }
        if (name.equals(LEVEL)) {
            return level(reader == null ? 0 : Levels.network(reader.getUniqueId()));
        }
        if (name.startsWith(GAME_LEVEL) && Levels.isGame(name.substring(GAME_LEVEL.length()))) {
            return level(reader == null ? 0 : Levels.level(reader.getUniqueId(), name.substring(GAME_LEVEL.length())));
        }
        if (!name.startsWith(BOARD)) {
            return null;
        }
        String part = name.substring(BOARD.length());
        Component line = switch (part) {
            case "own" -> top.own(reader == null ? null : reader.getUniqueId());
            case "updated" -> top.updated();
            default -> part.matches("[1-9]\\d{0,3}") ? top.row(Integer.parseInt(part)) : null;
        };
        return line == null ? null : MiniMessage.miniMessage().serialize(line);
    }

    private static String level(int level) {
        return level == 0 ? UNKNOWN : String.valueOf(level);
    }
}
