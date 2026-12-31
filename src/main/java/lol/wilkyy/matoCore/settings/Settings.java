package lol.wilkyy.matoCore.settings;

import lol.wilkyy.matoCore.utils.MatopyllyCues;
import lol.wilkyy.matoCore.utils.MatopyllyMenu;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Layout;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.State;
import lol.wilkyy.matoCore.utils.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The settings menu: a row of settings that every server has, then a row of the ones this server's game has. */
public final class Settings implements Listener {

    // On the left what this player gets, on the right what is about other players
    private static final Layout GENERAL = Layout.of(".........", ".AAA.AAA.", "<........");
    private static final Layout WITH_GAME = Layout.of(".AAA.AAA.", ".........", "<.B.B.B..");

    private final SettingStore store;
    private final MatopyllyMenu.Host menus;

    public Settings(JavaPlugin plugin, MatopyllyMenu.Host menus) {
        store = new SettingStore(plugin);
        this.menus = menus;
    }

    public void open(Player player) {
        open(player, null);
    }

    /** "back" is what the Back button does. Null for no button. */
    public void open(Player player, Consumer<Player> back) {
        boolean game = Stream.of(Setting.values()).anyMatch(Setting::ofThisGame);
        MatopyllyMenu menu = new MatopyllyMenu(menus, player, game ? WITH_GAME : GENERAL, Msg.raw("settings-title"), "");
        fill(menu, player, game);
        if (back != null) {
            menu.back(back);
        }
        menu.open();
    }

    /** First, so the settings are right before any plugin sends or plays something. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        store.load(event.getPlayer());
        Msg.sounds(event.getPlayer(), Setting.SOUNDS.isOn(event.getPlayer()));
    }

    private void fill(MatopyllyMenu menu, Player player, boolean game) {
        menu.put('A', buttons(menu, player, game, Setting::everywhere));
        if (game) {
            menu.put('B', buttons(menu, player, true, Setting::ofThisGame));
        }
    }

    private List<MatopyllyMenu.Thing> buttons(MatopyllyMenu menu, Player player, boolean game, Predicate<Setting> which) {
        return Stream.of(Setting.values()).filter(Setting::hasButton).filter(which).map(setting -> menu.button(icon(player, setting), clicker -> {
            change(clicker, setting);
            fill(menu, clicker, game);
        }).silent().state(setting.isOn(player) ? State.CHOSEN : null)).toList();
    }

    /** For a setting that a command changes. */
    public void set(Player player, Setting setting, boolean on) {
        store.set(player, setting, on);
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
