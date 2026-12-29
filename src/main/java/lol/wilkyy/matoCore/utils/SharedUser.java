package lol.wilkyy.matoCore.utils;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;

import java.util.concurrent.CompletableFuture;

/** Saves to the database that all servers share. Only touch this class when LuckPerms is there. */
public final class SharedUser {

    private SharedUser() {
    }

    /**
     * Saves the player and then tells the other servers and the proxy to read them again. Without that, they would
     * go on with their old copy until the player's next join.
     */
    public static CompletableFuture<Void> save(User user) {
        LuckPerms luckPerms = LuckPermsProvider.get();
        return luckPerms.getUserManager().saveUser(user).thenRun(() ->
                luckPerms.getMessagingService().ifPresent(service -> service.pushUserUpdate(user)));
    }
}
