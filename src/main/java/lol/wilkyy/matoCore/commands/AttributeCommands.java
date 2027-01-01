package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

import static lol.wilkyy.matoCore.utils.Msg.p;

/**
 * /scale, /gravity and /reach, each with [number] [player]. Without the number it goes back to normal. The server saves
 * these with the player, so they stay until changed again, also after a death.
 */
public final class AttributeCommands {

    private interface Change {
        /** {@code number} null: back to normal. */
        void run(CommandSender sender, Player target, @Nullable Double number);
    }

    private AttributeCommands() {
    }

    /** The limits are Minecraft's own. */
    public static void register(Commands registrar) {
        register(registrar, "scale", 0.0625, 16, "Vaihtaa koon", (sender, target, number) ->
                multiply(sender, target, Attribute.SCALE, "scale", number));
        register(registrar, "gravity", 0, 12.5, "Vaihtaa painovoiman", (sender, target, number) ->
                multiply(sender, target, Attribute.GRAVITY, "gravity", number));
        register(registrar, "reach", 0, 64, "Vaihtaa, miten kauas yltää", AttributeCommands::reach);
    }

    private static void register(Commands registrar, String name, double min, double max, String does, Change change) {
        // The number comes first: "2" could be a player's name too. And the limits aren't in the argument, as then a
        // number past them would be taken for a player.
        registrar.register(Commands.literal(name)
                .requires(CommandUtil.permission(name))
                .then(Commands.argument("number", DoubleArgumentType.doubleArg())
                        .executes(ctx -> {
                            double number = number(ctx, min, max);
                            Player self = CommandUtil.self(ctx);
                            return self == null ? 0 : run(change, ctx.getSource().getSender(), self, number);
                        })
                        .then(CommandUtil.playerArgument()
                                .requires(CommandUtil.permission(name + ".others"))
                                .executes(ctx -> run(change, ctx.getSource().getSender(), CommandUtil.player(ctx),
                                        number(ctx, min, max)))))
                .then(CommandUtil.playerArgument()
                        .requires(CommandUtil.permission(name + ".others"))
                        .executes(ctx -> run(change, ctx.getSource().getSender(), CommandUtil.player(ctx), null)))
                .executes(ctx -> {
                    Player self = CommandUtil.self(ctx);
                    return self == null ? 0 : run(change, ctx.getSource().getSender(), self, null);
                })
                .build(), does);
    }

    private static double number(CommandContext<CommandSourceStack> ctx, double min, double max) throws CommandSyntaxException {
        double number = DoubleArgumentType.getDouble(ctx, "number");
        if (number < min) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.doubleTooLow().create(number, min);
        }
        if (number > max) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.doubleTooHigh().create(number, max);
        }
        return number;
    }

    private static int run(Change change, CommandSender sender, Player target, @Nullable Double number) {
        change.run(sender, target, number);
        return 1;
    }

    /** 1 is normal, 2 is twice that. */
    private static void multiply(CommandSender sender, Player target, Attribute attribute, String key, @Nullable Double number) {
        double times = number == null ? 1 : number;
        target.getAttribute(attribute).setBaseValue(normal(attribute) * times);
        Msg.sendAbout(sender, target, key, p("number", text(times)));
    }

    /** In blocks, the same for blocks and for players and mobs. Normally those two differ. */
    private static void reach(CommandSender sender, Player target, @Nullable Double blocks) {
        for (Attribute attribute : new Attribute[]{Attribute.BLOCK_INTERACTION_RANGE, Attribute.ENTITY_INTERACTION_RANGE}) {
            target.getAttribute(attribute).setBaseValue(blocks == null ? normal(attribute) : blocks);
        }
        if (blocks == null) {
            Msg.sendAbout(sender, target, "reach-normal");
        } else {
            Msg.sendAbout(sender, target, "reach", p("blocks", text(blocks)));
        }
    }

    private static double normal(Attribute attribute) {
        AttributeInstance normal = EntityType.PLAYER.getDefaultAttributes().getAttribute(attribute);
        return normal.getBaseValue();
    }

    /** As numbers are written in Finnish: 0,5. */
    private static String text(double number) {
        return new DecimalFormat("0.####", DecimalFormatSymbols.getInstance(Locale.of("fi"))).format(number);
    }
}
