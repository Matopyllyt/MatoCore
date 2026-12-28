// Matopylly Design Language 6.0.0: a chest menu for Paper plugins. Nothing can be taken from it.
// It needs MatopyllyMenuBoard, MatopyllyMenus, MatopyllyCues and MatopyllyCuePlayer. Change the package to your own.
package lol.wilkyy.matoCore.utils;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockDataMeta;
import org.bukkit.plugin.Plugin;
import lol.wilkyy.matoCore.utils.MatopyllyCues.Cue;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Icon;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Layout;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.State;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Title;

/** One player's menu. Extend it, or make one and fill it from outside. */
public class MatopyllyMenu extends MatopyllyMenuBoard<ItemStack, Player> implements InventoryHolder {
    /** A line from the messages file: {@code messages::line}. The menus ask for menu-back, menu-page and menu-page-other. */
    @FunctionalInterface
    public interface Words {
        Component line(Player player, String key, TagResolver... values);
    }

    /** Runs the menus of a plugin. Make one in onEnable, register its events, and call closeAll in onDisable. */
    public record Host(Plugin plugin, MatopyllyCuePlayer cues, Words words) implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent event) {
            MatopyllyMenu menu = menu(event.getInventory());
            if (menu == null) return;
            event.setCancelled(true); // also shift-clicks from the player's own slots
            Click click = switch (event.getClick()) {
                case LEFT -> Click.LEFT;
                case RIGHT -> Click.RIGHT;
                case SHIFT_LEFT, SHIFT_RIGHT -> Click.SHIFT;
                default -> null; // DOUBLE_CLICK follows two clicks that already ran
            };
            if (click == null || !(event.getWhoClicked() instanceof Player player)) return;
            Consumer<Player> action = menu.click(player, event.getRawSlot(), click);
            // A tick later, because a menu can't be opened or closed safely inside the click event
            if (action != null) player.getScheduler().run(plugin, task -> action.accept(player), null);
        }

        @EventHandler
        public void onDrag(InventoryDragEvent event) {
            if (menu(event.getInventory()) != null) event.setCancelled(true);
        }

        @EventHandler
        public void onClose(InventoryCloseEvent event) {
            MatopyllyMenu menu = menu(event.getInventory());
            if (menu != null && !menu.reopening && event.getPlayer() instanceof Player player) menu.closed(player);
        }

        /** Closes every open menu. After a reload nothing would cancel their clicks anymore. */
        public void closeAll() {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (menu(player.getOpenInventory().getTopInventory()) != null) player.closeInventory();
            }
        }

        private MatopyllyMenu menu(Inventory inventory) {
            return inventory.getHolder(false) instanceof MatopyllyMenu menu && menu.host.plugin == plugin ? menu : null;
        }
    }

    /** What vanilla may still say about an icon. Everything else it adds, such as attack damage, is hidden. */
    private static final Set<DataComponentType> SAID = Set.of(DataComponentTypes.LORE, DataComponentTypes.ENCHANTMENTS,
        DataComponentTypes.STORED_ENCHANTMENTS, DataComponentTypes.POTION_CONTENTS);

    private final Host host;
    private final Player player;
    private Inventory inventory;
    private boolean reopening;

    public MatopyllyMenu(Host host, Player player, Layout layout, String left, String right) {
        super(layout);
        this.host = host;
        this.player = player;
        this.inventory = inventory(left, right);
    }

    public final Player player() {
        return player;
    }

    protected final Host host() {
        return host;
    }

    /** Shows the menu. Coming from another menu, the pointer stays where it is. */
    public final void open() {
        boolean first = host.menu(player.getOpenInventory().getTopInventory()) == null;
        player.openInventory(inventory);
        if (first) play(player, MatopyllyCues.MENU_OPEN);
    }

    /** Changes the title. The menu opens again to show it, so do this after a click and never on a timer. */
    public final void title(String left, String right) {
        ItemStack[] contents = inventory.getContents();
        boolean open = player.getOpenInventory().getTopInventory().getHolder(false) == this;
        inventory = inventory(left, right);
        inventory.setContents(contents);
        if (!open) return;
        reopening = true;
        player.openInventory(inventory);
        reopening = false;
    }

    /** The Back button, in the bottom left corner. */
    public final void back(Consumer<Player> action) {
        put('<', button(icon(Icon.BACK, line("menu-back")), action).cue(MatopyllyCues.BACK));
    }

    /** Called when the player leaves the menu, also for another one. */
    protected void closed(Player player) {}

    // ---- Icons ----

    /** An item with a name and lore. The lines vanilla adds to it are hidden. */
    public static ItemStack icon(ItemStack item, Component name, Component... lore) {
        ItemStack icon = item.clone();
        icon.setData(DataComponentTypes.ITEM_NAME, name);
        if (lore.length > 0) icon.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(lore)));
        Set<DataComponentType> hidden = new HashSet<>(icon.getDataTypes());
        hidden.removeAll(SAID);
        icon.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hiddenComponents(hidden));
        return icon;
    }

    public static ItemStack icon(Material item, Component name, Component... lore) {
        return icon(ItemStack.of(item), name, lore);
    }

    public static ItemStack icon(Icon item, Component name, Component... lore) {
        return icon(item(item.item()), name, lore);
    }

    /** A dye, honeycomb, clay or a chain, for a slot that stands for nothing else: a main button, a step, a chart. */
    public static ItemStack icon(State state, Component name, Component... lore) {
        return icon(item(state.item()), name, lore);
    }

    /** A player's head. */
    public static ItemStack head(Player of, Component name, Component... lore) {
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(of.getPlayerProfile()));
        return icon(head, name, lore);
    }

    /** The light item, which prints a level from 0 to 15 on itself. */
    public static ItemStack light(int level, Component name, Component... lore) {
        ItemStack light = ItemStack.of(Material.LIGHT);
        light.editMeta(BlockDataMeta.class, meta ->
            meta.setBlockData(Material.LIGHT.createBlockData(data -> ((Levelled) data).setLevel(level))));
        return icon(light, name, lore);
    }

    /** Prints a number on an icon, 99 at most. */
    public static ItemStack count(ItemStack icon, int count) {
        if (count > icon.getMaxStackSize()) {
            icon.unsetData(DataComponentTypes.MAX_DAMAGE); // a tool can't be damaged and stacked at once
            icon.unsetData(DataComponentTypes.DAMAGE);
            icon.setData(DataComponentTypes.MAX_STACK_SIZE, 99);
        }
        icon.setAmount(Math.clamp(count, 1, 99));
        return icon;
    }

    /** Shows a part of a whole, from 0 to 1, as the bar on the icon. A full bar isn't drawn. */
    public static ItemStack bar(ItemStack icon, double part) {
        icon.setAmount(1);
        icon.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        icon.setData(DataComponentTypes.MAX_DAMAGE, 100);
        icon.setData(DataComponentTypes.DAMAGE, 100 - (int) Math.round(Math.clamp(part, 0, 1) * 100));
        return icon;
    }

    // ---- Inside ----

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    @Override
    protected final void draw(int slot, ItemStack icon) {
        inventory.setItem(slot, icon);
    }

    @Override
    protected final ItemStack glinting(ItemStack icon) {
        ItemStack copy = icon.clone();
        copy.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return copy;
    }

    @Override
    protected final ItemStack dotIcon(int page, int pages, boolean open) {
        TagResolver values = TagResolver.resolver(Placeholder.unparsed("page", String.valueOf(page)), Placeholder.unparsed("pages", String.valueOf(pages)));
        return open ? icon(Icon.PAGE, line("menu-page", values)) : icon(Icon.PAGE_OTHER, line("menu-page-other", values), line("menu-page-open"));
    }

    @Override
    protected final void play(Player player, Cue cue) {
        host.cues.play(player, cue);
    }

    /** A line from the messages file, in this player's language. */
    protected final Component line(String key, TagResolver... values) {
        return host.words.line(player, key, values);
    }

    private Inventory inventory(String left, String right) {
        Title title = MatopyllyMenus.title(left, right);
        return switch (layout().columns()) {
            case 3 -> Bukkit.createInventory(this, InventoryType.DISPENSER, Component.text(left));
            case 5 -> Bukkit.createInventory(this, InventoryType.HOPPER, text(title));
            default -> Bukkit.createInventory(this, layout().size(), text(title));
        };
    }

    /** Plain text, so vanilla draws the title in its own gray. */
    private static Component text(Title title) {
        return Component.text(title.left() + " ".repeat(title.plain()))
            .append(Component.text(" ".repeat(title.bold())).decorate(TextDecoration.BOLD))
            .append(Component.text(title.right()));
    }

    private static ItemStack item(String id) {
        return ItemStack.of(Objects.requireNonNull(Material.matchMaterial(id), id));
    }
}
