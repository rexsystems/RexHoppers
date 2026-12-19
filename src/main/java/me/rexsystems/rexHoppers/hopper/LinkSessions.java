package me.rexsystems.rexHoppers.hopper;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Players who chose "Add link" and must now click a container. */
public final class LinkSessions {

    public record Session(UUID hopper, long expiresAt) {
    }

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public void start(UUID player, UUID hopper, long timeoutMillis) {
        sessions.put(player, new Session(hopper, System.currentTimeMillis() + timeoutMillis));
    }

    /** The live session, or null. An expired session is removed and reported as {@code expired}. */
    public Session get(UUID player) {
        return sessions.get(player);
    }

    public boolean expired(Session session) {
        return session != null && System.currentTimeMillis() > session.expiresAt();
    }

    public Session end(UUID player) {
        return sessions.remove(player);
    }

    public void clear() {
        sessions.clear();
    }
}
