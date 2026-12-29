package com.campus.handlers;

import com.campus.dao.AnnouncementDAO;
import com.campus.util.HttpUtil;
import com.campus.util.SessionStore;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;

public class AnnouncementHandler implements HttpHandler {

    private final AnnouncementDAO dao = new AnnouncementDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            if (method.equals("GET")) {
                SessionStore.Session s = Guard.requireAuth(exchange);
                if (s == null) return;
                HttpUtil.ok(exchange, dao.listRecent(20));
            } else if (method.equals("POST")) {
                SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
                if (s == null) return;
                JsonObject body = HttpUtil.readJson(exchange);
                String title = AuthHandler.str(body, "title");
                String message = AuthHandler.str(body, "message");
                if (title.isEmpty() || message.isEmpty()) {
                    HttpUtil.error(exchange, 400, "Title and message are required");
                    return;
                }
                dao.create(title, message, s.userId);
                HttpUtil.ok(exchange, dao.listRecent(20));
            } else {
                HttpUtil.error(exchange, 405, "Method not allowed");
            }
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.error(exchange, 500, "Server error: " + e.getMessage());
        }
    }
}
