package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import static lol.wilkyy.matoCore.utils.Msg.p;

/** /fly, /god, /heal and /feed, each with [player]. */
public final class PlayerCommands {

    private PlayerCommands() {
    }

    public static void register(Commands registrar) {
        registrar.register(CommandUtil.selfOrOther("fly", PlayerCommands::fly).build(), "Lentäminen päälle tai pois");
        registrar.register(CommandUtil.selfOrOther("god", PlayerCommands::god).build(), "Kuolemattomuus päälle tai pois");
        registrar.register(CommandUtil.selfOrOther("heal", PlayerCommands::heal).build(), "Parantaa pelaajan");
        registrar.register(CommandUtil.selfOrOther("feed", PlayerCommands::feed).build(), "Täyttää nälän");
    }

    private static int fly(CommandSender sender, Player target) {
        GameMode mode = target.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            Msg.send(sender, "fly-always", p("mode", GamemodeCommands.displayName(mode)));
            return 0;
        }
        boolean on = !target.getAllowFlight();
        target.setAllowFlight(on); // off also stops the flight
        Msg.sendAbout(sender, target, on ? "fly-on" : "fly-off");
        return 1;
    }

    /** The server saves this with the player, so it stays on after a rejoin. */
    private static int god(CommandSender sender, Player target) {
        // Bukkit's own checks also say yes in creative mode or while the player is still loading in.
        boolean on = !((CraftPlayer) target).getHandle().isPermanentlyInvulnerable();
        target.setInvulnerable(on);
        Msg.sendAbout(sender, target, on ? "god-on" : "god-off");
        return 1;
    }

    private static int heal(CommandSender sender, Player target) {
        if (isDead(sender, target)) {
            return 0;
        }
        target.setHealth(target.getAttribute(Attribute.MAX_HEALTH).getValue());
        target.setFireTicks(0);
        target.setFreezeTicks(0);
        Msg.sendAbout(sender, target, "heal");
        return 1;
    }

    private static int feed(CommandSender sender, Player target) {
        if (isDead(sender, target)) {
            return 0;
        }
        target.setFoodLevel(20);
        target.setSaturation(10f);
        target.setExhaustion(0f);
        Msg.sendAbout(sender, target, "feed");
        return 1;
    }

    private static boolean isDead(CommandSender sender, Player target) {
        if (target.isDead()) {
            Msg.send(sender, "player-dead", p("player", target.getName()));
            return true;
        }
        return false;
    }
}
