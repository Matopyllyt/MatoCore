package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.utils.Msg;
import org.bukkit.GameMode;

import static lol.wilkyy.matoCore.utils.Msg.p;

/** /gmc, /gms, /gma and /gmsp, each with [player]. */
public final class GamemodeCommands {

    private GamemodeCommands() {
    }

    public static void register(Commands registrar) {
        register(registrar, "gmc", GameMode.CREATIVE);
        register(registrar, "gms", GameMode.SURVIVAL);
        register(registrar, "gma", GameMode.ADVENTURE);
        register(registrar, "gmsp", GameMode.SPECTATOR);
    }

    private static void register(Commands registrar, String name, GameMode mode) {
        registrar.register(CommandUtil.selfOrOther(name, (sender, target) -> {
            target.setGameMode(mode);
            if (target.getGameMode() != mode) { // another plugin cancelled it
                Msg.send(sender, "failed");
                return 0;
            }
            Msg.sendAbout(sender, target, "gamemode-set", p("mode", displayName(mode)));
            return 1;
        }).build(), "Vaihtaa pelimuodon: " + displayName(mode));
    }

    static String displayName(GameMode mode) {
        String name = mode.name();
        return name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT);
    }
}
