package lol.wilkyy.matoCore.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import lol.wilkyy.matoCore.utils.MessageUtil;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class GiveCommand {
    public static void register(Commands registrar) {
        registrar.register(Commands.literal("i")
                .requires(source -> source.getExecutor() instanceof Player)
                .then(Commands.argument("item", ArgumentTypes.itemStack())
                        .suggests((ctx, builder) -> {
                            String remaining = builder.getRemaining().toLowerCase();
                            for (Material material : Material.values()) {
                                if (material.isLegacy()) continue;
                                String materialName = material.name().toLowerCase();

                                if (materialName.startsWith(remaining)) {
                                    builder.suggest(materialName);
                                }
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            Player player = (Player) ctx.getSource().getSender();
                            ItemStack item = ctx.getArgument("item", ItemStack.class);
                            giveItem(player, item);
                            return 1;
                        })
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> {
                                    Player player = (Player) ctx.getSource().getSender();
                                    ItemStack item = ctx.getArgument("item", ItemStack.class);
                                    int count = ctx.getArgument("count", Integer.class);
                                    giveItem(player, item, count);
                                    return 1;
                                })
                        )
                )
                .build());
    }

    private static void giveItem(Player player, ItemStack item, int count) {
        String name = item.hasItemMeta() && item.getItemMeta().hasDisplayName()
                ? PlainTextComponentSerializer.plainText().serialize(item.getItemMeta().displayName())
                : formatMaterialName(item.getType());

        item.setAmount(count);
        player.getInventory().addItem(item);

        MessageUtil.Message(player, "<gray>Annettu <white>" + count + "x " + name);
    }

    private static String formatMaterialName(Material material) {
        String[] words = material.name().toLowerCase().split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            result.append(Character.toUpperCase(word.charAt(0)))
                    .append(word.substring(1))
                    .append(' ');
        }
        return result.toString().trim();
    }
    private static void giveItem(Player player, ItemStack item) {
        giveItem(player, item, 1);
    };
}
