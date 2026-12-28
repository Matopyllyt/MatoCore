// Matopylly Design Language 6.0.0: plays the cues to players, from a Paper plugin or a server-side Fabric mod.
// It needs MatopyllyCues.java and Adventure. Change the package to your own.
package lol.wilkyy.matoCore.utils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import lol.wilkyy.matoCore.utils.MatopyllyCues.Cue;
import lol.wilkyy.matoCore.utils.MatopyllyCues.Deck;
import lol.wilkyy.matoCore.utils.MatopyllyCues.Shot;
import lol.wilkyy.matoCore.utils.MatopyllyCues.Voice;

public final class MatopyllyCuePlayer {
    private static final class Listener {
        Audience audience;
        final Deck deck;

        Listener(Voice voice) {
            this.deck = new Deck(voice, shot -> audience.playSound(sound(shot), Sound.Emitter.self()));
        }
    }

    /** A cue that plays at a place. A song goes on until you stop it. */
    public static final class Placed {
        private final MatopyllyCues.Run run;
        private final Consumer<Shot> out;
        private boolean stopped;

        private Placed(Cue cue, Consumer<Shot> out) {
            this.run = new MatopyllyCues.Run(cue, 0);
            this.out = out;
        }

        public void stop() {
            stopped = true;
        }
    }

    private final Voice voice;
    private final Map<UUID, Listener> listeners = new ConcurrentHashMap<>();
    private final List<Placed> places = new ArrayList<>();

    public MatopyllyCuePlayer(Voice voice) {
        this.voice = voice;
    }

    /** Plays a cue to a player, a team, a world or the whole server: any audience works. */
    public void play(Audience audience, Cue cue) {
        play(audience, cue, 0);
    }

    /** Plays a cue that climbs. {@code step} is how many times it happened in a row before this: 0, 1, 2 and so on. */
    public void play(Audience audience, Cue cue, int step) {
        each(audience, deck -> deck.play(cue, step));
    }

    /** Plays cues one after another, such as CRATE_OPEN and then DROP_EPIC. */
    public void playInOrder(Audience audience, Cue... cues) {
        each(audience, deck -> deck.playInOrder(cues));
    }

    /** Starts a song that loops until you stop it, and ends the client's own background music. */
    public void startSong(Audience audience, Cue song) {
        audience.stopSound(SoundStop.source(Sound.Source.MUSIC));
        each(audience, deck -> deck.play(song));
    }

    public void stopSong(Audience audience) {
        each(audience, Deck::stopSong);
    }

    /**
     * Plays a cue at a place, such as a gate, a chest or a base. {@code near} is asked for every note, so it can give
     * the players near it now. A player who turned sounds off hears nothing. It needs {@link #tick()}, so on Folia
     * play the cue to the players near the place instead.
     */
    public Placed playAt(Supplier<? extends Audience> near, double x, double y, double z, Cue cue) {
        Placed placed = new Placed(cue, shot -> near.get().forEachAudience(one -> {
            float level = one.get(Identity.UUID).map(listeners::get).map(it -> it.deck.level(cue)).orElse(1f);
            if (level > 0f) one.playSound(Sound.sound(sound(shot)).volume(shot.volume() * level).build(), x, y, z);
        }));
        if (placed.run.tick(voice, "block", 1f, placed.out)) places.add(placed);
        return placed;
    }

    /** A player's own levels, from 0 (off) to 1. Set them when the player joins and when they change the setting. */
    public void levels(Audience player, float sounds, float music) {
        each(player, deck -> deck.levels(sounds, music));
    }

    /** Call it when a player leaves. */
    public void forget(UUID player) {
        listeners.remove(player);
    }

    /** Call it once a tick, at the start of the tick. */
    public void tick() {
        for (Listener listener : listeners.values()) listener.deck.tick();
        for (Iterator<Placed> it = places.iterator(); it.hasNext(); ) {
            Placed placed = it.next();
            if (placed.stopped || !placed.run.tick(voice, "block", 1f, placed.out)) it.remove();
        }
    }

    /** For Folia: call it for each player from that player's own scheduler, in place of {@link #tick()}. */
    public void tick(UUID player) {
        Listener listener = listeners.get(player);
        if (listener != null) listener.deck.tick();
    }

    private void each(Audience audience, Consumer<Deck> action) {
        audience.forEachAudience(one -> one.get(Identity.UUID).ifPresent(id -> {
            Listener listener = listeners.computeIfAbsent(id, key -> new Listener(voice));
            listener.audience = one;
            action.accept(listener.deck);
        }));
    }

    private static Sound sound(Shot shot) {
        return Sound.sound(Key.key(shot.event()), Sound.Source.NAMES.valueOrThrow(shot.source()), shot.volume(), shot.pitch());
    }
}
