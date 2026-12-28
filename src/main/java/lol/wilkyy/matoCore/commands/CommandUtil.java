package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** What the commands have in common. */
final class CommandUtil {

    interface PlayerAction {
        /** Returns 1 when it worked and 0 when it didn't. */
        int run(CommandSender sender, Player target);
    }

    private CommandUtil() {
    }

    static Predicate<CommandSourceStack> permission(String name) {
        return source -> source.getSender().hasPermission("matocore." + name);
    }

    /** /name for yourself, and /name &lt;player&gt; with the permission "matocore.name.others". */
    static LiteralArgumentBuilder<CommandSourceStack> selfOrOther(String name, PlayerAction action) {
        return Commands.literal(name)
                .requires(permission(name))
                .executes(ctx -> {
                    Player self = self(ctx);
                    return self == null ? 0 : action.run(ctx.getSource().getSender(), self);
                })
                .then(playerArgument()
                        .requires(permission(name + ".others"))
                        .executes(ctx -> action.run(ctx.getSource().getSender(), player(ctx))));
    }

    static RequiredArgumentBuilder<CommandSourceStack, PlayerSelectorArgumentResolver> playerArgument() {
        return Commands.argument("player", ArgumentTypes.player());
    }

    static Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    /** The player who runs the command. Null, after an error message, when it isn't a player. */
    static @Nullable Player self(CommandContext<CommandSourceStack> ctx) {
        // The executor and not the sender: they differ in "/execute as <player> run ...".
        if (ctx.getSource().getExecutor() instanceof Player player) {
            return player;
        }
        Msg.send(ctx.getSource().getSender(), "players-only");
        return null;
    }
}
