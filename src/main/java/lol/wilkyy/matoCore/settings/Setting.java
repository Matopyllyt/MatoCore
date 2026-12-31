package lol.wilkyy.matoCore.settings;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * A player's own on/off settings, all on by default. Texts: messages.setting-&lt;id&gt; and setting-&lt;id&gt;-does.
 * The other plugins read them from the player's data: "matocore:sounds_off" is there only while sounds are off.
 */
public enum Setting {
    SOUNDS(null, "sounds", Material.MUSIC_DISC_CREATOR),
    JOIN_MESSAGES(null, "join-messages", Material.OAK_DOOR),
    /** MatoProxy has /msg and follows this one. */
    PRIVATE_MESSAGES(null, "private-messages", Material.WRITABLE_BOOK),
    /** The proxy has the friends and parties too: MatoFriends follows these three. */
    FRIEND_REQUESTS(null, "friend-requests", Material.PAPER),
    FRIEND_ONLINE(null, "friend-online", Material.BELL),
    PARTY_INVITES(null, "party-invites", Material.NAME_TAG),
    /** Has a command, /glow, and no button: only MATO players have a glow. */
    GLOW(null, "glow", null),
    // Three to a game at most: they share a row
    SIDEBAR("kusitaisto", "sidebar", Material.OAK_SIGN),
    STREAK_PARTICLES("kusitaisto", "streak-particles", Material.BLAZE_POWDER),
    ZONE_NOTICES("kusitaisto", "zone-notices", Material.SHIELD);

    /** The plugin of the game that has this setting. Null for the ones that every server has. */
    final String game;
    final String id;
    final Material icon;
    private final NamespacedKey offKey;

    Setting(String game, String id, Material icon) {
        this.game = game;
        this.id = id;
        this.icon = icon;
        offKey = keyOf(game == null ? "matocore" : game);
    }

    NamespacedKey keyOf(String plugin) {
        return new NamespacedKey(plugin, id.replace('-', '_') + "_off");
    }

    boolean hasButton() {
        return icon != null;
    }

    boolean everywhere() {
        return game == null;
    }

    boolean ofThisGame() {
        return game != null && Bukkit.getPluginManager().isPluginEnabled(game);
    }

    public boolean isOn(Player player) {
        return !player.getPersistentDataContainer().has(offKey, PersistentDataType.BYTE);
    }

    void set(Player player, boolean on) {
        if (on) {
            player.getPersistentDataContainer().remove(offKey);
        } else {
            player.getPersistentDataContainer().set(offKey, PersistentDataType.BYTE, (byte) 1);
        }
    }
}
