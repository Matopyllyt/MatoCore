package lol.wilkyy.matoCore.playtime;

import lol.wilkyy.matoCore.utils.Msg;
import lol.wilkyy.matoCore.utils.SharedDatabase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Who has played the most on the whole network, in chat and as hologram lines. MatoStats on the proxy saves the
 * playtime. Time as vanished is never counted, not even in the reader's own line: a total that jumps would give the
 * vanish away. So /peliaika can show staff more for themselves than this does.
 */
public final class PlaytimeTop {

    /** As long as this, plus the half a minute that MatoStats takes to save. */
    private static final int READ_SECONDS = 60;
    private static final int PER_PAGE = 8;
    private static final String COMMAND = "/playtimetop ";

    /** The names of players who haven't been here since MatoStats came are only in LuckPerms' table, in small letters. */
    private static final String QUERY = """
            SELECT every.player, COALESCE(MAX(p.name), MAX(l.username)) AS name, SUM(every.millis) DIV 60000 AS minutes
            FROM (
              SELECT player, ended - started AS millis FROM mato_stays WHERE NOT vanished
              UNION ALL SELECT player, millis FROM mato_playtime_before
            ) AS every
            LEFT JOIN mato_players p ON p.player = every.player
            LEFT JOIN luckperms_players l ON l.uuid = every.player
            GROUP BY every.player HAVING minutes > 0 AND name IS NOT NULL ORDER BY minutes DESC, name""";

    private record Row(UUID player, String name, long minutes, int rank) {
    }

    private record Scores(List<Row> rows, long read) {
    }

    private final JavaPlugin plugin;
    /** Null until the database has been read. */
    private volatile Scores scores;
    private boolean failing;

    public PlaytimeTop(JavaPlugin plugin) {
        this.plugin = plugin;
        if (SharedDatabase.exists()) {
            Bukkit.getAsyncScheduler().runAtFixedRate(plugin, task -> update(), 0, READ_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** One at a time: the next one waits when the database is slow. */
    private synchronized void update() {
        try {
            scores = new Scores(read(), System.currentTimeMillis());
            failing = false;
        } catch (SQLException e) {
            if (!failing) {
                failing = true;
                plugin.getLogger().warning("Playtime: the database can't be read, trying again every minute: " + e.getMessage());
            }
        }
    }

    private static List<Row> read() throws SQLException {
        List<Row> rows = new ArrayList<>();
        try (Connection connection = SharedDatabase.connect(); Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery(QUERY)) {
            while (row.next()) {
                long minutes = row.getLong("minutes");
                // The same time is the same rank, and the next rank is skipped: 1, 2, 2, 4
                int rank = !rows.isEmpty() && rows.getLast().minutes == minutes ? rows.getLast().rank : rows.size() + 1;
                rows.add(new Row(UUID.fromString(row.getString("player")), row.getString("name"), minutes, rank));
            }
        }
        return List.copyOf(rows);
    }

    // ---- In chat ----

    /** Pages count from 1. */
    public int send(CommandSender to, int page) {
        Scores scores = this.scores;
        if (scores == null) {
            Msg.send(to, "playtime-top-unavailable");
            return 0;
        }
        List<Row> rows = scores.rows;
        int pages = Math.max(1, Math.ceilDiv(rows.size(), PER_PAGE));
        if (rows.isEmpty()) {
            Msg.send(to, "playtime-top-empty");
            return 0;
        }
        if (page > pages) {
            Msg.send(to, "page-out-of-range", Msg.p("page", page), Msg.p("pages", pages));
            return 0;
        }
        List<Row> shown = rows.subList((page - 1) * PER_PAGE, Math.min(rows.size(), page * PER_PAGE));
        Msg.send(to, "playtime-top-header");
        shown.forEach(row -> to.sendMessage(line("playtime-top-row", row)));
        if (pages > 1) {
            Msg.quiet(to, "list-footer", Msg.p("page", page), Msg.p("pages", pages),
                    Placeholder.component("previous", arrow("list-previous", page - 1, pages)),
                    Placeholder.component("next", arrow("list-next", page + 1, pages)));
        }
        Row own = to instanceof Player player ? find(rows, player.getUniqueId()) : null;
        if (own != null && !shown.contains(own)) {
            to.sendMessage(line("playtime-top-own", own));
        }
        return 1;
    }

    private static Component arrow(String key, int page, int pages) {
        return page < 1 || page > pages ? Msg.get(key + "-off")
                : Msg.get(key, Placeholder.styling("turn", ClickEvent.runCommand(COMMAND + page)), Msg.p("command", COMMAND + page));
    }

    // ---- For holograms, from any thread ----

    /** The line of a place, counted from 1. An empty place has a line too, so the hologram keeps its height. */
    public Component row(int place) {
        Scores scores = this.scores;
        return scores == null || place > scores.rows.size() ? Msg.get("playtime-top-row-empty", Msg.p("rank", place))
                : line("playtime-top-row", scores.rows.get(place - 1));
    }

    public Component own(UUID reader) {
        Scores scores = this.scores;
        Row own = scores == null || reader == null ? null : find(scores.rows, reader);
        return own == null ? Msg.get("playtime-top-own-none") : line("playtime-top-own", own);
    }

    public Component updated() {
        Scores scores = this.scores;
        if (scores == null) {
            return Msg.get("playtime-top-loading");
        }
        long minutes = (System.currentTimeMillis() - scores.read) / 60_000;
        return Msg.get("playtime-top-updated", Msg.p("time", minutes == 0 ? "alle 1 min" : time(minutes)));
    }

    private static Row find(List<Row> rows, UUID player) {
        return rows.stream().filter(row -> row.player.equals(player)).findFirst().orElse(null);
    }

    private static Component line(String key, Row row) {
        return Msg.get(key, Msg.p("rank", row.rank), Msg.p("player", row.name), Msg.p("time", time(row.minutes)));
    }

    /** As /peliaika writes it. */
    private static String time(long minutes) {
        return minutes < 60 ? minutes + " min" : minutes / 60 + " h " + minutes % 60 + " min";
    }
}
