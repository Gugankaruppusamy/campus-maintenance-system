package com.campus.handlers;

import com.campus.dao.ComplaintDAO;
import com.campus.dao.NotificationDAO;
import com.campus.model.Complaint;
import com.campus.util.EmailService;
import com.campus.util.SmsService;
import com.campus.util.HttpUtil;
import com.campus.util.SessionStore;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class ComplaintHandler implements HttpHandler {

    private final ComplaintDAO complaintDAO = new ComplaintDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String[] parts = path.split("/"); // ["", "api", "complaints", <id or export>, <action>]
            String method = exchange.getRequestMethod();

            if (parts.length == 3) {
                if (method.equals("GET")) listComplaints(exchange);
                else if (method.equals("POST")) createComplaint(exchange);
                else HttpUtil.error(exchange, 405, "Method not allowed");
                return;
            }
            if (parts.length == 4 && parts[3].equals("export")) {
                exportCsv(exchange);
                return;
            }
            if (parts.length == 4) {
                if (method.equals("GET")) getDetail(exchange, parseId(parts[3]));
                else HttpUtil.error(exchange, 405, "Method not allowed");
                return;
            }
            if (parts.length == 5) {
                int id = parseId(parts[3]);
                String action = parts[4];
                switch (action) {
                    case "status": updateStatus(exchange, id); return;
                    case "assign": assignStaff(exchange, id); return;
                    case "cancel": cancelComplaint(exchange, id); return;
                    case "feedback": addFeedback(exchange, id); return;
                    default: HttpUtil.error(exchange, 404, "Unknown route"); return;
                }
            }
            HttpUtil.error(exchange, 404, "Unknown route");
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.error(exchange, 500, "Server error: " + e.getMessage());
        }
    }

    private int parseId(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return -1; }
    }

    private void listComplaints(HttpExchange exchange) throws Exception {
        SessionStore.Session s = Guard.requireAuth(exchange);
        if (s == null) return;
        Map<String, String> q = HttpUtil.queryParams(exchange);
        switch (s.role) {
            case "STUDENT":
                HttpUtil.ok(exchange, complaintDAO.listForStudent(s.userId));
                break;
            case "STAFF":
                HttpUtil.ok(exchange, complaintDAO.listForStaff(s.userId));
                break;
            case "ADMIN":
                HttpUtil.ok(exchange, complaintDAO.listAll(q.get("status"), q.get("category"), q.get("priority"), q.get("search")));
                break;
            default:
                HttpUtil.error(exchange, 403, "Unknown role");
        }
    }

    private void createComplaint(HttpExchange exchange) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "STUDENT");
        if (s == null) return;
        JsonObject body = HttpUtil.readJson(exchange);
        String category = AuthHandler.str(body, "category");
        String building = AuthHandler.str(body, "locationBuilding");
        String description = AuthHandler.str(body, "description");
        if (category.isEmpty() || building.isEmpty() || description.isEmpty()) {
            HttpUtil.error(exchange, 400, "Category, building and description are required");
            return;
        }
        Complaint c = new Complaint();
        c.studentId = s.userId;
        c.category = category;
        c.locationBuilding = building;
        c.locationFloor = AuthHandler.str(body, "locationFloor");
        c.locationRoom = AuthHandler.str(body, "locationRoom");
        c.description = description;
        String priority = AuthHandler.str(body, "priority");
        c.priority = priority.isEmpty() ? "MEDIUM" : priority;
        String photoBase64 = AuthHandler.str(body, "photoBase64");
        if (!photoBase64.isEmpty()) {
            c.photoBefore = PhotoStore.save(photoBase64);
        }
        int id = complaintDAO.create(c);
        HttpUtil.ok(exchange, complaintDAO.findById(id));
    }

    private void getDetail(HttpExchange exchange, int id) throws Exception {
        SessionStore.Session s = Guard.requireAuth(exchange);
        if (s == null) return;
        Complaint c = complaintDAO.findById(id);
        if (c == null) { HttpUtil.error(exchange, 404, "Complaint not found"); return; }
        if (s.role.equals("STUDENT") && c.studentId != s.userId) { HttpUtil.error(exchange, 403, "Not your complaint"); return; }
        if (s.role.equals("STAFF") && (c.assignedStaffId == null || c.assignedStaffId != s.userId)) { HttpUtil.error(exchange, 403, "Not assigned to you"); return; }
        Map<String, Object> data = new HashMap<>();
        data.put("complaint", c);
        data.put("timeline", complaintDAO.getTimeline(id));
        HttpUtil.ok(exchange, data);
    }

    private void updateStatus(HttpExchange exchange, int id) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "STAFF", "ADMIN");
        if (s == null) return;
        Complaint c = complaintDAO.findById(id);
        if (c == null) { HttpUtil.error(exchange, 404, "Complaint not found"); return; }
        if (s.role.equals("STAFF") && (c.assignedStaffId == null || c.assignedStaffId != s.userId)) {
            HttpUtil.error(exchange, 403, "This complaint is not assigned to you");
            return;
        }
        JsonObject body = HttpUtil.readJson(exchange);
        String newStatus = AuthHandler.str(body, "status");
        String remarks = AuthHandler.str(body, "remarks");
        String photoBase64 = AuthHandler.str(body, "photoAfterBase64");
        String photoAfter = photoBase64.isEmpty() ? null : PhotoStore.save(photoBase64);
        complaintDAO.updateStatus(id, c.status, newStatus, remarks.isEmpty() ? null : remarks, photoAfter, s.userId);

        if (newStatus.equals("RESOLVED") || newStatus.equals("CANNOT_RESOLVE")) {
            String verb = newStatus.equals("RESOLVED") ? "marked as Resolved" : "marked as Cannot Resolve";
            String msg = "Your complaint " + ticketId(id) + " (" + c.category + ") has been " + verb + ".";
            notificationDAO.create(c.studentId, id, msg);

            String siteUrl = System.getProperty("app.url", "http://localhost:8080");
            String emailBody = "Hi " + c.studentName + ",\n\n" +
                    "Your complaint " + ticketId(id) + " has an update:\n\n" +
                    "  Category: " + c.category + "\n" +
                    "  Location: " + c.locationBuilding + (c.locationRoom != null && !c.locationRoom.isEmpty() ? ", Room " + c.locationRoom : "") + "\n" +
                    "  Status: " + statusLabel(newStatus) + "\n" +
                    (remarks.isEmpty() ? "" : "  Staff remarks: " + remarks + "\n") +
                    "\nView full details here: " + siteUrl + "/student.html\n\n" +
                    "This is an automated message from the Campus Maintenance Desk — please don't reply to this email.";
            EmailService.sendAsync(c.studentEmail, "Complaint " + ticketId(id) + " " + statusLabel(newStatus), emailBody);

            String smsText = "Campus Maintenance: Your complaint " + ticketId(id) + " (" + c.category + ") has been "
                    + (newStatus.equals("RESOLVED") ? "RESOLVED" : "marked Cannot Resolve") + ". Log in for details.";
            SmsService.sendAsync(c.studentPhone, smsText);
        }

        HttpUtil.ok(exchange, complaintDAO.findById(id));
    }

    private static String ticketId(int id) {
        return "WO-" + String.format("%04d", id);
    }

    private static String statusLabel(String s) {
        return s.replace('_', ' ');
    }

    private void assignStaff(HttpExchange exchange, int id) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
        if (s == null) return;
        JsonObject body = HttpUtil.readJson(exchange);
        int staffId;
        try { staffId = body.get("staffId").getAsInt(); } catch (Exception e) {
            HttpUtil.error(exchange, 400, "staffId is required"); return;
        }
        complaintDAO.assignStaff(id, staffId, s.userId);

        Complaint assigned = complaintDAO.findById(id);

        // Tell the staff member they've been given a new work order.
        String inAppMsg = "New work order " + ticketId(id) + " (" + assigned.category + ") assigned to you at "
                + assigned.locationBuilding + ".";
        notificationDAO.create(staffId, id, inAppMsg);

        com.campus.model.User staffUser = new com.campus.dao.UserDAO().findById(staffId);
        if (staffUser != null) {
            String smsText = "Campus Maintenance: New work order " + ticketId(id) + " (" + assigned.category + ") assigned to you at "
                    + assigned.locationBuilding
                    + (assigned.locationRoom != null && !assigned.locationRoom.isEmpty() ? ", Room " + assigned.locationRoom : "")
                    + ". Priority: " + assigned.priority + ". Log in for details.";
            SmsService.sendAsync(staffUser.phone, smsText);

            String emailBody = "Hi " + staffUser.name + ",\n\n" +
                    "A new work order has been assigned to you:\n\n" +
                    "  Work order: " + ticketId(id) + "\n" +
                    "  Category: " + assigned.category + "\n" +
                    "  Location: " + assigned.locationBuilding
                    + (assigned.locationRoom != null && !assigned.locationRoom.isEmpty() ? ", Room " + assigned.locationRoom : "") + "\n" +
                    "  Priority: " + assigned.priority + "\n" +
                    "  Reported by: " + assigned.studentName + "\n\n" +
                    "  Description: " + assigned.description + "\n" +
                    "\nLog in to the Campus Maintenance Desk to update its status.\n\n" +
                    "This is an automated message from the Campus Maintenance Desk \u2014 please don't reply to this email.";
            EmailService.sendAsync(staffUser.email, "New work order assigned: " + ticketId(id), emailBody);
        }

        HttpUtil.ok(exchange, assigned);
    }

    private void cancelComplaint(HttpExchange exchange, int id) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "STUDENT");
        if (s == null) return;
        Complaint c = complaintDAO.findById(id);
        if (c == null) { HttpUtil.error(exchange, 404, "Complaint not found"); return; }
        if (c.studentId != s.userId) { HttpUtil.error(exchange, 403, "Not your complaint"); return; }
        if (!c.status.equals("PENDING")) { HttpUtil.error(exchange, 400, "Only pending complaints can be cancelled"); return; }
        complaintDAO.updateStatus(id, c.status, "CANCELLED", "Cancelled by student", null, s.userId);
        HttpUtil.ok(exchange, complaintDAO.findById(id));
    }

    private void addFeedback(HttpExchange exchange, int id) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "STUDENT");
        if (s == null) return;
        Complaint c = complaintDAO.findById(id);
        if (c == null) { HttpUtil.error(exchange, 404, "Complaint not found"); return; }
        if (c.studentId != s.userId) { HttpUtil.error(exchange, 403, "Not your complaint"); return; }
        if (!c.status.equals("RESOLVED")) { HttpUtil.error(exchange, 400, "Feedback is only allowed on resolved complaints"); return; }
        JsonObject body = HttpUtil.readJson(exchange);
        int rating;
        try { rating = body.get("rating").getAsInt(); } catch (Exception e) {
            HttpUtil.error(exchange, 400, "rating (1-5) is required"); return;
        }
        complaintDAO.addFeedback(id, rating, AuthHandler.str(body, "comments"));
        HttpUtil.ok(exchange, "feedback recorded");
    }

    private void exportCsv(HttpExchange exchange) throws Exception {
        SessionStore.Session s = Guard.requireRole(exchange, "ADMIN");
        if (s == null) return;
        StringBuilder sb = new StringBuilder();
        for (String[] row : complaintDAO.exportCsvRows()) {
            for (int i = 0; i < row.length; i++) {
                String cell = row[i] == null ? "" : row[i].replace("\"", "\"\"");
                sb.append('"').append(cell).append('"');
                if (i < row.length - 1) sb.append(',');
            }
            sb.append("\r\n");
        }
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/csv; charset=utf-8");
        exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"complaints_report.csv\"");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
