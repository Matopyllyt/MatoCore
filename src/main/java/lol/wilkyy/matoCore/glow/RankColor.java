package lol.wilkyy.matoCore.glow;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** The colour of a player's rank, or the nearest of the sixteen that Minecraft has for glows. */
final class RankColor {

    private RankColor() {
    }

    /** Null when the rank has none, and without LuckPerms. */
    static NamedTextColor of(Player player) {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms") ? Ranks.color(player) : null;
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    private static final class Ranks {

        /** The last colour in the prefix. */
        static NamedTextColor color(Player player) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            String prefix = user == null ? null : user.getCachedData().getMetaData().getPrefix();
            TextColor last = null;
            if (prefix != null) {
                for (Component part : MiniMessage.miniMessage().deserialize(prefix).iterable(ComponentIteratorType.DEPTH_FIRST)) {
                    last = part.color() == null ? last : part.color();
                }
            }
            return last == null ? null : NamedTextColor.nearestTo(last);
        }
    }
}
