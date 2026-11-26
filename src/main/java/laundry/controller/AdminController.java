package laundry.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import laundry.dao.BookingDAO;
import laundry.dao.MachineDAO;
import laundry.dao.UsageLogDAO;
import laundry.dao.UserDAO;
import laundry.model.Booking;
import laundry.model.Machine;
import laundry.model.User;
import laundry.util.PasswordUtil;

public class AdminController {

    private static final String DENIED = "Admin access required.";

    private final User actor;
    private final UserDAO userDAO = new UserDAO();
    private final MachineDAO machineDAO = new MachineDAO();
    private final BookingDAO bookingDAO = new BookingDAO();
    private final UsageLogDAO usageLogDAO = new UsageLogDAO();
    private final AuthController auth = new AuthController();

    // Result of switching a machine's status: an error text (null = success),
    // and how many upcoming bookings were moved to another machine / cancelled
    public static class MaintenanceResult {
        private final String error;
        private final int moved;
        private final int cancelled;

        public MaintenanceResult(String error, int moved, int cancelled) {
            this.error = error;
            this.moved = moved;
            this.cancelled = cancelled;
        }

        public String getError() { return error; }
        public int getMoved() { return moved; }
        public int getCancelled() { return cancelled; }
    }

    public AdminController(User actor) { this.actor = actor; }

    // Every method checks this first, so a normal user can never use admin features
    private boolean isAdmin() { return actor != null && actor.isAdmin(); }

    // ---------- Users ----------
    public List<User> getUsers() {
        return isAdmin() ? userDAO.getAll() : new ArrayList<>();
    }

    public List<User> searchUsers(String keyword) {
        if (!isAdmin()) return new ArrayList<>();
        return keyword == null || keyword.isBlank() ? userDAO.getAll() : userDAO.search(keyword.trim());
    }

    // Admins can create both User and Admin accounts
    public String addUser(String username, String password, String name, String roomNo, String role) {
        if (!isAdmin()) return DENIED;
        if (!User.ROLE_ADMIN.equals(role) && !User.ROLE_USER.equals(role)) {
            return "Role must be Admin or User.";
        }
        return auth.createAccount(username, password, password, name, roomNo, role);
    }

    public String editUser(int userId, String name, String roomNo) {
        if (!isAdmin()) return DENIED;
        if (name.isBlank() || roomNo.isBlank()) return "Name and room number cannot be empty.";
        return userDAO.update(userId, name.trim(), roomNo.trim()) ? null : "Failed to update user.";
    }

    public String resetPassword(int userId, String newPassword) {
        if (!isAdmin()) return DENIED;
        if (newPassword.length() < 6) return "Password must be at least 6 characters.";
        return userDAO.updatePassword(userId, PasswordUtil.hash(newPassword))
                ? null : "Failed to reset password.";
    }

    // Soft delete. The user's upcoming bookings are cancelled so they stop blocking machines.
    public String deleteUser(int userId) {
        if (!isAdmin()) return DENIED;
        if (userId == actor.getUserId()) return "You cannot delete your own account.";
        for (Booking b : bookingDAO.getByUser(userId)) {
            if (Booking.STATUS_BOOKED.equals(b.getStatus())) {
                bookingDAO.setStatus(b.getBookingId(), Booking.STATUS_CANCELLED);
            }
        }
        return userDAO.softDelete(userId) ? null : "Failed to delete user.";
    }

    // ---------- Machines ----------
    public List<Machine> getMachines() {
        return isAdmin() ? machineDAO.getAll() : new ArrayList<>();
    }

    public List<Machine> searchMachines(String keyword) {
        if (!isAdmin()) return new ArrayList<>();
        return keyword == null || keyword.isBlank()
                ? machineDAO.getAll() : machineDAO.search(keyword.trim());
    }

    public String addMachine(String name, String type, String size, String priceText, String cycleText) {
        if (!isAdmin()) return DENIED;
        String error = checkMachineFields(name, type, size);
        if (error != null) return error;
        Double price = parsePrice(priceText);
        if (price == null) return "Price must be a number between 0 and 100.";
        Integer cycle = parseCycle(cycleText);
        if (cycle == null) return "Cycle time must be a whole number between 5 and 240 minutes.";
        return machineDAO.insert(name.trim(), type, size, price, cycle) ? null : "Failed to save machine.";
    }

    public String editMachine(int machineId, String name, String type, String size,
                              String priceText, String cycleText) {
        if (!isAdmin()) return DENIED;
        String error = checkMachineFields(name, type, size);
        if (error != null) return error;
        Double price = parsePrice(priceText);
        if (price == null) return "Price must be a number between 0 and 100.";
        Integer cycle = parseCycle(cycleText);
        if (cycle == null) return "Cycle time must be a whole number between 5 and 240 minutes.";
        return machineDAO.update(machineId, name.trim(), type, size, price, cycle)
                ? null : "Failed to update machine.";
    }

    // Soft delete, but not while the machine still has upcoming bookings
    public String deleteMachine(int machineId) {
        if (!isAdmin()) return DENIED;
        LocalDateTime now = LocalDateTime.now();
        for (Booking b : bookingDAO.getAll()) {
            if (b.getMachineId() == machineId && b.isActive() && b.getEndTime().isAfter(now)) {
                return "This machine still has active bookings. Cancel them first.";
            }
        }
        return machineDAO.softDelete(machineId) ? null : "Failed to delete machine.";
    }

    // How many upcoming Booked bookings would be affected if this machine goes into
    // maintenance (shown in the confirmation window before the change)
    public int countAffectedBookings(int machineId) {
        if (!isAdmin()) return 0;
        return bookingDAO.getUpcomingBooked(machineId, LocalDateTime.now()).size();
    }

    // Switches a machine between Active and Maintenance.
    // Going into Maintenance: a machine that is In Use is left to finish. Each upcoming Booked
    // booking is moved to another Active machine of the same type and size that is free at the
    // same time; if none is free, the booking is cancelled (status Cancelled, not a soft
    // delete) and the reason is written in its note.
    public MaintenanceResult setMachineStatus(int machineId, String status) {
        if (!isAdmin()) return new MaintenanceResult(DENIED, 0, 0);
        if (!Machine.STATUS_ACTIVE.equals(status) && !Machine.STATUS_MAINTENANCE.equals(status)) {
            return new MaintenanceResult("Status must be Active or Maintenance.", 0, 0);
        }
        Machine machine = machineDAO.findById(machineId);
        if (machine == null) return new MaintenanceResult("Machine not found.", 0, 0);
        if (status.equals(machine.getStatus())) return new MaintenanceResult(null, 0, 0);
        if (!machineDAO.setStatus(machineId, status)) {
            return new MaintenanceResult("Failed to change the machine status.", 0, 0);
        }
        if (Machine.STATUS_ACTIVE.equals(status)) return new MaintenanceResult(null, 0, 0);

        // The machine is already Maintenance now, so it is not in this list
        List<Machine> others = machineDAO.getByTypeAndSize(machine.getType(), machine.getSize());
        int moved = 0;
        int cancelled = 0;
        for (Booking b : bookingDAO.getUpcomingBooked(machineId, LocalDateTime.now())) {
            boolean placed = false;
            for (Machine other : others) {
                if (other.getMachineId() == machineId) continue;
                if (!bookingDAO.hasOverlap(other.getMachineId(), b.getStartTime(),
                        b.getEndTime(), b.getBookingId())) {
                    bookingDAO.relocate(b.getBookingId(), other.getMachineId(),
                            "Moved from " + machine.getName() + " (maintenance)");
                    moved++;
                    placed = true;
                    break;
                }
            }
            if (!placed) {
                bookingDAO.cancelWithNote(b.getBookingId(),
                        "Cancelled: " + machine.getName() + " is under maintenance");
                cancelled++;
            }
        }
        return new MaintenanceResult(null, moved, cancelled);
    }

    private String checkMachineFields(String name, String type, String size) {
        if (name.isBlank()) return "Machine name cannot be empty.";
        if (!Machine.TYPE_WASHER.equals(type) && !Machine.TYPE_DRYER.equals(type)) {
            return "Type must be Washer or Dryer.";
        }
        if (!Machine.SIZE_SMALL.equals(size) && !Machine.SIZE_LARGE.equals(size)) {
            return "Size must be Small or Large.";
        }
        return null;
    }

    private Double parsePrice(String text) {
        try {
            double p = Double.parseDouble(text.trim());
            return (p > 0 && p <= 100) ? p : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseCycle(String text) {
        try {
            int c = Integer.parseInt(text.trim());
            return (c >= 5 && c <= 240) ? c : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---------- Bookings ----------
    // Empty keyword returns every booking
    public List<Booking> getAllBookings(String keyword) {
        if (!isAdmin()) return new ArrayList<>();
        return keyword == null || keyword.isBlank()
                ? bookingDAO.getAll() : bookingDAO.search(keyword.trim());
    }

    // Move a booking to another machine / start time (the end time follows the machine's cycle)
    public String editBooking(int bookingId, int machineId, LocalDateTime start) {
        if (!isAdmin()) return DENIED;
        Booking b = bookingDAO.findById(bookingId);
        if (b == null) return "Booking not found.";
        if (!b.isActive()) return "Only Booked or In Use bookings can be edited.";
        Machine m = machineDAO.findById(machineId);
        if (m == null) return "Machine not found.";
        if (m.isMaintenance() && m.getMachineId() != b.getMachineId()) {
            return "That machine is under maintenance.";
        }

        LocalDateTime end = start.plusMinutes(m.getCycleMin());
        LocalDateTime open = start.toLocalDate().atTime(BookingController.OPEN_HOUR, 0);
        LocalDateTime close = start.toLocalDate().atTime(BookingController.CLOSE_HOUR, 0);
        if (start.isBefore(open) || end.isAfter(close)) {
            return String.format("Bookings must fit between %02d:00 and %02d:00.",
                    BookingController.OPEN_HOUR, BookingController.CLOSE_HOUR);
        }
        return bookingDAO.update(bookingId, machineId, start, end)
                ? null : "That machine is already booked at that time.";
    }

    public String deleteBooking(int bookingId) {
        if (!isAdmin()) return DENIED;
        return bookingDAO.softDelete(bookingId) ? null : "Failed to delete booking.";
    }

    // ---------- Usage logs ----------
    // Each row: {log id, user name, room, machine, booking start, actual minutes, logged at}
    public List<Object[]> getLogs(String keyword) {
        if (!isAdmin()) return new ArrayList<>();
        return usageLogDAO.getAllDetailed(keyword == null ? "" : keyword.trim());
    }

    public String editLogMinutes(int logId, String minutesText) {
        if (!isAdmin()) return DENIED;
        int minutes;
        try {
            minutes = Integer.parseInt(minutesText.trim());
        } catch (NumberFormatException e) {
            return "Minutes must be a whole number.";
        }
        if (minutes < 1 || minutes > 240) return "Minutes must be between 1 and 240.";
        return usageLogDAO.updateMinutes(logId, minutes) ? null : "Failed to update the log.";
    }

    public String deleteLog(int logId) {
        if (!isAdmin()) return DENIED;
        return usageLogDAO.softDelete(logId) ? null : "Failed to delete the log.";
    }

    // ---------- Calculation module: statistics ----------
    // {number of logs, total minutes}
    public int[] getUsageStats() {
        return isAdmin() ? usageLogDAO.getStats() : new int[]{0, 0};
    }

    public double getAverageMinutes() {
        int[] s = getUsageStats();
        return s[0] == 0 ? 0 : (double) s[1] / s[0];
    }

    // Each row: {machine name, completed uses, revenue}
    public List<Object[]> getRevenueByMachine() {
        return isAdmin() ? bookingDAO.getRevenueByMachine() : new ArrayList<>();
    }

    public double getTotalRevenue() {
        double total = 0;
        for (Object[] row : getRevenueByMachine()) total += (Double) row[2];
        return total;
    }
}
