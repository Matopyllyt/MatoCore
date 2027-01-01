package lol.wilkyy.matoCore;

import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import lol.wilkyy.matoCore.achievements.Achievements;
import lol.wilkyy.matoCore.afk.Afk;
import lol.wilkyy.matoCore.combat.OldCombat;
import lol.wilkyy.matoCore.commands.AchievementsCommand;
import lol.wilkyy.matoCore.commands.AttributeCommands;
import lol.wilkyy.matoCore.commands.BackCommand;
import lol.wilkyy.matoCore.commands.CenterCommand;
import lol.wilkyy.matoCore.commands.ForcefieldCommand;
import lol.wilkyy.matoCore.commands.GamemodeCommands;
import lol.wilkyy.matoCore.commands.GiveCommand;
import lol.wilkyy.matoCore.commands.GlowCommand;
import lol.wilkyy.matoCore.commands.InvseeCommand;
import lol.wilkyy.matoCore.commands.LevelCommand;
import lol.wilkyy.matoCore.commands.PlayerCommands;
import lol.wilkyy.matoCore.commands.PlaytimeTopCommand;
import lol.wilkyy.matoCore.commands.SettingsCommand;
import lol.wilkyy.matoCore.commands.SpeedCommand;
import lol.wilkyy.matoCore.commands.StaffCommands;
import lol.wilkyy.matoCore.commands.TpCommand;
import lol.wilkyy.matoCore.commands.TrimCommand;
import lol.wilkyy.matoCore.commands.VanishCommand;
import lol.wilkyy.matoCore.friends.FriendMenus;
import lol.wilkyy.matoCore.glow.Glow;
import lol.wilkyy.matoCore.joins.JoinMessages;
import lol.wilkyy.matoCore.levels.Levels;
import lol.wilkyy.matoCore.nametags.NameTags;
import lol.wilkyy.matoCore.playtime.PlaytimeTop;
import lol.wilkyy.matoCore.settings.Settings;
import lol.wilkyy.matoCore.staff.GrimAlerts;
import lol.wilkyy.matoCore.trims.Trims;
import lol.wilkyy.matoCore.utils.MatopyllyMenu;
import lol.wilkyy.matoCore.utils.Msg;
import lol.wilkyy.matoCore.utils.PlainLevelOne;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class MatoCore extends JavaPlugin implements Listener {

    private Achievements achievements;
    private OldCombat oldCombat;
    private Glow glow;
    private Levels levels;
    private NameTags nameTags;
    private MatopyllyMenu.Host menus;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Msg.start(this);
        PlainLevelOne.start(this);

        BackCommand back = new BackCommand();
        InvseeCommand invsee = new InvseeCommand();
        JoinMessages joins = new JoinMessages(this);
        VanishCommand vanish = new VanishCommand(this, joins);
        ForcefieldCommand forcefield = new ForcefieldCommand(this, vanish::isVanished);
        menus = Msg.menus(); // one for the whole plugin: two would both run every click
        achievements = new Achievements(this, menus, vanish::isVanished);
        Settings settings = new Settings(this, menus);
        new FriendMenus(this, menus, settings);
        oldCombat = new OldCombat(this);
        glow = new Glow(this, settings);
        Afk afk = new Afk(this, glow::update);
        levels = new Levels(this);
        nameTags = new NameTags(this);
        PlaytimeTop playtimeTop = new PlaytimeTop(this);
        GrimAlerts.start(this);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new Placeholders(playtimeTop).register();
        }
        for (Listener listener : new Listener[]{this, menus, settings, back, invsee, joins, vanish, forcefield,
                achievements, oldCombat, glow, afk, levels, nameTags, new Trims(this, menus)}) {
            getServer().getPluginManager().registerEvents(listener, this);
        }

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands registrar = event.registrar();
            SpeedCommand.register(registrar);
            AttributeCommands.register(registrar);
            GamemodeCommands.register(registrar);
            GiveCommand.register(registrar);
            TpCommand.register(registrar);
            PlayerCommands.register(registrar);
            StaffCommands.register(registrar);
            CenterCommand.register(registrar);
            AchievementsCommand.register(registrar, achievements);
            SettingsCommand.register(registrar, settings);
            TrimCommand.register(registrar);
            GlowCommand.register(registrar, glow);
            PlaytimeTopCommand.register(registrar, playtimeTop);
            LevelCommand.register(registrar, levels);
            back.register(registrar);
            invsee.register(registrar);
            vanish.register(registrar);
            forcefield.register(registrar);
        });
    }

    @Override
    public void onDisable() {
        PlainLevelOne.stop();
        if (menus != null) {
            menus.closeAll();
        }
        if (achievements != null) {
            achievements.stop();
        }
        if (oldCombat != null) {
            oldCombat.stop();
        }
        if (glow != null) {
            glow.stop();
        }
        if (nameTags != null) {
            nameTags.stop();
        }
        if (levels != null) {
            levels.stop();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Msg.forget(event.getPlayer().getUniqueId());
    }
}
