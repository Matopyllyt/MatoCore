package lol.wilkyy.matoCore.utils;

import lol.wilkyy.matoCore.utils.MatopyllyCues.Cue;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;

import static java.util.Map.entry;

/** Sends the texts of config.yml, each with its Matopylly sound cue. */
public final class Msg {

    private static final MatopyllyCuePlayer CUES = new MatopyllyCuePlayer(MatopyllyCues.PROJECT_VOICE);
    /** Our own lines. The others get their cue from the design language, by key or by status glyph. */
    private static final Map<String, Cue> OWN_CUES = Map.ofEntries(
            entry("fly-on", MatopyllyCues.TOGGLE_ON),
            entry("fly-off", MatopyllyCues.TOGGLE_OFF),
            entry("god-on", MatopyllyCues.TOGGLE_ON),
            entry("god-off", MatopyllyCues.TOGGLE_OFF),
            entry("forcefield-on", MatopyllyCues.TOGGLE_ON),
            entry("forcefield-off", MatopyllyCues.TOGGLE_OFF),
            entry("glow-on", MatopyllyCues.TOGGLE_ON),
            entry("glow-off", MatopyllyCues.TOGGLE_OFF),
            entry("glow-server-on", MatopyllyCues.TOGGLE_ON),
            entry("glow-server-off", MatopyllyCues.TOGGLE_OFF),
            entry("glow-vip-only", MatopyllyCues.DENIED),
            entry("heal", MatopyllyCues.HEAL),
            entry("tphere-target", MatopyllyCues.TELEPORT),
            entry("trim-vip-only", MatopyllyCues.DENIED),
            entry("back", MatopyllyCues.TELEPORT));

    /** How far a sound carries, in blocks. */
    private static final int HEARING = 16;

    private static JavaPlugin plugin;

    private Msg() {
    }

    public static void start(JavaPlugin owner) {
        plugin = owner;
        owner.getServer().getScheduler().runTaskTimer(owner, () -> CUES.tick(), 1L, 1L);
    }

    public static Component get(String key, TagResolver... values) {
        return MiniMessage.miniMessage().deserialize(raw(key), values);
    }

    public static void send(Audience to, String key, TagResolver... values) {
        String raw = raw(key);
        if (raw.isEmpty()) {
            return;
        }
        quiet(to, key, values);
        Cue cue = OWN_CUES.containsKey(key) ? OWN_CUES.get(key) : MatopyllyCues.forMessage(key, raw);
        if (cue != null) {
            cue(to, cue);
        }
    }

    /** Sends the text without a sound. */
    public static void quiet(Audience to, String key, TagResolver... values) {
        if (!raw(key).isEmpty()) {
            to.sendMessage(get(key, values));
        }
    }

    public static void cue(Audience to, Cue cue) {
        CUES.play(to, cue);
    }

    /** Plays the cue at a place, for everyone who is near enough to hear it. */
    public static void cueAt(Location at, Cue cue) {
        CUES.playAt(() -> Audience.audience(at.getNearbyPlayers(HEARING)), at.x(), at.y(), at.z(), cue);
    }

    /** Turns our sounds on or off for the player. Call it when they join and when they change the setting. */
    public static void sounds(Player player, boolean on) {
        CUES.levels(player, on ? 1f : 0f, on ? 1f : 0f);
    }

    /** Runs our menus, with these texts and sounds. The caller registers it and closes its menus at the end. */
    public static MatopyllyMenu.Host menus() {
        return new MatopyllyMenu.Host(plugin, CUES, (player, key, values) -> get(key, values));
    }

    /** Tells the target, and with the "-for" line also the sender when that is someone else. */
    public static void sendAbout(CommandSender sender, Player target, String key, TagResolver... values) {
        send(target, key, values);
        if (!sender.equals(target)) {
            send(sender, key + "-for", TagResolver.resolver(values), p("player", target.getName()));
        }
    }

    /** A value shown as plain text: tags in it do nothing. */
    public static TagResolver p(String name, Object value) {
        return Placeholder.unparsed(name, String.valueOf(value));
    }

    /** Call it when a player leaves. */
    public static void forget(UUID player) {
        CUES.forget(player);
    }

    /** The text as it is in config.yml, not parsed. */
    public static String raw(String key) {
        // Without a second argument: with one, a text missing from config.yml would not get its default.
        String text = plugin.getConfig().getString("messages." + key);
        return text == null ? key : text;
    }
}
