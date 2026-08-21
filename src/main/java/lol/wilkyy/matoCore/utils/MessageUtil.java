package lol.wilkyy.matoCore.utils;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;

public class MessageUtil {
    public static void Message(Player player, String message) {
        player.sendMessage(MiniMessage.miniMessage().deserialize("<gradient:#DE5EA3:#F2C6DE><b>Matoja</b></gradient> <dark_gray>» <reset>" + message));
    }
}
