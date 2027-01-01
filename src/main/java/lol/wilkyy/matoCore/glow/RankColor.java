package lol.wilkyy.matoCore.glow;

import lol.wilkyy.matoCore.utils.RankPrefix;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;

/** The colour of a player's rank, or the nearest of the sixteen that Minecraft has for glows. */
final class RankColor {

    private RankColor() {
    }

    /** Null when the rank has no colour, and without LuckPerms. */
    static NamedTextColor of(Player player) {
        TextColor color = RankPrefix.color(player);
        return color == null ? null : NamedTextColor.nearestTo(color);
    }
}
