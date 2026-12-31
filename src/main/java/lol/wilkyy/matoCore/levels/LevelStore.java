package lol.wilkyy.matoCore.levels;

import lol.wilkyy.matoCore.utils.SharedDatabase;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.stream.StreamSupport;

/**
 * Everyone's experience, in the network's database. What is earned goes there about once a second, always as an
 * addition, so servers can add to the same player at the same time.
 * <p>
 * Nothing is lost or added twice when the database goes away in the middle: what is on its way is first written to a
 * file, and it has an id that the database saves together with the experience. So it can be sent until it's certain
 * that it arrived, also after a restart. Everything arrives in the order it was earned.
 */
final class LevelStore {

    private static final int RETRY_SECONDS = 5;
    /** How soon a player sees what came from somewhere else, such as their old experience. */
    private static final int READ_SECONDS = 60;
    /** Longer than one try at the database takes. */
    private static final int STOP_SECONDS = 12;
    private static final String FILE_END = ".txt";

    private static final List<String> SETUP = List.of("""
            CREATE TABLE IF NOT EXISTS mato_levels (
              player UUID NOT NULL,
              game VARCHAR(32) NOT NULL,
              xp BIGINT NOT NULL DEFAULT 0 COMMENT 'All of it, old_xp too. Only ever add to it: SET xp = xp + ...',
              old_xp BIGINT NULL COMMENT 'From before there were levels. NULL: not brought in yet',
              PRIMARY KEY (player, game)
            ) DEFAULT CHARSET = utf8mb4""", """
            CREATE TABLE IF NOT EXISTS mato_levels_saved (
              batch UUID NOT NULL PRIMARY KEY COMMENT 'What a server has added to mato_levels, so it never adds the same again',
              saved TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
            ) DEFAULT CHARSET = utf8mb4""",
            "DELETE FROM mato_levels_saved WHERE saved < NOW() - INTERVAL 90 DAY");

    private record Key(UUID player, String game) {
        /** Every server changes the rows in this order, so two of them never wait for each other. */
        static final Comparator<Key> ORDER = Comparator.comparing((Key key) -> key.player.toString()).thenComparing(Key::game);
    }

    /** What is sent to the database at once. */
    private static final class Batch {
        final UUID id;
        /** Its place in the queue. The file's name starts with it, so the order lasts over a restart. */
        long number;
        final Map<Key, Long> added = new TreeMap<>(Key.ORDER);
        final Map<Key, Long> old = new TreeMap<>(Key.ORDER);
        /** The database may already have it, so nothing can be put in it any more. */
        boolean tried;

        Batch(UUID id) {
            this.id = id;
        }

        boolean isEmpty() {
            return added.isEmpty() && old.isEmpty();
        }

        void put(Batch other) {
            other.added.forEach((key, xp) -> added.merge(key, xp, Long::sum));
            other.old.forEach(old::putIfAbsent);
        }
    }

    /** @param xp by game */
    record Found(String name, Map<String, Long> xp) {
    }

    private final JavaPlugin plugin;
    private final Path folder;
    /** Null when there is no database: then levels last until the player leaves. */
    private final ScheduledExecutorService worker;

    // Every thread uses these, with the lock
    private final Set<UUID> online = new HashSet<>();
    /** Experience by game of those online whose experience has been read. Has what isn't in the database yet, too. */
    private final Map<UUID, Map<String, Long>> known = new HashMap<>();
    private final Set<UUID> toRead = new HashSet<>();
    private Batch next = new Batch(UUID.randomUUID());
    /** On their way, the oldest first. Only the worker changes it. */
    private final Deque<Batch> queue = new ArrayDeque<>();

    // Only the worker uses these
    private long lastNumber;
    private boolean ready;
    private long nextRead;
    private long nextTry;
    private volatile boolean failing;

    LevelStore(JavaPlugin plugin) {
        this.plugin = plugin;
        folder = plugin.getDataFolder().toPath().resolve("unsaved-levels");
        if (!SharedDatabase.exists()) {
            worker = null;
            plugin.getLogger().info("Levels aren't saved: this server has no LUCKPERMS_DATA_ADDRESS, so it doesn't know the database");
            return;
        }
        readFiles();
        worker = Executors.newSingleThreadScheduledExecutor(work -> {
            Thread thread = new Thread(work, "MatoCore levels");
            thread.setDaemon(true);
            return thread;
        });
        worker.scheduleWithFixedDelay(this::work, 0, 1, TimeUnit.SECONDS);
    }

    // ---- From any thread ----

    synchronized void join(UUID player) {
        online.add(player);
        if (worker == null) {
            known.put(player, new HashMap<>());
        } else {
            toRead.add(player);
            worker.execute(this::work);
        }
    }

    /** Saves at once: the player may be on their way to another server, which reads their experience. */
    synchronized void quit(UUID player) {
        online.remove(player);
        known.remove(player);
        toRead.remove(player);
        if (worker != null) {
            worker.execute(this::work);
        }
    }

    /** Experience by game before this was added. Null when it isn't known. */
    synchronized Map<String, Long> add(UUID player, String game, long xp) {
        if (worker != null) {
            next.added.merge(new Key(player, game), xp, Long::sum);
        }
        Map<String, Long> now = known.get(player);
        if (now == null) {
            return null;
        }
        Map<String, Long> before = Map.copyOf(now);
        now.merge(game, xp, Long::sum);
        return before;
    }

    synchronized void addOld(UUID player, String game, long xp) {
        if (worker != null) {
            next.old.putIfAbsent(new Key(player, game), xp);
        }
    }

    /** Experience by game. Null when it isn't known: the player isn't here, or it hasn't been read yet. */
    synchronized Map<String, Long> xp(UUID player) {
        Map<String, Long> xp = known.get(player);
        return xp == null ? null : Map.copyOf(xp);
    }

    /** Someone who may be anywhere. Null when there is no such player; fails when the database can't be read. */
    CompletableFuture<Found> find(String name) {
        if (worker == null || failing) {
            return CompletableFuture.failedFuture(new SQLException("no database"));
        }
        CompletableFuture<Found> found = new CompletableFuture<>();
        worker.execute(() -> {
            try (Connection connection = connect()) {
                found.complete(find(connection, name));
            } catch (SQLException | RuntimeException e) {
                found.completeExceptionally(e);
            }
        });
        return found;
    }

    /** When the server stops. What the database doesn't get now stays in the files until the next start. */
    void stop() {
        if (worker == null) {
            return;
        }
        worker.execute(() -> {
            nextTry = 0;
            work();
        });
        worker.shutdown();
        try {
            if (!worker.awaitTermination(STOP_SECONDS, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Levels: the database is too slow, the rest is saved at the next start");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ---- The worker ----

    private void work() {
        try {
            collect();
            long now = System.nanoTime() / 1_000_000_000L;
            if (now < nextTry && nextTry != 0) {
                return;
            }
            synchronized (this) {
                if (now >= nextRead) {
                    nextRead = now + READ_SECONDS;
                    toRead.addAll(online);
                }
                if (queue.isEmpty() && toRead.isEmpty() && ready && !failing) {
                    return;
                }
            }
            try (Connection connection = connect()) {
                send(connection);
                read(connection);
                nextTry = 0;
                if (failing) {
                    failing = false;
                    plugin.getLogger().info("Levels: the database works again, everything is saved");
                }
            } catch (SQLException e) {
                nextTry = now + RETRY_SECONDS;
                if (!failing) {
                    failing = true;
                    plugin.getLogger().warning("Levels: the database doesn't answer, trying again until it does. Nothing is lost: "
                            + e.getMessage());
                }
            }
        } catch (RuntimeException e) { // or the worker would never run again
            plugin.getLogger().log(Level.SEVERE, "Levels: saving failed, trying again", e);
        }
    }

    private Connection connect() throws SQLException {
        Connection connection = SharedDatabase.connect();
        if (!ready) {
            try (Statement statement = connection.createStatement()) {
                for (String sql : SETUP) {
                    statement.execute(sql);
                }
                ready = true;
            } catch (SQLException e) {
                connection.close();
                throw e;
            }
        }
        return connection;
    }

    /** Puts what was earned since the last time on its way. In a long outage it all goes in one file. */
    private void collect() {
        Batch batch;
        synchronized (this) {
            if (next.isEmpty()) {
                return;
            }
            batch = queue.peekLast();
            if (batch == null || batch.tried) {
                batch = next;
                batch.number = ++lastNumber;
                queue.add(batch);
            } else {
                batch.put(next);
            }
            next = new Batch(UUID.randomUUID());
        }
        write(batch);
    }

    private void send(Connection connection) throws SQLException {
        for (Batch batch = queue.peek(); batch != null; batch = queue.peek()) {
            batch.tried = true;
            save(connection, batch);
            synchronized (this) {
                queue.remove();
                batch.old.keySet().stream().map(Key::player).filter(online::contains).forEach(toRead::add);
            }
            try {
                Files.deleteIfExists(file(batch));
            } catch (IOException e) { // the database knows its id, so sending it again does nothing
                plugin.getLogger().warning("Levels: can't delete " + file(batch) + ": " + e.getMessage());
            }
        }
    }

    private static void save(Connection connection, Batch batch) throws SQLException {
        connection.setAutoCommit(false);
        try (PreparedStatement once = connection.prepareStatement("INSERT IGNORE INTO mato_levels_saved (batch) VALUES (?)");
             PreparedStatement add = connection.prepareStatement(
                     "INSERT INTO mato_levels (player, game, xp) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE xp = xp + VALUES(xp)");
             PreparedStatement row = connection.prepareStatement("INSERT IGNORE INTO mato_levels (player, game) VALUES (?, ?)");
             PreparedStatement old = connection.prepareStatement(
                     "UPDATE mato_levels SET xp = xp + ?, old_xp = ? WHERE player = ? AND game = ? AND old_xp IS NULL")) {
            once.setString(1, batch.id.toString());
            if (once.executeUpdate() == 1) {
                for (Map.Entry<Key, Long> entry : batch.added.entrySet()) {
                    add.setString(1, entry.getKey().player.toString());
                    add.setString(2, entry.getKey().game);
                    add.setLong(3, entry.getValue());
                    add.executeUpdate();
                }
                for (Map.Entry<Key, Long> entry : batch.old.entrySet()) {
                    row.setString(1, entry.getKey().player.toString());
                    row.setString(2, entry.getKey().game);
                    row.executeUpdate();
                    old.setLong(1, entry.getValue());
                    old.setLong(2, entry.getValue());
                    old.setString(3, entry.getKey().player.toString());
                    old.setString(4, entry.getKey().game);
                    old.executeUpdate();
                }
            }
            connection.commit();
        }
        // After an error the connection is closed, and the database takes back what wasn't committed
        connection.setAutoCommit(true);
    }

    private void read(Connection connection) throws SQLException {
        List<UUID> players;
        synchronized (this) {
            players = List.copyOf(toRead);
        }
        if (players.isEmpty()) {
            return;
        }
        Map<UUID, Map<String, Long>> read = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT player, game, xp FROM mato_levels WHERE player IN ("
                + String.join(", ", Collections.nCopies(players.size(), "?")) + ")")) {
            for (int i = 0; i < players.size(); i++) {
                statement.setString(i + 1, players.get(i).toString());
            }
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    read.computeIfAbsent(UUID.fromString(row.getString("player")), player -> new HashMap<>())
                            .put(row.getString("game"), row.getLong("xp"));
                }
            }
        }
        synchronized (this) {
            for (UUID player : players) {
                toRead.remove(player);
                if (online.contains(player)) {
                    known.put(player, withUnsaved(player, read.getOrDefault(player, new HashMap<>())));
                }
            }
        }
    }

    /** Only from the worker: between reading and this, nothing on its way may arrive. */
    private synchronized Map<String, Long> withUnsaved(UUID player, Map<String, Long> xp) {
        for (Batch batch : queue) {
            addTo(xp, batch, player);
        }
        addTo(xp, next, player);
        return xp;
    }

    private static void addTo(Map<String, Long> xp, Batch batch, UUID player) {
        batch.added.forEach((key, amount) -> {
            if (key.player.equals(player)) {
                xp.merge(key.game, amount, Long::sum);
            }
        });
    }

    /** LuckPerms knows everyone who has been here, in small letters. MatoStats has the name as it's written. */
    private Found find(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT l.uuid, COALESCE(p.name, l.username) AS name, x.game, x.xp FROM luckperms_players l
                LEFT JOIN mato_players p ON p.player = l.uuid LEFT JOIN mato_levels x ON x.player = l.uuid
                WHERE l.username = LOWER(?)""")) {
            statement.setString(1, name);
            try (ResultSet row = statement.executeQuery()) {
                UUID player = null;
                String written = null;
                Map<String, Long> xp = new HashMap<>();
                while (row.next()) {
                    player = UUID.fromString(row.getString("uuid"));
                    written = row.getString("name");
                    if (row.getString("game") != null) {
                        xp.put(row.getString("game"), row.getLong("xp"));
                    }
                }
                return player == null ? null : new Found(written, withUnsaved(player, xp));
            }
        }
    }

    // ---- The files: one for each batch, a line for each player and game. Their names sort in the order of the queue ----

    private Path file(Batch batch) {
        return folder.resolve("%019d_%s%s".formatted(batch.number, batch.id, FILE_END));
    }

    private void write(Batch batch) {
        StringBuilder text = new StringBuilder();
        batch.added.forEach((key, xp) -> text.append("add ").append(key.player).append(' ').append(key.game).append(' ').append(xp).append('\n'));
        batch.old.forEach((key, xp) -> text.append("old ").append(key.player).append(' ').append(key.game).append(' ').append(xp).append('\n'));
        Path file = file(batch);
        Path half = folder.resolve(batch.id + ".tmp");
        try {
            Files.createDirectories(folder);
            Files.writeString(half, text);
            Files.move(half, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().warning("Levels: can't write " + file + ", so a crash right now would lose it: " + e.getMessage());
        }
    }

    /**
     * What the database didn't get before the server stopped, the oldest first: of a player's old experience only the
     * first amount counts, and a later one also has what they earned in between.
     */
    private void readFiles() {
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + FILE_END)) {
            for (Path file : StreamSupport.stream(files.spliterator(), false).sorted().toList()) {
                try {
                    String[] name = file.getFileName().toString().replace(FILE_END, "").split("_");
                    Batch batch = new Batch(UUID.fromString(name[1]));
                    batch.number = Long.parseLong(name[0]);
                    lastNumber = Math.max(lastNumber, batch.number);
                    for (String line : Files.readAllLines(file)) {
                        String[] part = line.split(" ");
                        (part[0].equals("old") ? batch.old : batch.added)
                                .put(new Key(UUID.fromString(part[1]), part[2]), Long.parseLong(part[3]));
                    }
                    batch.tried = true;
                    queue.add(batch);
                } catch (IOException | RuntimeException e) {
                    plugin.getLogger().warning("Levels: can't read " + file + ", it was left there: " + e);
                }
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Levels: can't read " + folder + ": " + e.getMessage());
        }
    }
}
