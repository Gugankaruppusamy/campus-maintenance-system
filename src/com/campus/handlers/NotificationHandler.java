package com.campus.handlers;

import com.campus.dao.NotificationDAO;
import com.campus.util.HttpUtil;
import com.campus.util.SessionStore;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class NotificationHandler implements HttpHandler {

    private final NotificationDAO dao = new NotificationDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            SessionStore.Session s = Guard.requireAuth(exchange);
            if (s == null) return;

            String path = exchange.getRequestURI().getPath();
            String[] parts = path.split("/"); // ["", "api", "notifications", <id>?, "read"?]
            String method = exchange.getRequestMethod();

            if (parts.length == 3 && method.equals("GET")) {
                Map<String, Object> data = new HashMap<>();
                data.put("notifications", dao.listForUser(s.userId, 30));
                data.put("unreadCount", dao.countUnread(s.userId));
                HttpUtil.ok(exchange, data);
                return;
            }
            if (parts.length == 4 && parts[3].equals("read-all") && method.equals("POST")) {
                dao.markAllRead(s.userId);
                HttpUtil.ok(exchange, "all marked read");
                return;
            }
            if (parts.length == 5 && parts[4].equals("read") && method.equals("POST")) {
                int id = Integer.parseInt(parts[3]);
                dao.markRead(id, s.userId);
                HttpUtil.ok(exchange, "marked read");
                return;
            }
            HttpUtil.error(exchange, 404, "Unknown route");
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.error(exchange, 500, "Server error: " + e.getMessage());
        }
    }
}
