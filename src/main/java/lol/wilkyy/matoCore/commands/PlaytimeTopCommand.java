package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.playtime.PlaytimeTop;

import java.util.List;

/** /playtimetop, page by page. The proxy has /playtime: anything after that is a player's name there. */
public final class PlaytimeTopCommand {

    private PlaytimeTopCommand() {
    }

    public static void register(Commands registrar, PlaytimeTop top) {
        registrar.register(Commands.literal("playtimetop")
                .requires(CommandUtil.permission("playtimetop"))
                .executes(ctx -> top.send(ctx.getSource().getSender(), 1))
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(ctx -> top.send(ctx.getSource().getSender(), IntegerArgumentType.getInteger(ctx, "page"))))
                .build(), "Eniten pelanneet", List.of("peliaikatop"));
    }
}
