package laundry.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import laundry.controller.BookingController;
import laundry.model.Booking;
import laundry.model.User;

// Fills the database with fake data so the timeline, tables and charts can be tried quickly:
// 8 demo users, about 10 days of past bookings (with usage logs), and a few upcoming bookings.
// Loading again keeps the users and history, and replaces the upcoming bookings based on the current time.
public class DemoData {

    public static final String DEMO_PASSWORD = "demo123";
    private static final int PAST_DAYS = 10;
    private static final int UPCOMING_BOOKINGS = 6;

    private static final String[][] USERS = {
            {"demo1", "Ali Hassan", "A-101"},
            {"demo2", "Siti Aminah", "A-102"},
            {"demo3", "Chong Wei", "A-203"},
            {"demo4", "Priya Nair", "B-104"},
            {"demo5", "Hafiz Rahman", "B-205"},
            {"demo6", "Mei Ling", "B-306"},
            {"demo7", "Daniel Tan", "C-107"},
            {"demo8", "Aisyah Omar", "C-208"}
    };

    // A booking that is already planned, used to avoid overlaps when placing upcoming ones
    private static class Slot {
        final int machineId;
        final LocalDateTime start;
        final LocalDateTime end;

        Slot(int machineId, LocalDateTime start, LocalDateTime end) {
            this.machineId = machineId;
            this.start = start;
            this.end = end;
        }
    }

    // Returns null on success, otherwise a message to show to the Admin
    public static String load() {
        try (Connection conn = DBConnection.getConnection()) {
            boolean reload = demoExists(conn);
            conn.setAutoCommit(false);
            try {
                List<Integer> userIds = reload ? readDemoUsers(conn) : insertUsers(conn);
                if (userIds.size() < 2) {
                    conn.rollback();
                    return "The demo users were deleted. Delete laundry.db and load again.";
                }
                List<int[]> machines = readMachines(conn);   // each: {machine id, cycle minutes}
                if (machines.isEmpty()) {
                    conn.rollback();
                    return "There are no machines to book.";
                }
                Random random = new Random(42);   // fixed seed: the same demo data every time
                if (reload) {
                    removeOldUpcoming(conn, userIds);
                } else {
                    insertPastBookings(conn, userIds, machines, random);
                }
                insertUpcomingBookings(conn, userIds, readActiveMachines(conn), random);
                conn.commit();
                return null;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            return "Failed to load demo data: " + e.getMessage();
        }
    }

    private static boolean demoExists(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM users WHERE username = ?")) {
            ps.setString(1, USERS[0][0]);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static List<Integer> readDemoUsers(Connection conn) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT user_id FROM users WHERE username = ? AND is_deleted = 0")) {
            for (String[] u : USERS) {
                ps.setString(1, u[0]);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }

    // Soft deletes the demo users' unfinished bookings before new ones are added
    private static void removeOldUpcoming(Connection conn, List<Integer> userIds) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE bookings SET is_deleted = 1 WHERE user_id = ? AND status IN (?, ?)")) {
            for (int userId : userIds) {
                ps.setInt(1, userId);
                ps.setString(2, Booking.STATUS_BOOKED);
                ps.setString(3, Booking.STATUS_IN_USE);
                ps.executeUpdate();
            }
        }
    }

    // Upcoming bookings must not use a machine that is under maintenance
    private static List<int[]> readActiveMachines(Connection conn) throws SQLException {
        List<int[]> list = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT machine_id, cycle_min FROM machines "
                     + "WHERE is_deleted = 0 AND status = 'Active' ORDER BY machine_id")) {
            while (rs.next()) list.add(new int[]{rs.getInt(1), rs.getInt(2)});
        }
        return list;
    }

    // Unfinished bookings already in the database (for example made by real users)
    private static List<Slot> readTakenSlots(Connection conn) throws SQLException {
        List<Slot> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT machine_id, start_time, end_time FROM bookings "
                        + "WHERE is_deleted = 0 AND status IN (?, ?)")) {
            ps.setString(1, Booking.STATUS_BOOKED);
            ps.setString(2, Booking.STATUS_IN_USE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Slot(rs.getInt(1), DateTimeUtil.fromText(rs.getString(2)),
                            DateTimeUtil.fromText(rs.getString(3))));
                }
            }
        }
        return list;
    }

    private static List<Integer> insertUsers(Connection conn) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        String sql = "INSERT INTO users (username, password_hash, name, room_no, role) "
                + "VALUES (?, ?, ?, ?, ?)";
        for (String[] u : USERS) {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, u[0]);
                ps.setString(2, PasswordUtil.hash(DEMO_PASSWORD));
                ps.setString(3, u[1]);
                ps.setString(4, u[2]);
                ps.setString(5, User.ROLE_USER);
                ps.executeUpdate();
            }
            ids.add(lastId(conn));
        }
        return ids;
    }

    private static List<int[]> readMachines(Connection conn) throws SQLException {
        List<int[]> list = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT machine_id, cycle_min FROM machines "
                     + "WHERE is_deleted = 0 ORDER BY machine_id")) {
            while (rs.next()) list.add(new int[]{rs.getInt(1), rs.getInt(2)});
        }
        return list;
    }

    // ---------- Past days: mostly Completed (with a usage log), some Cancelled / No-Show ----------
    private static void insertPastBookings(Connection conn, List<Integer> userIds,
                                           List<int[]> machines, Random random) throws SQLException {
        LocalDate today = LocalDate.now();
        for (int d = PAST_DAYS; d >= 1; d--) {
            LocalDate day = today.minusDays(d);
            LocalDateTime close = day.atTime(BookingController.CLOSE_HOUR, 0);
            for (int[] machine : machines) {
                LocalDateTime t = day.atTime(BookingController.OPEN_HOUR, 0)
                        .plusMinutes(5 * random.nextInt(13));
                // Walk through the day; the +10 leaves room for a late start
                while (!t.plusMinutes(machine[1] + 10).isAfter(close)) {
                    if (random.nextDouble() < chanceAt(t.getHour())) {
                        int userId = userIds.get(random.nextInt(userIds.size()));
                        t = addPastBooking(conn, userId, machine, t, random);
                    } else {
                        t = t.plusMinutes(30);
                    }
                }
            }
        }
    }

    // The evening is the busiest time
    private static double chanceAt(int hour) {
        if (hour < 12) return 0.15;
        if (hour < 17) return 0.20;
        return 0.50;
    }

    // Saves one past booking and returns the earliest time the next one can start
    private static LocalDateTime addPastBooking(Connection conn, int userId, int[] machine,
                                                LocalDateTime start, Random random) throws SQLException {
        int cycle = machine[1];
        double roll = random.nextDouble();
        LocalDateTime end = start.plusMinutes(cycle);

        if (roll < 0.80) {
            LocalDateTime startedAt = start.plusMinutes(random.nextInt(9));   // pressed Start 0-8 min late
            end = startedAt.plusMinutes(cycle);
            int actual = Math.max(10, cycle + random.nextInt(11) - 4);
            int bookingId = insertBooking(conn, userId, machine[0], start, end,
                    Booking.STATUS_COMPLETED, startedAt);
            insertLog(conn, bookingId, actual, startedAt.plusMinutes(actual));
        } else if (roll < 0.90) {
            insertBooking(conn, userId, machine[0], start, end, Booking.STATUS_CANCELLED, null);
        } else {
            insertBooking(conn, userId, machine[0], start, end, Booking.STATUS_NO_SHOW, null);
        }
        return end.plusMinutes(5 * (1 + random.nextInt(6)));   // a 5-30 minute gap
    }

    // ---------- Today and the next days: one machine in use now, a few Booked ----------
    private static void insertUpcomingBookings(Connection conn, List<Integer> userIds,
                                               List<int[]> machines, Random random) throws SQLException {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        List<Slot> planned = readTakenSlots(conn);
        if (machines.isEmpty()) return;

        // One booking that is in use right now (only during opening hours)
        if (now.getHour() > BookingController.OPEN_HOUR && now.getHour() < BookingController.CLOSE_HOUR - 2) {
            int[] machine = machines.get(Math.min(2, machines.size() - 1));
            LocalDateTime start = now.minusMinutes(10);
            LocalDateTime end = start.plusMinutes(machine[1]);
            if (!overlaps(planned, machine[0], start, end)) {
                insertBooking(conn, userIds.get(0), machine[0], start, end, Booking.STATUS_IN_USE, start);
                planned.add(new Slot(machine[0], start, end));
            }
        }

        // A few Booked bookings, each for a different user (the rule is max 2 per user)
        int placed = 0;
        for (int attempt = 0; attempt < 300 && placed < UPCOMING_BOOKINGS; attempt++) {
            int[] machine = machines.get(random.nextInt(machines.size()));
            // The first three are for today if there is still room, so the timeline is not empty
            int offset = (placed < 3 && attempt < 150) ? 0 : random.nextInt(3);
            LocalDate day = LocalDate.now().plusDays(offset);
            int slots = (BookingController.CLOSE_HOUR - BookingController.OPEN_HOUR) * 60 / 5;
            LocalDateTime start = day.atTime(BookingController.OPEN_HOUR, 0)
                    .plusMinutes(5L * random.nextInt(slots));
            LocalDateTime end = start.plusMinutes(machine[1]);

            if (!start.isAfter(now.plusMinutes(30))) continue;
            if (end.isAfter(day.atTime(BookingController.CLOSE_HOUR, 0))) continue;
            if (overlaps(planned, machine[0], start, end)) continue;

            int userId = userIds.get(1 + placed % (userIds.size() - 1));
            insertBooking(conn, userId, machine[0], start, end, Booking.STATUS_BOOKED, null);
            planned.add(new Slot(machine[0], start, end));
            placed++;
        }
    }

    private static boolean overlaps(List<Slot> planned, int machineId,
                                    LocalDateTime start, LocalDateTime end) {
        for (Slot s : planned) {
            if (s.machineId == machineId && s.start.isBefore(end) && start.isBefore(s.end)) return true;
        }
        return false;
    }

    // ---------- Database helpers ----------
    private static int insertBooking(Connection conn, int userId, int machineId, LocalDateTime start,
                                     LocalDateTime end, String status, LocalDateTime startedAt)
            throws SQLException {
        String sql = "INSERT INTO bookings (user_id, machine_id, start_time, end_time, status, started_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, machineId);
            ps.setString(3, DateTimeUtil.toText(start));
            ps.setString(4, DateTimeUtil.toText(end));
            ps.setString(5, status);
            ps.setString(6, DateTimeUtil.toText(startedAt));
            ps.executeUpdate();
        }
        return lastId(conn);
    }

    private static void insertLog(Connection conn, int bookingId, int actualMin,
                                  LocalDateTime createdAt) throws SQLException {
        String sql = "INSERT INTO usage_logs (booking_id, actual_min, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, actualMin);
            ps.setString(3, DateTimeUtil.toText(createdAt));
            ps.executeUpdate();
        }
    }

    private static int lastId(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }
}
