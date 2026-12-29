package lol.wilkyy.matoCore.achievements;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The achievements one player has. */
final class Progress {

    private static final String DONE = "achievement-";

    /** The day they got each (days since 1970). It can hold ones that don't exist anymore. */
    final Map<String, Long> done = new HashMap<>();
    /** Saved names ("achievement-...") that changed after the last save. */
    final Set<String> unsaved = new HashSet<>();

    /** Puts in a saved value. Other names are ignored. */
    void read(String name, long value) {
        if (name.startsWith(DONE)) {
            done.merge(name.substring(DONE.length()), value, Math::min);
        }
    }

    /** Null when they don't have it anymore. */
    Long saved(String name) {
        return done.get(name.substring(DONE.length()));
    }

    void finish(Achievement achievement, long day) {
        done.put(achievement.id(), day);
        unsaved.add(DONE + achievement.id());
    }

    void remove(Achievement achievement) {
        done.remove(achievement.id());
        unsaved.add(DONE + achievement.id());
    }

    boolean has(Achievement achievement) {
        return done.containsKey(achievement.id());
    }
}
