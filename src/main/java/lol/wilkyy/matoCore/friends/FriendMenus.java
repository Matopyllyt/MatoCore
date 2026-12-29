package lol.wilkyy.matoCore.friends;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import lol.wilkyy.matoCore.settings.Settings;
import lol.wilkyy.matoCore.utils.Ask;
import lol.wilkyy.matoCore.utils.MatopyllyMenu;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Icon;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Layout;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.State;
import lol.wilkyy.matoCore.utils.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The menus for friends, parties and blocked players. The proxy has them all (MatoFriends): it sends what the player may
 * see, and this draws it and sends the clicks back. The proxy checks every click again, answers it in chat, and sends the
 * menu as it is after that.
 *
 * <p>The proxy lets nothing from a player's own client through on this channel, so what comes here is from the proxy.
 */
public final class FriendMenus implements PluginMessageListener {

    private static final String CHANNEL = "matoja:friends";
    private static final Gson GSON = new Gson();

    private static final Layout LIST = Layout.of(
            "S........",
            "S.GGGGG..",
            "S.GGGGG..",
            "S.GGGGG..",
            "S........",
            "...---..*");
    /** The members and a cushion for each free seat, then the open invites. */
    private static final Layout PARTY = Layout.of(
            "S........",
            "S.GGGGG..",
            "S........",
            "S.IIIII..",
            "S........",
            "..A.B.C.*");

    /** In the order of the sections. */
    private static final List<String> VIEWS = List.of("friends", "requests", "party", "blocks");
    /** These can't be taken back, or the player notices only later. A dialog asks first. */
    private static final Set<String> ASKS_FIRST = Set.of("friend-remove", "friend-cancel", "block", "unblock",
            "party-cancel", "party-lead", "party-kick", "party-leave", "party-disband");
    /** At most one of these for each player. */
    private static final Set<String> HARSH = Set.of("friend-remove", "block", "party-kick");
    private static final int MOST_NAME = 16;
    private static final int MOST_TEXT = 200;

    /** One player in a menu. "server" is null for someone who is not online, "actions" is what can be done with them. */
    private record Person(UUID id, String name, String server, String tag, List<String> actions) {
        boolean is(String what) {
            return what.equals(tag);
        }
    }

    /** What the proxy sends. "open" is true when the player asked for the menu with a command. */
    private record Shown(String view, boolean open, List<Person> people, List<Person> invites, boolean leads, int most,
                         int requests, int invited) {
    }

    /** What the proxy gets. "view" is the menu it sends back, or null for none. */
    private record Click(String act, String who, String text, String view) {
    }

    /** One of these menus, and what it shows. */
    private static final class Menu extends MatopyllyMenu {
        final Shown shown;
        /** The page of the list, also in the menu of one player: Back goes there. */
        int listPage = 1;

        Menu(Host host, Player player, Layout layout, String left, String right, Shown shown) {
            super(host, player, layout, left, right);
            this.shown = shown;
        }
    }

    private final JavaPlugin plugin;
    private final MatopyllyMenu.Host host;
    private final Settings settings;

    public FriendMenus(JavaPlugin plugin, MatopyllyMenu.Host host, Settings settings) {
        this.plugin = plugin;
        this.host = host;
        this.settings = settings;
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
    }

    // ---- The proxy ----

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        Shown shown;
        try {
            shown = GSON.fromJson(new String(message, StandardCharsets.UTF_8), Shown.class);
        } catch (JsonParseException e) {
            shown = null;
        }
        if (shown == null || !VIEWS.contains(shown.view()) || shown.people() == null || shown.invites() == null) {
            plugin.getLogger().warning("Could not read a menu from the proxy. MatoCore and MatoFriends may not fit together.");
            return;
        }
        Shown menu = shown;
        player.getScheduler().run(plugin, task -> show(player, menu), null);
    }

    private void show(Player player, Shown shown) {
        // An answer to a click comes a moment later. If the player has left the menu by then, it stays closed.
        if (!shown.open() && now(player) == null) {
            return;
        }
        open(player, shown, now(player) instanceof Menu before && before.shown.view().equals(shown.view()) ? before.listPage : 1);
        if (shown.open() && now(player) != null) {
            send(player, new Click("opened", null, null, null));
        }
    }

    /** The menu of ours that is open, or null. */
    private static MatopyllyMenu now(Player player) {
        return player.getOpenInventory().getTopInventory().getHolder(false) instanceof MatopyllyMenu menu ? menu : null;
    }

    private void send(Player player, Click click) {
        player.sendPluginMessage(plugin, CHANNEL, GSON.toJson(click).getBytes(StandardCharsets.UTF_8));
    }

    private void view(Player player, String view) {
        send(player, new Click("show", null, null, view));
    }

    // ---- The menus ----

    private void open(Player player, Shown shown, int page) {
        Menu menu = shown.view().equals("party") ? party(player, shown) : list(player, shown);
        sections(menu);
        menu.page(page);
        menu.listPage = menu.page();
        menu.open();
    }

    private Menu list(Player player, Shown shown) {
        String view = shown.view();
        List<Person> people = shown.people();
        boolean friends = view.equals("friends");
        long count = friends ? people.stream().filter(person -> person.server() != null).count() : people.size();
        Menu menu = new Menu(host, player, LIST, Msg.raw("friends-title-" + view),
                people.isEmpty() ? "" : friends ? Msg.raw("friends-online").replace("<count>", "" + count) : "" + count, shown);
        menu.list('G', people.stream().map(person -> thing(menu, person)).toList(),
                menu.show(MatopyllyMenu.icon(State.OFF, Msg.get("friends-empty-" + view), Msg.get("friends-empty-" + view + "-how"))));
        menu.put('*', view.equals("blocks") ? typed(menu, Icon.ADD, "block") : typed(menu, Icon.ADD, "friend-add"));
        return menu;
    }

    private Menu party(Player player, Shown shown) {
        List<Person> members = shown.people();
        Menu menu = new Menu(host, player, PARTY, Msg.raw("friends-title-party"),
                members.isEmpty() ? "" : members.size() + "/" + shown.most(), shown);
        List<MatopyllyMenu.Thing> seats = new ArrayList<>(members.stream().map(person -> thing(menu, person)).toList());
        while (!members.isEmpty() && seats.size() < shown.most()) {
            seats.add(menu.show(MatopyllyMenu.icon(Icon.SEAT, Msg.get("friends-seat"))));
        }
        menu.list('G', seats, menu.show(MatopyllyMenu.icon(State.OFF, Msg.get("friends-empty-party"), Msg.get("friends-empty-party-how"))));
        menu.put('I', shown.invites().stream().map(person -> thing(menu, person)).toList());
        if (!members.isEmpty()) {
            menu.put('A', menu.button(icon("party-message", null), clicker -> write(clicker, "party-message", null)));
            menu.put('B', button(menu, "party-leave", null));
            if (shown.leads()) {
                menu.put('C', button(menu, "party-disband", null));
            }
        }
        if (shown.leads()) {
            menu.put('*', typed(menu, Icon.INVITE, "party-invite"));
        }
        return menu;
    }

    /** The four menus and the settings, down the left side. */
    private void sections(Menu menu) {
        Shown shown = menu.shown;
        int open = VIEWS.indexOf(shown.view());
        List<MatopyllyMenu.Thing> sections = new ArrayList<>();
        for (String view : VIEWS) {
            int waiting = view.equals("requests") ? shown.requests() : view.equals("party") ? shown.invited() : 0;
            List<Component> lore = new ArrayList<>(List.of(Msg.get("friends-section-" + view)));
            if (waiting > 0) {
                lore.add(Msg.get("friends-waiting", Msg.p("count", waiting)));
            }
            lore.add(Component.empty());
            lore.add(Msg.get(sections.size() == open ? "friends-section-open" : "menu-open"));
            ItemStack icon = MatopyllyMenu.count(MatopyllyMenu.icon(sectionIcon(view),
                    Msg.get("friends-name", Msg.p("name", Msg.raw("friends-title-" + view))), lore.toArray(Component[]::new)), waiting);
            sections.add(menu.button(icon, clicker -> view(clicker, view)).slow());
        }
        sections.add(menu.button(MatopyllyMenu.icon(Icon.SETTINGS, Msg.get("friends-settings"), Msg.get("friends-settings-does"),
                Component.empty(), Msg.get("menu-open")), clicker -> settings.open(clicker, back -> view(back, shown.view()))));
        menu.sections(open, sections);
    }

    private static Material sectionIcon(String view) {
        return switch (view) {
            case "friends" -> Material.PLAYER_HEAD;
            case "requests" -> Material.PAPER;
            case "party" -> Material.RED_CUSHION;
            default -> Material.IRON_CHAIN;
        };
    }

    /** One player and what can be done with them. */
    private void open(Player player, Menu from, Person person) {
        List<String> actions = person.actions();
        List<String> kind = actions.stream().filter(action -> !HARSH.contains(action)).toList();
        List<String> harsh = actions.stream().filter(HARSH::contains).toList();
        // What hurts is alone on the right
        String row = harsh.isEmpty() ? "..A...A.." : switch (kind.size()) {
            case 0 -> "....B....";
            case 1 -> "..A...B..";
            case 2 -> "..AA..B..";
            default -> ".AAA...B.";
        };
        Menu menu = new Menu(host, player, Layout.of("....P....", ".........", row, ".........", "<........"),
                person.name(), person.server() == null ? "" : person.server(), from.shown);
        menu.listPage = from.page();
        menu.put('P', menu.show(head(person)));
        if (!kind.isEmpty()) {
            menu.put('A', kind.stream().map(action -> button(menu, action, person)).toList());
        }
        if (!harsh.isEmpty()) {
            menu.put('B', button(menu, harsh.getFirst(), person));
        }
        menu.back(clicker -> view(clicker, from.shown.view()));
        menu.open();
    }

    // ---- Things ----

    /** A player in a list. A click opens them, or does the only thing that can be done with a request or a block. */
    private MatopyllyMenu.Thing thing(Menu menu, Person person) {
        if (person.actions().isEmpty()) {
            return menu.show(head(person));
        }
        boolean direct = person.is("out") || menu.shown.view().equals("blocks");
        String only = person.actions().getFirst();
        return menu.button(head(person, Component.empty(), Msg.get(direct ? "friends-click-" + only : "menu-open")),
                direct ? clicker -> act(clicker, menu, only, person) : clicker -> open(clicker, menu, person));
    }

    private MatopyllyMenu.Thing button(Menu menu, String action, Person person) {
        MatopyllyMenu.Thing button = menu.button(icon(action, person), clicker -> act(clicker, menu, action, person));
        // The others get their sound from the dialog, or from the proxy's answer.
        return (action.equals("go") ? button : button.silent()).slow();
    }

    /** A tool that asks for a player's name. */
    private MatopyllyMenu.Thing typed(Menu menu, Icon icon, String action) {
        return menu.button(MatopyllyMenu.icon(icon, Msg.get("friends-new-" + action), Msg.get("friends-" + action + "-does")),
                clicker -> Ask.text(clicker, "friends-type-" + action, MOST_NAME,
                        name -> send(clicker, new Click(action, name, null, menu.shown.view())))).silent().slow();
    }

    private void act(Player player, Menu menu, String action, Person person) {
        if (action.equals("message")) {
            write(player, action, person);
            return;
        }
        Click click = new Click(action, person == null ? null : person.id().toString(), null, menu.shown.view());
        if (ASKS_FIRST.contains(action)) {
            Ask.yes(player, "friends-ask-" + action, clicker -> send(clicker, click), name(person));
        } else {
            send(player, click);
        }
    }

    /** The proxy sends it as the player's own /msg or /pc. The answers are in chat, so the menu makes way for it. */
    private void write(Player player, String action, Person to) {
        Ask.text(player, "friends-type-" + action, MOST_TEXT, text -> {
            player.closeInventory();
            send(player, new Click(action, to == null ? null : to.id().toString(), text, null));
        }, name(to));
    }

    private static TagResolver name(Person person) {
        return Msg.p("player", person == null ? "" : person.name());
    }

    private static ItemStack icon(String action, Person person) {
        Component name = Msg.get("friends-" + action);
        Component does = Msg.get("friends-" + action + "-does",
                Msg.p("server", person == null || person.server() == null ? "" : person.server()));
        return switch (action) {
            case "message", "party-message" -> MatopyllyMenu.icon(Material.WRITABLE_BOOK, name, does);
            case "go" -> MatopyllyMenu.icon(Icon.TELEPORT, name, does);
            case "party-invite" -> MatopyllyMenu.icon(Icon.INVITE, name, does);
            case "friend-add" -> MatopyllyMenu.icon(Icon.ADD, name, does);
            case "party-lead" -> MatopyllyMenu.icon(Material.GOLDEN_HELMET, name, does);
            case "friend-accept", "party-accept" -> MatopyllyMenu.icon(State.READY, name, does);
            case "friend-remove", "party-disband" -> MatopyllyMenu.icon(Icon.DELETE, name, does);
            case "block" -> MatopyllyMenu.icon(State.LOCKED, name, does);
            default -> MatopyllyMenu.icon(State.NO, name, does);
        };
    }

    /**
     * Only the id goes on the head: each player's own game looks for the skin, and shows a plain one until it finds it.
     * So the server never waits for skins.
     */
    private static ItemStack head(Person person, Component... below) {
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().uuid(person.id()).build());
        List<Component> lore = new ArrayList<>();
        if (person.is("in") || person.is("out")) {
            lore.add(Msg.get("friends-" + person.tag()));
        } else if (person.actions().contains("unblock")) {
            lore.add(Msg.get("friends-blocked"));
        } else {
            lore.add(person.server() == null ? Msg.get("friends-away") : Msg.get("friends-here", Msg.p("server", person.server())));
        }
        if (person.is("leader")) {
            lore.add(Msg.get("friends-leader"));
        }
        lore.addAll(List.of(below));
        boolean away = person.server() == null && person.tag() == null && !person.actions().contains("unblock");
        return MatopyllyMenu.icon(head, Msg.get(away ? "friends-name-away" : "friends-name", Msg.p("name", person.name())),
                lore.toArray(Component[]::new));
    }
}
