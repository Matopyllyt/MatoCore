package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

/** /center: to the middle of the block you stand on, looking level at the nearest of north, east, south and west. */
public final class CenterCommand {

    private CenterCommand() {
    }

    public static void register(Commands registrar) {
        registrar.register(Commands.literal("center")
                .requires(CommandUtil.permission("center"))
                .executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    return self == null ? 0 : center(self);
                })
                .build(), "Siirtää sinut kuution keskelle ja suoristaa katseesi");
    }

    private static int center(Player player) {
        ServerPlayer handle = ((CraftPlayer) player).getHandle();
        // On an edge your feet can be over the next block: its middle could be a drop.
        BlockPos block = handle.onGround()
                ? handle.mainSupportingBlockPos.orElse(handle.blockPosition())
                : handle.blockPosition();
        Location to = player.getLocation();
        to.setX(block.getX() + 0.5);
        to.setZ(block.getZ() + 0.5);
        to.setYaw(Math.round(to.getYaw() / 90) * 90);
        to.setPitch(0);
        if (!player.teleport(to, TeleportCause.COMMAND)) {
            Msg.send(player, "failed");
            return 0;
        }
        Msg.send(player, "center");
        return 1;
    }
}
