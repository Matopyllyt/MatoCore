package lol.wilkyy.matoCore.utils;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.CommandResponseTracker;
import net.minecraft.server.commands.CommandResponseTracker.MessagesWithArg;
import net.minecraft.server.commands.LookAt;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** Does the teleporting and sends the feedback messages, the same way as vanilla. */
public final class Teleporter {

    private static final SimpleCommandExceptionType INVALID_POSITION =
            new SimpleCommandExceptionType(Component.translatable("commands.teleport.invalidPosition"));

    private static final MessagesWithArg<Entity, Entity> MOVED_TO_ENTITY = CommandResponseTracker.messages(
            (entity, count, destination) -> Component.translatable("commands.teleport.success.entity.single",
                    entity.getDisplayName(), destination.getDisplayName()),
            (count, total, destination) -> Component.translatable("commands.teleport.success.entity.multiple",
                    count, destination.getDisplayName()));

    private static final MessagesWithArg<Entity, Vec3> MOVED_TO_POSITION = CommandResponseTracker.messages(
            (entity, count, pos) -> Component.translatable("commands.teleport.success.location.single",
                    entity.getDisplayName(), format(pos.x), format(pos.y), format(pos.z)),
            (count, total, pos) -> Component.translatable("commands.teleport.success.location.multiple",
                    count, format(pos.x), format(pos.y), format(pos.z)));

    private Teleporter() {
    }

    /** Teleports the targets to another entity, and copies where that entity is looking. */
    public static int toEntity(CommandSourceStack source, Collection<? extends Entity> targets, Entity destination)
            throws CommandSyntaxException {
        CommandResponseTracker<Entity> moved = CommandResponseTracker.create();
        for (Entity target : targets) {
            teleport(source, target, (ServerLevel) destination.level(),
                    destination.getX(), destination.getY(), destination.getZ(),
                    EnumSet.noneOf(Relative.class), destination.getYRot(), destination.getXRot(), null);
            moved.track(target);
        }
        return moved.sendFeedback(source, true, MOVED_TO_ENTITY, destination);
    }

    /**
     * Teleports the targets to a position.
     *
     * @param rotation where they should look, or null to keep their rotation
     * @param lookAt   what they should face, or null for nothing
     */
    public static int toPosition(CommandSourceStack source, Collection<? extends Entity> targets, ServerLevel level,
                                 Coordinates location, @Nullable Coordinates rotation, @Nullable LookAt lookAt)
            throws CommandSyntaxException {
        CommandResponseTracker<Entity> moved = CommandResponseTracker.create();
        Vec3 pos = location.getPosition(source);
        Vec2 rot = rotation == null ? null : rotation.getRotation(source);

        for (Entity target : targets) {
            boolean sameDimension = target.level().dimension() == level.dimension();
            float yaw = rot == null ? target.getYRot() : rot.y;
            float pitch = rot == null ? target.getXRot() : rot.x;
            teleport(source, target, level, pos.x, pos.y, pos.z,
                    relatives(location, rotation, sameDimension), yaw, pitch, lookAt);
            moved.track(target);
        }
        return moved.sendFeedback(source, true, MOVED_TO_POSITION, pos);
    }

    /**
     * Which values were typed with ~ or ^. Those are sent as an offset instead of a fixed value,
     * so players keep their momentum and don't get a camera jerk.
     */
    private static Set<Relative> relatives(Coordinates location, @Nullable Coordinates rotation, boolean sameDimension) {
        boolean x = location.isXRelative();
        boolean y = location.isYRelative();
        boolean z = location.isZRelative();
        return Relative.union(
                Relative.direction(x, y, z),
                sameDimension ? Relative.position(x, y, z) : Set.of(),
                rotation == null ? Relative.ROTATION : Relative.rotation(rotation.isYRelative(), rotation.isXRelative()));
    }

    private static void teleport(CommandSourceStack source, Entity target, ServerLevel level,
                                 double x, double y, double z, Set<Relative> relatives,
                                 float yaw, float pitch, @Nullable LookAt lookAt) throws CommandSyntaxException {
        if (!Level.isInSpawnableBounds(BlockPos.containing(x, y, z))) {
            throw INVALID_POSITION.create();
        }

        // Relative values have to be given as the difference from where the target is now.
        double newX = relatives.contains(Relative.X) ? x - target.getX() : x;
        double newY = relatives.contains(Relative.Y) ? y - target.getY() : y;
        double newZ = relatives.contains(Relative.Z) ? z - target.getZ() : z;
        float newYaw = Mth.wrapDegrees(relatives.contains(Relative.Y_ROT) ? yaw - target.getYRot() : yaw);
        float newPitch = Mth.wrapDegrees(relatives.contains(Relative.X_ROT) ? pitch - target.getXRot() : pitch);

        // False when it didn't happen, for example because another plugin cancelled it.
        if (!target.teleportTo(level, newX, newY, newZ, relatives, newYaw, newPitch, true, TeleportCause.COMMAND)) {
            return;
        }

        if (lookAt != null) {
            lookAt.perform(source, target);
        }

        // Stop falling, unless gliding with an elytra.
        if (!(target instanceof LivingEntity living && living.isFallFlying())) {
            target.setDeltaMovement(target.getDeltaMovement().multiply(1.0, 0.0, 1.0));
            target.setOnGround(true);
        }

        // Mobs forget where they were walking to.
        if (target instanceof PathfinderMob mob) {
            mob.getNavigation().stop();
        }
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%f", value);
    }
}
