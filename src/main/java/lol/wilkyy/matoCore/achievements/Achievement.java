package lol.wilkyy.matoCore.achievements;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.List;

/** One achievement, as it is in the database. */
record Achievement(String id, Material icon, String title, String description, Rarity rarity, JoinCheck joinCheck) {

    /** Minecraft's three toast frames. */
    enum Rarity { TASK, GOAL, CHALLENGE }

    record Category(Material icon, String name, String description, List<Achievement> achievements) {
    }

    /** The title, with what it took in the hover text. */
    Component name() {
        return Component.text(title).hoverEvent(Component.text(description));
    }
}
