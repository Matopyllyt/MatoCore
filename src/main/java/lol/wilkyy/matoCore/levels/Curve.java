package lol.wilkyy.matoCore.levels;

import org.bukkit.configuration.ConfigurationSection;

/**
 * The experience each level takes. Levels start from 1.
 *
 * @param name  what players see, such as "Kalastustaso"
 * @param first what level 2 takes
 * @param more  how much more each level takes than the one before
 */
record Curve(String name, int highest, int first, int more) {

    private static final int MOST_LEVELS = 1000;

    static Curve read(ConfigurationSection config) {
        return new Curve(config.getString("name"), Math.clamp(config.getInt("highest"), 1, MOST_LEVELS),
                Math.max(1, config.getInt("first")), Math.max(0, config.getInt("more")));
    }

    /** All the experience it takes to get to a level. */
    long start(int level) {
        long steps = level - 1;
        return steps * first + more * (steps * (steps - 1) / 2);
    }

    int of(long xp) {
        int level = 1;
        while (level < highest && xp >= start(level + 1)) {
            level++;
        }
        return level;
    }
}
