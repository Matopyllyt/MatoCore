package lol.wilkyy.matoCore.achievements;

import lol.wilkyy.matoCore.achievements.Achievement.Category;
import lol.wilkyy.matoCore.achievements.Achievement.Rarity;
import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Reads the achievements from the network's database, the one LuckPerms uses: the servers get its address and login
 * as LUCKPERMS_DATA_... environment variables. Call it off the main thread, and from one thread at a time.
 */
final class AchievementDatabase {

    private static final String SETUP = "achievements-setup.sql";
    private static final int TIMEOUT_MILLIS = 5000;

    private final JavaPlugin plugin;
    private final String address = System.getenv("LUCKPERMS_DATA_ADDRESS");
    /** What was wrong at the last read, so that the console hears of it once. */
    private List<String> problems = List.of();

    AchievementDatabase(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** False on a server that isn't part of the network, such as a test server. */
    boolean exists() {
        return address != null;
    }

    /** The categories in order, also the ones without achievements yet. Null when the database can't be read. */
    List<Category> read() {
        List<String> found = new ArrayList<>();
        List<Category> categories = null;
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            setUp(statement);
            categories = read(statement, found);
        } catch (SQLException | IOException e) {
            found.add("the database can't be read, trying again every minute: " + e.getMessage());
        }
        if (!found.equals(problems)) {
            found.forEach(problem -> plugin.getLogger().warning("Achievements: " + problem));
            problems = found;
        }
        return categories;
    }

    private Connection connect() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver"); // comes with Paper
        } catch (ClassNotFoundException e) {
            throw new SQLException("no database driver", e);
        }
        return DriverManager.getConnection("jdbc:mysql://" + address + "/" + System.getenv("LUCKPERMS_DATA_DATABASE")
                        + "?connectTimeout=" + TIMEOUT_MILLIS + "&socketTimeout=" + TIMEOUT_MILLIS,
                System.getenv("LUCKPERMS_DATA_USERNAME"), System.getenv("LUCKPERMS_DATA_PASSWORD"));
    }

    /** Makes the tables on the network's first start. The lock is for servers that start at the same time. */
    private void setUp(Statement statement) throws SQLException, IOException {
        if (hasTables(statement)) {
            return;
        }
        statement.execute("DO GET_LOCK('matocore_achievements', 4)");
        try {
            if (!hasTables(statement)) {
                try (InputStream file = Objects.requireNonNull(plugin.getResource(SETUP))) {
                    for (String sql : new String(file.readAllBytes(), StandardCharsets.UTF_8).split(";\\s*(\\R|$)")) {
                        if (!sql.isBlank()) {
                            statement.execute(sql);
                        }
                    }
                }
                plugin.getLogger().info("Achievements: made the tables in the database");
            }
        } finally {
            statement.execute("DO RELEASE_LOCK('matocore_achievements')");
        }
    }

    /** Looks for the table that is made last. */
    private static boolean hasTables(Statement statement) throws SQLException {
        try (ResultSet table = statement.executeQuery("SHOW TABLES LIKE 'matocore\\_achievements'")) {
            return table.next();
        }
    }

    private static List<Category> read(Statement statement, List<String> problems) throws SQLException {
        Map<String, Category> categories = new LinkedHashMap<>();
        try (ResultSet row = statement.executeQuery("SELECT * FROM matocore_achievement_categories ORDER BY position, id")) {
            while (row.next()) {
                categories.put(row.getString("id"), new Category(icon(row, problems), row.getString("name"),
                        row.getString("description"), new ArrayList<>()));
            }
        }
        try (ResultSet row = statement.executeQuery("SELECT * FROM matocore_achievements ORDER BY position, id")) {
            while (row.next()) {
                String id = row.getString("id");
                Category category = categories.get(row.getString("category"));
                JoinCheck joinCheck = joinCheck(row);
                String problem = !id.matches("[a-z0-9_-]+") ? "the id may only have a-z, 0-9, - and _"
                        : category == null ? "no such category"
                        : joinCheck == null ? "it needs ranks or joined_before" : null;
                if (problem != null) {
                    problems.add(id + " was left out: " + problem);
                    continue;
                }
                category.achievements().add(new Achievement(id, icon(row, problems), row.getString("title"),
                        row.getString("description"), Rarity.valueOf(row.getString("rarity").toUpperCase(Locale.ROOT)), joinCheck));
            }
        }
        if (categories.size() > AchievementMenu.MAX_CATEGORIES) {
            problems.add("only the first " + AchievementMenu.MAX_CATEGORIES + " categories are used, the menu has no room for more");
        }
        return categories.values().stream().limit(AchievementMenu.MAX_CATEGORIES).toList();
    }

    /** Null when the row has neither. */
    private static JoinCheck joinCheck(ResultSet row) throws SQLException {
        String ranks = row.getString("ranks");
        if (ranks != null && !ranks.isBlank()) {
            return new JoinCheck.Rank(Arrays.stream(ranks.toLowerCase(Locale.ROOT).split(","))
                    .map(String::trim).collect(Collectors.toSet()));
        }
        LocalDate date = row.getObject("joined_before", LocalDate.class);
        return date == null ? null : new JoinCheck.JoinedBefore(date);
    }

    private static Material icon(ResultSet row, List<String> problems) throws SQLException {
        Material icon = Material.matchMaterial(row.getString("icon"));
        if (icon == null || !icon.isItem() || icon.isAir()) {
            problems.add(row.getString("id") + " has no such item as its icon: " + row.getString("icon"));
            return Material.PAPER;
        }
        return icon;
    }
}
