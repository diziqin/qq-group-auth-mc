package io.github.qqgroupauth;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SessionManager {
    private final Set<UUID> loggedIn = ConcurrentHashMap.newKeySet();

    public boolean isLoggedIn(UUID uuid) {
        return loggedIn.contains(uuid);
    }

    public void login(UUID uuid) {
        loggedIn.add(uuid);
    }

    public void logout(UUID uuid) {
        loggedIn.remove(uuid);
    }
}
