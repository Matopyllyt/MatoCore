package lol.wilkyy.matoCore.achievements;

import lol.wilkyy.matoCore.achievements.Achievement.Category;
import lol.wilkyy.matoCore.achievements.Achievement.Rarity;
import lol.wilkyy.matoCore.utils.MatopyllyCues;
import lol.wilkyy.matoCore.utils.MatopyllyMenu;
import lol.wilkyy.matoCore.utils.Msg;
import lol.wilkyy.matoCore.utils.SharedDatabase;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/** Checks a player's achievements at every lobby join: gives new ones, takes away lost ones. Also shows the menu. */
public final class Achievements implements Listener {

    /** Nothing is given while the player's screen is still loading. */
    private static final int QUIET_TICKS = 60;
    /** How soon a change in the database shows on the servers. */
    private static final int READ_SECONDS = 60;

    private final JavaPlugin plugin;
    private final Predicate<Player> hidden;
    private final ProgressStore store;
    /** Null until the database has been read. */
    private volatile List<Category> categories;
    private final MatopyllyMenu.Host menus;
    /** Everyone online. */
    private final Map<UUID, Progress> players = new HashMap<>();

    /** {@code hidden}: vanished players, whose achievements nobody else hears of. */
    public Achievements(JavaPlugin plugin, MatopyllyMenu.Host menus, Predicate<Player> hidden) {
        this.plugin = plugin;
        this.menus = menus;
        this.hidden = hidden;
        store = new ProgressStore(plugin);
        if (SharedDatabase.exists()) {
            AchievementDatabase database = new AchievementDatabase(plugin);
            // The next read waits for the one before it
            Bukkit.getAsyncScheduler().runAtFixedRate(plugin, task -> {
                synchronized (database) {
                    List<Category> read = database.read();
                    if (read != null) {
                        categories = read;
                    }
                }
            }, 0, READ_SECONDS, TimeUnit.SECONDS);
        } else {
            plugin.getLogger().info("No achievements: this server has no LUCKPERMS_DATA_ADDRESS, so it doesn't know the database");
        }
    }

    /** Shows {@code owner}'s achievements to {@code viewer}. */
    public void open(Player viewer, Player owner) {
        Progress progress = players.get(owner.getUniqueId());
        if (categories == null) {
            Msg.send(viewer, "achievements-unavailable");
        } else if (progress != null) {
            new AchievementMenu(menus, viewer, owner, categories, progress).open();
        }
    }

    /** When the server stops: waits a moment for the database. */
    public void stop() {
        CompletableFuture.allOf(Bukkit.getOnlinePlayers().stream().filter(player -> players.containsKey(player.getUniqueId()))
                .map(player -> store.save(player, players.get(player.getUniqueId())))
                .toArray(CompletableFuture[]::new)).completeOnTimeout(null, 5, TimeUnit.SECONDS).join();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Progress progress = store.load(player);
        players.put(player.getUniqueId(), progress);
        if (inLobby()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (players.get(player.getUniqueId()) == progress) { // still the same visit
                    check(player, progress);
                }
            }, QUIET_TICKS);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Progress progress = players.remove(event.getPlayer().getUniqueId());
        if (progress != null) {
            store.save(event.getPlayer(), progress);
        }
    }

    /** The lobby is the server without a game. */
    private static boolean inLobby() {
        return !Bukkit.getPluginManager().isPluginEnabled("kusitaisto") && !Bukkit.getPluginManager().isPluginEnabled("ruudukkotaisto");
    }

    private void check(Player player, Progress progress) {
        List<Category> categories = this.categories;
        if (categories == null) {
            return;
        }
        List<Achievement> all = categories.stream().flatMap(category -> category.achievements().stream()).toList();
        List<Achievement> reached = all.stream().filter(a -> !progress.has(a) && a.joinCheck().passes(player)).toList();
        // Taken away without a word
        all.stream().filter(a -> progress.has(a) && a.joinCheck().lost(player, progress.done.get(a.id()))).forEach(progress::remove);
        reached.forEach(a -> progress.finish(a, LocalDate.now().toEpochDay()));
        store.save(player, progress);
        if (!reached.isEmpty()) {
            tell(player, reached);
        }
    }

    /** One toast and one line at a time, also when a player gets many at once. */
    private void tell(Player player, List<Achievement> reached) {
        Achievement best = reached.stream().max(Comparator.comparing(Achievement::rarity)).orElseThrow();
        Toast.show(plugin, player, best);
        if (best.rarity() != Rarity.CHALLENGE) { // the game plays its own sound for those
            Msg.cue(player, MatopyllyCues.SECRET);
        }
        if (reached.size() > 1) {
            Msg.quiet(player, "achievement-many", Msg.p("count", reached.size()));
            return;
        }
        TagResolver values = TagResolver.resolver(Placeholder.component("title", best.name()), Msg.p("player", player.getName()));
        Msg.quiet(player, best.rarity() == Rarity.CHALLENGE ? "achievement-challenge" : "achievement-made", values);
        if (best.rarity() != Rarity.TASK && !hidden.test(player)) {
            String key = best.rarity() == Rarity.CHALLENGE ? "achievement-challenge-others" : "achievement-made-others";
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(player)) {
                    Msg.quiet(other, key, values);
                }
            }
        }
    }
}
