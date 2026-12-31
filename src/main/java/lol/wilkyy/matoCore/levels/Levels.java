package lol.wilkyy.matoCore.levels;

import lol.wilkyy.matoCore.utils.MatopyllyCues;
import lol.wilkyy.matoCore.utils.MatopyllyMenus;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The network's levels. Every game has its own experience and level, and the network level comes from all of it
 * together. The games are in config.yml, by the names used here: "kusitaisto", "ruudukkotaisto" and "kalastus".
 * <p>
 * The static methods are for the games. A name that isn't in config.yml is a mistake in the game, and throws.
 */
public final class Levels implements Listener {

    /** The game's own sound for what gave the experience, such as a kill, comes first. */
    private static final int SOUND_DELAY = 15;

    private static Levels levels;

    private final JavaPlugin plugin;
    private final LevelStore store;
    private final Curve network;
    private final Map<String, Curve> games = new LinkedHashMap<>();

    public Levels(JavaPlugin plugin) {
        this.plugin = plugin;
        network = Curve.read(section("levels.network"));
        // The keys of both: a server's config.yml can be older than the levels
        Set<String> names = new LinkedHashSet<>(Objects.requireNonNull(
                Objects.requireNonNull(plugin.getConfig().getDefaults()).getConfigurationSection("levels.games")).getKeys(false));
        names.addAll(section("levels.games").getKeys(false));
        names.forEach(name -> games.put(name, Curve.read(section("levels.games." + name))));
        store = new LevelStore(plugin);
        levels = this;
    }

    private ConfigurationSection section(String path) {
        return Objects.requireNonNull(plugin.getConfig().getConfigurationSection(path), path);
    }

    public void stop() {
        store.stop();
    }

    // ---- For the games ----

    /** Gives experience, and tells the player when they get a level. The sound comes a little later. Call it on the main thread. */
    public static void add(Player player, String game, int xp) {
        Rise rise = levels.give(player, game, xp);
        rise.game.tell(player);
        rise.network.tell(player);
        if (rise.game.isUp() || rise.network.isUp()) {
            // One sound, also for two levels at once
            levels.playLater(player, rise.game.isTenth() || rise.network.isTenth() ? MatopyllyCues.MILESTONE : MatopyllyCues.LEVEL_UP);
        }
    }

    /**
     * For a game that tells about its own levels by itself: as {@link #add}, but the player only gets the line about the
     * network level, and no sound.
     *
     * @return whether the network level went up, for the sound
     */
    public static boolean addSilently(Player player, String game, int xp) {
        Rise rise = levels.give(player, game, xp);
        rise.network.tell(player);
        return rise.network.isUp();
    }

    /**
     * Brings in what a player did before there were levels. Only the first call for a player and game counts, on any
     * server and also after a restart, so it can be called at every join. Tells the player nothing.
     * <p>
     * Call it before the first {@link #add} for the player, with 0 for someone who has nothing: otherwise what they get
     * from {@code add} would be brought in again as old experience the next time they join.
     */
    public static void addOld(UUID player, String game, long xp) {
        levels.curve(game);
        if (xp < 0) {
            throw new IllegalArgumentException("Experience can't be taken away: " + xp);
        }
        levels.store.addOld(player, game, xp);
    }

    /** A player's level in a game, from 1. 0 when it isn't known: they aren't on this server, or it's still being read. */
    public static int level(UUID player, String game) {
        Curve curve = levels.curve(game);
        Map<String, Long> xp = levels.store.xp(player);
        return xp == null ? 0 : curve.of(xp.getOrDefault(game, 0L));
    }

    /** The network level, from 1. 0 when it isn't known, as above. */
    public static int network(UUID player) {
        Map<String, Long> xp = levels.store.xp(player);
        return xp == null ? 0 : levels.network.of(sum(xp));
    }

    public static boolean isGame(String game) {
        return levels.games.containsKey(game);
    }

    /** A level before and after. */
    private record Change(Curve curve, int before, int now) {
        static Change of(Curve curve, long before, long now) {
            return new Change(curve, curve.of(before), curve.of(now));
        }

        boolean isUp() {
            return now > before;
        }

        boolean isTenth() {
            return now / 10 > before / 10;
        }

        void tell(Player player) {
            if (isUp()) {
                Msg.quiet(player, "level-up", Msg.p("name", curve.name()), Msg.p("level", now));
            }
        }
    }

    private record Rise(Change game, Change network) {
    }

    /** No change when the player's experience isn't known yet. It's saved all the same. */
    private Rise give(Player player, String game, int xp) {
        Curve curve = curve(game);
        if (xp < 0) {
            throw new IllegalArgumentException("Experience can't be taken away: " + xp);
        }
        Map<String, Long> before = xp == 0 ? null : store.add(player.getUniqueId(), game, xp);
        if (before == null) {
            return new Rise(Change.of(curve, 0, 0), Change.of(network, 0, 0));
        }
        long own = before.getOrDefault(game, 0L);
        long all = sum(before);
        return new Rise(Change.of(curve, own, own + xp), Change.of(network, all, all + xp));
    }

    private void playLater(Player player, MatopyllyCues.Cue cue) {
        if (!plugin.isEnabled()) {
            return; // a game can give experience while the server stops
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                Msg.cue(player, cue);
            }
        }, SOUND_DELAY);
    }

    private Curve curve(String game) {
        Curve curve = games.get(game);
        if (curve == null) {
            throw new IllegalArgumentException("No such game in MatoCore's config.yml: " + game);
        }
        return curve;
    }

    private static long sum(Map<String, Long> xp) {
        return xp.values().stream().mapToLong(Long::longValue).sum();
    }

    // ---- What players see ----

    /** /taso */
    public int show(Player player) {
        Map<String, Long> xp = store.xp(player.getUniqueId());
        if (xp == null) {
            Msg.send(player, "levels-unavailable");
            return 0;
        }
        Msg.send(player, "levels-header");
        rows(player, xp);
        return 1;
    }

    /** /taso with a name. The player doesn't have to be online, and the answer doesn't tell whether they are. */
    public void show(CommandSender to, String name) {
        store.find(name).whenComplete((found, error) -> {
            if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) {
                        Msg.send(to, "levels-unavailable");
                    } else if (found == null) {
                        Msg.send(to, "levels-no-player", Msg.p("player", name));
                    } else {
                        Msg.send(to, "levels-header-other", Msg.p("player", found.name()));
                        rows(to, found.xp());
                    }
                });
            }
        });
    }

    private void rows(CommandSender to, Map<String, Long> xp) {
        row(to, network, sum(xp));
        games.forEach((game, curve) -> row(to, curve, xp.getOrDefault(game, 0L)));
    }

    private static void row(CommandSender to, Curve curve, long xp) {
        int level = curve.of(xp);
        if (level == curve.highest()) {
            Msg.quiet(to, "levels-row-highest", Msg.p("name", curve.name()), Msg.p("level", level));
            return;
        }
        long done = xp - curve.start(level);
        long needed = curve.start(level + 1) - curve.start(level);
        MatopyllyMenus.Progress bar = MatopyllyMenus.progress(done, needed);
        Msg.quiet(to, "levels-row", Msg.p("name", curve.name()), Msg.p("level", level), Msg.p("filled", bar.filled()),
                Msg.p("empty", bar.empty()), Msg.p("amount", done), Msg.p("goal", needed));
    }

    // ---- Who is here ----

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        store.join(event.getPlayer().getUniqueId());
    }

    /** Last, so that what a game gives at the quit is saved too. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        store.quit(event.getPlayer().getUniqueId());
    }
}
