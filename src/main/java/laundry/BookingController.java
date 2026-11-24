package laundry;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class BookingController {

    public static final int FIRST_SLOT = 8;   // 08:00
    public static final int LAST_SLOT = 21;   // 21:00 - 22:00

    private final UserDAO userDAO = new UserDAO();
    private final MachineDAO machineDAO = new MachineDAO();
    private final BookingDAO bookingDAO = new BookingDAO();

    // ---------- Users ----------
    public List<User> getUsers() { return userDAO.getAll(); }
    public List<User> searchUsers(String keyword) { return userDAO.search(keyword); }

    public String addUser(String name, String roomNo) {
        if (name.isBlank() || roomNo.isBlank()) {
            return "Name and room number cannot be empty.";
        }
        return userDAO.insert(name.trim(), roomNo.trim()) ? null : "Failed to save user.";
    }

    public String editUser(int userId, String name, String roomNo) {
        if (name.isBlank() || roomNo.isBlank()) {
            return "Name and room number cannot be empty.";
        }
        return userDAO.update(userId, name.trim(), roomNo.trim()) ? null : "Failed to update user.";
    }

    public boolean deleteUser(int userId) { return userDAO.softDelete(userId); }

    // ---------- Machines ----------
    public List<Machine> getMachines() { return machineDAO.getAll(); }
    public List<Machine> searchMachines(String keyword) { return machineDAO.search(keyword); }

    public String addMachine(String type, String status) {
        return machineDAO.insert(type, status) ? null : "Failed to save machine.";
    }

    public String editMachine(int machineId, String type, String status) {
        return machineDAO.update(machineId, type, status) ? null : "Failed to update machine.";
    }

    public boolean deleteMachine(int machineId) { return machineDAO.softDelete(machineId); }

    // ---------- Bookings ----------
    public List<Booking> getBookings() { return bookingDAO.getAll(); }
    public List<Booking> searchBookings(String keyword) { return bookingDAO.search(keyword); }

    // Returns null on success, or an error message to show the user
    public String addBooking(int userId, int machineId, String date, int slot) {
        String error = validate(date, slot);
        if (error != null) return error;
        if (bookingDAO.isSlotTaken(machineId, date, slot)) {
            return "This machine is already booked at that time. Please choose another slot.";
        }
        return bookingDAO.insert(userId, machineId, date, slot) ? null : "Failed to save booking.";
    }

    public String editBooking(int bookingId, int machineId, String date, int slot) {
        String error = validate(date, slot);
        if (error != null) return error;
        return bookingDAO.update(bookingId, machineId, date, slot)
                ? null : "Slot is already taken, or the update failed.";
    }

    public boolean deleteBooking(int bookingId) { return bookingDAO.softDelete(bookingId); }

    private String validate(String date, int slot) {
        try {
            LocalDate d = LocalDate.parse(date);
            if (d.isBefore(LocalDate.now())) {
                return "You cannot book a date in the past.";
            }
        } catch (DateTimeParseException e) {
            return "Date format must be yyyy-MM-dd (example: 2026-11-25).";
        }
        if (slot < FIRST_SLOT || slot > LAST_SLOT) {
            return "Time slot must be between " + FIRST_SLOT + ":00 and " + (LAST_SLOT + 1) + ":00.";
        }
        return null;
    }

    // ---------- Calculation module ----------
    // Bookings per slot, for the chart
    public int[] getSlotCounts() { return bookingDAO.countBySlot(); }

    // Peak slot = the slot with the most bookings (-1 if there are no bookings)
    public int getPeakSlot() {
        int[] counts = bookingDAO.countBySlot();
        int peak = -1;
        int max = 0;
        for (int s = FIRST_SLOT; s <= LAST_SLOT; s++) {
            if (counts[s] > max) {
                max = counts[s];
                peak = s;
            }
        }
        return peak;
    }

    // Recommended slot = the slot with the fewest bookings (earliest one if tied)
    public int getRecommendedSlot() {
        int[] counts = bookingDAO.countBySlot();
        int best = FIRST_SLOT;
        for (int s = FIRST_SLOT; s <= LAST_SLOT; s++) {
            if (counts[s] < counts[best]) {
                best = s;
            }
        }
        return best;
    }

    public static String slotLabel(int slot) {
        return String.format("%02d:00 - %02d:00", slot, slot + 1);
    }
}