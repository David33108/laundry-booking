package laundry.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import laundry.model.Booking;
import laundry.util.DBConnection;
import laundry.util.DateTimeUtil;

public class BookingDAO {

    private Booking map(ResultSet rs) throws SQLException {
        return new Booking(
                rs.getInt("booking_id"),
                rs.getInt("user_id"),
                rs.getInt("machine_id"),
                DateTimeUtil.fromText(rs.getString("start_time")),
                DateTimeUtil.fromText(rs.getString("end_time")),
                rs.getString("status"),
                DateTimeUtil.fromText(rs.getString("started_at")),
                rs.getString("note"),
                rs.getInt("is_deleted") == 1);
    }

    private List<Booking> queryList(String sql, Object... params) {
        List<Booking> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO query error: " + e.getMessage());
        }
        return list;
    }

    private boolean execute(String sql, Object... params) {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("BookingDAO execute error: " + e.getMessage());
            return false;
        }
    }

    // CONFLICT CHECK: does another active booking on this machine overlap [start, end)?
    // Two ranges overlap when each one starts before the other ends.
    // Times are stored as "yyyy-MM-dd HH:mm" text, so text comparison is time comparison.
    // excludeBookingId lets an edit ignore the booking being edited (use -1 for a new booking).
    public boolean hasOverlap(int machineId, LocalDateTime start, LocalDateTime end,
                              int excludeBookingId) {
        String sql = "SELECT COUNT(*) FROM bookings "
                + "WHERE machine_id = ? AND is_deleted = 0 "
                + "AND status IN ('Booked', 'In Use') "
                + "AND start_time < ? AND end_time > ? AND booking_id <> ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, machineId);
            ps.setString(2, DateTimeUtil.toText(end));
            ps.setString(3, DateTimeUtil.toText(start));
            ps.setInt(4, excludeBookingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO.hasOverlap error: " + e.getMessage());
            return true; // on error, block the booking to be safe
        }
    }

    // Saves a booking and returns its new id, or -1 if it overlaps or an error occurred
    public int insert(int userId, int machineId, LocalDateTime start, LocalDateTime end) {
        if (hasOverlap(machineId, start, end, -1)) return -1;
        String sql = "INSERT INTO bookings (user_id, machine_id, start_time, end_time, status) "
                + "VALUES (?, ?, ?, ?, 'Booked')";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, machineId);
            ps.setString(3, DateTimeUtil.toText(start));
            ps.setString(4, DateTimeUtil.toText(end));
            ps.executeUpdate();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO.insert error: " + e.getMessage());
            return -1;
        }
    }

    public Booking findById(int bookingId) {
        List<Booking> list = queryList(
                "SELECT * FROM bookings WHERE booking_id = ? AND is_deleted = 0", bookingId);
        return list.isEmpty() ? null : list.get(0);
    }

    // For the timeline: every booking that touches this date.
    // Cancelled / No-Show are included too; the timeline only shows them to their owner
    // and to an Admin, and the clash checks only look at active bookings.
    public List<Booking> getForDate(LocalDate date) {
        return queryList("SELECT * FROM bookings WHERE is_deleted = 0 "
                + "AND start_time < ? AND end_time > ? ORDER BY start_time",
                DateTimeUtil.toText(date.plusDays(1).atStartOfDay()),
                DateTimeUtil.toText(date.atStartOfDay()));
    }

    // "My bookings": newest first
    public List<Booking> getByUser(int userId) {
        return queryList("SELECT * FROM bookings WHERE user_id = ? AND is_deleted = 0 "
                + "ORDER BY start_time DESC", userId);
    }

    // Admin view: every booking, newest first
    public List<Booking> getAll() {
        return queryList("SELECT * FROM bookings WHERE is_deleted = 0 ORDER BY start_time DESC");
    }

    // Admin search: by user name, username, machine name, date/time text, status or note
    public List<Booking> search(String keyword) {
        String like = "%" + keyword + "%";
        return queryList("SELECT b.* FROM bookings b "
                + "JOIN users u ON b.user_id = u.user_id "
                + "JOIN machines m ON b.machine_id = m.machine_id "
                + "WHERE b.is_deleted = 0 "
                + "AND (u.name LIKE ? OR u.username LIKE ? OR m.name LIKE ? "
                + "OR b.start_time LIKE ? OR b.status LIKE ? OR b.note LIKE ?) "
                + "ORDER BY b.start_time DESC", like, like, like, like, like, like);
    }

    // Admin edit: move a booking to another machine / time (conflict check ignores itself)
    public boolean update(int bookingId, int machineId, LocalDateTime start, LocalDateTime end) {
        if (hasOverlap(machineId, start, end, bookingId)) return false;
        return execute("UPDATE bookings SET machine_id = ?, start_time = ?, end_time = ? "
                + "WHERE booking_id = ?", machineId, DateTimeUtil.toText(start),
                DateTimeUtil.toText(end), bookingId);
    }

    public boolean setStatus(int bookingId, String status) {
        return execute("UPDATE bookings SET status = ? WHERE booking_id = ?", status, bookingId);
    }

    // The user pressed Start at the machine: the end time becomes actual start + cycle
    public boolean markStarted(int bookingId, LocalDateTime startedAt, LocalDateTime newEnd) {
        return execute("UPDATE bookings SET status = 'In Use', started_at = ?, end_time = ? "
                + "WHERE booking_id = ?", DateTimeUtil.toText(startedAt),
                DateTimeUtil.toText(newEnd), bookingId);
    }

    // Booked bookings on one machine that start at or after "from", earliest first.
    // Used to push them later when the booking before them started late.
    public List<Booking> getBookedFrom(int machineId, LocalDateTime from, int excludeBookingId) {
        return queryList("SELECT * FROM bookings WHERE machine_id = ? AND is_deleted = 0 "
                + "AND status = 'Booked' AND booking_id <> ? AND start_time >= ? "
                + "ORDER BY start_time", machineId, excludeBookingId, DateTimeUtil.toText(from));
    }

    // Booked bookings on one machine that have not ended yet (affected by maintenance)
    public List<Booking> getUpcomingBooked(int machineId, LocalDateTime now) {
        return queryList("SELECT * FROM bookings WHERE machine_id = ? AND is_deleted = 0 "
                + "AND status = 'Booked' AND end_time > ? ORDER BY start_time",
                machineId, DateTimeUtil.toText(now));
    }

    // Moves a booking to a new time and writes a note (no conflict check: the caller
    // shifts bookings one by one in order)
    public boolean shift(int bookingId, LocalDateTime start, LocalDateTime end, String note) {
        return execute("UPDATE bookings SET start_time = ?, end_time = ?, note = ? "
                + "WHERE booking_id = ?", DateTimeUtil.toText(start), DateTimeUtil.toText(end),
                note, bookingId);
    }

    // Moves a booking to another machine at the same time and writes a note
    public boolean relocate(int bookingId, int machineId, String note) {
        return execute("UPDATE bookings SET machine_id = ?, note = ? WHERE booking_id = ?",
                machineId, note, bookingId);
    }

    // Cancelled by the system (not a soft delete) with the reason in the note
    public boolean cancelWithNote(int bookingId, String note) {
        return execute("UPDATE bookings SET status = 'Cancelled', note = ? WHERE booking_id = ?",
                note, bookingId);
    }

    // Booked bookings whose start time is before the cutoff were never started -> No-Show.
    // Returns how many bookings were released.
    public int markNoShows(LocalDateTime cutoff) {
        String sql = "UPDATE bookings SET status = 'No-Show' "
                + "WHERE status = 'Booked' AND is_deleted = 0 AND start_time <= ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, DateTimeUtil.toText(cutoff));
            return ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("BookingDAO.markNoShows error: " + e.getMessage());
            return 0;
        }
    }

    public boolean softDelete(int bookingId) {
        return execute("UPDATE bookings SET is_deleted = 1 WHERE booking_id = ?", bookingId);
    }

    // CALCULATION MODULE: revenue per machine = completed bookings x machine price.
    // Each row is {machine name, number of completed uses, revenue}.
    public List<Object[]> getRevenueByMachine() {
        List<Object[]> rows = new ArrayList<>();
        String sql = "SELECT m.name, COUNT(b.booking_id) AS uses, "
                + "COUNT(b.booking_id) * m.price AS revenue "
                + "FROM machines m "
                + "LEFT JOIN bookings b ON b.machine_id = m.machine_id "
                + "AND b.status = 'Completed' AND b.is_deleted = 0 "
                + "WHERE m.is_deleted = 0 GROUP BY m.machine_id ORDER BY m.machine_id";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new Object[]{rs.getString("name"), rs.getInt("uses"),
                        rs.getDouble("revenue")});
            }
        } catch (SQLException e) {
            System.err.println("BookingDAO.getRevenueByMachine error: " + e.getMessage());
        }
        return rows;
    }
}
