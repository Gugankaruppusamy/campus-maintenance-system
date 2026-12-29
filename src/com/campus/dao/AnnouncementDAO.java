package com.campus.dao;

import com.campus.db.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AnnouncementDAO {

    public void create(String title, String message, int createdBy) throws SQLException {
        String sql = "INSERT INTO announcements (title, message, created_by) VALUES (?,?,?)";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, message);
            ps.setInt(3, createdBy);
            ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> listRecent(int limit) throws SQLException {
        String sql = "SELECT a.*, u.name AS author FROM announcements a LEFT JOIN users u ON a.created_by = u.user_id " +
                "ORDER BY a.created_at DESC LIMIT ?";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getInt("announcement_id"));
                    row.put("title", rs.getString("title"));
                    row.put("message", rs.getString("message"));
                    row.put("author", rs.getString("author"));
                    row.put("createdAt", String.valueOf(rs.getTimestamp("created_at")));
                    out.add(row);
                }
            }
        }
        return out;
    }
}
