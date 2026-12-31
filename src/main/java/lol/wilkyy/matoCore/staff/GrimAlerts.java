package lol.wilkyy.matoCore.staff;

import ac.grim.grimac.api.AbstractCheck;
import ac.grim.grimac.api.GrimAPIProvider;
import ac.grim.grimac.api.GrimAbstractAPI;
import ac.grim.grimac.api.config.ConfigManager;
import ac.grim.grimac.api.event.events.CommandExecuteEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Passes the alerts of Grim, the anticheat, to the proxy: MatoProxy shows them to the staff on every server. Grim's
 * punishments.yml decides what is worth an alert. They go through the connection of the player they are about, so the
 * proxy knows who and where that is.
 */
public final class GrimAlerts {

    private static final String CHANNEL = "matoproxy:alert";
    /** MatoProxy reads this first. A new number whenever what follows changes. */
    private static final int FORMAT = 1;
    private static final int LONGEST_DETAILS = 200;

    private GrimAlerts() {
    }

    /** Does nothing on a server without Grim. */
    public static void start(JavaPlugin plugin) {
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        if (Bukkit.getPluginManager().isPluginEnabled("GrimAC")) {
            Grim.listen(plugin);
        }
    }

    private static void send(JavaPlugin plugin, UUID id, byte[] alert) {
        Player player = Bukkit.getPlayer(id);
        if (player != null) {
            player.sendPluginMessage(plugin, CHANNEL, alert);
        }
    }

    /** On its own, so the server never looks for Grim's classes when Grim isn't there. */
    private static final class Grim {

        private static final Pattern PLACEHOLDER = Pattern.compile("%[^%\\s]+%");

        static void listen(JavaPlugin plugin) {
            GrimAbstractAPI grim = GrimAPIProvider.get();
            // Not always on the main thread
            grim.getEventBus().get(CommandExecuteEvent.class).onCommandExecuteSupplier(grim.getGrimPlugin(plugin), (user, check, details, command, cancelled) -> {
                if (!cancelled && plugin.isEnabled() && isAlert(grim.getConfigManager(), command)) {
                    UUID id = user.getUniqueId();
                    byte[] alert = write(check, details.get());
                    Bukkit.getScheduler().runTask(plugin, () -> send(plugin, id, alert));
                }
                return cancelled;
            });
        }

        /**
         * Grim has already put its alert line in place of the "[alert]" in punishments.yml, so that line tells it. The
         * line for its own "[proxy]" can look the same but for a word more.
         */
        private static boolean isAlert(ConfigManager config, String command) {
            String alert = config.getStringElse("alerts-format", "");
            String proxy = config.getStringElse("alerts-format-proxy", "");
            return isFrom(alert, command) && (alert.equals(proxy) || !isFrom(proxy, command));
        }

        /** Whether {@code text} is this format with its placeholders filled in. */
        private static boolean isFrom(String format, String text) {
            if (format.isBlank()) {
                return false;
            }
            StringBuilder regex = new StringBuilder();
            Matcher placeholder = PLACEHOLDER.matcher(format);
            int end = 0;
            while (placeholder.find()) {
                regex.append(Pattern.quote(format.substring(end, placeholder.start()))).append(".*?");
                end = placeholder.end();
            }
            regex.append(Pattern.quote(format.substring(end)));
            return Pattern.compile(regex.toString(), Pattern.DOTALL).matcher(text).matches();
        }

        private static byte[] write(AbstractCheck check, String details) {
            String description = check.getDescription();
            String shown = details == null ? "" : details;
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                out.writeByte(FORMAT);
                out.writeUTF(check.getCheckName());
                out.writeUTF(description == null ? "" : description);
                out.writeInt((int) check.getViolations());
                out.writeUTF(shown.substring(0, Math.min(shown.length(), LONGEST_DETAILS)));
            } catch (IOException e) {
                throw new UncheckedIOException(e); // never: it only writes to memory
            }
            return bytes.toByteArray();
        }
    }
}
