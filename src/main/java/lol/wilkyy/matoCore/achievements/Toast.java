package lol.wilkyy.matoCore.achievements;

import io.papermc.paper.adventure.PaperAdventure;
import net.kyori.adventure.text.Component;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStackTemplate;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Minecraft's own advancement toast. Only the player's game is told about the advancement, for a second:
 * the server never has it, so nothing is saved or announced.
 */
final class Toast {

    private static final String CRITERION = "done";

    private Toast() {
    }

    static void show(JavaPlugin plugin, Player player, Achievement achievement) {
        Identifier id = Identifier.fromNamespaceAndPath("matocore", "achievement/" + achievement.id());
        DisplayInfo display = new DisplayInfo(
                ItemStackTemplate.fromNonEmptyStack(CraftItemStack.asNMSCopy(new ItemStack(achievement.icon()))),
                PaperAdventure.asVanilla(Component.text(achievement.title())),
                PaperAdventure.asVanilla(Component.text(achievement.description())),
                Optional.empty(), AdvancementType.valueOf(achievement.rarity().name()), true, false, false);
        AdvancementRequirements requirements = AdvancementRequirements.allOf(Set.of(CRITERION));
        AdvancementHolder advancement = new AdvancementHolder(id, new Advancement(Optional.empty(), Optional.of(display),
                AdvancementRewards.EMPTY, Map.of(), requirements, false));
        AdvancementProgress progress = new AdvancementProgress();
        progress.update(requirements);
        progress.grantProgress(CRITERION);

        send(player, new ClientboundUpdateAdvancementsPacket(false,
                List.of(new ClientboundUpdateAdvancementsPacket.PositionedAdvancement(advancement, 0, 0)),
                Set.of(), Map.of(id, progress), true));
        Bukkit.getScheduler().runTaskLater(plugin, () -> send(player,
                new ClientboundUpdateAdvancementsPacket(false, List.of(), Set.of(id), Map.of(), false)), 20);
    }

    private static void send(Player player, Packet<?> packet) {
        ((CraftPlayer) player).getHandle().connection.send(packet);
    }
}
