package lol.wilkyy.matoCore.achievements;

import lol.wilkyy.matoCore.achievements.Achievement.Category;
import lol.wilkyy.matoCore.utils.MatopyllyMenu;
import lol.wilkyy.matoCore.utils.MatopyllyMenus;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Layout;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.State;
import lol.wilkyy.matoCore.utils.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The achievements menu: the categories, and behind them each category's achievements and the ones the owner has.
 * Someone else's menu has their name as the title of every page.
 */
final class AchievementMenu {

    static final int MAX_CATEGORIES = 7;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d.M.yyyy");
    private static final int PER_ROW = 7;
    private static final int MAX_ROWS = 3;
    /** Up to this many achievements are a square each, more are a bar. */
    private static final int MAX_SQUARES = 10;

    private final MatopyllyMenu.Host host;
    private final Player viewer;
    private final Player owner;
    private final List<Category> categories;
    private final Progress progress;
    private final boolean own;

    AchievementMenu(MatopyllyMenu.Host host, Player viewer, Player owner, List<Category> categories, Progress progress) {
        this.host = host;
        this.viewer = viewer;
        this.owner = owner;
        this.categories = categories;
        this.progress = progress;
        own = viewer.equals(owner);
    }

    void open() {
        List<Achievement> all = categories.stream().flatMap(category -> category.achievements().stream()).toList();
        MatopyllyMenu menu = menu(Msg.raw("achievements-title"), all, Layout.of(
                "@........", row('A', categories.size()), "........."));
        if (!categories.isEmpty()) {
            menu.put('A', categories.stream().map(category -> menu.button(categoryIcon(category,
                    Component.empty(), Msg.get("menu-open")), player -> openCategory(category))).toList());
        }
        menu.put('@', menu.button(MatopyllyMenu.head(owner,
                own ? Msg.get("achievements-own") : Msg.get("achievements-name", Msg.p("name", owner.getName())),
                count(all), Component.empty(), Msg.get("menu-open")), player -> openObtained(all)));
        menu.open();
    }

    private void openCategory(Category category) {
        List<Achievement> all = category.achievements();
        MatopyllyMenu menu = menu(category.name(), all, list("....A....", Math.max(1, all.size())));
        menu.put('A', menu.show(categoryIcon(category)));
        menu.list('G', all.stream().map(achievement -> menu.show(icon(achievement))).toList(),
                menu.show(MatopyllyMenu.icon(State.OFF, Msg.get("achievements-empty"))));
        menu.back(player -> open());
        menu.open();
    }

    /** The achievements the owner has, from every category. */
    private void openObtained(List<Achievement> all) {
        List<Achievement> obtained = obtained(all);
        MatopyllyMenu menu = menu(Msg.raw("achievements-own-title"), all, list("@........", Math.max(1, obtained.size())));
        menu.put('@', menu.show(MatopyllyMenu.head(owner, Msg.get("achievements-name", Msg.p("name", owner.getName())), count(all))));
        Component[] hint = own ? new Component[]{Msg.get("achievements-empty-hint")} : new Component[0];
        menu.list('G', obtained.stream().map(achievement -> menu.show(icon(achievement))).toList(),
                menu.show(MatopyllyMenu.icon(State.OFF, Msg.get("achievements-empty"), hint)));
        menu.back(player -> open());
        menu.open();
    }

    private MatopyllyMenu menu(String title, List<Achievement> counted, Layout layout) {
        return new MatopyllyMenu(host, viewer, layout, own ? title : owner.getName(), obtained(counted).size() + "/" + counted.size());
    }

    // ---- Layouts ----

    /** Up to seven things are centered. More fill rows of seven, and three rows make a page. */
    private static Layout list(String top, int count) {
        List<String> rows = new ArrayList<>(List.of(top, "........."));
        if (count <= PER_ROW) {
            rows.add(row('G', count));
        } else {
            for (int i = 0; i < Math.min(MAX_ROWS, Math.ceilDiv(count, PER_ROW)); i++) {
                rows.add(row('G', PER_ROW));
            }
        }
        // Six rows are the most a chest has
        if (rows.size() == 5) {
            rows.remove(1);
        }
        rows.add(".........");
        rows.add("<..---...");
        return new Layout(rows);
    }

    private static String row(char mark, int count) {
        StringBuilder row = new StringBuilder(".........");
        if (count > 0) {
            MatopyllyMenus.centered(count).forEach(column -> row.setCharAt(column, mark));
        }
        return row.toString();
    }

    // ---- Things ----

    /** A category with how much of it the owner has, in the tooltip and as the bar on the icon. */
    private ItemStack categoryIcon(Category category, Component... below) {
        List<Achievement> all = category.achievements();
        int count = obtained(all).size();
        List<Component> lore = new ArrayList<>();
        lore.add(Msg.get("achievements-text", Msg.p("text", category.description())));
        if (all.isEmpty()) {
            lore.add(Msg.get("achievements-nothing"));
        } else if (count == all.size()) {
            lore.add(Msg.get("achievements-all"));
        } else {
            MatopyllyMenus.Progress bar = all.size() <= MAX_SQUARES
                    ? MatopyllyMenus.steps(count, all.size()) : MatopyllyMenus.progress(count, all.size());
            lore.add(Msg.get("menu-progress", Msg.p("filled", bar.filled()), Msg.p("empty", bar.empty()),
                    Msg.p("amount", count), Msg.p("goal", all.size())));
        }
        lore.addAll(List.of(below));
        ItemStack icon = MatopyllyMenu.icon(category.icon(),
                Msg.get("achievements-name", Msg.p("name", category.name())), lore.toArray(Component[]::new));
        return count == 0 ? icon : MatopyllyMenu.bar(icon, (double) count / all.size());
    }

    /** What the owner has is itself, the rest are clay balls that say how to get them. */
    private ItemStack icon(Achievement achievement) {
        Long day = progress.done.get(achievement.id());
        return day == null
                ? MatopyllyMenu.icon(State.OFF, Msg.get("achievements-name-missing", Msg.p("name", achievement.title())),
                        Msg.get("achievements-missing", Msg.p("text", achievement.description())))
                : MatopyllyMenu.icon(achievement.icon(), Msg.get("achievements-name", Msg.p("name", achievement.title())),
                        Msg.get("achievements-text", Msg.p("text", achievement.description())),
                        Msg.get("achievements-date", Msg.p("date", DATE.format(LocalDate.ofEpochDay(day)))));
    }

    private List<Achievement> obtained(List<Achievement> achievements) {
        return achievements.stream().filter(progress::has).toList();
    }

    private Component count(List<Achievement> achievements) {
        return Msg.get("achievements-count", Msg.p("count", obtained(achievements).size()), Msg.p("total", achievements.size()));
    }
}
