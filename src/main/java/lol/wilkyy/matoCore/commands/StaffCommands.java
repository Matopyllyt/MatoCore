package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

import static lol.wilkyy.matoCore.utils.Msg.p;

/** /tphere &lt;player&gt; and /broadcast &lt;message&gt;. */
public final class StaffCommands {

    private StaffCommands() {
    }

    public static void register(Commands registrar) {
        registrar.register(Commands.literal("tphere")
                .requires(CommandUtil.permission("tphere"))
                .then(CommandUtil.playerArgument().executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    return self == null ? 0 : teleportHere(self, CommandUtil.player(ctx));
                }))
                .build(), "Siirtää pelaajan luoksesi");
        registrar.register(Commands.literal("broadcast")
                .requires(CommandUtil.permission("broadcast"))
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                    Msg.send(Bukkit.getServer(), "broadcast", p("message", StringArgumentType.getString(ctx, "message")));
                    return 1;
                }))
                .build(), "Lähettää viestin kaikille tällä palvelimella");
    }

    private static int teleportHere(Player self, Player target) {
        if (self.equals(target)) {
            Msg.send(self, "tphere-self");
            return 0;
        }
        if (!target.teleport(self.getLocation(), TeleportCause.COMMAND)) {
            Msg.send(self, "failed");
            return 0;
        }
        Msg.send(target, "tphere-target", p("player", self.getName()));
        Msg.send(self, "tphere", p("player", target.getName()));
        return 1;
    }
}
