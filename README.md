# Smart Laundry Room Booking System

A Java Swing desktop application for booking washers and dryers in a dormitory laundry room (BITP 3113 Object-Oriented Programming group project).

Students used to walk down to the laundry room to check which machines were free and then queue. With this system everyone can see on a **timeline** when each machine is booked, book a slot from their room, or let the system find the **earliest available time**.

## Features

- Login and self-registration (passwords stored as salted SHA-256 hashes)
- **Timeline view**: one row per machine, one block per booking, a red "now" line, day navigation
- Double-click a free spot on the timeline to book it
- **Earliest Available**: finds the soonest free machine of the chosen type and size
- **Start / Complete** at the machine; the actual usage time is logged
- **Late start handling**: pressing Start late moves the following bookings on that machine later (chain reaction); a booking pushed past closing time is cancelled with a note
- **Machine maintenance**: a machine under maintenance turns grey and cannot be booked; its upcoming bookings are moved to another free machine of the same type and size, or cancelled with a note
- Cancelled / No-Show bookings stay visible to their owner (red dashed block on the timeline, coloured row in My Bookings) and the user is notified when the system changes a booking
- Admin tabs: All Bookings, Users, Machines, Usage Logs (search, edit, soft delete) and Statistics (total revenue, average usage time, JFreeChart bar charts)
- Statistics tab has a **Load Demo Data** button that fills the database with fake users, bookings and logs

## Booking rules

| Rule | Value |
|---|---|
| Opening hours | 07:00 - 23:00 |
| Active bookings per user | 2 |
| Book ahead | up to 3 days |
| Cancel | not within 15 minutes of the start |
| Start | from 10 minutes before the slot |
| No-Show | not started within 10 minutes after the start time |

Admins are not limited by the per-user rules. The numbers are constants at the top of `BookingController`.

## Tech

Java 17+ (tested with JDK 21), Maven, Java Swing, SQLite (`sqlite-jdbc` 3.46.1.0), JFreeChart 1.5.4.

## Run

1. Open the project folder in VS Code (or any IDE) and run `laundry.Main`, or from a terminal:

   ```
   mvn compile org.codehaus.mojo:exec-maven-plugin:3.1.0:java -Dexec.mainClass=laundry.Main
   ```

2. The database file `laundry.db` is created in the project folder on the first run.
3. If the table structure changes, delete `laundry.db` and run again.

Default account: `admin` / `admin123`. After pressing **Load Demo Data** (Admin > Statistics) there are also `demo1` ... `demo8`, all with the password `demo123`.

## Project structure (MVC)

```
src/main/java/laundry
├── Main.java
├── model         User, Machine, Booking, UsageLog
├── view          LoginFrame, MainFrame, TimelineTab, TimelinePanel, MyBookingsTab,
│                 AdminTab, AdminBookingsTab, AdminUsersTab, AdminMachinesTab,
│                 AdminLogsTab, AdminStatsTab
├── controller    AuthController, BookingController, AdminController
├── dao           UserDAO, MachineDAO, BookingDAO, UsageLogDAO
└── util          DBConnection, PasswordUtil, DateTimeUtil, DemoData
```

- **Model**: plain objects that hold the data and small rules (for example `Booking.overlaps()`).
- **View**: Swing screens. They only show data and call controllers; they contain no SQL.
- **Controller**: all rules and calculations (booking rules, late-start shifting, maintenance, Earliest Available, statistics). `AdminController` checks that the user is an Admin before every method.
- **DAO**: all SQL. Every table has an `is_deleted` column, so deleting a record is a soft delete.

## Database (4 tables)

| Table | Main columns |
|---|---|
| `users` | user_id, username (unique), password_hash, name, room_no, role, is_deleted |
| `machines` | machine_id, name, type, size, price, cycle_min, status, is_deleted |
| `bookings` | booking_id, user_id, machine_id, start_time, end_time, status, started_at, note, is_deleted |
| `usage_logs` | log_id, booking_id, actual_min, created_at, is_deleted |

Booking status: Booked, In Use, Completed, Cancelled, No-Show. Machine status: Active, Maintenance.

## Limitations

- It is a desktop program, so it cannot push notifications; a user sees changes to their bookings the next time the My Bookings tab refreshes (every 30 seconds) or after login.
- The system cannot detect whether a machine is really running; it relies on users pressing Start and Complete.
- Prices and cycle times are sample values.
