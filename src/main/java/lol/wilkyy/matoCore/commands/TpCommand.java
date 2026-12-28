package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import lol.wilkyy.matoCore.utils.Teleporter;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.commands.arguments.coordinates.RotationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.server.commands.LookAt;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * The syntax of /tp, the same as vanilla:
 * <pre>
 * /tp &lt;location&gt;
 * /tp &lt;destination&gt;
 * /tp &lt;targets&gt; &lt;destination&gt;
 * /tp &lt;targets&gt; &lt;location&gt;
 * /tp &lt;targets&gt; &lt;location&gt; &lt;rotation&gt;
 * /tp &lt;targets&gt; &lt;location&gt; facing &lt;facingLocation&gt;
 * /tp &lt;targets&gt; &lt;location&gt; facing entity &lt;facingEntity&gt; [&lt;facingAnchor&gt;]
 * </pre>
 * As in vanilla, the command itself is /teleport, and /tp is a shortcut to it.
 * What happens when it runs is in {@link Teleporter}.
 */
public final class TpCommand {

    private TpCommand() {
    }

    public static void register(io.papermc.paper.command.brigadier.Commands registrar) {
        LiteralCommandNode<CommandSourceStack> teleport = createTeleport();
        registrar.register(asPaperNode(teleport), "Teleports entities.");
        registrar.register(asPaperNode(createTp(teleport)), "Teleports entities.");
    }

    // Paper's CommandSourceStack is always the server's own CommandSourceStack underneath.
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static LiteralCommandNode<io.papermc.paper.command.brigadier.CommandSourceStack> asPaperNode(LiteralCommandNode node) {
        return (LiteralCommandNode<io.papermc.paper.command.brigadier.CommandSourceStack>) node;
    }

    /** /teleport, with everything it can do. */
    public static LiteralCommandNode<CommandSourceStack> createTeleport() {
        // Add your own subcommands here, as another .then(...). They work with /tp too.
        return literal("teleport")
                .requires(vanillaPermission())
                .then(argument("location", Vec3Argument.vec3())
                        .executes(c -> toPosition(c, self(c), null, null)))
                .then(argument("destination", EntityArgument.entity())
                        .executes(c -> toEntity(c, self(c))))
                .then(argument("targets", EntityArgument.entities())
                        .then(targetsToLocation())
                        .then(argument("destination", EntityArgument.entity())
                                .executes(c -> toEntity(c, targets(c)))))
                .build();
    }

    /** /tp, which continues as /teleport. */
    public static LiteralCommandNode<CommandSourceStack> createTp(LiteralCommandNode<CommandSourceStack> teleport) {
        return literal("tp")
                .requires(vanillaPermission())
                .redirect(teleport)
                .build();
    }

    /** /tp &lt;targets&gt; &lt;location&gt; ... */
    private static RequiredArgumentBuilder<CommandSourceStack, Coordinates> targetsToLocation() {
        return argument("location", Vec3Argument.vec3())
                .executes(c -> toPosition(c, targets(c), null, null))
                .then(argument("rotation", RotationArgument.rotation())
                        .executes(c -> toPosition(c, targets(c), RotationArgument.getRotation(c, "rotation"), null)))
                .then(facing());
    }

    /** ... facing &lt;facingLocation&gt; and ... facing entity &lt;facingEntity&gt; [&lt;facingAnchor&gt;] */
    private static LiteralArgumentBuilder<CommandSourceStack> facing() {
        return literal("facing")
                .then(literal("entity")
                        .then(argument("facingEntity", EntityArgument.entity())
                                .executes(c -> toPosition(c, targets(c), null, new LookAt.LookAtEntity(
                                        EntityArgument.getEntity(c, "facingEntity"),
                                        EntityAnchorArgument.Anchor.FEET)))
                                .then(argument("facingAnchor", EntityAnchorArgument.anchor())
                                        .executes(c -> toPosition(c, targets(c), null, new LookAt.LookAtEntity(
                                                EntityArgument.getEntity(c, "facingEntity"),
                                                EntityAnchorArgument.getAnchor(c, "facingAnchor")))))))
                .then(argument("facingLocation", Vec3Argument.vec3())
                        .executes(c -> toPosition(c, targets(c), null,
                                new LookAt.LookAtPosition(Vec3Argument.getVec3(c, "facingLocation")))));
    }

    private static int toPosition(CommandContext<CommandSourceStack> c, Collection<? extends Entity> targets,
                                  @Nullable Coordinates rotation, @Nullable LookAt lookAt) throws CommandSyntaxException {
        CommandSourceStack source = c.getSource();
        return Teleporter.toPosition(source, targets, source.getLevel(),
                Vec3Argument.getCoordinates(c, "location"), rotation, lookAt);
    }

    private static int toEntity(CommandContext<CommandSourceStack> c, Collection<? extends Entity> targets)
            throws CommandSyntaxException {
        return Teleporter.toEntity(c.getSource(), targets, EntityArgument.getEntity(c, "destination"));
    }

    /** Whoever runs the command. */
    private static Collection<? extends Entity> self(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return List.of(c.getSource().getEntityOrException());
    }

    private static Collection<? extends Entity> targets(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return EntityArgument.getEntities(c, "targets");
    }

    /** Operators (level 2), or anyone with "minecraft.command.teleport", as for the vanilla /tp. */
    private static PermissionProviderCheck<CommandSourceStack> vanillaPermission() {
        PermissionProviderCheck<CommandSourceStack> check = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
        // Paper builds the permission name from this name, and vanilla uses the same one for /tp.
        check.vanillaNode().set(literal("teleport").build());
        return check;
    }
}
