package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.levels.Levels;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /taso for yourself, and /taso &lt;player&gt; for anyone who has been on the network. */
public final class LevelCommand {

    private LevelCommand() {
    }

    public static void register(Commands registrar, Levels levels) {
        registrar.register(Commands.literal("taso")
                .requires(CommandUtil.permission("level"))
                .executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    return self == null ? 0 : levels.show(self);
                })
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(CommandUtil.permission("level.others"))
                        .suggests((ctx, suggestions) -> {
                            String typed = suggestions.getRemainingLowerCase();
                            for (Player player : Bukkit.getOnlinePlayers()) {
                                boolean seen = !(ctx.getSource().getSender() instanceof Player viewer) || viewer.canSee(player);
                                if (seen && player.getName().toLowerCase(Locale.ROOT).startsWith(typed)) {
                                    suggestions.suggest(player.getName());
                                }
                            }
                            return suggestions.buildFuture();
                        })
                        .executes(ctx -> {
                            levels.show(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "player"));
                            return 1;
                        }))
                .build(), "Näyttää tasot", List.of("level"));
    }
}
