package lol.wilkyy.matoCore.achievements;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

/** What is looked at only when a player joins the lobby: their rank, and when they first came. */
sealed interface JoinCheck {

    ZoneId FINLAND = ZoneId.of("Europe/Helsinki");

    boolean passes(Player player);

    /** Whether a player who got it on {@code day} (since 1970) isn't eligible anymore. False when that can't be known. */
    boolean lost(Player player, long day);

    /** One of these ranks, given to the player: a rank that another rank includes doesn't count. */
    record Rank(Set<String> ranks) implements JoinCheck {
        @Override
        public boolean passes(Player player) {
            return Bukkit.getPluginManager().isPluginEnabled("LuckPerms") && Ranks.has(player, ranks);
        }

        @Override
        public boolean lost(Player player, long day) {
            return Bukkit.getPluginManager().isPluginEnabled("LuckPerms") && Ranks.known(player) && !Ranks.has(player, ranks);
        }
    }

    record JoinedBefore(LocalDate date) implements JoinCheck {
        @Override
        public boolean passes(Player player) {
            Instant end = date.atStartOfDay(FINLAND).toInstant();
            long first = player.getFirstPlayed();
            return Instant.now().isBefore(end) || first > 0 && Instant.ofEpochMilli(first).isBefore(end);
        }

        /** Who got it before the date was here before the date, also if the lobby has forgotten them. */
        @Override
        public boolean lost(Player player, long day) {
            return day >= date.toEpochDay() && !passes(player);
        }
    }

    /** On its own, so the server never looks for LuckPerms' classes when LuckPerms isn't there. */
    final class Ranks {

        private Ranks() {
        }

        private static boolean known(Player player) {
            return LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId()) != null;
        }

        private static boolean has(Player player, Set<String> ranks) {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUniqueId());
            return user != null && user.getNodes(NodeType.INHERITANCE).stream()
                    .anyMatch(node -> node.getValue() && !node.hasExpired() && ranks.contains(node.getGroupName()));
        }
    }
}
