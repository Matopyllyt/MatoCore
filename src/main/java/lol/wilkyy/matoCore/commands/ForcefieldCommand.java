package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.MatopyllyCues;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** /forcefield and /ff: flings away the players who come near. It goes off when the player leaves the server. */
public final class ForcefieldCommand implements Listener {

    private static final double RADIUS = 4;
    private static final double SPEED = 1.5;
    private static final double LIFT = 0.5;
    private static final int CHECK_TICKS = 2;
    /** Time to fly off before the next fling: without it the lift would be given again and again. */
    private static final int REST_TICKS = 10;

    private final Predicate<Player> hidden;
    private final Set<UUID> fields = new HashSet<>();
    /** The tick each player was last flung on. */
    private final Map<UUID, Integer> flung = new HashMap<>();

    /** {@code hidden}: vanished players. They aren't flung, as the sound would give them away. */
    public ForcefieldCommand(JavaPlugin plugin, Predicate<Player> hidden) {
        this.hidden = hidden;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID id : fields) {
                Player owner = Bukkit.getPlayer(id);
                if (owner != null && !owner.isDead() && owner.getGameMode() != GameMode.SPECTATOR) {
                    push(owner);
                }
            }
        }, CHECK_TICKS, CHECK_TICKS);
    }

    public void register(Commands registrar) {
        registrar.register(CommandUtil.selfOrOther("forcefield", this::toggle).build(),
                "Voimakenttä päälle tai pois", List.of("ff"));
    }

    private int toggle(CommandSender sender, Player target) {
        boolean on = fields.add(target.getUniqueId());
        if (!on) {
            fields.remove(target.getUniqueId());
        }
        Msg.sendAbout(sender, target, on ? "forcefield-on" : "forcefield-off");
        return 1;
    }

    private void push(Player owner) {
        Location center = owner.getLocation();
        int now = Bukkit.getCurrentTick();
        boolean any = false;
        for (Player player : owner.getWorld().getPlayers()) {
            Location at = player.getLocation();
            if (player.equals(owner) || at.distanceSquared(center) > RADIUS * RADIUS || player.isDead()
                    || player.getGameMode() == GameMode.SPECTATOR || hidden.test(player)
                    || now - flung.getOrDefault(player.getUniqueId(), now - REST_TICKS) < REST_TICKS) {
                continue;
            }
            Vector away = at.toVector().subtract(center.toVector()).setY(0);
            if (away.lengthSquared() < 0.0001) { // in the very same spot: to where the owner looks
                double yaw = Math.toRadians(center.getYaw());
                away = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
            }
            player.leaveVehicle();
            player.setVelocity(away.normalize().multiply(SPEED).setY(LIFT));
            flung.put(player.getUniqueId(), now);
            any = true;
        }
        if (any) {
            Msg.cueAt(center, MatopyllyCues.LAUNCH);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        fields.remove(event.getPlayer().getUniqueId());
        flung.remove(event.getPlayer().getUniqueId());
    }
}
