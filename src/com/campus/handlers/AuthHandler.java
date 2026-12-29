package com.campus.handlers;

import com.campus.dao.UserDAO;
import com.campus.model.User;
import com.campus.util.HttpUtil;
import com.campus.util.PasswordUtil;
import com.campus.util.SessionStore;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class AuthHandler implements HttpHandler {

    public enum Action { REGISTER, LOGIN, LOGOUT, ME }

    private final Action action;
    private final UserDAO userDAO = new UserDAO();

    public AuthHandler(Action action) {
        this.action = action;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            switch (action) {
                case REGISTER: handleRegister(exchange); break;
                case LOGIN: handleLogin(exchange); break;
                case LOGOUT: handleLogout(exchange); break;
                case ME:
                    if (method.equals("GET")) handleGetMe(exchange);
                    else if (method.equals("PUT")) handleUpdateMe(exchange);
                    else HttpUtil.error(exchange, 405, "Method not allowed");
                    break;
            }
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.error(exchange, 500, "Server error: " + e.getMessage());
        }
    }

    private void handleRegister(HttpExchange exchange) throws Exception {
        if (!exchange.getRequestMethod().equals("POST")) { HttpUtil.error(exchange, 405, "Use POST"); return; }
        JsonObject body = HttpUtil.readJson(exchange);
        String name = str(body, "name");
        String email = str(body, "email");
        String password = str(body, "password");
        String phone = str(body, "phone");
        if (name.isEmpty() || email.isEmpty() || password.length() < 6) {
            HttpUtil.error(exchange, 400, "Name, email and a password of at least 6 characters are required");
            return;
        }
        if (!email.toLowerCase().matches("^[^\\s@]+@gmail\\.com$")) {
            HttpUtil.error(exchange, 400, "Please register with a Gmail address (e.g. you@gmail.com) — that's where we'll email you when your complaint is resolved");
            return;
        }
        if (phone.isEmpty() || !com.campus.util.PhoneUtil.isPlausible(phone)) {
            HttpUtil.error(exchange, 400, "A valid phone number is required so we can text you when your complaint is resolved");
            return;
        }
        if (userDAO.findByEmail(email) != null) {
            HttpUtil.error(exchange, 409, "An account with that email already exists");
            return;
        }
        User u = new User();
        u.name = name;
        u.email = email;
        u.passwordSalt = PasswordUtil.generateSalt();
        u.passwordHash = PasswordUtil.hash(password, u.passwordSalt);
        u.role = "STUDENT";
        u.rollNo = str(body, "rollNo");
        u.department = str(body, "department");
        u.roomNo = str(body, "roomNo");
        u.phone = phone;
        u.status = "ACTIVE";
        int id = userDAO.create(u);
        String token = SessionStore.createSession(id, "STUDENT", name);
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", userDAO.findById(id));
        HttpUtil.ok(exchange, data);
    }

    private void handleLogin(HttpExchange exchange) throws Exception {
        if (!exchange.getRequestMethod().equals("POST")) { HttpUtil.error(exchange, 405, "Use POST"); return; }
        JsonObject body = HttpUtil.readJson(exchange);
        String email = str(body, "email");
        String password = str(body, "password");
        User u = userDAO.findByEmail(email);
        if (u == null || !PasswordUtil.verify(password, u.passwordSalt, u.passwordHash)) {
            HttpUtil.error(exchange, 401, "Invalid email or password");
            return;
        }
        if ("BLOCKED".equals(u.status)) {
            HttpUtil.error(exchange, 403, "This account has been blocked. Contact the admin office.");
            return;
        }
        String token = SessionStore.createSession(u.userId, u.role, u.name);
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", u);
        HttpUtil.ok(exchange, data);
    }

    private void handleLogout(HttpExchange exchange) throws Exception {
        SessionStore.invalidate(HttpUtil.authToken(exchange));
        HttpUtil.ok(exchange, "logged out");
    }

    private void handleGetMe(HttpExchange exchange) throws Exception {
        SessionStore.Session s = Guard.requireAuth(exchange);
        if (s == null) return;
        HttpUtil.ok(exchange, userDAO.findById(s.userId));
    }

    private void handleUpdateMe(HttpExchange exchange) throws Exception {
        SessionStore.Session s = Guard.requireAuth(exchange);
        if (s == null) return;
        JsonObject body = HttpUtil.readJson(exchange);
        userDAO.updateProfile(s.userId, str(body, "name"), str(body, "phone"), str(body, "department"), str(body, "roomNo"));
        HttpUtil.ok(exchange, userDAO.findById(s.userId));
    }

    static String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString().trim() : "";
    }
}
