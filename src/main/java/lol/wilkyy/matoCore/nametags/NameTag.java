package lol.wilkyy.matoCore.nametags;

import io.netty.buffer.Unpooled;
import net.kyori.adventure.text.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One player's name tag: the name where Minecraft has it, the rank above it and the voice chat icon above that. The
 * lines ride the player, but only on the screens of those who see the player: the server knows nothing of them, so
 * teleports and the games work as before.
 */
final class NameTag {

    /** From one line to the next, as Minecraft has it between a name and a score. */
    private static final float LINE_PIXELS = 9 * 1.15f;
    /** The voice chat mod draws its icons 10 pixels high, and text has them 8 pixels high. */
    private static final float ICON_SCALE = 10 / 8f;
    private static final float ICON_PIXELS = 10 * 1.15f;

    private final Player player;
    /** Lifts the lines from the top of the head to where Minecraft has the name: a cloud is that high, and shows nothing. */
    private final AreaEffectCloud seat;
    private final TagLine name;
    private final TagLine rank;
    private final TagLine icon;
    private final Map<UUID, View> views = new HashMap<>();
    private List<Integer> passengers = List.of();
    private int remounts;

    /** What one player has on their screen. {@code icon} null: they don't have the voice chat mod. */
    private static final class View {
        private final Player viewer;
        private String icon;

        private View(Player viewer, String icon) {
            this.viewer = viewer;
            this.icon = icon;
        }
    }

    NameTag(Player player) {
        this.player = player;
        ServerLevel level = ((CraftWorld) player.getServer().getWorlds().getFirst()).getHandle();
        seat = new AreaEffectCloud(EntityTypes.AREA_EFFECT_CLOUD, level);
        seat.setRadius(0);
        name = new TagLine(level, 1, true);
        rank = new TagLine(level, 1, true);
        icon = new TagLine(level, ICON_SCALE, false);
        name.setHeight(0);
        rank.setHeight(LINE_PIXELS);
    }

    void setText(Component name, Component rank) {
        this.name.setText(name);
        this.rank.setText(rank);
        icon.setHeight(ICON_PIXELS + (this.rank.isEmpty() ? 0 : LINE_PIXELS));
    }

    void update(VoiceIcons voice) {
        for (TagLine line : List.of(name, rank, icon)) {
            line.setSneaking(player.isSneaking());
        }
        Set<Player> seers = player.getTrackedBy();
        views.values().removeIf(view -> {
            // Someone's voice chat connects a moment after they join: then the lines are sent anew, with the icon
            boolean stays = seers.contains(view.viewer) && isVisibleTo(view.viewer)
                    && (view.icon == null) == (voice.iconFor(view.viewer, player) == null);
            if (!stays) {
                remove(view);
            }
            return !stays;
        });
        sendChanges();
        for (Player viewer : seers) {
            if (!views.containsKey(viewer.getUniqueId()) && isVisibleTo(viewer)) {
                View view = new View(viewer, voice.iconFor(viewer, player));
                views.put(viewer.getUniqueId(), view);
                spawn(view);
            }
        }
        for (View view : views.values()) {
            String now = voice.iconFor(view.viewer, player);
            if (now != null && !now.equals(view.icon)) {
                view.icon = now;
                send(view.viewer, iconPackets(now));
            }
        }
        remount();
    }

    /** As with Minecraft's own: not of someone invisible, nor of the one whose eyes the viewer looks through. */
    private boolean isVisibleTo(Player viewer) {
        ServerPlayer eyes = ((CraftPlayer) viewer).getHandle();
        ServerPlayer target = ((CraftPlayer) player).getHandle();
        return eyes.getCamera() != target && !target.isInvisibleTo(eyes);
    }

    /** The viewer's screen has lost the player, or is about to get them again. */
    void forget(Player viewer) {
        View view = views.remove(viewer.getUniqueId());
        if (view != null) {
            remove(view);
        }
    }

    void removeAll() {
        views.values().forEach(this::remove);
        views.clear();
    }

    private void remove(View view) {
        send(view.viewer, List.of(new ClientboundRemoveEntitiesPacket(
                entities(view).stream().mapToInt(Entity::getId).toArray())));
    }

    private void sendChanges() {
        List<Packet<? super ClientGamePacketListener>> changes = new ArrayList<>();
        name.addChanges(changes);
        rank.addChanges(changes);
        int forAll = changes.size();
        icon.addChanges(changes);
        for (View view : views.values()) {
            send(view.viewer, view.icon == null ? changes.subList(0, forAll) : changes);
        }
    }

    private void spawn(View view) {
        List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
        for (Entity entity : entities(view)) {
            packets.add(new ClientboundAddEntityPacket(entity.getId(), entity.getUUID(), player.getX(), player.getY(),
                    player.getZ(), 0, 0, entity.getType(), 0, Vec3.ZERO, 0));
            List<SynchedEntityData.DataValue<?>> data = entity.getEntityData().getNonDefaultValues();
            if (data != null) {
                packets.add(new ClientboundSetEntityDataPacket(entity.getId(), data));
            }
        }
        if (view.icon != null) {
            packets.addAll(iconPackets(view.icon));
        }
        packets.add(mount(seat.getId(), lines(view).stream().map(Entity::getId).toList()));
        packets.add(mountSeat());
        send(view.viewer, packets);
    }

    private List<Entity> entities(View view) {
        List<Entity> entities = new ArrayList<>(lines(view));
        entities.addFirst(seat);
        return entities;
    }

    private List<Display.TextDisplay> lines(View view) {
        List<Display.TextDisplay> lines = new ArrayList<>(name.displays());
        lines.addAll(rank.displays());
        if (view.icon != null) {
            lines.addAll(icon.displays());
        }
        return lines;
    }

    /** The icon is each viewer's own, so it never is in the display itself. */
    private List<Packet<? super ClientGamePacketListener>> iconPackets(String iconName) {
        List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
        for (Display.TextDisplay display : icon.displays()) {
            packets.add(new ClientboundSetEntityDataPacket(display.getId(), VoiceIcons.data(iconName)));
        }
        return packets;
    }

    /** Minecraft tells the viewers when someone real starts or stops riding the player, and with that drops the seat. */
    private void remount() {
        List<Integer> now = player.getPassengers().stream().map(org.bukkit.entity.Entity::getEntityId).toList();
        if (!now.equals(passengers)) {
            passengers = now;
            remounts = 2; // Minecraft's own goes out later this tick
        }
        if (remounts > 0) {
            remounts--;
            views.values().forEach(view -> send(view.viewer, List.of(mountSeat())));
        }
    }

    private Packet<? super ClientGamePacketListener> mountSeat() {
        List<Integer> riders = new ArrayList<>(passengers);
        riders.add(seat.getId());
        return mount(player.getEntityId(), riders);
    }

    /** Minecraft makes this packet only of entities that really ride each other. */
    private static Packet<? super ClientGamePacketListener> mount(int vehicle, List<Integer> riders) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeVarInt(vehicle);
        buffer.writeVarIntArray(riders.stream().mapToInt(Integer::intValue).toArray());
        return ClientboundSetPassengersPacket.STREAM_CODEC.decode(buffer);
    }

    private static void send(Player viewer, List<Packet<? super ClientGamePacketListener>> packets) {
        if (viewer.isOnline() && !packets.isEmpty()) {
            ((CraftPlayer) viewer).getHandle().connection.send(new ClientboundBundlePacket(List.copyOf(packets)));
        }
    }
}
