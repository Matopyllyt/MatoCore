package lol.wilkyy.matoCore.utils;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import net.kyori.adventure.key.Key;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.RegistrySynchronization.PackedRegistryEntry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.enchantment.Enchantment;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;

/**
 * Items say "Sharpness" instead of "Sharpness I". Level II and up still have their number.
 * The player's game writes the number, and leaves it out at level one when an enchantment's highest level is one. So
 * that is what each player is told when they join. The server itself keeps the real highest levels.
 */
public final class PlainLevelOne {

    private static final String HANDLER = "matocore_plain_level_one";

    private PlainLevelOne() {
    }

    public static void start(JavaPlugin plugin) {
        Map<Identifier, Tag> plain;
        try {
            plain = plainEnchantments(MinecraftServer.getServer().registryAccess());
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Items will show the number of level one enchantments", e);
            return;
        }
        ChannelInitializeListenerHolder.addListener(key(), channel -> add(channel, plain));
    }

    public static void stop() {
        ChannelInitializeListenerHolder.removeListener(key());
    }

    private static Key key() {
        return Key.key("matocore", "plain_level_one");
    }

    private static void add(Channel channel, Map<Identifier, Tag> plain) {
        // Before the handler that sends packets: from there they pass this one while they are still packets.
        channel.pipeline().addBefore("packet_handler", HANDLER, new ChannelDuplexHandler() {
            @Override
            public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) throws Exception {
                super.write(context, message instanceof ClientboundRegistryDataPacket packet
                        && packet.registry().equals(Registries.ENCHANTMENT) ? plain(packet, plain) : message, promise);
            }
        });
    }

    /** The others stay as they are: most have no data, because the player's game already knows them. */
    private static ClientboundRegistryDataPacket plain(ClientboundRegistryDataPacket packet, Map<Identifier, Tag> plain) {
        List<PackedRegistryEntry> entries = packet.entries().stream()
                .map(entry -> plain.containsKey(entry.id())
                        ? new PackedRegistryEntry(entry.id(), Optional.of(plain.get(entry.id()))) : entry)
                .toList();
        return new ClientboundRegistryDataPacket(packet.registry(), entries);
    }

    /** Every enchantment with more than one level, as players are told about it. */
    private static Map<Identifier, Tag> plainEnchantments(RegistryAccess registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        Registry<Enchantment> enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        Map<Identifier, Tag> plain = new HashMap<>();
        for (Enchantment enchantment : enchantments) {
            if (enchantment.getMaxLevel() > 1) {
                CompoundTag tag = (CompoundTag) Enchantment.DIRECT_CODEC.encodeStart(ops, enchantment).getOrThrow();
                tag.putInt("max_level", 1);
                plain.put(enchantments.getKey(enchantment), tag);
            }
        }
        return plain;
    }
}
