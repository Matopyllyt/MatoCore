package lol.wilkyy.matoCore;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import lol.wilkyy.matoCore.commands.GamemodeCommands;
import lol.wilkyy.matoCore.commands.GiveCommand;
import lol.wilkyy.matoCore.commands.SpeedCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class MatoCore extends JavaPlugin {

    @Override
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            SpeedCommand.register(event.registrar());

            GamemodeCommands.register(event.registrar());

            GiveCommand.register(event.registrar());
        });
    }

    @Override
    public void onDisable() {
    }
}
