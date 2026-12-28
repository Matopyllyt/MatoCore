package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.achievements.Achievements;
import org.bukkit.entity.Player;

import java.util.List;

/** /achievements for yourself, and /achievements &lt;player&gt;. */
public final class AchievementsCommand {

    private AchievementsCommand() {
    }

    public static void register(Commands registrar, Achievements achievements) {
        registrar.register(Commands.literal("achievements")
                .requires(CommandUtil.permission("achievements"))
                .executes(ctx -> open(achievements, CommandUtil.self(ctx), null))
                .then(CommandUtil.playerArgument()
                        .requires(CommandUtil.permission("achievements.others"))
                        .executes(ctx -> open(achievements, CommandUtil.self(ctx), CommandUtil.player(ctx))))
                .build(), "Näyttää saavutukset", List.of("saavutukset"));
    }

    private static int open(Achievements achievements, Player viewer, Player owner) {
        if (viewer == null) {
            return 0;
        }
        achievements.open(viewer, owner == null ? viewer : owner);
        return 1;
    }
}
