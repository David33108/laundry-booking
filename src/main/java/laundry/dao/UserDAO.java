package laundry.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import laundry.model.User;
import laundry.util.DBConnection;

public class UserDAO {

    private User map(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("user_id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("name"),
                rs.getString("room_no"),
                rs.getString("role"),
                rs.getInt("is_deleted") == 1);
    }

    // Runs a SELECT and converts every row into a User
    private List<User> queryList(String sql, Object... params) {
        List<User> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            System.err.println("UserDAO query error: " + e.getMessage());
        }
        return list;
    }

    // Runs an INSERT / UPDATE and returns true if at least one row changed
    private boolean execute(String sql, Object... params) {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("UserDAO execute error: " + e.getMessage());
            return false;
        }
    }

    // Used by login. Soft-deleted users cannot log in.
    public User findByUsername(String username) {
        List<User> list = queryList(
                "SELECT * FROM users WHERE username = ? AND is_deleted = 0", username);
        return list.isEmpty() ? null : list.get(0);
    }

    public User findById(int userId) {
        List<User> list = queryList(
                "SELECT * FROM users WHERE user_id = ? AND is_deleted = 0", userId);
        return list.isEmpty() ? null : list.get(0);
    }

    // Includes soft-deleted users, because the username column is UNIQUE
    public boolean usernameExists(String username) {
        String sql = "SELECT COUNT(*) FROM users WHERE username = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            System.err.println("UserDAO.usernameExists error: " + e.getMessage());
            return true;
        }
    }

    public boolean insert(String username, String passwordHash, String name,
                          String roomNo, String role) {
        return execute("INSERT INTO users (username, password_hash, name, room_no, role) "
                + "VALUES (?, ?, ?, ?, ?)", username, passwordHash, name, roomNo, role);
    }

    public List<User> getAll() {
        return queryList("SELECT * FROM users WHERE is_deleted = 0 ORDER BY user_id");
    }

    // Search by name, username or room number
    public List<User> search(String keyword) {
        String like = "%" + keyword + "%";
        return queryList("SELECT * FROM users WHERE is_deleted = 0 "
                + "AND (name LIKE ? OR username LIKE ? OR room_no LIKE ?) "
                + "ORDER BY user_id", like, like, like);
    }

    public boolean update(int userId, String name, String roomNo) {
        return execute("UPDATE users SET name = ?, room_no = ? WHERE user_id = ?",
                name, roomNo, userId);
    }

    public boolean updatePassword(int userId, String passwordHash) {
        return execute("UPDATE users SET password_hash = ? WHERE user_id = ?",
                passwordHash, userId);
    }

    // Soft delete: the row stays in the database
    public boolean softDelete(int userId) {
        return execute("UPDATE users SET is_deleted = 1 WHERE user_id = ?", userId);
    }
}