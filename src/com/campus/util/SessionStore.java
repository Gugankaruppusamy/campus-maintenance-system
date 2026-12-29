package com.campus.util;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Minimal in-memory session store. Tokens live only as long as the JVM runs
 * (fine for a coursework/demo project). Swap for a DB-backed or Redis store
 * if you need sessions to survive a restart.
 */
public class SessionStore {

    public static class Session {
        public final int userId;
        public final String role;
        public final String name;

        public Session(int userId, String role, String name) {
            this.userId = userId;
            this.role = role;
            this.name = name;
        }
    }

    private static final Map<String, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();

    public static String createSession(int userId, String role, String name) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        SESSIONS.put(token, new Session(userId, role, name));
        return token;
    }

    public static Session get(String token) {
        if (token == null) return null;
        return SESSIONS.get(token);
    }

    public static void invalidate(String token) {
        if (token != null) SESSIONS.remove(token);
    }
}
