package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static lol.wilkyy.matoCore.utils.Msg.p;

/** /speed [1-10] [player]: the fly speed when flying, otherwise the walk speed. 1 is the normal speed of both. */
public final class SpeedCommand {

    private SpeedCommand() {
    }

    public static void register(Commands registrar) {
        registrar.register(Commands.literal("speed")
                .requires(CommandUtil.permission("speed"))
                .executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    return self == null ? 0 : set(ctx.getSource().getSender(), self, 1);
                })
                .then(Commands.argument("speed", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> {
                            Player self = CommandUtil.self(ctx);
                            return self == null ? 0 : set(ctx.getSource().getSender(), self,
                                    IntegerArgumentType.getInteger(ctx, "speed"));
                        })
                        .then(CommandUtil.playerArgument()
                                .requires(CommandUtil.permission("speed.others"))
                                .executes(ctx -> set(ctx.getSource().getSender(), CommandUtil.player(ctx),
                                        IntegerArgumentType.getInteger(ctx, "speed")))))
                .build(), "Vaihtaa kävely- tai lentonopeuden");
    }

    private static int set(CommandSender sender, Player target, int speed) {
        boolean flying = target.isFlying();
        if (flying) {
            target.setFlySpeed(speed / 10f);
        } else {
            // From the normal 0.2 to the highest allowed 1.0, in even steps.
            target.setWalkSpeed(Math.min(1f, 0.2f + (speed - 1) * 0.8f / 9f));
        }
        Msg.sendAbout(sender, target, flying ? "speed-fly" : "speed-walk", p("speed", speed));
        return 1;
    }
}
