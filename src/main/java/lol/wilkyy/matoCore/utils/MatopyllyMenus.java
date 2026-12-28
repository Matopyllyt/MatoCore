// Matopylly Design Language 6.0.0: the items of a chest menu, 27 layouts, and titles with two ends.
// For Paper plugins and Fabric servers. It needs no library. Generated from menus.yml's source: change the package to your own.
// MatopyllyMenuBoard fills a layout. MatopyllyMenu (Paper) and MatopyllyServerMenu (Fabric) show it to a player.
package lol.wilkyy.matoCore.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MatopyllyMenus {
    private MatopyllyMenus() {}

    // ---- Items ----

    /** The items that mean something in a menu. One meaning each, never a decoration. */
    public enum Icon {
        // The frame
        /** Back. To the menu before this one. */
        BACK("wind_charge"),
        /** This page. The dot for the page you are on. */
        PAGE("snowball"),
        /** Another page. Click a dot to go there. */
        PAGE_OTHER("clay_ball"),
        /** A player. Top left: whose menu it is. */
        PLAYER("player_head"),
        /** Money. Top right, with the balance in the title above it. */
        BALANCE("emerald"),
        /** Second currency. Gems, shards, tokens. */
        PREMIUM("amethyst_shard"),
        /** Settings. What is on and what is off. */
        SETTINGS("comparator"),
        /** Search, look closer. Opens a search dialog or a preview. */
        SEARCH("spyglass"),
        /** Order. Sorts or ranks the list. */
        ORDER("ladder"),
        // People
        /** A free seat. Party, team or guild slots that are open. */
        SEAT("gray_cushion"),
        /** A team. One cushion in each team color. */
        TEAM("red_cushion"),
        /** Invite, rename. Opens a dialog for the name. */
        INVITE("name_tag"),
        /** News, alerts. Anything that calls the player. */
        NEWS("goat_horn"),
        /** Bring here. Pulls a player or pet to you. */
        BRING("lead"),
        // Places
        /** Hub, spawn. The place everyone knows. */
        HUB("lodestone"),
        /** Teleport. Go to a player or a warp. */
        TELEPORT("ender_pearl"),
        /** Home. A place of your own without a better block. */
        HOME("campfire"),
        /** Random. Pick a team, map or place for me. */
        RANDOM("chorus_fruit"),
        /** Watch. Spectate a match or player. */
        SPECTATE("ender_eye"),
        /** Event running. It glows while the event is on. */
        EVENT("open_eyeblossom"),
        /** Event closed. The same flower, shut. */
        EVENT_SOON("closed_eyeblossom"),
        // Measures
        /** Time left. The count is seconds or minutes, 99 at most. */
        TIME("clock"),
        /** Volume, brightness. The light item prints its level, 0 to 15. */
        LEVEL("light"),
        /** Level, points. Anything counted in experience. */
        XP("experience_bottle"),
        /** Streak. The count is the days in a row. */
        STREAK("fire_charge"),
        /** Energy, power. Charges, stamina, fuel. */
        ENERGY("breeze_rod"),
        // Prizes
        /** Key. The count is how many you have. */
        KEY("trial_key"),
        /** Premium key or pass. The paid side of a season. */
        KEY_PREMIUM("ominous_trial_key"),
        /** Crate. What the keys open. */
        CRATE("vault"),
        /** Outfit, cosmetics. Everything a player can wear or show. */
        OUTFIT("armor_stand"),
        /** Top prize. The end of a track or path. */
        TOP_PRIZE("nether_star"),
        /** Effects. Trails, particles, cosmetics. */
        EFFECT("firework_rocket"),
        /** Sound, music. Volume, songs, note cosmetics. */
        MUSIC("music_disc_creator"),
        // Actions
        /** Add new. An empty frame: a home, preset or listing you could still make. */
        ADD("painting"),
        /** History, undo. What happened before. */
        HISTORY("recovery_compass"),
        /** Delete. Gone for good. A dialog asks first. */
        DELETE("lava_bucket");

        private final String item;

        Icon(String item) {
            this.item = item;
        }

        /** The item's id without its namespace, such as {@code wind_charge}. */
        public String item() {
            return item;
        }
    }

    /**
     * The items for a slot that stands for nothing else: a main button, a step, a bar in a chart. Never put one beside
     * a thing to describe it. A thing says its state in its own tooltip, and glints when it is chosen or on.
     */
    public enum State {
        /** Go. The main button, and the step or day you can take now. */
        READY("lime_dye"),
        /** Wait. In progress, or waiting for someone. */
        NOW("orange_dye"),
        /** No. Decline, leave, not possible. */
        NO("red_dye"),
        /** Info. A number in a chart. */
        INFO("light_blue_dye"),
        /** Yours. What players picked, in a chart. Uses the accent. */
        CHOSEN("magenta_dye"),
        /** Done. Done, claimed, finished: sealed with wax. */
        DONE("honeycomb"),
        /** Empty. Empty, not found, missed, still to come. */
        OFF("clay_ball"),
        /** Locked. A quest, stage or place that something else opens. */
        LOCKED("iron_chain");

        private final String item;

        State(String item) {
            this.item = item;
        }

        /** The item's id without its namespace, such as {@code lime_dye}. */
        public String item() {
            return item;
        }
    }

    // ---- Layouts ----

    /** One page dot: the slot it takes and the page it opens, from 1. */
    public record Dot(int slot, int page) {}

    /**
     * The shape of a menu, one character for each slot: {@code .} empty, {@code <} Back, {@code @} who or what,
     * {@code $} what the player has, {@code *} the tool, {@code -} page dots, {@code #} steps, {@code |} columns that
     * fill up, letters for the rest. One thing is one slot.
     */
    public record Layout(List<String> rows) {
        public Layout {
            rows = List.copyOf(rows);
            if (rows.isEmpty()) throw new IllegalArgumentException("A layout needs a row");
            int columns = rows.getFirst().length();
            boolean fits = switch (columns) {
                case 9 -> rows.size() <= 6;
                case 5 -> rows.size() == 1;
                case 3 -> rows.size() == 3;
                default -> false;
            };
            if (!fits) throw new IllegalArgumentException("A layout is 1 to 6 rows of 9, 1 row of 5 or 3 rows of 3");
            for (String row : rows) {
                if (row.length() != columns) throw new IllegalArgumentException("This row has the wrong length: " + row);
            }
        }

        public static Layout of(String... rows) {
            return new Layout(List.of(rows));
        }

        /** 9 for a chest screen, 5 for a hopper screen, 3 for a dispenser screen. */
        public int columns() {
            return rows.getFirst().length();
        }

        public int size() {
            return rows.size() * columns();
        }

        /** What is drawn at a slot. {@code .} for a slot outside the layout. */
        public char at(int slot) {
            return slot < 0 || slot >= size() ? '.' : rows.get(slot / columns()).charAt(slot % columns());
        }

        /** Every slot with this mark, in reading order. */
        public List<Integer> slots(char mark) {
            List<Integer> found = new ArrayList<>();
            for (int slot = 0; slot < size(); slot++) {
                if (at(slot) == mark) found.add(slot);
            }
            return found;
        }

        /** The columns of a mark, left to right, each from the bottom up. */
        public List<List<Integer>> bars(char mark) {
            List<List<Integer>> bars = new ArrayList<>();
            for (int column = 0; column < columns(); column++) {
                List<Integer> bar = new ArrayList<>();
                for (int row = rows.size() - 1; row >= 0; row--) {
                    int slot = row * columns() + column;
                    if (at(slot) == mark) bar.add(slot);
                }
                if (!bar.isEmpty()) bars.add(bar);
            }
            return bars;
        }

        /** The page dots, centered. One page has none. With more pages than dots, the dots move along with the player. */
        public List<Dot> dots(int page, int pages) {
            List<Integer> free = slots('-');
            int count = Math.min(free.size(), pages);
            if (count < 2) return List.of();
            int first = Math.clamp(page - count / 2, 1, pages - count + 1);
            boolean gap = free.size() % 2 == 1 && count % 2 == 0;
            int from = (free.size() - count) / 2;
            List<Dot> dots = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int place = from + i + (gap && i >= count / 2 ? 1 : 0);
                dots.add(new Dot(free.get(place), first + i));
            }
            return dots;
        }
    }

    /** Hub. The network or server menu: modes, services, settings. It has no Back, because nothing is above it. {@code A to D} the modes, each with how full it is; {@code E to G} services; {@code *} settings. */
    public static final Layout HUB = Layout.of(
        "@.......$",
        ".A.B.C.D.",
        ".........",
        "...EFG..*");

    /** Shop. One kind of goods, 21 to a page. The balance sits in the title, right above the emerald. {@code @} what is sold here; {@code G} the goods, seven to a row; {@code *} order. */
    public static final Layout SHOP = Layout.of(
        "@.......$",
        ".GGGGGGG.",
        ".GGGGGGG.",
        ".GGGGGGG.",
        ".........",
        "<..---..*");

    /** Market with sections. Many categories. The sections run down the left, the open one glints, and its goods stand in the middle. {@code S} the sections, five at most. Each is one of its own goods; {@code G} the goods of the open one, five to a row. */
    public static final Layout MARKET = Layout.of(
        "S.......$",
        "S.GGGGG..",
        "S.GGGGG..",
        "S.GGGGG..",
        "S........",
        "<..---..*");

    /** Look closer and buy. One thing and what you can do with it. The item is at the top, the amounts are the item itself with its count. {@code A} the item, with its full tooltip; {@code B} the amounts; {@code *} any other amount, in a dialog. */
    public static final Layout DETAIL = Layout.of(
        "....A...$",
        ".........",
        "..B.B.B..",
        ".........",
        "<.......*");

    /** Crate and its odds. What is inside, rarest first, before anyone opens it. Every prize has its chance in the tooltip. {@code A} the crate; {@code $} the keys you have; {@code G} the prizes, rarest first; {@code C} open one. */
    public static final Layout CRATE = Layout.of(
        "....A...$",
        ".........",
        ".GGGGGGG.",
        ".GGGGGGG.",
        ".........",
        "<...C....");

    /** Trade. Two players, two halves. Free slots show clay, so both sides keep their shape. The button in the middle says whose turn it is. {@code @} you; {@code P} the other player, and whether they accepted; {@code A} your offer; {@code B} theirs; {@code C} accept, or an orange dye while you wait. */
    public static final Layout TRADE = Layout.of(
        "@.......P",
        ".AAA.BBB.",
        ".AAA.BBB.",
        ".........",
        "<...C....");

    /** Profile. A player’s numbers. Four facts on top, then the last seven days as a chart. {@code A to D} four facts; {@code |} a bar for each day, filled from the bottom. */
    public static final Layout PROFILE = Layout.of(
        "@.......$",
        ".A.B.C.D.",
        ".|||||||.",
        ".|||||||.",
        ".|||||||.",
        "<.......*");

    /** Friends. A list of players. Online first, then in a match, then offline with the name in gray. Each head says where its player is. {@code G} the friends, fourteen to a page; {@code *} add a friend. */
    public static final Layout FRIENDS = Layout.of(
        "@........",
        ".GGGGGGG.",
        ".GGGGGGG.",
        ".........",
        "<..---..*");

    /** Party. A group with a set size. Cushions are the free seats, so the room left is something you see. {@code G} the players, then a gray cushion for each free seat; {@code C} the main action: orange while someone is missing, then green; {@code *} invite. */
    public static final Layout PARTY = Layout.of(
        ".........",
        "..GGGGG..",
        ".........",
        "<...C...*");

    /** Leaderboard. First, second and third stand on blocks of gold, iron and copper. The next seven follow, and you are in the bottom row. {@code A, B, C} first, second and third; {@code |} their blocks; {@code G} ranks 4 to 10; {@code Y} you; {@code *} which board. */
    public static final Layout LEADERBOARD = Layout.of(
        "....A....",
        "..B.|....",
        "..|.|.C..",
        "..|.|.|..",
        ".GGGGGGG.",
        "<...Y...*");

    /** Player tools. Moderation, or any menu about one player. Space sorts the tools: look, move, then the one that can’t be undone, alone. {@code P} the player; {@code A, B} look; {@code C, D} move; {@code E} the harsh one, apart from the rest. */
    public static final Layout STAFF = Layout.of(
        "....P....",
        ".........",
        ".AB.CD.E.",
        ".........",
        "<........");

    /** Season rewards. Free rewards above, premium rewards below, one column for each tier. Claimed ones turn into honeycomb, and the tier you are on shows its bar. {@code F} the free rewards; {@code P} the premium rewards; {@code $} the XP of this tier; {@code *} get the pass. */
    public static final Layout SEASON = Layout.of(
        "@.......$",
        ".FFFFFFF.",
        ".........",
        ".PPPPPPP.",
        ".........",
        "<..---..*");

    /** Daily rewards. Four weeks at a glance, one slot for each day. A row is a week and ends in its prize. A missed day stays clay. {@code #} the days; {@code A} the prize for a full week, with how far you are; {@code B} the streak. */
    public static final Layout DAILY = Layout.of(
        "@........",
        ".######A.",
        ".######A.",
        ".######A.",
        ".######A.",
        "<...B....");

    /** Quests. Two groups of three quests, with an empty row between them. The bar on the icon and in its tooltip is the progress. {@code A} today’s quests; {@code B} this week’s. Honeycomb is claimed, a chain is locked. */
    public static final Layout QUESTS = Layout.of(
        "@.A.A.A.$",
        ".........",
        "..B.B.B..",
        ".........",
        "<........");

    /** Upgrades. Bed wars, tycoons, islands. One upgrade is one slot: its count is the level, and its tooltip shows every level and the price of the next one. {@code A} the upgrades, each with its own levels. */
    public static final Layout UPGRADES = Layout.of(
        "@.......$",
        ".A.A.A.A.",
        ".........",
        "<........");

    /** Skill tree. A tree that grows from the middle. The links are honeycomb where you have been and clay where you could go. {@code R} the root; {@code A to F} the skills; {@code #} the links; {@code $} the points left. */
    public static final Layout SKILLS = Layout.of(
        "..A...B..",
        "..#...#..",
        "..C#R#D..",
        "..#...#..",
        "..E...F..",
        "<.......$");

    /** Level path. Parkour stages, a story, a world map. Every stage is one slot, the path climbs like a road, and the prize waits at the end. {@code a to v} the stages, in order along the path; {@code T} the prize at the end. */
    public static final Layout LEVELS = Layout.of(
        ".qrstuvT.",
        ".p.......",
        ".onmlkji.",
        ".......h.",
        ".abcdefg.",
        "<........");

    /** Collection log. Fish, monuments, pets, achievements. What you have is itself, what you haven’t found is a clay ball. {@code A} the collection, with its progress as a bar; {@code G} the entries. */
    public static final Layout LOG = Layout.of(
        "@...A....",
        ".GGGGGGG.",
        ".GGGGGGG.",
        ".GGGGGGG.",
        ".........",
        "<...*....");

    /** Team pick. A cushion in each team color, and the players already on it below. A chorus fruit picks for you. {@code A to D} the teams; {@code |} their players, from the top; {@code R} random. */
    public static final Layout TEAMS = Layout.of(
        ".........",
        ".A.B.C.D.",
        ".|.|.|.|.",
        ".|.|.|.|.",
        "....R....");

    /** Map vote. Every vote is a dye in your accent on top of its map, so the menu is its own chart. The whole column is the button. {@code A, B, C} the maps; {@code |} the votes, filled from the bottom; {@code T} the time left. */
    public static final Layout VOTE = Layout.of(
        "..|.|.|..",
        "..|.|.|..",
        "..|.|.|..",
        "..|.|.|..",
        "..A.B.C..",
        "....T....");

    /** Kits. Kits down the left, each shown by its best item. The open one glints and is laid out the way it is worn: armor in a column, then what you hold. {@code S} the kits; {@code A} the armor, head to feet; {@code B} the hotbar; {@code C} choose it. */
    public static final Layout KITS = Layout.of(
        "S........",
        "S.A.BBB..",
        "S.A.BBB..",
        "S.A......",
        "S.A......",
        "<...C....");

    /** Homes and other slots. Homes, plots, characters, saved outfits. Yours first, then an empty frame for a new one, then a chain where a rank opens more. {@code G} your things, then what you could still add. */
    public static final Layout HOMES = Layout.of(
        "@........",
        "..GGGGG..",
        ".........",
        "<........");

    /** Settings. Six settings to a page. A setting that is on glints, and its tooltip says On or Off. The light item prints a level by itself. {@code A to F} the settings. A click switches them. */
    public static final Layout SETTINGS = Layout.of(
        "@.A.B.C..",
        ".........",
        "..D.E.F..",
        ".........",
        "<..---...");

    /** Color picker. The one menu where a dye is only a color. The result beside them is the button. A firework star or dyed leather can show any color you like. {@code G} the sixteen dyes. The chosen one glints; {@code A} the result. A click saves it. */
    public static final Layout COLORS = Layout.of(
        ".........",
        ".GGGG....",
        ".GGGG..A.",
        ".GGGG....",
        ".GGGG....",
        "<........");

    /** Make something. Crafting, fusing, brewing. What goes in is on the left, and what comes out is on the right with the work left on its own bar. {@code A} the ingredients; {@code B} the result, with its progress; {@code C} finish it now. */
    public static final Layout FORGE = Layout.of(
        ".........",
        "..AAA.B..",
        ".........",
        "<...C....");

    /** Three choices. A hopper screen: five slots in a line, right in the middle. For two or three quick choices. {@code A, B, C} the choices, a gap between them. */
    public static final Layout SIZE = Layout.of(
        "A.B.C");

    /** Nine choices. A dispenser screen: three by three, with a centered title. For a code, a compass or a set of emotes. {@code A to I} the choices. The light item prints 1 to 9. */
    public static final Layout CODE = Layout.of(
        "ABC",
        "DEF",
        "GHI");

    // ---- Progress in a tooltip ----

    /** The two runs of a bar: what is filled and what is left. Color the first one and print the number after them. */
    public record Progress(String filled, String empty) {}

    /** An amount as twenty pipes, rounded down, so it is only full when everything is done. */
    public static Progress progress(double done, double total) {
        int filled = total <= 0 ? 0 : (int) Math.clamp(Math.floor(done / total * 20), 0, 20);
        return new Progress("|".repeat(filled), "|".repeat(20 - filled));
    }

    /** Levels or steps as one square each, for 10 at most. */
    public static Progress steps(int done, int total) {
        int filled = Math.clamp(done, 0, total);
        return new Progress("\u25a0".repeat(filled), "\u25a0".repeat(total - filled));
    }

    // ---- Spacing ----

    /** The columns for a row of so many things, from 0: centered, with a slot between them when they fit. */
    public static List<Integer> centered(int count) {
        return switch (count) {
            case 1 -> List.of(4);
            case 2 -> List.of(3, 5);
            case 3 -> List.of(2, 4, 6);
            case 4 -> List.of(1, 3, 5, 7);
            case 5 -> List.of(2, 3, 4, 5, 6);
            case 6 -> List.of(1, 2, 3, 5, 6, 7);
            case 7 -> List.of(1, 2, 3, 4, 5, 6, 7);
            default -> throw new IllegalArgumentException("A row holds 1 to 7 things, not " + count);
        };
    }

    // ---- Titles ----

    /** GUI pixels from the start of a title to the right edge of the last slot. */
    private static final int TITLE_WIDTH = 161;

    /** A title with two ends: left, then plain spaces, then bold spaces, then right. Send all of it as plain text. */
    public record Title(String left, int plain, int bold, String right) {}

    /**
     * Lines up {@code right} with the last slot. A plain space is 4 pixels wide and a bold one 5, so every gap can be made.
     * A left end that is too long is cut with an ellipsis. For a chest screen: a dispenser screen centers its title.
     */
    public static Title title(String left, String right) {
        if (right.isEmpty()) return new Title(left, 0, 0, "");
        String start = left;
        for (int keep = left.length(); keep >= 0; keep--) {
            if (keep < left.length()) {
                if (keep > 0 && Character.isHighSurrogate(left.charAt(keep - 1))) continue;
                start = left.substring(0, keep).stripTrailing() + "\u2026";
            }
            int gap = TITLE_WIDTH - width(start) - width(right);
            int bold = Math.floorMod(gap, 4);
            int plain = (gap - 5 * bold) / 4;
            if (gap >= 5 * bold + 4) return new Title(start, plain, bold, right);
        }
        return new Title(right, 0, 0, "");
    }

    /** The width of a line in GUI pixels, in the game's own font. */
    public static int width(String line) {
        return line.codePoints().map(MatopyllyMenus::width).sum();
    }

    private static int width(int c) {
        Integer known = c < 0x10000 ? WIDTHS.get((char) c) : null;
        if (known != null) return known;
        boolean wide = c >= 0x2E80 && c < 0xA4D0 || c >= 0xAC00 && c < 0xD7A4 || c >= 0xF900 && c < 0xFB00 || c >= 0xFF00 && c < 0xFF61;
        return wide ? 9 : 6;
    }

    private static final Map<Character, Integer> WIDTHS = new HashMap<>();

    private static void widths(int width, String characters) {
        for (char c : characters.toCharArray()) WIDTHS.put(c, width);
    }

    static {
        widths(0, "\u200c");
        widths(2, "!',.:;i|\u00a1\u00a6\u00b7\u0131\u01c0\u01c3\u02bb\u02cc\u02d9\u037e\u0387\u0456\u1ecb\u204f\u2071\u23fd");
        widths(3, "`l\u00b4\u00ec\u00ed\u012f\u013a\u013c\u0269\u026d\u0327\u03af\u03b9\u0559\u055a\u055b\u055d\u056c\u1e37\u1f31\u1f77\u2018\u2019\u201a\u2022\u2032\u2035\u207d\u207e\u208d\u208e");
        widths(4, " \"()*I[]t{}\u00a8\u00ad\u00b9\u00cc\u00cd\u00ce\u00cf\u00ee\u00ef\u012a\u012b\u012e\u0130\u013e\u0140\u0163\u0167\u017f\u0196\u0197\u019a\u01ab\u01ad\u01c1\u01cf\u01d0\u021b\u0234\u0268");
        widths(4, "\u026a\u0287\u0288\u0399\u03aa\u03ca\u0406\u0407\u0457\u04c0\u055c\u055e\u10fb\u10fc\u1e2e\u1e2f\u1e39\u1e3b\u1e3d\u1e6b\u1e6d\u1e6f\u1e71\u1e97\u1e9b\u1ec8\u1ec9\u1eca\u1f30\u1f76\u1fd1\u1fd2\u1fd3\u1fd9\u2010\u2011\u2039\u203a\u203c\u204e");
        widths(4, "\u2051\u2052\u207a\u207b\u207c\u2081\u208a\u208b\u208c\u2225\u22c6\u23f4\u23f5\u23f8\u25d8\u25e6\u2640\u2669\u266d\u266e");
        widths(5, "<>fk\u00aa\u00b0\u00b2\u00b3\u00ba\u0128\u0129\u012c\u012d\u0133\u0137\u0138\u0142\u0165\u0199\u01e9\u020a\u020b\u0236\u025f\u026c\u029e\u03ba\u0433\u043a\u0453\u045c\u0495\u04c4\u04f7\u053c\u0552\u0567\u0582\u10ef\u1e1f");
        widths(5, "\u1e2c\u1e2d\u1e31\u1e33\u1e35\u1e9c\u1e9d\u1efd\u1f36\u1f37\u1fd0\u1fd6\u1fd7\u1fd8\u201c\u201d\u201e\u2033\u2036\u204a\u2070\u2074\u2075\u2076\u2077\u2078\u2079\u207f\u2080\u2082\u2083\u2084\u2085\u2086\u2087\u2088\u2089\u2201\u2321\u258c");
        widths(5, "\u25cf");
        widths(7, "@~\u00ab\u00b6\u00bb\u00d0\u0110\u0111\u0127\u0141\u0180\u0184\u0185\u0187\u0188\u0189\u0191\u0193\u019d\u01ac\u01b3\u01e4\u01e5\u023d\u0243\u0247\u0248\u0249\u024a\u024b\u024c\u024d\u0256\u0257\u0260\u0272\u0273\u027b\u0284\u0286");
        widths(7, "\u0290\u029b\u02a0\u02ae\u03c3\u03d4\u040a\u040b\u0414\u0426\u042a\u0434\u0449\u044a\u044b\u0452\u045a\u045b\u0462\u0463\u0474\u0475\u0476\u0477\u048a\u048b\u048c\u048d\u0492\u0497\u049a\u049e\u04a0\u04a2\u04a3\u04a4\u04a5\u04a8\u04a9\u04b2");
        widths(7, "\u04b3\u04b5\u04b6\u04b7\u04c5\u04c6\u04c9\u04ca\u04cd\u04ce\u04f9\u04fa\u0506\u0507\u050e\u050f\u0524\u0525\u0526\u0527\u0528\u0529\u052c\u052d\u052e\u052f\u0533\u0534\u0539\u053a\u053d\u0542\u0544\u054c\u0563\u0564\u0566\u056a\u056d\u0572");
        widths(7, "\u0574\u0576\u057e\u0584\u0587\u0588\u10f1\u1efb\u1eff\u1f05\u1f38\u1f3e\u1f3f\u1fda\u1fdb\u2013\u2034\u2037\u204b\u20a3\u20ab\u20ac\u20ad\u20ba\u20bd\u20be\u215f\u21f5\u221a\u221d\u2248\u2261\u2262\u23e9\u23ea\u23ef\u25b6\u25b7\u25c0\u25c1");
        widths(7, "\u26c4\u2714\u2718\u274c");
        widths(8, "\u00a4\u00a9\u00ae\u00bc\u00bd\u00be\u010f\u0126\u0149\u0181\u018a\u01a0\u01a1\u01a2\u01a3\u01a4\u01af\u01b0\u01b4\u01c9\u0221\u0235\u0244\u024e\u024f\u025a\u025d\u0277\u0289\u02a7\u02aa\u02ab\u02af\u0386\u0388\u0389\u038c\u038e\u038f\u03c9");
        widths(8, "\u03ce\u0402\u0409\u0416\u0424\u0428\u042b\u042e\u044e\u0459\u04b4\u04bc\u04bd\u04be\u04bf\u04c1\u04dc\u04f8\u0504\u0505\u057f\u0583\u10da\u1eda\u1edb\u1edc\u1edd\u1ede\u1edf\u1ee0\u1ee1\u1ee2\u1ee3\u1ee8\u1ee9\u1eea\u1eeb\u1eec\u1eed\u1eee");
        widths(8, "\u1eef\u1ef0\u1ef1\u1efa\u1f3b\u1f3d\u1f60\u1f61\u1f62\u1f63\u1f64\u1f65\u1f66\u1f67\u1f7c\u1f7d\u1fa0\u1fa1\u1fa2\u1fa3\u1fa4\u1fa5\u1fa6\u1fa7\u1ff2\u1ff3\u1ff4\u1ff6\u1ff7\u2026\u2030\u203b\u2042\u2048\u2049\u20a6\u20a9\u20aa\u20b1\u20b3");
        widths(8, "\u20b4\u20b7\u20bb\u2117\u2159\u215a\u2190\u2192\u21c4\u2200\u2205\u221b\u221c\u221e\u2254\u2300\u2302\u2318\u231a\u231b\u2320\u23ed\u23ee\u23f3\u23fb\u23fc\u2551\u2556\u2557\u255c\u255d\u2562\u2563\u2591\u25ce\u2602\u2603\u2604\u2605\u2606");
        widths(8, "\u2608\u2614\u2620\u263b\u266b\u266c\u2680\u2681\u2682\u2683\u2684\u2685\u2690\u2691\u2693\u2694\u2697\u26e8\u2702\u2709\u270e\u2744\u2764\u29c8\u2b50\u2b58\u2bea\u2beb");
        widths(9, "\u0195\u01f6\u02a6\u02a8\u0429\u0496\u04a6\u04a7\u0502\u0503\u0508\u0509\u050a\u050b\u0514\u0515\u0516\u0517\u0520\u0521\u0522\u0523\u1f08\u1f09\u1f0e\u1f0f\u1f18\u1f19\u1f28\u1f29\u1f2e\u1f2f\u1f3a\u1f3c\u1f48\u1f49\u1f59\u1f5f\u1f68\u1f69");
        widths(9, "\u1f6e\u1f88\u1f89\u1f8e\u1f8f\u1f98\u1f99\u1f9e\u1f9f\u1fa8\u1fa9\u1fae\u1fba\u1fbb\u1fc8\u1fc9\u1fca\u1fcb\u1fea\u1feb\u1fec\u1ff8\u1ff9\u1ffa\u1ffb\u2014\u2031\u2057\u2122\u2150\u2151\u2153\u2154\u2155\u2156\u2157\u215b\u215c\u215d\u215e");
        widths(9, "\u2189\u2194\u21cf\u21d2\u21d4\u2500\u250c\u2514\u251c\u252c\u2534\u253c\u2550\u2552\u2553\u2554\u2558\u2559\u255a\u255e\u255f\u2560\u2564\u2565\u2566\u2567\u2568\u2569\u256a\u256b\u256c\u2580\u2584\u2588\u2590\u2592\u2593\u2600\u2601\u263d");
        widths(9, "\u26c8\u26cf");
        widths(10, "\u00c6\u00e6\u0152\u0153\u01c4\u01c5\u01c6\u01c7\u01c8\u01ca\u01cb\u01cc\u01e2\u01e3\u01f1\u01f2\u01f3\u01fc\u01fd\u0238\u0239\u0276\u02a3\u02a4\u02a5\u02a9\u03d3\u04d4\u04d5\u0518\u0519\u052a\u052b\u1f0a\u1f0b\u1f0c\u1f0d\u1f1a\u1f1b\u1f1c");
        widths(10, "\u1f1d\u1f2a\u1f2b\u1f2c\u1f2d\u1f39\u1f4a\u1f4b\u1f4c\u1f4d\u1f5b\u1f5d\u1f6a\u1f6b\u1f6c\u1f6d\u1f6f\u1f8a\u1f8b\u1f8c\u1f8d\u1f9a\u1f9b\u1f9c\u1f9d\u1faa\u1fab\u1fac\u1fad\u1faf\u2047\u20a7\u20a8\u20af\u2116\u2139\u2152\u2158\u2460\u2461");
        widths(10, "\u2462\u2463\u2464\u2465\u2466\u2467\u2468\u2469\u246a\u246b\u246c\u246d\u246e\u246f\u2470\u2471\u2472\u2473\u24b6\u24b7\u24b8\u24b9\u24ba\u24bb\u24bc\u24bd\u24be\u24bf\u24c0\u24c1\u24c2\u24c3\u24c4\u24c5\u24c6\u24c7\u24c8\u24c9\u24ca\u24cb");
        widths(10, "\u24cc\u24cd\u24ce\u24cf\u24d0\u24d1\u24d2\u24d3\u24d4\u24d5\u24d6\u24d7\u24d8\u24d9\u24da\u24db\u24dc\u24dd\u24de\u24df\u24e0\u24e1\u24e2\u24e3\u24e4\u24e5\u24e6\u24e7\u24e8\u24e9\u24ea\u2610\u2611\u2612\u261c\u261e\u262e\u262f\u26a0");
    }
}
