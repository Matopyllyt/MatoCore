package lol.wilkyy.matoCore.trims;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import lol.wilkyy.matoCore.trims.TrimStore.Choice;
import lol.wilkyy.matoCore.utils.MatopyllyCues;
import lol.wilkyy.matoCore.utils.MatopyllyCues.Cue;
import lol.wilkyy.matoCore.utils.MatopyllyMenu;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Layout;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.State;
import lol.wilkyy.matoCore.utils.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * MATO players' armour trims (/trim), the same on every server. Each armour piece gets its own pattern and material.
 * A game calls {@link #dress} for every armour piece it gives. /trim also changes the armour the player has on.
 */
public final class Trims implements Listener {

    /** The MATO rank has had this since trims were only on Kusitaisto. */
    private static final String PERMISSION = "kusitaisto.vip";
    /** The material when a pattern is picked first. */
    private static final String DEFAULT_MATERIAL = "minecraft:gold";

    /** The four pieces: the id in texts and saved data, and the item shown when nothing is worn there. */
    private enum Piece {
        HELMET("helmet", EquipmentSlot.HEAD, Material.IRON_HELMET),
        CHESTPLATE("chestplate", EquipmentSlot.CHEST, Material.IRON_CHESTPLATE),
        LEGGINGS("leggings", EquipmentSlot.LEGS, Material.IRON_LEGGINGS),
        BOOTS("boots", EquipmentSlot.FEET, Material.IRON_BOOTS);

        final String id;
        final EquipmentSlot slot;
        final Material fallback;

        Piece(String id, EquipmentSlot slot, Material fallback) {
            this.id = id;
            this.slot = slot;
            this.fallback = fallback;
        }

        static Piece of(EquipmentSlot slot) {
            for (Piece piece : values()) {
                if (piece.slot == slot) {
                    return piece;
                }
            }
            return null;
        }
    }

    /** Trim material id -> the item used for it in the smithing table, for the menu icons. */
    private static final Map<String, Material> MATERIAL_ICONS = Map.ofEntries(
            Map.entry("iron", Material.IRON_INGOT), Map.entry("copper", Material.COPPER_INGOT),
            Map.entry("gold", Material.GOLD_INGOT), Map.entry("lapis", Material.LAPIS_LAZULI),
            Map.entry("emerald", Material.EMERALD), Map.entry("diamond", Material.DIAMOND),
            Map.entry("netherite", Material.NETHERITE_INGOT), Map.entry("redstone", Material.REDSTONE),
            Map.entry("amethyst", Material.AMETHYST_SHARD), Map.entry("quartz", Material.QUARTZ),
            Map.entry("resin", Material.RESIN_BRICK));
    private static final Layout PIECES = Layout.of(".........", ".P.P.P.P.", ".........");
    private static final int PER_ROW = 7;
    /** Six rows are the most a chest has: the piece, three rows, an empty one and the buttons. */
    private static final int MAX_ROWS = 3;
    /** Matopylly rarity-common, the colour of plain item names. */
    private static final TextColor COMMON = TextColor.color(0xF2F2EA);
    private static final TextColor STRONG = TextColor.color(0xFFFFFF);

    private static Trims instance;

    private final TrimStore store;
    private final MatopyllyMenu.Host menus;

    public Trims(JavaPlugin plugin, MatopyllyMenu.Host menus) {
        store = new TrimStore(plugin);
        this.menus = menus;
        instance = this;
    }

    /** First, so the trims are there before a game gives armour. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        store.load(event.getPlayer(), Stream.of(Piece.values()).map(piece -> piece.id).toList());
    }

    private static Choice choice(Player player, Piece piece) {
        return TrimStore.get(player, piece.id);
    }

    private static Registry<TrimPattern> patternRegistry() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_PATTERN);
    }

    private static Registry<TrimMaterial> materialRegistry() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_MATERIAL);
    }

    private static <T extends Keyed> List<T> sorted(Registry<T> registry) {
        return StreamSupport.stream(registry.spliterator(), false)
                .sorted(Comparator.comparing(t -> registry.getKeyOrThrow(t).toString()))
                .toList();
    }

    /** The trim for this piece, or null (nothing picked, half picked, or no longer a MATO player). */
    private static ArmorTrim trimOf(Player player, Piece piece) {
        Choice choice = choice(player, piece);
        if (choice.pattern() == null || choice.material() == null || !player.hasPermission(PERMISSION)) {
            return null;
        }
        NamespacedKey patternKey = NamespacedKey.fromString(choice.pattern());
        NamespacedKey materialKey = NamespacedKey.fromString(choice.material());
        TrimPattern pattern = patternKey == null ? null : patternRegistry().get(patternKey);
        TrimMaterial material = materialKey == null ? null : materialRegistry().get(materialKey);
        return pattern == null || material == null ? null : new ArmorTrim(material, pattern);
    }

    /** Puts the player's trim for that slot on the item, or takes its trim off when they have none. */
    public static void dress(Player player, EquipmentSlot slot, ItemStack item) {
        Piece piece = Piece.of(slot);
        if (item == null || piece == null || !(item.getItemMeta() instanceof ArmorMeta)) {
            return;
        }
        ArmorTrim trim = trimOf(player, piece);
        item.editMeta(ArmorMeta.class, meta -> meta.setTrim(trim));
    }

    /** Re-dresses the armour the player is wearing right now. */
    private static void dressWorn(Player player) {
        for (Piece piece : Piece.values()) {
            ItemStack item = player.getInventory().getItem(piece.slot);
            if (item != null && !item.getType().isAir()) {
                dress(player, piece.slot, item);
                player.getInventory().setItem(piece.slot, item);
            }
        }
    }

    // ------------------------------------------------------------------ menu

    /** Opens the editor, or tells the player that it is for MATO players. */
    public static void open(Player player) {
        instance.openPieces(player);
    }

    private void openPieces(Player player) {
        if (!player.hasPermission(PERMISSION)) {
            Msg.send(player, "trim-vip-only");
            return;
        }
        MatopyllyMenu menu = new MatopyllyMenu(menus, player, PIECES, Msg.raw("trim-title"), "");
        menu.put('P', Stream.of(Piece.values()).map(piece -> menu.button(pieceIcon(player, piece,
                Component.empty(), Msg.get("trim-edit")), clicker -> openPatterns(clicker, piece))).toList());
        menu.open();
    }

    private void openPatterns(Player player, Piece piece) {
        List<TrimPattern> patterns = sorted(patternRegistry());
        MatopyllyMenu menu = new MatopyllyMenu(menus, player, layout(patterns.size(), "<..R.C..M"), pieceName(piece), "");
        fillPatterns(menu, player, piece, patterns);
        menu.back(this::openPieces);
        menu.open();
    }

    private void fillPatterns(MatopyllyMenu menu, Player player, Piece piece, List<TrimPattern> patterns) {
        Choice choice = choice(player, piece);
        TrimMaterial material = material(choice.material());
        String materialId = choice.material() != null ? choice.material() : DEFAULT_MATERIAL;
        menu.put('A', menu.show(pieceIcon(player, piece)));
        menu.put('G', patterns.stream().map(pattern -> {
            String id = patternRegistry().getKeyOrThrow(pattern).toString();
            boolean chosen = id.equals(choice.pattern());
            ItemStack item = template(patternRegistry().getKeyOrThrow(pattern));
            if (item == null) {
                item = armour(player, piece, material == null ? null : new ArmorTrim(material, pattern));
            }
            // Clicking the chosen pattern again takes it off.
            return menu.button(option(item, pattern.description(), chosen), clicker -> {
                change(clicker, chosen ? MatopyllyCues.DESELECT : MatopyllyCues.SELECT, Map.of(piece, new Choice(chosen ? null : id, materialId)));
                fillPatterns(menu, clicker, piece, patterns);
            }).silent().state(chosen ? State.CHOSEN : null);
        }).toList());
        menu.put('R', menu.button(button(Material.GRINDSTONE, "trim-remove", "trim-remove-hint", piece), clicker -> {
            change(clicker, MatopyllyCues.UNDONE, Map.of(piece, Choice.NONE));
            fillPatterns(menu, clicker, piece, patterns);
        }).silent());
        menu.put('C', menu.button(button(Material.SMITHING_TABLE, "trim-copy-all", "trim-copy-all-hint", piece), clicker -> {
            Map<Piece, Choice> all = new EnumMap<>(Piece.class);
            for (Piece other : Piece.values()) {
                all.put(other, choice);
            }
            change(clicker, MatopyllyCues.SAVED, all);
            fillPatterns(menu, clicker, piece, patterns);
        }).silent());
        menu.put('M', menu.button(MatopyllyMenu.icon(materialItem(materialId), Msg.get("trim-material"),
                Msg.get("trim-material-now", Placeholder.component("material",
                        material == null ? Component.text("-") : material.description().color(STRONG))),
                Component.empty(), Msg.get("trim-material-open")), clicker -> openMaterials(clicker, piece)));
    }

    private void openMaterials(Player player, Piece piece) {
        List<TrimMaterial> materials = sorted(materialRegistry());
        MatopyllyMenu menu = new MatopyllyMenu(menus, player, layout(materials.size(), "<........"),
                Msg.raw("trim-material-title"), pieceName(piece));
        fillMaterials(menu, player, piece, materials);
        menu.back(clicker -> openPatterns(clicker, piece));
        menu.open();
    }

    private void fillMaterials(MatopyllyMenu menu, Player player, Piece piece, List<TrimMaterial> materials) {
        Choice choice = choice(player, piece);
        menu.put('A', menu.show(pieceIcon(player, piece)));
        menu.put('G', materials.stream().map(material -> {
            String id = materialRegistry().getKeyOrThrow(material).toString();
            boolean chosen = id.equals(choice.material());
            return menu.button(option(new ItemStack(materialItem(id)), material.description(), chosen), clicker -> {
                change(clicker, MatopyllyCues.SELECT, Map.of(piece, new Choice(choice.pattern(), id)));
                fillMaterials(menu, clicker, piece, materials);
            }).silent().state(chosen ? State.CHOSEN : null);
        }).toList());
    }

    /** The piece at the top, then as many rows of seven as it takes. More than three rows don't fit. */
    private static Layout layout(int count, String buttons) {
        List<String> rows = new ArrayList<>(List.of("....A...."));
        for (int row = 0; row < Math.min(MAX_ROWS, Math.ceilDiv(count, PER_ROW)); row++) {
            rows.add(".GGGGGGG.");
        }
        rows.add(".........");
        rows.add(buttons);
        return new Layout(rows);
    }

    /** Saves the new choices, puts them on the armour and plays the cue. */
    private void change(Player player, Cue cue, Map<Piece, Choice> changes) {
        if (!player.hasPermission(PERMISSION)) {
            return; // it ran out while the menu was open
        }
        store.set(player, changes.entrySet().stream()
                .collect(Collectors.toMap(change -> change.getKey().id, Map.Entry::getValue)));
        dressWorn(player);
        Msg.cue(player, cue);
    }

    /** The material of a choice, or the default one. Null when the server has neither. */
    private static TrimMaterial material(String id) {
        NamespacedKey key = NamespacedKey.fromString(id != null ? id : DEFAULT_MATERIAL);
        return key == null ? null : materialRegistry().get(key);
    }

    private static Material materialItem(String id) {
        return MATERIAL_ICONS.getOrDefault(id.substring(id.indexOf(':') + 1), Material.SMITHING_TABLE);
    }

    /**
     * The smithing template of a pattern, or null if it has none (a data pack's own pattern). Only its look, on paper:
     * a real template always says "Applies to" and "Ingredients" in its tooltip, and that can't be hidden.
     */
    private static ItemStack template(NamespacedKey pattern) {
        Material template = Material.matchMaterial(pattern + "_armor_trim_smithing_template");
        if (template == null) {
            return null;
        }
        ItemStack item = new ItemStack(Material.PAPER);
        item.setData(DataComponentTypes.ITEM_MODEL, template.getKey());
        return item;
    }

    private static ItemStack option(ItemStack item, Component name, boolean chosen) {
        return MatopyllyMenu.icon(item, name.color(COMMON), Msg.get(chosen ? "trim-selected" : "trim-select"));
    }

    private static ItemStack button(Material icon, String nameKey, String hintKey, Piece piece) {
        return MatopyllyMenu.icon(icon, Msg.get(nameKey), Msg.get(hintKey, Msg.p("piece", pieceName(piece))));
    }

    private static String pieceName(Piece piece) {
        return Msg.raw("trim-piece-" + piece.id);
    }

    /** What the player wears there now, without its enchantments: in a menu a glint means chosen. */
    private static ItemStack armour(Player player, Piece piece, ArmorTrim trim) {
        ItemStack worn = player.getInventory().getItem(piece.slot);
        ItemStack item = new ItemStack(worn != null && worn.getItemMeta() instanceof ArmorMeta ? worn.getType() : piece.fallback);
        item.editMeta(ArmorMeta.class, meta -> meta.setTrim(trim));
        return item;
    }

    private static ItemStack pieceIcon(Player player, Piece piece, Component... below) {
        ArmorTrim trim = trimOf(player, piece);
        Choice choice = choice(player, piece);
        String status = trim != null ? "trim-status-on" : choice.isEmpty() ? "trim-status-off"
                : choice.pattern() == null ? "trim-status-pick-pattern" : "trim-status-pick-material";
        return MatopyllyMenu.icon(armour(player, piece, trim),
                Msg.get("trim-piece-title", Msg.p("piece", pieceName(piece))),
                Stream.concat(Stream.of(Msg.get(status)), Stream.of(below)).toArray(Component[]::new));
    }
}
