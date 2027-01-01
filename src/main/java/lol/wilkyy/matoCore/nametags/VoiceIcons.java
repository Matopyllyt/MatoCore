package lol.wilkyy.matoCore.nametags;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EntitySoundPacketEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.SoundPacketEvent;
import de.maxhenkel.voicechat.api.events.StaticSoundPacketEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Which icon of the voice chat mod belongs above a player. The mod draws them itself, but only next to Minecraft's own
 * name tag. These are the same pictures by the same rules: they are in the mod, so only those who have it get them.
 */
final class VoiceIcons {

    static final String NONE = "";
    private static final String TALKING = "speaker", WHISPERING = "speaker_whisper", OFF = "speaker_off",
            NOT_CONNECTED = "disconnected", IN_GROUP = "group";
    private static final Map<String, List<SynchedEntityData.DataValue<?>>> DATA = new HashMap<>();

    /** Who has the mod, and what they have set in it. As of the last {@link #refresh()}. */
    private final Map<UUID, State> states = new HashMap<>();
    /** The voice chat's own thread adds these. */
    private final Map<Heard, Voice> heard = new ConcurrentHashMap<>();

    private record State(boolean connected, boolean off, UUID group) {
    }

    private record Heard(UUID speaker, UUID listener) {
    }

    private record Voice(long time, boolean whispering) {
        /** The mod's own time. */
        private static final long LASTS = TimeUnit.MILLISECONDS.toNanos(250);

        private boolean isOver() {
            return System.nanoTime() - time > LASTS;
        }
    }

    VoiceIcons() {
        if (Bukkit.getPluginManager().isPluginEnabled("voicechat")) {
            Mod.start(this);
        }
    }

    /** Null when the viewer has no voice chat mod, {@link #NONE} when there is nothing to show. */
    String iconFor(Player viewer, Player player) {
        State own = states.get(viewer.getUniqueId());
        if (own == null) {
            return null;
        }
        Voice voice = heard.get(new Heard(player.getUniqueId(), viewer.getUniqueId()));
        if (voice != null && !voice.isOver()) {
            return voice.whispering ? WHISPERING : TALKING;
        }
        State state = states.get(player.getUniqueId());
        if (state == null || !state.connected) {
            return NOT_CONNECTED;
        }
        if (state.group != null && !state.group.equals(own.group)) {
            return IN_GROUP;
        }
        return state.off ? OFF : NONE;
    }

    void refresh() {
        heard.values().removeIf(Voice::isOver);
        states.clear();
        if (Bukkit.getPluginManager().isPluginEnabled("voicechat")) {
            Mod.addStates(states);
        }
    }

    /** The text of a text display, as it is sent. */
    static List<SynchedEntityData.DataValue<?>> data(String icon) {
        return DATA.computeIfAbsent(icon, name -> {
            Display.TextDisplay display = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY,
                    ((CraftWorld) Bukkit.getWorlds().getFirst()).getHandle());
            // A space, as Minecraft leaves an empty text out of what it sends
            ((TextDisplay) display.getBukkitEntity()).text(name.equals(NONE) ? Component.space()
                    : Component.object(ObjectContents.sprite(Key.key("gui"), Key.key("voicechat", "icons/" + name))));
            return display.getEntityData().packDirty();
        });
    }

    /** On its own, so the server never looks for the voice chat's classes when it isn't there. */
    private static final class Mod implements VoicechatPlugin {

        private static VoicechatServerApi api;
        private final VoiceIcons icons;

        private Mod(VoiceIcons icons) {
            this.icons = icons;
        }

        static void start(VoiceIcons icons) {
            BukkitVoicechatService service = Bukkit.getServicesManager().load(BukkitVoicechatService.class);
            if (service != null) {
                service.registerPlugin(new Mod(icons));
            }
        }

        static void addStates(Map<UUID, State> states) {
            if (api == null) {
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                VoicechatConnection connection = api.getConnectionOf(player.getUniqueId());
                if (connection != null && connection.isInstalled()) {
                    states.put(player.getUniqueId(), new State(connection.isConnected(), connection.isDisabled(),
                            connection.getGroup() == null ? null : connection.getGroup().getId()));
                }
            }
        }

        @Override
        public String getPluginId() {
            return "matocore";
        }

        @Override
        public void initialize(VoicechatApi voicechat) {
            api = (VoicechatServerApi) voicechat;
        }

        @Override
        public void registerEvents(EventRegistration registration) {
            registration.registerEvent(EntitySoundPacketEvent.class, event -> hear(event, event.getPacket().isWhispering()));
            registration.registerEvent(StaticSoundPacketEvent.class, event -> hear(event, false));
        }

        /** Sent for each listener, about fifty times a second. */
        private void hear(SoundPacketEvent<?> event, boolean whispering) {
            if (event.getSenderConnection() != null && event.getReceiverConnection() != null) {
                icons.heard.put(new Heard(event.getSenderConnection().getPlayer().getUuid(),
                        event.getReceiverConnection().getPlayer().getUuid()), new Voice(System.nanoTime(), whispering));
            }
        }
    }
}
