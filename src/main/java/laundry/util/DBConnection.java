package laundry.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import laundry.model.User;

public class DBConnection {

    private static final String URL = "jdbc:sqlite:laundry.db";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    public static void initDatabase() {
        String createUsers = "CREATE TABLE IF NOT EXISTS users ("
                + "user_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "username TEXT NOT NULL UNIQUE, "
                + "password_hash TEXT NOT NULL, "
                + "name TEXT NOT NULL, "
                + "room_no TEXT NOT NULL, "
                + "role TEXT NOT NULL DEFAULT 'User', "
                + "is_deleted INTEGER NOT NULL DEFAULT 0)";

        String createMachines = "CREATE TABLE IF NOT EXISTS machines ("
                + "machine_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "type TEXT NOT NULL, "
                + "size TEXT NOT NULL, "
                + "price REAL NOT NULL, "
                + "cycle_min INTEGER NOT NULL, "
                + "status TEXT NOT NULL DEFAULT 'Active', "
                + "is_deleted INTEGER NOT NULL DEFAULT 0)";

        String createBookings = "CREATE TABLE IF NOT EXISTS bookings ("
                + "booking_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "machine_id INTEGER NOT NULL, "
                + "start_time TEXT NOT NULL, "
                + "end_time TEXT NOT NULL, "
                + "status TEXT NOT NULL DEFAULT 'Booked', "
                + "started_at TEXT, "
                + "note TEXT, "
                + "is_deleted INTEGER NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (user_id) REFERENCES users(user_id), "
                + "FOREIGN KEY (machine_id) REFERENCES machines(machine_id))";

        String createUsageLogs = "CREATE TABLE IF NOT EXISTS usage_logs ("
                + "log_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "booking_id INTEGER NOT NULL, "
                + "actual_min INTEGER NOT NULL, "
                + "created_at TEXT NOT NULL, "
                + "is_deleted INTEGER NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (booking_id) REFERENCES bookings(booking_id))";

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(createUsers);
            stmt.execute(createMachines);
            stmt.execute(createBookings);
            stmt.execute(createUsageLogs);
            System.out.println("Database initialised: 4 tables ready.");
            seedDefaultData(conn);
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    // Default data is only inserted when the tables are empty
    private static void seedDefaultData(Connection conn) throws SQLException {
        if (countRows(conn, "users") == 0) {
            String sql = "INSERT INTO users (username, password_hash, name, room_no, role) "
                    + "VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, "admin");
                ps.setString(2, PasswordUtil.hash("admin123"));
                ps.setString(3, "Administrator");
                ps.setString(4, "-");
                ps.setString(5, User.ROLE_ADMIN);
                ps.executeUpdate();
            }
            System.out.println("Default admin created (admin / admin123).");
        }

        if (countRows(conn, "machines") == 0) {
            Object[][] machines = {
                    {"Washer Small 1", "Washer", "Small", 4.00, 28},
                    {"Washer Small 2", "Washer", "Small", 4.00, 28},
                    {"Washer Large 1", "Washer", "Large", 6.00, 40},
                    {"Washer Large 2", "Washer", "Large", 6.00, 40},
                    {"Dryer Small 1", "Dryer", "Small", 3.00, 30},
                    {"Dryer Large 1", "Dryer", "Large", 5.00, 45}
            };
            String sql = "INSERT INTO machines (name, type, size, price, cycle_min) "
                    + "VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (Object[] m : machines) {
                    ps.setString(1, (String) m[0]);
                    ps.setString(2, (String) m[1]);
                    ps.setString(3, (String) m[2]);
                    ps.setDouble(4, (Double) m[3]);
                    ps.setInt(5, (Integer) m[4]);
                    ps.executeUpdate();
                }
            }
            System.out.println("Default machines created: 4 washers, 2 dryers.");
        }
    }

    private static int countRows(Connection conn, String table) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
