package lol.wilkyy.matoCore.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.PermissionHolder;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.metadata.types.InheritanceOriginMetadata;
import net.luckperms.api.node.types.PrefixNode;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** A player's rank: the one whose prefix LuckPerms shows before the player's name. */
public final class RankPrefix {

    private RankPrefix() {
    }

    /** The rank's own name in the colour of its prefix. Empty when no rank gives a prefix, and without LuckPerms. */
    public static Component name(Player player) {
        PrefixNode prefix = prefix(player);
        String name = prefix == null ? null : Ranks.name(prefix);
        return name == null ? Component.empty() : Component.text(name, color(prefix));
    }

    /** The last colour in the prefix. Null when it has none, and without LuckPerms. */
    public static TextColor color(Player player) {
        PrefixNode prefix = prefix(player);
        return prefix == null ? null : color(prefix);
    }

    private static PrefixNode prefix(Player player) {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms") ? Ranks.prefix(player) : null;
    }

    private static TextColor color(PrefixNode prefix) {
        TextColor last = null;
        Component text = MiniMessage.miniMessage().deserialize(prefix.getMetaValue());
        for (Component part : text.iterable(ComponentIteratorType.DEPTH_FIRST)) {
            last = part.color() == null ? last : part.color();
        }
        return last;
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    private static final class Ranks {

        static PrefixNode prefix(Player player) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            return user == null ? null : user.getCachedData().getMetaData().queryPrefix().node();
        }

        /** Null when the prefix is the player's own and not a rank's. */
        static String name(PrefixNode prefix) {
            LuckPerms luckPerms = LuckPermsProvider.get();
            PermissionHolder.Identifier origin = prefix.metadata(InheritanceOriginMetadata.KEY).getOrigin();
            Group group = origin.getType().equals(PermissionHolder.Identifier.GROUP_TYPE)
                    ? luckPerms.getGroupManager().getGroup(origin.getName()) : null;
            return group == null ? null : group.getFriendlyName();
        }
    }
}
