package lol.wilkyy.matoCore.commands;

import io.papermc.paper.command.brigadier.Commands;
import lol.wilkyy.matoCore.settings.Settings;
import org.bukkit.entity.Player;

import java.util.List;

/** /settings: the player's own settings. */
public final class SettingsCommand {

    private SettingsCommand() {
    }

    public static void register(Commands registrar, Settings settings) {
        registrar.register(Commands.literal("settings")
                .requires(CommandUtil.permission("settings"))
                .executes(ctx -> {
                    Player player = CommandUtil.self(ctx);
                    if (player == null) {
                        return 0;
                    }
                    settings.open(player);
                    return 1;
                })
                .build(), "Muuta asetuksia", List.of("asetukset", "options"));
    }
}
