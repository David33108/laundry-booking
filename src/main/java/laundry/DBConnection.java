package laundry;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DBConnection {

    private static final String URL = "jdbc:sqlite:laundry.db";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    public static void initDatabase() {
        String createUsers = "CREATE TABLE IF NOT EXISTS users ("
                + "user_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "room_no TEXT NOT NULL, "
                + "is_deleted INTEGER NOT NULL DEFAULT 0)";

        String createMachines = "CREATE TABLE IF NOT EXISTS machines ("
                + "machine_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "type TEXT NOT NULL, "
                + "status TEXT NOT NULL DEFAULT 'Available', "
                + "is_deleted INTEGER NOT NULL DEFAULT 0)";

        String createBookings = "CREATE TABLE IF NOT EXISTS bookings ("
                + "booking_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "machine_id INTEGER NOT NULL, "
                + "booking_date TEXT NOT NULL, "
                + "time_slot INTEGER NOT NULL, "
                + "is_deleted INTEGER NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (user_id) REFERENCES users(user_id), "
                + "FOREIGN KEY (machine_id) REFERENCES machines(machine_id))";

        String createUsageLogs = "CREATE TABLE IF NOT EXISTS usage_logs ("
                + "log_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "booking_id INTEGER NOT NULL, "
                + "duration_min INTEGER NOT NULL, "
                + "created_at TEXT NOT NULL, "
                + "is_deleted INTEGER NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (booking_id) REFERENCES bookings(booking_id))";

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(createUsers);
            stmt.execute(createMachines);
            stmt.execute(createBookings);
            stmt.execute(createUsageLogs);
            System.out.println("Database initialised: 4 tables ready.");
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }
}