package laundry.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import laundry.util.DBConnection;
import laundry.util.DateTimeUtil;

public class UsageLogDAO {

    private boolean execute(String sql, Object... params) {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("UsageLogDAO execute error: " + e.getMessage());
            return false;
        }
    }

    // One log per booking
    public boolean existsForBooking(int bookingId) {
        String sql = "SELECT COUNT(*) FROM usage_logs WHERE booking_id = ? AND is_deleted = 0";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            System.err.println("UsageLogDAO.existsForBooking error: " + e.getMessage());
            return true;
        }
    }

    // Returns the new log id, or -1 on error
    public int insert(int bookingId, int actualMin, LocalDateTime createdAt) {
        String sql = "INSERT INTO usage_logs (booking_id, actual_min, created_at) VALUES (?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, actualMin);
            ps.setString(3, DateTimeUtil.toText(createdAt));
            ps.executeUpdate();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        } catch (SQLException e) {
            System.err.println("UsageLogDAO.insert error: " + e.getMessage());
            return -1;
        }
    }

    // Admin log view with search. Each row is
    // {log id, user name, room, machine name, booking start, actual minutes, logged at}.
    // An empty keyword returns every log.
    public List<Object[]> getAllDetailed(String keyword) {
        List<Object[]> rows = new ArrayList<>();
        String like = "%" + keyword + "%";
        String sql = "SELECT l.log_id, u.name AS user_name, u.room_no, m.name AS machine_name, "
                + "b.start_time, l.actual_min, l.created_at "
                + "FROM usage_logs l "
                + "JOIN bookings b ON l.booking_id = b.booking_id "
                + "JOIN users u ON b.user_id = u.user_id "
                + "JOIN machines m ON b.machine_id = m.machine_id "
                + "WHERE l.is_deleted = 0 "
                + "AND (u.name LIKE ? OR m.name LIKE ? OR b.start_time LIKE ?) "
                + "ORDER BY l.log_id DESC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, like);
            ps.setString(2, like);
            ps.setString(3, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Object[]{rs.getInt("log_id"), rs.getString("user_name"),
                            rs.getString("room_no"), rs.getString("machine_name"),
                            rs.getString("start_time"), rs.getInt("actual_min"),
                            rs.getString("created_at")});
                }
            }
        } catch (SQLException e) {
            System.err.println("UsageLogDAO.getAllDetailed error: " + e.getMessage());
        }
        return rows;
    }

    // CALCULATION MODULE: {number of logs, total minutes}
    public int[] getStats() {
        String sql = "SELECT COUNT(*), COALESCE(SUM(actual_min), 0) "
                + "FROM usage_logs WHERE is_deleted = 0";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return new int[]{rs.getInt(1), rs.getInt(2)};
        } catch (SQLException e) {
            System.err.println("UsageLogDAO.getStats error: " + e.getMessage());
        }
        return new int[]{0, 0};
    }

    public boolean updateMinutes(int logId, int actualMin) {
        return execute("UPDATE usage_logs SET actual_min = ? WHERE log_id = ?", actualMin, logId);
    }

    public boolean softDelete(int logId) {
        return execute("UPDATE usage_logs SET is_deleted = 1 WHERE log_id = ?", logId);
    }
}