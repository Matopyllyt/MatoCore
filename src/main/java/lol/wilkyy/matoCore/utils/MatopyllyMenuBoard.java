// Matopylly Design Language 6.0.0: fills a layout with things, page dots, sections and charts.
// It needs MatopyllyMenus.java and MatopyllyCues.java, and no library. Change the package to your own.
// Use it through MatopyllyMenu (Paper) or MatopyllyServerMenu (Fabric server).
package lol.wilkyy.matoCore.utils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lol.wilkyy.matoCore.utils.MatopyllyCues.Cue;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Dot;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.Layout;
import lol.wilkyy.matoCore.utils.MatopyllyMenus.State;

/** What is in one open menu. {@code I} is the platform's item stack and {@code P} its player. */
public abstract class MatopyllyMenuBoard<I, P> {
    public enum Click { LEFT, RIGHT, SHIFT }

    /** One thing in a menu: what it looks like, its state, and what a click does. */
    public final class Thing {
        private final I icon;
        private final Map<Click, Consumer<P>> clicks = new HashMap<>();
        private State state;
        private Cue cue;
        private boolean ownCue;
        private boolean slow;

        private Thing(I icon) {
            this.icon = icon;
        }

        /**
         * What the thing is doing. {@code CHOSEN} makes it glint: use it for a choice and for a setting that is on.
         * {@code LOCKED} and {@code NO} give a thing without a click their cue. The tooltip has to say it in words.
         */
        public Thing state(State state) {
            this.state = state;
            return this;
        }

        /** Another cue than the plain click. */
        public Thing cue(Cue cue) {
            this.cue = cue;
            this.ownCue = true;
            return this;
        }

        /** No cue on the click, because the action plays the one of its result, such as {@code bought}. */
        public Thing silent() {
            return cue(null);
        }

        /** A shortcut for a shift-click. Without one, a shift-click does the same as a click. */
        public Thing shift(Consumer<P> action) {
            clicks.put(Click.SHIFT, action);
            return this;
        }

        /** A shortcut for a right click. Bedrock players don't have one, so give the action its own slot too. */
        public Thing right(Consumer<P> action) {
            clicks.put(Click.RIGHT, action);
            return this;
        }

        /** Ignores a second click within half a second. For anything that costs something. */
        public Thing slow() {
            this.slow = true;
            return this;
        }
    }

    private final class Paged {
        private final List<Integer> slots;
        private final List<Thing> things;
        private final Thing empty;

        private Paged(List<Integer> slots, List<Thing> things, Thing empty) {
            this.slots = slots;
            this.things = things;
            this.empty = empty;
        }
    }

    private final Layout layout;
    private final Map<Integer, Thing> things = new HashMap<>();
    private final Map<Character, Paged> lists = new LinkedHashMap<>();
    private int page = 1;
    private long slowUntil;

    protected MatopyllyMenuBoard(Layout layout) {
        this.layout = layout;
    }

    public final Layout layout() {
        return layout;
    }

    // ---- Making things ----

    /** A thing to look at. */
    public final Thing show(I icon) {
        return new Thing(icon);
    }

    /** A thing to click. */
    public final Thing button(I icon, Consumer<P> action) {
        Thing thing = new Thing(icon);
        thing.clicks.put(Click.LEFT, action);
        return thing;
    }

    // ---- Placing things ----

    /** Fills the slots of one mark in reading order. Slots without a thing are left empty. */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public final void put(char mark, Thing... all) {
        put(mark, Arrays.asList(all));
    }

    /** Fills the slots of one mark in reading order. Slots without a thing are left empty. */
    public final void put(char mark, List<Thing> all) {
        List<Integer> slots = layout.slots(mark);
        if (slots.isEmpty()) throw new IllegalArgumentException("The layout has no " + mark);
        for (int i = 0; i < slots.size(); i++) set(slots.get(i), i < all.size() ? all.get(i) : null);
    }

    /** One thing for each mark, in the order of the marks: {@code put("ABCD", modes)}. */
    public final void put(String marks, List<Thing> all) {
        for (int i = 0; i < marks.length(); i++) {
            if (i < all.size()) put(marks.charAt(i), all.get(i));
            else put(marks.charAt(i));
        }
    }

    /** A list that may need more than one page. Lists in the same menu turn their pages together. */
    public final void list(char mark, List<Thing> all) {
        list(mark, all, null);
    }

    /** A list that may need more than one page. {@code empty} stands in the middle when there is nothing in it. */
    public final void list(char mark, List<Thing> all, Thing empty) {
        List<Integer> slots = layout.slots(mark);
        if (slots.isEmpty()) throw new IllegalArgumentException("The layout has no " + mark);
        lists.put(mark, new Paged(slots, List.copyOf(all), empty));
        drawPage();
    }

    /** The sections down the left side. The open one glints, counted from 0. */
    public final void sections(int open, List<Thing> all) {
        for (int i = 0; i < all.size(); i++) {
            Thing section = all.get(i);
            if (!section.ownCue) section.cue(MatopyllyCues.TAB_SWITCH);
            if (i == open) section.state = State.CHOSEN;
            else if (section.state == State.CHOSEN) section.state = null;
        }
        put('S', all);
    }

    /** One column of a chart, from the left and from 0, filled from the bottom up to a height. */
    public final void bar(int column, int height, Thing thing) {
        List<Integer> bar = layout.bars('|').get(column);
        for (int i = 0; i < bar.size(); i++) set(bar.get(i), i < height ? thing : null);
    }

    /** One column of a chart, from the left and from 0, with a thing in each slot from the top down. */
    public final void column(int column, List<Thing> all) {
        List<Integer> bar = layout.bars('|').get(column).reversed();
        for (int i = 0; i < bar.size(); i++) set(bar.get(i), i < all.size() ? all.get(i) : null);
    }

    // ---- Pages ----

    public final int page() {
        return page;
    }

    public final int pages() {
        int pages = 1;
        for (Paged list : lists.values()) pages = Math.max(pages, Math.ceilDiv(list.things.size(), list.slots.size()));
        return pages;
    }

    /** Opens a page, from 1. */
    public final void page(int page) {
        this.page = page;
        drawPage();
    }

    private void drawPage() {
        int pages = pages();
        page = Math.clamp(page, 1, pages);
        for (Paged list : lists.values()) {
            int size = list.slots.size();
            for (int i = 0; i < size; i++) {
                int at = (page - 1) * size + i;
                set(list.slots.get(i), at < list.things.size() ? list.things.get(at) : null);
            }
            if (list.things.isEmpty() && list.empty != null) set(list.slots.get(size / 2), list.empty);
        }
        for (int slot : layout.slots('-')) set(slot, null);
        for (Dot dot : layout.dots(page, pages)) {
            I icon = dotIcon(dot.page(), pages, dot.page() == page);
            set(dot.slot(), dot.page() == page ? show(icon) : button(icon, player -> page(dot.page()))
                .cue(dot.page() > page ? MatopyllyCues.PAGE_NEXT : MatopyllyCues.PAGE_BACK));
        }
    }

    // ---- For the platform ----

    /** Puts an item in a slot of the open screen, or empties it when {@code icon} is null. */
    protected abstract void draw(int slot, I icon);

    /** A copy of an icon that glints. */
    protected abstract I glinting(I icon);

    /** The item of a page dot. */
    protected abstract I dotIcon(int page, int pages, boolean open);

    /** Plays a cue to the player. */
    protected abstract void play(P player, Cue cue);

    /** Plays the click's cue and returns what to do next, or null for nothing. */
    protected final Consumer<P> click(P player, int slot, Click click) {
        Thing thing = things.get(slot);
        if (thing == null) return null;
        Consumer<P> action = thing.clicks.getOrDefault(click, thing.clicks.get(Click.LEFT));
        if (action != null && thing.slow) {
            long now = System.currentTimeMillis();
            if (now < slowUntil) return null;
            slowUntil = now + 500;
        }
        Cue cue = thing.cue;
        if (!thing.ownCue) {
            if (action != null) cue = MatopyllyCues.CLICK;
            else if (thing.state == State.LOCKED) cue = MatopyllyCues.LOCKED;
            else if (thing.state == State.NO) cue = MatopyllyCues.DENIED;
        }
        if (cue != null) play(player, cue);
        return action;
    }

    private void set(int slot, Thing thing) {
        if (thing == null) things.remove(slot);
        else things.put(slot, thing);
        draw(slot, thing == null ? null : thing.state == State.CHOSEN ? glinting(thing.icon) : thing.icon);
    }
}
