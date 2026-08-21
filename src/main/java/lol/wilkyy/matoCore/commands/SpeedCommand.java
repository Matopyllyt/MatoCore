package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.MessageUtil;
import org.bukkit.entity.Player;

public class SpeedCommand {
    public static void register(Commands registrar) {
        registrar.register(Commands.literal("speed")
                .requires(source -> source.getExecutor() instanceof Player)
                .executes(ctx -> {
                    Player player = (Player) ctx.getSource().getSender();

                    if (player.isFlying()) {
                        player.setFlySpeed(0.1f);
                    } else {
                        player.setWalkSpeed(0.2f);
                    }

                    MessageUtil.Message(player, "<gray>Nopeus palautettu oletusarvoon");
                    return 1;
                })
                .then(Commands.argument("speed", IntegerArgumentType.integer())
                        .executes(ctx -> {
                            Player player = (Player) ctx.getSource().getSender();
                            int speed = ctx.getArgument("speed", int.class);

                            if (player.isFlying()) {
                                player.setFlySpeed((float) speed / 10);
                            } else {
                                if (speed != 10) {
                                    speed += 1;
                                    player.setWalkSpeed((float) speed / 10);
                                    speed -= 1;
                                } else {
                                    player.setWalkSpeed((float) speed / 10);
                                }
                            }

                            MessageUtil.Message(player, "<gray>Nopeudeksi vaihdettu <white>" + speed);
                            return 1;
                        })
                )
                .build());
    }
}
