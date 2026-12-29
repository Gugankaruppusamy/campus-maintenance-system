package com.campus.dao;

import com.campus.db.DBConnection;
import com.campus.model.Complaint;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ComplaintDAO {

    private static final String BASE_SELECT =
        "SELECT c.*, s.name AS student_name, s.email AS student_email, s.phone AS student_phone, st.name AS staff_name " +
        "FROM complaints c " +
        "JOIN users s ON c.student_id = s.user_id " +
        "LEFT JOIN users st ON c.assigned_staff_id = st.user_id ";

    private Complaint map(ResultSet rs) throws SQLException {
        Complaint c = new Complaint();
        c.complaintId = rs.getInt("complaint_id");
        c.studentId = rs.getInt("student_id");
        c.studentName = rs.getString("student_name");
        c.studentEmail = rs.getString("student_email");
        c.studentPhone = rs.getString("student_phone");
        c.category = rs.getString("category");
        c.locationBuilding = rs.getString("location_building");
        c.locationFloor = rs.getString("location_floor");
        c.locationRoom = rs.getString("location_room");
        c.description = rs.getString("description");
        c.priority = rs.getString("priority");
        c.photoBefore = rs.getString("photo_before");
        c.photoAfter = rs.getString("photo_after");
        c.status = rs.getString("status");
        int assigned = rs.getInt("assigned_staff_id");
        c.assignedStaffId = rs.wasNull() ? null : assigned;
        c.assignedStaffName = rs.getString("staff_name");
        c.staffRemarks = rs.getString("staff_remarks");
        c.createdAt = String.valueOf(rs.getTimestamp("created_at"));
        c.updatedAt = String.valueOf(rs.getTimestamp("updated_at"));
        return c;
    }

    public int create(Complaint c) throws SQLException {
        String sql = "INSERT INTO complaints (student_id, category, location_building, location_floor, location_room, description, priority, photo_before, status) " +
                "VALUES (?,?,?,?,?,?,?,?,'PENDING')";
        try (Connection conn = DBConnection.get(); PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, c.studentId);
            ps.setString(2, c.category);
            ps.setString(3, c.locationBuilding);
            ps.setString(4, c.locationFloor);
            ps.setString(5, c.locationRoom);
            ps.setString(6, c.description);
            ps.setString(7, c.priority == null ? "MEDIUM" : c.priority);
            ps.setString(8, c.photoBefore);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                int id = keys.getInt(1);
                logChange(conn, id, null, "PENDING", c.studentId, "Complaint submitted");
                return id;
            }
        }
    }

    public Complaint findById(int id) throws SQLException {
        String sql = BASE_SELECT + "WHERE c.complaint_id = ?";
        try (Connection conn = DBConnection.get(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<Complaint> listForStudent(int studentId) throws SQLException {
        String sql = BASE_SELECT + "WHERE c.student_id = ? ORDER BY c.created_at DESC";
        return queryList(sql, studentId);
    }

    public List<Complaint> listForStaff(int staffId) throws SQLException {
        String sql = BASE_SELECT + "WHERE c.assigned_staff_id = ? ORDER BY FIELD(c.priority,'HIGH','MEDIUM','LOW'), c.created_at ASC";
        return queryList(sql, staffId);
    }

    private List<Complaint> queryList(String sql, int param) throws SQLException {
        List<Complaint> out = new ArrayList<>();
        try (Connection conn = DBConnection.get(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    /** Admin view: optional filters, any of which may be null/blank to skip. */
    public List<Complaint> listAll(String status, String category, String priority, String search) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (status != null && !status.isEmpty()) { sql.append("AND c.status = ? "); params.add(status); }
        if (category != null && !category.isEmpty()) { sql.append("AND c.category = ? "); params.add(category); }
        if (priority != null && !priority.isEmpty()) { sql.append("AND c.priority = ? "); params.add(priority); }
        if (search != null && !search.isEmpty()) {
            sql.append("AND (c.description LIKE ? OR c.location_building LIKE ? OR s.name LIKE ?) ");
            String like = "%" + search + "%";
            params.add(like); params.add(like); params.add(like);
        }
        sql.append("ORDER BY c.created_at DESC");

        try (Connection conn = DBConnection.get(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            List<Complaint> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
            return out;
        }
    }

    public void assignStaff(int complaintId, int staffId, int actingUserId) throws SQLException {
        try (Connection conn = DBConnection.get()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE complaints SET assigned_staff_id=?, status=IF(status='PENDING','ACCEPTED',status) WHERE complaint_id=?")) {
                ps.setInt(1, staffId);
                ps.setInt(2, complaintId);
                ps.executeUpdate();
            }
            logChange(conn, complaintId, null, "ACCEPTED", actingUserId, "Assigned to staff");
            conn.commit();
        }
    }

    public void updateStatus(int complaintId, String oldStatus, String newStatus, String remarks, String photoAfter, int actingUserId) throws SQLException {
        try (Connection conn = DBConnection.get()) {
            conn.setAutoCommit(false);
            StringBuilder sql = new StringBuilder("UPDATE complaints SET status=?");
            List<Object> params = new ArrayList<>();
            params.add(newStatus);
            if (remarks != null) { sql.append(", staff_remarks=?"); params.add(remarks); }
            if (photoAfter != null) { sql.append(", photo_after=?"); params.add(photoAfter); }
            sql.append(" WHERE complaint_id=?");
            params.add(complaintId);
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                ps.executeUpdate();
            }
            logChange(conn, complaintId, oldStatus, newStatus, actingUserId, remarks);
            conn.commit();
        }
    }

    private void logChange(Connection conn, int complaintId, String oldStatus, String newStatus, int actingUserId, String remarks) throws SQLException {
        String sql = "INSERT INTO complaint_logs (complaint_id, updated_by, old_status, new_status, remarks) VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, complaintId);
            ps.setInt(2, actingUserId);
            ps.setString(3, oldStatus);
            ps.setString(4, newStatus);
            ps.setString(5, remarks);
            ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> getTimeline(int complaintId) throws SQLException {
        String sql = "SELECT l.*, u.name AS actor_name FROM complaint_logs l LEFT JOIN users u ON l.updated_by = u.user_id " +
                "WHERE complaint_id = ? ORDER BY l.created_at ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DBConnection.get(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, complaintId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("oldStatus", rs.getString("old_status"));
                    row.put("newStatus", rs.getString("new_status"));
                    row.put("remarks", rs.getString("remarks"));
                    row.put("actorName", rs.getString("actor_name"));
                    row.put("createdAt", String.valueOf(rs.getTimestamp("created_at")));
                    out.add(row);
                }
            }
        }
        return out;
    }

    public void addFeedback(int complaintId, int rating, String comments) throws SQLException {
        String sql = "INSERT INTO feedback (complaint_id, rating, comments) VALUES (?,?,?)";
        try (Connection conn = DBConnection.get(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, complaintId);
            ps.setInt(2, rating);
            ps.setString(3, comments);
            ps.executeUpdate();
        }
    }

    /** Dashboard stats for the admin view. */
    public Map<String, Object> getStats() throws SQLException {
        Map<String, Object> stats = new LinkedHashMap<>();
        try (Connection conn = DBConnection.get(); Statement st = conn.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM complaints")) {
                rs.next(); stats.put("total", rs.getInt(1));
            }
            Map<String, Integer> byStatus = new LinkedHashMap<>();
            try (ResultSet rs = st.executeQuery("SELECT status, COUNT(*) c FROM complaints GROUP BY status")) {
                while (rs.next()) byStatus.put(rs.getString("status"), rs.getInt("c"));
            }
            stats.put("byStatus", byStatus);

            Map<String, Integer> byCategory = new LinkedHashMap<>();
            try (ResultSet rs = st.executeQuery("SELECT category, COUNT(*) c FROM complaints GROUP BY category ORDER BY c DESC")) {
                while (rs.next()) byCategory.put(rs.getString("category"), rs.getInt("c"));
            }
            stats.put("byCategory", byCategory);

            try (ResultSet rs = st.executeQuery(
                    "SELECT AVG(TIMESTAMPDIFF(HOUR, created_at, updated_at)) FROM complaints WHERE status='RESOLVED'")) {
                rs.next();
                double avgHours = rs.getDouble(1);
                stats.put("avgResolutionHours", rs.wasNull() ? null : Math.round(avgHours * 10) / 10.0);
            }
        }
        return stats;
    }

    public List<String[]> exportCsvRows() throws SQLException {
        String sql = BASE_SELECT + "ORDER BY c.created_at DESC";
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"ID","Student","Category","Building","Room","Priority","Status","Assigned Staff","Created","Updated"});
        try (Connection conn = DBConnection.get(); Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Complaint c = map(rs);
                rows.add(new String[]{
                        String.valueOf(c.complaintId), c.studentName, c.category, c.locationBuilding,
                        String.valueOf(c.locationRoom), c.priority, c.status,
                        c.assignedStaffName == null ? "" : c.assignedStaffName,
                        c.createdAt, c.updatedAt
                });
            }
        }
        return rows;
    }
}
