package lol.wilkyy.matoCore.nametags;

import net.kyori.adventure.text.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import org.bukkit.Color;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * One line above a head, drawn as Minecraft draws a name tag: once faintly, also through walls, and once in full on top
 * of that. Of someone who sneaks only the faint one is left, and not through walls. Neither is ever in the world.
 */
final class TagLine {

    /** Blocks in one pixel of text. */
    static final float PIXEL = 0.025f;
    private static final float TEXT_HEIGHT = 9 * PIXEL;
    private static final byte HALF = (byte) 0x80;
    /** Times 64 blocks. */
    private static final float FAR = 1, SNEAKING = 0.5f, NEVER = 0;

    private final Display.TextDisplay faint;
    private final Display.TextDisplay full;
    private final float scale;
    private final boolean background;
    private boolean sneaking;
    private Component text = Component.empty();
    private float down = Float.NaN;

    TagLine(ServerLevel level, float scale, boolean background) {
        this.scale = scale;
        this.background = background;
        faint = display(level, background);
        full = display(level, false);
        bukkit(faint).setTextOpacity(HALF);
        bukkit(faint).setSeeThrough(true);
        updateRange();
    }

    private static Display.TextDisplay display(ServerLevel level, boolean background) {
        Display.TextDisplay display = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
        TextDisplay bukkit = bukkit(display);
        bukkit.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
        bukkit.setLineWidth(Integer.MAX_VALUE);
        bukkit.setDefaultBackground(background);
        if (!background) {
            bukkit.setBackgroundColor(Color.fromARGB(0));
        }
        return display;
    }

    private static TextDisplay bukkit(Display.TextDisplay display) {
        return (TextDisplay) display.getBukkitEntity();
    }

    /** {@code pixels}: how far above the name's line. */
    void setHeight(float pixels) {
        float y = pixels * PIXEL - TEXT_HEIGHT * scale;
        if (y == down) {
            return;
        }
        down = y;
        // Minecraft draws a text display one pixel to the right of the middle
        Transformation place = new Transformation(new Vector3f(-PIXEL * scale, y, 0), new Quaternionf(),
                new Vector3f(scale), new Quaternionf());
        bukkit(faint).setTransformation(place);
        bukkit(full).setTransformation(place);
    }

    void setText(Component text) {
        if (!text.equals(this.text)) {
            this.text = text;
            bukkit(faint).text(text);
            bukkit(full).text(text);
            updateRange();
        }
    }

    boolean isEmpty() {
        return text.equals(Component.empty());
    }

    void setSneaking(boolean sneaking) {
        if (sneaking == this.sneaking) {
            return;
        }
        this.sneaking = sneaking;
        bukkit(faint).setSeeThrough(!sneaking);
        updateRange();
    }

    private void updateRange() {
        boolean empty = background && isEmpty(); // Minecraft draws the background of an empty text too
        bukkit(faint).setViewRange(empty ? NEVER : sneaking ? SNEAKING : FAR);
        bukkit(full).setViewRange(empty || sneaking ? NEVER : FAR);
    }

    /** The faint one first: Minecraft draws them in this order. */
    List<Display.TextDisplay> displays() {
        return List.of(faint, full);
    }

    /** Adds what has changed since the last call. */
    void addChanges(List<Packet<? super ClientGamePacketListener>> packets) {
        for (Display.TextDisplay display : displays()) {
            List<SynchedEntityData.DataValue<?>> changes = display.getEntityData().packDirty();
            if (changes != null) {
                packets.add(new ClientboundSetEntityDataPacket(display.getId(), changes));
            }
        }
    }
}
