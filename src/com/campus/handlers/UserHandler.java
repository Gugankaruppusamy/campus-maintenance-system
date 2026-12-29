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
import java.util.List;
import java.util.Map;

public class UserHandler implements HttpHandler {

    private final UserDAO userDAO = new UserDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String[] parts = path.split("/"); // ["", "api", "users", <id>?]
            String method = exchange.getRequestMethod();

            if (parts.length == 3) {
                if (method.equals("GET")) listUsers(exchange);
                else if (method.equals("POST")) createUser(exchange);
                else HttpUtil.error(exchange, 405, "Method not allowed");
                return;
            }
            if (parts.length == 4) {
                int id = Integer.parseInt(parts[3]);
                if (method.equals("PUT")) updateUser(exchange, id);
                else if (method.equals("DELETE")) deleteUser(exchange, id);
                else HttpUtil.error(exchange, 405, "Method not allowed");
                return;
            }
            HttpUtil.error(exchange, 404, "Unknown route");
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.error(exchange, 500, "Server error: " + e.getMessage());
        }
    }

    private void listUsers(HttpExchange exchange) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
        if (s == null) return;
        Map<String, String> q = HttpUtil.queryParams(exchange);
        String role = q.get("role");
        List<User> users = (role == null || role.isEmpty()) ? userDAO.listAll() : userDAO.listByRole(role.toUpperCase());
        HttpUtil.ok(exchange, users);
    }

    /** Admin creates STAFF or ADMIN accounts (students self-register via /api/register). */
    private void createUser(HttpExchange exchange) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
        if (s == null) return;
        JsonObject body = HttpUtil.readJson(exchange);
        String name = AuthHandler.str(body, "name");
        String email = AuthHandler.str(body, "email");
        String password = AuthHandler.str(body, "password");
        String role = AuthHandler.str(body, "role").toUpperCase();
        String phone = AuthHandler.str(body, "phone");
        if (name.isEmpty() || email.isEmpty() || password.length() < 6 || !(role.equals("STAFF") || role.equals("ADMIN"))) {
            HttpUtil.error(exchange, 400, "Name, email, password (6+ chars) and role STAFF or ADMIN are required");
            return;
        }
        // Staff get SMS alerts when a complaint is assigned to them, so a usable number is required.
        if (role.equals("STAFF") && (phone.isEmpty() || !com.campus.util.PhoneUtil.isPlausible(phone))) {
            HttpUtil.error(exchange, 400, "A valid phone number is required for staff \u2014 it's used to text them when a complaint is assigned");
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
        u.role = role;
        u.department = AuthHandler.str(body, "department");
        u.phone = phone;
        u.status = "ACTIVE";
        int id = userDAO.create(u);
        HttpUtil.ok(exchange, userDAO.findById(id));
    }

    private void updateUser(HttpExchange exchange, int id) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
        if (s == null) return;
        JsonObject body = HttpUtil.readJson(exchange);
        if (body.has("status")) {
            userDAO.updateStatus(id, AuthHandler.str(body, "status").toUpperCase());
        }
        if (body.has("name") || body.has("phone") || body.has("department") || body.has("roomNo")) {
            User existing = userDAO.findById(id);
            if (existing == null) { HttpUtil.error(exchange, 404, "User not found"); return; }
            userDAO.updateProfile(id,
                    body.has("name") ? AuthHandler.str(body, "name") : existing.name,
                    body.has("phone") ? AuthHandler.str(body, "phone") : existing.phone,
                    body.has("department") ? AuthHandler.str(body, "department") : existing.department,
                    body.has("roomNo") ? AuthHandler.str(body, "roomNo") : existing.roomNo);
        }
        if (body.has("password")) {
            String pw = AuthHandler.str(body, "password");
            if (pw.length() >= 6) {
                String salt = PasswordUtil.generateSalt();
                userDAO.resetPassword(id, PasswordUtil.hash(pw, salt), salt);
            }
        }
        HttpUtil.ok(exchange, userDAO.findById(id));
    }

    private void deleteUser(HttpExchange exchange, int id) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
        if (s == null) return;
        userDAO.delete(id);
        HttpUtil.ok(exchange, "deleted");
    }
}
