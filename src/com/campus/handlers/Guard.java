package com.campus.handlers;

import com.campus.util.HttpUtil;
import com.campus.util.SessionStore;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;

/** Small helper so every handler doesn't repeat the same auth-check boilerplate. */
public class Guard {

    /** Returns the session if a valid token was supplied, otherwise writes a 401 and returns null. */
    public static SessionStore.Session requireAuth(HttpExchange exchange) throws IOException {
        SessionStore.Session s = SessionStore.get(HttpUtil.authToken(exchange));
        if (s == null) {
            HttpUtil.error(exchange, 401, "Please log in to continue");
            return null;
        }
        return s;
    }

    /** Returns the session if the token is valid AND the role matches, otherwise writes 401/403 and returns null. */
    public static SessionStore.Session requireRole(HttpExchange exchange, String... roles) throws IOException {
        SessionStore.Session s = requireAuth(exchange);
        if (s == null) return null;
        for (String r : roles) {
            if (r.equals(s.role)) return s;
        }
        HttpUtil.error(exchange, 403, "You don't have permission to do that");
        return null;
    }
}
