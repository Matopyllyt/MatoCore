package lol.wilkyy.matoCore.glow;

import lol.wilkyy.matoCore.afk.Afk;
import lol.wilkyy.matoCore.settings.Setting;
import lol.wilkyy.matoCore.settings.Settings;
import lol.wilkyy.matoCore.utils.Msg;
import lol.wilkyy.matoCore.utils.NameTagColor;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * MATO players glow in the colour of their rank, where "vip-glow" in config.yml is on. Each player can turn their
 * own glow off, for every server at once.
 */
public final class Glow implements Listener {

    private static final String SERVER_SWITCH = "vip-glow";
    private static final Pattern SWITCH_LINE = Pattern.compile("(?m)^" + SERVER_SWITCH + ":[^\\r\\n]*");
    private static final int CHECK_TICKS = 20;

    private final JavaPlugin plugin;
    private final Settings settings;
    /** On those whose glow is ours. In the player's data, as Minecraft saves the glow there too: also after a crash. */
    private final NamespacedKey ours;
    private boolean on;

    public Glow(JavaPlugin plugin, Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
        ours = new NamespacedKey(plugin, "glow");
        on = plugin.getConfig().getBoolean(SERVER_SWITCH);
        // Again and again: ranks, invisibility and game modes change, and games turn a glow off
        Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, CHECK_TICKS, CHECK_TICKS);
    }

    /** /glow: the player's own. */
    public int toggle(Player player) {
        if (!isVip(player)) {
            Msg.send(player, "glow-vip-only");
            return 0;
        }
        if (!on) {
            Msg.send(player, "glow-not-here");
            return 0;
        }
        boolean glow = !Setting.GLOW.isOn(player);
        settings.set(player, Setting.GLOW, glow);
        update(player);
        Msg.send(player, glow ? "glow-on" : "glow-off");
        return 1;
    }

    /** /glow server: everyone's, on this server. Stays so after a restart. */
    public int toggleServer(CommandSender sender) {
        on = !on;
        updateAll();
        Msg.send(sender, on ? "glow-server-on" : "glow-server-off");
        try {
            save();
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not save \"" + SERVER_SWITCH + "\" in config.yml", e);
            Msg.send(sender, "glow-server-not-saved");
        }
        return 1;
    }

    /** Changes only its own line: saving the whole config would lose how the file is written. */
    private void save() throws IOException {
        Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        String text = Files.readString(file);
        String line = SERVER_SWITCH + ": " + on;
        Files.writeString(file, SWITCH_LINE.matcher(text).find() ? SWITCH_LINE.matcher(text).replaceFirst(line)
                : line + System.lineSeparator() + text);
    }

    /** When the server stops, before it saves the players. */
    public void stop() {
        Bukkit.getOnlinePlayers().forEach(this::remove);
    }

    private void updateAll() {
        Bukkit.getOnlinePlayers().forEach(this::update);
    }

    /** Call it also when something that changes the colour does, such as {@link Afk}. */
    public void update(Player player) {
        // The outline shows an invisible player too, and spectators
        if (on && isVip(player) && Setting.GLOW.isOn(player) && !player.isInvisible() && player.getGameMode() != GameMode.SPECTATOR) {
            if (!player.isGlowing()) {
                player.setGlowing(true);
                player.getPersistentDataContainer().set(ours, PersistentDataType.BYTE, (byte) 1);
            }
        } else {
            remove(player);
        }
        NameTagColor.set(player, nameColor(player));
    }

    /** Grey for someone who is AFK, their glow too. But a glow that isn't ours can mean something, as a bounty does. */
    private NamedTextColor nameColor(Player player) {
        boolean isOurs = player.getPersistentDataContainer().has(ours);
        if (Afk.isAfk(player.getUniqueId()) && (isOurs || !player.isGlowing())) {
            return NamedTextColor.GRAY;
        }
        return isOurs ? RankColor.of(player) : null;
    }

    /** Leaves a glow that someone else gave. */
    private void remove(Player player) {
        if (player.getPersistentDataContainer().has(ours)) {
            player.getPersistentDataContainer().remove(ours);
            player.setGlowing(false);
        }
    }

    private static boolean isVip(Player player) {
        return player.hasPermission("kusitaisto.vip");
    }

    /** Before the games look at the player. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        remove(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        remove(event.getPlayer());
    }
}
