package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import lol.wilkyy.matoCore.utils.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

import static lol.wilkyy.matoCore.utils.Msg.p;

/** /i &lt;item&gt; [count] and /give &lt;players&gt; &lt;item&gt; [count]. The plain /minecraft:give still works too. */
public final class GiveCommand {

    /** A whole inventory without armor. */
    private static final int MAX_STACKS = 36;

    private GiveCommand() {
    }

    public static void register(Commands registrar) {
        registrar.register(Commands.literal("i")
                .requires(CommandUtil.permission("i"))
                .then(Commands.argument("item", ArgumentTypes.itemStack())
                        .executes(ctx -> giveSelf(ctx, 1))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> giveSelf(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                .build(), "Antaa sinulle tavaran");
        registrar.register(Commands.literal("give")
                .requires(CommandUtil.permission("give"))
                .then(Commands.argument("players", ArgumentTypes.players())
                        .then(Commands.argument("item", ArgumentTypes.itemStack())
                                .executes(ctx -> giveOthers(ctx, 1))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1))
                                        .executes(ctx -> giveOthers(ctx, IntegerArgumentType.getInteger(ctx, "count"))))))
                .build(), "Antaa pelaajalle tavaran");
    }

    private static int giveSelf(CommandContext<CommandSourceStack> ctx, int count) {
        Player self = CommandUtil.self(ctx);
        return self == null ? 0 : give(ctx, List.of(self), count);
    }

    private static int giveOthers(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        return give(ctx, ctx.getArgument("players", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()), count);
    }

    private static int give(CommandContext<CommandSourceStack> ctx, List<Player> targets, int count) {
        CommandSender sender = ctx.getSource().getSender();
        ItemStack item = ctx.getArgument("item", ItemStack.class);
        if (item.isEmpty()) {
            Msg.send(sender, "item-empty");
            return 0;
        }
        // /i always allows 64, as its count does.
        int max = Math.max(64, item.getMaxStackSize() * MAX_STACKS);
        if (count > max) {
            Msg.send(sender, "item-too-many", p("max", max));
            return 0;
        }

        Component name = item.effectiveName();
        for (Player target : targets) {
            int dropped = giveOrDrop(target, item, count);
            Msg.send(target, "item-received", p("count", count), Placeholder.component("item", name));
            if (dropped > 0) {
                Msg.send(target, "inventory-full", p("count", dropped));
            }
            if (!sender.equals(target)) {
                Msg.send(sender, "item-given", p("player", target.getName()), p("count", count),
                        Placeholder.component("item", name));
            }
        }
        return targets.size();
    }

    /** Returns how many didn't fit. Those are dropped at the player's feet, and only the player can pick them up. */
    private static int giveOrDrop(Player player, ItemStack item, int count) {
        int dropped = 0;
        for (int left = count; left > 0; left -= item.getMaxStackSize()) {
            ItemStack stack = item.asQuantity(Math.min(left, item.getMaxStackSize()));
            for (ItemStack rest : player.getInventory().addItem(stack).values()) {
                dropped += rest.getAmount();
                player.getWorld().dropItem(player.getLocation(), rest, drop -> {
                    drop.setOwner(player.getUniqueId());
                    drop.setPickupDelay(0);
                });
            }
        }
        return dropped;
    }
}
