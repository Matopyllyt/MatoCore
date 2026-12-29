package lol.wilkyy.matoCore.joins;

import lol.wilkyy.matoCore.settings.Setting;
import lol.wilkyy.matoCore.utils.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The join and leave lines of every server, in place of Minecraft's and the games' own. A line that is null stays
 * hidden. When it's crowded there are fewer: up to 30 players every line, up to 100 only first joins, then none.
 * Someone who is back within a minute isn't announced again.
 * <p>
 * Where "games" in config.yml isn't empty (the lobby), the leave line tells which game the player went to. Only the
 * proxy knows that, and only once the player has arrived, so there the leave line comes a moment later.
 */
public final class JoinMessages implements Listener, PluginMessageListener {

    private static final int EVERY_LINE = 30;
    private static final int FIRST_JOINS = 100;
    private static final long JUST_LEFT_MS = 60_000;
    /** The proxy answers plugins' questions on this channel. */
    private static final String CHANNEL = "BungeeCord";
    /** The server a player is on. No answer while they are between two servers. */
    private static final String WHERE = "GetPlayerServer";
    /** Asked only because any player who is still in the network gets an answer. */
    private static final String STILL_HERE = "UUIDOther";
    private static final int ASK_TICKS = 4;
    /** This long without an answer, and the player has left the network. */
    private static final int GONE_TICKS = 20;
    /** A slow computer can take seconds to change servers. After this the line comes anyway. */
    private static final int LONGEST_TICKS = 200;

    private final JavaPlugin plugin;
    /** The proxy's name for a server, and the name that players see. */
    private final Map<String, String> games = new HashMap<>();
    private final Map<UUID, Long> leftAt = new HashMap<>();
    /** By name: those who left, and whose line waits for the proxy. */
    private final Map<String, Leave> waiting = new HashMap<>();

    private static final class Leave {
        private final Component normalLine;
        private final int leftTick = Bukkit.getCurrentTick();
        private int answerTick = leftTick;
        private int asked;

        private Leave(Component normalLine) {
            this.normalLine = normalLine;
        }
    }

    public JoinMessages(JavaPlugin plugin) {
        this.plugin = plugin;
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("games");
        if (section != null) {
            section.getKeys(false).forEach(server -> games.put(server, section.getString(server)));
        }
        if (!games.isEmpty()) {
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
            Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
            Bukkit.getScheduler().runTaskTimer(plugin, this::checkWaiting, ASK_TICKS, ASK_TICKS);
        }
    }

    /** For vanish: the line that a real join or leave would give now, to these players only. */
    public void fake(Player about, boolean leaving, Predicate<Player> viewers) {
        Component line = leaving ? leaveLine(about) : joinLine(about, false);
        if (leaving) {
            rememberLeave(about);
        }
        send(line, viewers.and(viewer -> !viewer.equals(about)));
    }

    /** After the games, which set their own line at NORMAL, and before vanish, which hides it at HIGHEST. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        if (event.joinMessage() != null) {
            event.joinMessage(joinLine(event.getPlayer(), !event.getPlayer().hasPlayedBefore()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        if (event.quitMessage() != null) {
            event.quitMessage(leaveLine(event.getPlayer()));
        }
    }

    // We send the lines ourselves, only to those who want them.

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoinDone(PlayerJoinEvent event) {
        waiting.remove(event.getPlayer().getName()); // the game sent them straight back: as if they never left
        announce(event.joinMessage());
        event.joinMessage(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuitDone(PlayerQuitEvent event) {
        Component line = event.quitMessage();
        if (line == null) {
            return;
        }
        event.quitMessage(null);
        rememberLeave(event.getPlayer());
        if (games.isEmpty()) {
            announce(line);
        } else {
            waiting.put(event.getPlayer().getName(), new Leave(line));
        }
    }

    private @Nullable Component joinLine(Player player, boolean first) {
        int online = Bukkit.getOnlinePlayers().size();
        if (first) {
            return online <= FIRST_JOINS ? line("join-first", player.getName()) : null;
        }
        boolean justLeft = System.currentTimeMillis() - leftAt.getOrDefault(player.getUniqueId(), 0L) < JUST_LEFT_MS;
        return online <= EVERY_LINE && !justLeft ? line("join", player.getName()) : null;
    }

    private static @Nullable Component leaveLine(Player player) {
        return Bukkit.getOnlinePlayers().size() <= EVERY_LINE ? line("leave", player.getName()) : null;
    }

    private static @Nullable Component line(String key, String player, TagResolver... values) {
        return Msg.raw(key).isEmpty() ? null
                : Msg.get(key, TagResolver.resolver(values), Msg.p("player", player));
    }

    private void rememberLeave(Player player) {
        long now = System.currentTimeMillis();
        leftAt.values().removeIf(at -> now - at >= JUST_LEFT_MS);
        leftAt.put(player.getUniqueId(), now);
    }

    private static void announce(@Nullable Component line) {
        if (line != null) {
            Bukkit.getConsoleSender().sendMessage(line);
            send(line, viewer -> true);
        }
    }

    private static void send(@Nullable Component line, Predicate<Player> viewers) {
        if (line == null) {
            return;
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (Setting.JOIN_MESSAGES.isOn(viewer) && viewers.test(viewer)) {
                viewer.sendMessage(line);
            }
        }
    }

    // ------------------------------------------------------------------ where the player went

    private void checkWaiting() {
        int now = Bukkit.getCurrentTick();
        for (Map.Entry<String, Leave> entry : List.copyOf(waiting.entrySet())) {
            Leave leave = entry.getValue();
            if (now - leave.answerTick >= GONE_TICKS || now - leave.leftTick >= LONGEST_TICKS) {
                waiting.remove(entry.getKey());
                announce(leave.normalLine);
            } else {
                ask(entry.getKey(), leave.asked++);
            }
        }
    }

    /** Any player here can carry the questions. Another one each time, as someone who just joined may not be ready. */
    private void ask(String name, int attempt) {
        List<Player> online = List.copyOf(Bukkit.getOnlinePlayers());
        if (online.isEmpty()) {
            return;
        }
        Player carrier = online.get(attempt % online.size());
        for (String question : new String[]{WHERE, STILL_HERE}) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                out.writeUTF(question);
                out.writeUTF(name);
            } catch (IOException e) {
                throw new UncheckedIOException(e); // never: it only writes to memory
            }
            carrier.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
        }
    }

    /** The proxy says nothing about a player who left the whole network. */
    @Override
    public void onPluginMessageReceived(String channel, Player carrier, byte[] message) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
            String question = in.readUTF();
            if (!question.equals(WHERE) && !question.equals(STILL_HERE)) {
                return; // the answer to another plugin
            }
            String name = in.readUTF();
            Leave leave = waiting.get(name);
            if (leave == null) {
                return;
            }
            leave.answerTick = Bukkit.getCurrentTick();
            if (question.equals(WHERE)) {
                waiting.remove(name);
                String game = games.get(in.readUTF());
                announce(game == null ? leave.normalLine : line("leave-to", name, Msg.p("game", game)));
            }
        } catch (IOException e) {
            plugin.getLogger().warning("The proxy sent something unreadable: " + e.getMessage());
        }
    }
}
