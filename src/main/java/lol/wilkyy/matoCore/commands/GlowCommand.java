package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.glow.Glow;
import org.bukkit.entity.Player;

import java.util.List;

/** /glow for your own glow: everyone has it, and it tells the others that it's for MATO players. /glow server for all. */
public final class GlowCommand {

    private GlowCommand() {
    }

    public static void register(Commands registrar, Glow glow) {
        registrar.register(Commands.literal("glow")
                .executes(ctx -> {
                    Player player = CommandUtil.self(ctx);
                    return player == null ? 0 : glow.toggle(player);
                })
                .then(Commands.literal("server")
                        .requires(CommandUtil.permission("glow.server"))
                        .executes(ctx -> glow.toggleServer(ctx.getSource().getSender())))
                .build(), "Hohto päälle tai pois (MATO)", List.of("hohto"));
    }
}
