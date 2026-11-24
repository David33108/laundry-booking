package laundry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BookingDAO {

    // Conflict check: is this machine already booked at this date and slot?
    // Soft-deleted bookings do not count, so a cancelled slot can be booked again.
    public boolean isSlotTaken(int machineId, String date, int slot) {
        String sql = "SELECT COUNT(*) FROM bookings "
                + "WHERE machine_id = ? AND booking_date = ? AND time_slot = ? AND is_deleted = 0";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, machineId);
            ps.setString(2, date);
            ps.setInt(3, slot);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO.isSlotTaken error: " + e.getMessage());
            return true; // on error, block the booking to be safe
        }
    }

    // Returns true if the booking was saved, false if the slot is taken or an error occurred
    public boolean insert(int userId, int machineId, String date, int slot) {
        if (isSlotTaken(machineId, date, slot)) {
            return false;
        }
        String sql = "INSERT INTO bookings (user_id, machine_id, booking_date, time_slot) "
                + "VALUES (?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, machineId);
            ps.setString(3, date);
            ps.setInt(4, slot);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("BookingDAO.insert error: " + e.getMessage());
            return false;
        }
    }

    public List<Booking> getAll() {
        return query("SELECT * FROM bookings WHERE is_deleted = 0 "
                + "ORDER BY booking_date, time_slot", null);
    }

    // Search by date (e.g. "2026-11-24") or by user name
    public List<Booking> search(String keyword) {
        String sql = "SELECT b.* FROM bookings b "
                + "JOIN users u ON b.user_id = u.user_id "
                + "WHERE b.is_deleted = 0 "
                + "AND (b.booking_date LIKE ? OR u.name LIKE ?) "
                + "ORDER BY b.booking_date, b.time_slot";
        return query(sql, "%" + keyword + "%");
    }

    // Edit: move a booking to another machine / date / slot (checks conflict first,
    // ignoring the booking itself)
    public boolean update(int bookingId, int machineId, String date, int slot) {
        String check = "SELECT COUNT(*) FROM bookings "
                + "WHERE machine_id = ? AND booking_date = ? AND time_slot = ? "
                + "AND is_deleted = 0 AND booking_id <> ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(check)) {
            ps.setInt(1, machineId);
            ps.setString(2, date);
            ps.setInt(3, slot);
            ps.setInt(4, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return false;
                }
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO.update check error: " + e.getMessage());
            return false;
        }

        String sql = "UPDATE bookings SET machine_id = ?, booking_date = ?, time_slot = ? "
                + "WHERE booking_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, machineId);
            ps.setString(2, date);
            ps.setInt(3, slot);
            ps.setInt(4, bookingId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("BookingDAO.update error: " + e.getMessage());
            return false;
        }
    }

    public boolean softDelete(int bookingId) {
        String sql = "UPDATE bookings SET is_deleted = 1 WHERE booking_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("BookingDAO.softDelete error: " + e.getMessage());
            return false;
        }
    }

    // CALCULATION MODULE: count active bookings per hour slot (index 0..23)
    public int[] countBySlot() {
        int[] counts = new int[24];
        String sql = "SELECT time_slot, COUNT(*) AS total FROM bookings "
                + "WHERE is_deleted = 0 GROUP BY time_slot";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int slot = rs.getInt("time_slot");
                if (slot >= 0 && slot < 24) {
                    counts[slot] = rs.getInt("total");
                }
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO.countBySlot error: " + e.getMessage());
        }
        return counts;
    }

    private List<Booking> query(String sql, String keyword) {
        List<Booking> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (keyword != null) {
                ps.setString(1, keyword);
                ps.setString(2, keyword);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Booking(
                            rs.getInt("booking_id"),
                            rs.getInt("user_id"),
                            rs.getInt("machine_id"),
                            rs.getString("booking_date"),
                            rs.getInt("time_slot"),
                            rs.getInt("is_deleted") == 1));
                }
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO.query error: " + e.getMessage());
        }
        return list;
    }
}