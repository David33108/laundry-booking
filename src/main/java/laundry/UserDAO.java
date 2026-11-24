package laundry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {

    public boolean insert(String name, String roomNo) {
        String sql = "INSERT INTO users (name, room_no) VALUES (?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, roomNo);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("UserDAO.insert error: " + e.getMessage());
            return false;
        }
    }

    public List<User> getAll() {
        return query("SELECT * FROM users WHERE is_deleted = 0 ORDER BY user_id", null);
    }

    // Search by name or room number (case-insensitive, partial match)
    public List<User> search(String keyword) {
        String sql = "SELECT * FROM users WHERE is_deleted = 0 "
                + "AND (name LIKE ? OR room_no LIKE ?) ORDER BY user_id";
        return query(sql, "%" + keyword + "%");
    }

    public boolean update(int userId, String name, String roomNo) {
        String sql = "UPDATE users SET name = ?, room_no = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, roomNo);
            ps.setInt(3, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("UserDAO.update error: " + e.getMessage());
            return false;
        }
    }

    // Soft delete: only mark as deleted, the row stays in the database
    public boolean softDelete(int userId) {
        String sql = "UPDATE users SET is_deleted = 1 WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("UserDAO.softDelete error: " + e.getMessage());
            return false;
        }
    }

    private List<User> query(String sql, String keyword) {
        List<User> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (keyword != null) {
                ps.setString(1, keyword);
                ps.setString(2, keyword);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new User(
                            rs.getInt("user_id"),
                            rs.getString("name"),
                            rs.getString("room_no"),
                            rs.getInt("is_deleted") == 1));
                }
            }
        } catch (SQLException e) {
            System.err.println("UserDAO.query error: " + e.getMessage());
        }
        return list;
    }
}