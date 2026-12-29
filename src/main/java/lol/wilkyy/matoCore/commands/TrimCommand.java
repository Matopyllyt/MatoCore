package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.trims.Trims;
import org.bukkit.entity.Player;

import java.util.List;

/** /trim: the armour trim editor. Everyone has the command; it tells the others that trims are for MATO players. */
public final class TrimCommand {

    private TrimCommand() {
    }

    public static void register(Commands registrar) {
        registrar.register(Commands.literal("trim")
                .executes(ctx -> {
                    Player player = CommandUtil.self(ctx);
                    if (player == null) {
                        return 0;
                    }
                    Trims.open(player);
                    return 1;
                })
                .build(), "Haarniskan koristeet (MATO)", List.of("trimmi", "trimmit"));
    }
}
