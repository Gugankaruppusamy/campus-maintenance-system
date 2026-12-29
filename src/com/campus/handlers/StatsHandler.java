package com.campus.handlers;

import com.campus.dao.ComplaintDAO;
import com.campus.dao.UserDAO;
import com.campus.util.HttpUtil;
import com.campus.util.SessionStore;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

public class StatsHandler implements HttpHandler {

    private final ComplaintDAO complaintDAO = new ComplaintDAO();
    private final UserDAO userDAO = new UserDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!exchange.getRequestMethod().equals("GET")) { HttpUtil.error(exchange, 405, "Method not allowed"); return; }
            SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
            if (s == null) return;
            Map<String, Object> stats = complaintDAO.getStats();
            stats.put("totalStudents", userDAO.countByRole("STUDENT"));
            stats.put("totalStaff", userDAO.countByRole("STAFF"));
            HttpUtil.ok(exchange, stats);
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.error(exchange, 500, "Server error: " + e.getMessage());
        }
    }
}
