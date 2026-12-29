package lol.wilkyy.matoCore.utils;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Asks yes or no, or for a line of text, over the menu that is open. After it the player is back in the menu. The texts
 * are "key", "key-text" (or "key-label" above the text box) and "key-yes".
 */
public final class Ask {

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(15)).build();
    private static final int BUTTON = 150;
    private static final int WIDE = 300;

    private Ask() {
    }

    public static void yes(Player player, String key, Consumer<Player> yes, TagResolver... values) {
        show(player, key, List.of(DialogBody.plainMessage(Msg.get(key + "-text", values))), List.of(),
                (answer, audience) -> answered(audience, yes));
    }

    /** "text" gets what was typed, never empty. */
    public static void text(Player player, String key, int most, Consumer<String> text, TagResolver... values) {
        DialogInput input = DialogInput.text("text", Msg.get(key + "-label", values)).maxLength(most).width(WIDE).build();
        show(player, key, List.of(), List.of(input), (answer, audience) -> {
            String typed = answer.getText("text");
            if (typed == null || typed.isBlank()) {
                Msg.cue(audience, MatopyllyCues.CANCEL);
            } else {
                answered(audience, clicker -> text.accept(typed.strip()));
            }
        });
    }

    private static void answered(Audience audience, Consumer<Player> then) {
        if (audience instanceof Player player) {
            Msg.cue(player, MatopyllyCues.CONFIRM);
            then.accept(player);
        }
    }

    private static void show(Player player, String key, List<DialogBody> body, List<DialogInput> inputs, DialogActionCallback yes) {
        DialogBase base = DialogBase.builder(Msg.get(key)).body(body).inputs(inputs).build();
        DialogType type = DialogType.confirmation(button(Msg.get(key + "-yes"), yes),
                button(Msg.get("ask-no"), (answer, audience) -> Msg.cue(audience, MatopyllyCues.CANCEL)));
        player.showDialog(Dialog.create(dialog -> dialog.empty().base(base).type(type)));
        Msg.cue(player, MatopyllyCues.ASK);
    }

    private static ActionButton button(Component label, DialogActionCallback action) {
        return ActionButton.builder(label).width(BUTTON).action(DialogAction.customClick(action, ONCE)).build();
    }
}
