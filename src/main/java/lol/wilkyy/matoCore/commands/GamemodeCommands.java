package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.MessageUtil;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

public class GamemodeCommands {
    public static void register(Commands registrar) {
        registrar.register(Commands.literal("gmc")
                .requires(source -> source.getExecutor() instanceof Player)
                .executes(ctx -> {
                    Player player = (Player) ctx.getSource().getSender();

                    player.setGameMode(GameMode.CREATIVE);

                    MessageUtil.Message(player, "<gray>Pelimuodoksi asetettu <white>Creative");
                    return 1;
                })
                .build());
        registrar.register(Commands.literal("gms")
                .requires(source -> source.getExecutor() instanceof Player)
                .executes(ctx -> {
                    Player player = (Player) ctx.getSource().getSender();

                    player.setGameMode(GameMode.SURVIVAL);

                    MessageUtil.Message(player, "<gray>Pelimuodoksi asetettu <white>Survival");
                    return 1;
                })
                .build());
        registrar.register(Commands.literal("gmsp")
                .requires(source -> source.getExecutor() instanceof Player)
                .executes(ctx -> {
                    Player player = (Player) ctx.getSource().getSender();

                    player.setGameMode(GameMode.SPECTATOR);

                    MessageUtil.Message(player, "<gray>Pelimuodoksi asetettu <white>Spectator");
                    return 1;
                })
                .build());
        registrar.register(Commands.literal("gma")
                .requires(source -> source.getExecutor() instanceof Player)
                .executes(ctx -> {
                    Player player = (Player) ctx.getSource().getSender();

                    player.setGameMode(GameMode.ADVENTURE);

                    MessageUtil.Message(player, "<gray>Pelimuodoksi asetettu <white>Adventure");
                    return 1;
                })
                .build());
    }
}
