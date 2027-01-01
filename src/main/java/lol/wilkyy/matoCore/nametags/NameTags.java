package lol.wilkyy.matoCore.nametags;

import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import lol.wilkyy.matoCore.afk.Afk;
import lol.wilkyy.matoCore.utils.RankPrefix;
import lol.wilkyy.matoCore.utils.TabNameTag;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The name tags above players' heads, in place of Minecraft's: name, rank and voice chat icon, from the bottom up. */
public final class NameTags implements Listener {

    private static final int TEXT_TICKS = 5;
    private static final TextColor NAME = TextColor.color(0xFFFFFF);
    /** As in the player list. */
    private static final TextColor AFK = TextColor.color(0x9A9A9A);

    private final Map<UUID, NameTag> tags = new HashMap<>();
    private final VoiceIcons voice = new VoiceIcons();
    private int ticks;

    public NameTags(JavaPlugin plugin) {
        Bukkit.getScheduler().runTaskTimer(plugin, this::update, 1, 1);
    }

    private void update() {
        boolean texts = ticks++ % TEXT_TICKS == 0;
        if (texts) {
            voice.refresh();
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            NameTag tag = tags.get(player.getUniqueId());
            boolean isNew = tag == null;
            if (isNew) {
                tag = new NameTag(player);
                tags.put(player.getUniqueId(), tag);
            }
            if (texts || isNew) {
                TabNameTag.setHidden(player, true);
                tag.setText(TabNameTag.name(player, Afk.isAfk(player.getUniqueId()) ? AFK : NAME), RankPrefix.name(player));
            }
            tag.update(voice);
        }
    }

    /** The viewer gets the player right after this, and the name tag with the next update. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrack(PlayerTrackEntityEvent event) {
        if (event.getEntity() instanceof Player player && tags.containsKey(player.getUniqueId())) {
            tags.get(player.getUniqueId()).forget(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        NameTag tag = tags.remove(event.getPlayer().getUniqueId());
        if (tag != null) {
            tag.removeAll();
        }
    }

    public void stop() {
        tags.values().forEach(NameTag::removeAll);
        tags.clear();
        Bukkit.getOnlinePlayers().forEach(player -> TabNameTag.setHidden(player, false));
    }
}
