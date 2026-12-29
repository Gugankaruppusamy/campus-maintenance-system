package com.campus.dao;

import com.campus.db.DBConnection;
import com.campus.model.User;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {

    private User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.userId = rs.getInt("user_id");
        u.name = rs.getString("name");
        u.email = rs.getString("email");
        u.passwordHash = rs.getString("password_hash");
        u.passwordSalt = rs.getString("password_salt");
        u.role = rs.getString("role");
        u.rollNo = rs.getString("roll_no");
        u.department = rs.getString("department");
        u.roomNo = rs.getString("room_no");
        u.phone = rs.getString("phone");
        u.status = rs.getString("status");
        u.createdAt = String.valueOf(rs.getTimestamp("created_at"));
        return u;
    }

    public User findByEmail(String email) throws SQLException {
        String sql = "SELECT * FROM users WHERE email = ?";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public User findById(int id) throws SQLException {
        String sql = "SELECT * FROM users WHERE user_id = ?";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public int create(User u) throws SQLException {
        String sql = "INSERT INTO users (name, email, password_hash, password_salt, role, roll_no, department, room_no, phone, status) " +
                "VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.name);
            ps.setString(2, u.email);
            ps.setString(3, u.passwordHash);
            ps.setString(4, u.passwordSalt);
            ps.setString(5, u.role);
            ps.setString(6, u.rollNo);
            ps.setString(7, u.department);
            ps.setString(8, u.roomNo);
            ps.setString(9, u.phone);
            ps.setString(10, u.status == null ? "ACTIVE" : u.status);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public List<User> listByRole(String role) throws SQLException {
        String sql = "SELECT * FROM users WHERE role = ? ORDER BY name";
        List<User> out = new ArrayList<>();
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, role);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    public List<User> listAll() throws SQLException {
        String sql = "SELECT * FROM users ORDER BY role, name";
        List<User> out = new ArrayList<>();
        try (Connection c = DBConnection.get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) out.add(map(rs));
        }
        return out;
    }

    public void updateProfile(int userId, String name, String phone, String department, String roomNo) throws SQLException {
        String sql = "UPDATE users SET name=?, phone=?, department=?, room_no=? WHERE user_id=?";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, phone);
            ps.setString(3, department);
            ps.setString(4, roomNo);
            ps.setInt(5, userId);
            ps.executeUpdate();
        }
    }

    public void updateStatus(int userId, String status) throws SQLException {
        String sql = "UPDATE users SET status=? WHERE user_id=?";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public void resetPassword(int userId, String hash, String salt) throws SQLException {
        String sql = "UPDATE users SET password_hash=?, password_salt=? WHERE user_id=?";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, hash);
            ps.setString(2, salt);
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }

    public void delete(int userId) throws SQLException {
        String sql = "DELETE FROM users WHERE user_id=?";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    public int countByRole(String role) throws SQLException {
        String sql = "SELECT COUNT(*) FROM users WHERE role=?";
        try (Connection c = DBConnection.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, role);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
