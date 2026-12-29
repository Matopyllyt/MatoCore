package lol.wilkyy.matoCore.settings;

import lol.wilkyy.matoCore.utils.MatopyllyCues;
import lol.wilkyy.matoCore.utils.MatopyllyMenu;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Layout;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.State;
import lol.wilkyy.matoCore.utils.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The settings menu: a row of settings that every server has, then a row of the ones this server's game has. */
public final class Settings implements Listener {

    private static final Layout GENERAL = Layout.of(".........", "...A.A...", ".........");
    private static final Layout WITH_GAME = Layout.of("...A.A...", ".........", "..B.B.B..");

    private final SettingStore store;
    private final MatopyllyMenu.Host menus;

    public Settings(JavaPlugin plugin, MatopyllyMenu.Host menus) {
        store = new SettingStore(plugin);
        this.menus = menus;
    }

    public void open(Player player) {
        boolean game = Stream.of(Setting.values()).anyMatch(Setting::ofThisGame);
        MatopyllyMenu menu = new MatopyllyMenu(menus, player, game ? WITH_GAME : GENERAL, Msg.raw("settings-title"), "");
        fill(menu, player, game);
        menu.open();
    }

    /** First, so the settings are right before any plugin sends or plays something. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        store.load(event.getPlayer());
        Msg.sounds(event.getPlayer(), Setting.SOUNDS.isOn(event.getPlayer()));
    }

    /** The join and leave lines, only to those who want them. Last, so a line that was hidden (vanish) stays hidden. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoinMessage(PlayerJoinEvent event) {
        announce(event.joinMessage());
        event.joinMessage(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuitMessage(PlayerQuitEvent event) {
        announce(event.quitMessage());
        event.quitMessage(null);
    }

    private static void announce(Component line) {
        if (line == null) {
            return;
        }
        Bukkit.getConsoleSender().sendMessage(line);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (Setting.JOIN_MESSAGES.isOn(player)) {
                player.sendMessage(line);
            }
        }
    }

    private void fill(MatopyllyMenu menu, Player player, boolean game) {
        menu.put('A', buttons(menu, player, game, Setting::everywhere));
        if (game) {
            menu.put('B', buttons(menu, player, true, Setting::ofThisGame));
        }
    }

    private List<MatopyllyMenu.Thing> buttons(MatopyllyMenu menu, Player player, boolean game, Predicate<Setting> which) {
        return Stream.of(Setting.values()).filter(which).map(setting -> menu.button(icon(player, setting), clicker -> {
            change(clicker, setting);
            fill(menu, clicker, game);
        }).silent().state(setting.isOn(player) ? State.CHOSEN : null)).toList();
    }

    private void change(Player player, Setting setting) {
        boolean on = !setting.isOn(player);
        store.set(player, setting, on);
        if (setting == Setting.SOUNDS) {
            Msg.sounds(player, on);
        }
        Msg.cue(player, on ? MatopyllyCues.TOGGLE_ON : MatopyllyCues.TOGGLE_OFF);
    }

    private static ItemStack icon(Player player, Setting setting) {
        boolean on = setting.isOn(player);
        return MatopyllyMenu.icon(setting.icon,
                Msg.get(on ? "setting-name-on" : "setting-name-off", Msg.p("setting", Msg.raw("setting-" + setting.id))),
                Msg.get("setting-" + setting.id + "-does"),
                Msg.get(on ? "setting-on" : "setting-off"),
                Component.empty(),
                Msg.get("setting-toggle"));
    }
}
