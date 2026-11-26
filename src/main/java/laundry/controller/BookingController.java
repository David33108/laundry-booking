package laundry.controller;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import laundry.dao.BookingDAO;
import laundry.dao.MachineDAO;
import laundry.dao.UsageLogDAO;
import laundry.dao.UserDAO;
import laundry.model.Booking;
import laundry.model.Machine;
import laundry.model.User;

public class BookingController {

    // ---------- Booking rules (change the numbers here) ----------
    public static final int OPEN_HOUR = 7;            // machines open at 07:00
    public static final int CLOSE_HOUR = 23;          // booking must end by 23:00
    public static final int MAX_ACTIVE_BOOKINGS = 2;  // per user at the same time
    public static final int MAX_DAYS_AHEAD = 3;       // how far ahead a user can book
    public static final int CANCEL_LOCK_MIN = 15;     // no cancelling this close to the start
    public static final int NO_SHOW_GRACE_MIN = 10;   // not started within 10 min -> No-Show
    public static final int EARLY_START_MIN = 10;     // can press Start 10 min before the slot
    public static final int STEP_MIN = 5;             // search step for "Earliest Available"

    private static final String DELAY_PREFIX = "Delayed +";
    private static final DateTimeFormatter HOUR_MIN = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingDAO bookingDAO = new BookingDAO();
    private final MachineDAO machineDAO = new MachineDAO();
    private final UserDAO userDAO = new UserDAO();
    private final UsageLogDAO usageLogDAO = new UsageLogDAO();

    // Result of "Earliest Available": which machine and when
    public static class Suggestion {
        private final Machine machine;
        private final LocalDateTime start;

        public Suggestion(Machine machine, LocalDateTime start) {
            this.machine = machine;
            this.start = start;
        }

        public Machine getMachine() { return machine; }
        public LocalDateTime getStart() { return start; }
    }

    // ---------- Reading data for the screens ----------
    public List<Machine> getMachines() { return machineDAO.getAll(); }

    public Map<Integer, Machine> getMachineMap() {
        Map<Integer, Machine> map = new HashMap<>();
        for (Machine m : machineDAO.getAll()) map.put(m.getMachineId(), m);
        return map;
    }

    // Only the Admin screen should show these names; the User timeline must not use them
    public Map<Integer, String> getUserLabels() {
        Map<Integer, String> map = new HashMap<>();
        for (User u : userDAO.getAll()) map.put(u.getUserId(), u.toString());
        return map;
    }

    public List<Booking> getBookingsForDate(LocalDate date) {
        releaseNoShows();
        return bookingDAO.getForDate(date);
    }

    public List<Booking> getMyBookings(User user) {
        releaseNoShows();
        return bookingDAO.getByUser(user.getUserId());
    }

    // Booked bookings that were not started within the grace period become No-Show,
    // which frees the slot for other people. Returns how many were released.
    public int releaseNoShows() {
        return bookingDAO.markNoShows(LocalDateTime.now().minusMinutes(NO_SHOW_GRACE_MIN));
    }

    // ---------- Booking ----------
    // Returns null on success, or the reason the booking was refused.
    // A normal user can only book for themselves; an Admin can book for anyone
    // and is not limited by the per-user rules.
    public String book(User actor, int userId, int machineId, LocalDateTime start) {
        releaseNoShows();
        if (!actor.isAdmin() && actor.getUserId() != userId) {
            return "You can only book for yourself.";
        }
        Machine machine = machineDAO.findById(machineId);
        if (machine == null) return "Machine not found.";
        if (machine.isMaintenance()) return "This machine is under maintenance.";
        if (userDAO.findById(userId) == null) return "User not found.";

        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(machine.getCycleMin());

        if (start.isBefore(now)) return "You cannot book a time in the past.";

        LocalDateTime open = start.toLocalDate().atTime(OPEN_HOUR, 0);
        LocalDateTime close = start.toLocalDate().atTime(CLOSE_HOUR, 0);
        if (start.isBefore(open) || end.isAfter(close)) {
            return String.format("Bookings must fit between %02d:00 and %02d:00.",
                    OPEN_HOUR, CLOSE_HOUR);
        }

        if (!actor.isAdmin()) {
            if (start.toLocalDate().isAfter(LocalDate.now().plusDays(MAX_DAYS_AHEAD))) {
                return "You can only book up to " + MAX_DAYS_AHEAD + " days ahead.";
            }
            List<Booking> active = activeBookingsOf(userId);
            if (active.size() >= MAX_ACTIVE_BOOKINGS) {
                return "You already have " + MAX_ACTIVE_BOOKINGS
                        + " active bookings. Finish or cancel one first.";
            }
            for (Booking b : active) {
                if (b.overlaps(start, end)) {
                    return "You already have a booking at that time on another machine.";
                }
            }
        }

        int id = bookingDAO.insert(userId, machineId, start, end);
        return id > 0 ? null : "This machine is already booked at that time.";
    }

    // The user presses Start at the machine.
    // The end time becomes the real start time + the machine's cycle. If that pushes into
    // the next booking on the same machine, the following bookings are moved later.
    public String startUsing(User actor, int bookingId) {
        releaseNoShows();
        Booking b = bookingDAO.findById(bookingId);
        if (b == null) return "Booking not found.";
        if (!actor.isAdmin() && b.getUserId() != actor.getUserId()) return "This is not your booking.";
        if (Booking.STATUS_NO_SHOW.equals(b.getStatus())) {
            return "This booking was released because it was not started in time.";
        }
        if (!Booking.STATUS_BOOKED.equals(b.getStatus())) {
            return "Only a Booked booking can be started (current status: " + b.getStatus() + ").";
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime earliest = b.getStartTime().minusMinutes(EARLY_START_MIN);
        if (now.isBefore(earliest)) {
            return "Too early. You can start from " + earliest.format(HOUR_MIN) + ".";
        }
        Machine machine = machineDAO.findById(b.getMachineId());
        if (machine == null) return "Machine not found.";
        if (machine.isMaintenance()) return "This machine is under maintenance.";

        LocalDateTime actualStart = now.withSecond(0).withNano(0);
        LocalDateTime newEnd = actualStart.plusMinutes(machine.getCycleMin());
        if (!bookingDAO.markStarted(bookingId, actualStart, newEnd)) {
            return "Failed to start the booking.";
        }
        shiftFollowing(b, newEnd);
        return null;
    }

    // The user finishes: writes the usage log (actual minutes) and marks the booking Completed
    public String complete(User actor, int bookingId) {
        Booking b = bookingDAO.findById(bookingId);
        if (b == null) return "Booking not found.";
        if (!actor.isAdmin() && b.getUserId() != actor.getUserId()) return "This is not your booking.";
        if (!Booking.STATUS_IN_USE.equals(b.getStatus())) {
            return "Press Start first. Only an In Use booking can be completed.";
        }
        if (usageLogDAO.existsForBooking(bookingId)) return "This booking is already logged.";

        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        long minutes = b.getStartedAt() == null ? 1
                : Duration.between(b.getStartedAt(), now).toMinutes();
        int actual = (int) Math.max(1, minutes);

        if (usageLogDAO.insert(bookingId, actual, now) < 0) return "Failed to save the usage log.";
        return bookingDAO.setStatus(bookingId, Booking.STATUS_COMPLETED)
                ? null : "Failed to complete the booking.";
    }

    public String cancel(User actor, int bookingId) {
        releaseNoShows();
        Booking b = bookingDAO.findById(bookingId);
        if (b == null) return "Booking not found.";
        if (!actor.isAdmin() && b.getUserId() != actor.getUserId()) return "This is not your booking.";

        boolean cancellable = Booking.STATUS_BOOKED.equals(b.getStatus())
                || (actor.isAdmin() && Booking.STATUS_IN_USE.equals(b.getStatus()));
        if (!cancellable) return "This booking cannot be cancelled (status: " + b.getStatus() + ").";

        if (!actor.isAdmin()
                && LocalDateTime.now().isAfter(b.getStartTime().minusMinutes(CANCEL_LOCK_MIN))) {
            return "You cannot cancel within " + CANCEL_LOCK_MIN
                    + " minutes of the start time. Please contact an admin.";
        }
        return bookingDAO.setStatus(bookingId, Booking.STATUS_CANCELLED)
                ? null : "Failed to cancel the booking.";
    }

    // ---------- Late start: push the following bookings later ----------
    // "freeFrom" is when the machine becomes free again (the new end time of the booking
    // that just started). Every Booked booking after it that now clashes is moved to start
    // right after the one before it (chain reaction). A booking pushed past closing time
    // is cancelled with a note.
    private void shiftFollowing(Booking started, LocalDateTime freeFrom) {
        LocalDateTime cursor = freeFrom;
        List<Booking> following = bookingDAO.getBookedFrom(
                started.getMachineId(), started.getStartTime(), started.getBookingId());

        for (Booking next : following) {
            // No clash: this one and everything after it can stay where they are
            if (!next.getStartTime().isBefore(cursor)) break;

            long duration = Duration.between(next.getStartTime(), next.getEndTime()).toMinutes();
            LocalDateTime newStart = cursor;
            LocalDateTime newEnd = newStart.plusMinutes(duration);
            LocalDateTime close = newStart.toLocalDate().atTime(CLOSE_HOUR, 0);

            boolean otherDay = !newStart.toLocalDate().equals(next.getStartTime().toLocalDate());
            if (otherDay || newEnd.isAfter(close)) {
                bookingDAO.cancelWithNote(next.getBookingId(),
                        "Cancelled: delay pushed it past closing time");
                continue;
            }

            long thisDelay = Duration.between(next.getStartTime(), newStart).toMinutes();
            long totalDelay = previousDelay(next.getNote()) + thisDelay;
            bookingDAO.shift(next.getBookingId(), newStart, newEnd,
                    DELAY_PREFIX + totalDelay + " min");
            cursor = newEnd;
        }
    }

    // Reads the minutes out of an earlier note such as "Delayed +9 min" (0 if there is none)
    private long previousDelay(String note) {
        if (note == null || !note.startsWith(DELAY_PREFIX)) return 0;
        try {
            return Long.parseLong(note.substring(DELAY_PREFIX.length()).replace("min", "").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------- Calculation module: Earliest Available ----------
    // Looks at every Active machine of the chosen type and size (machines under maintenance
    // are skipped) and finds the earliest start time where the machine is free for a full
    // cycle (and the user has no clash of their own).
    // Returns null if nothing is free in the next MAX_DAYS_AHEAD days.
    public Suggestion findEarliest(User user, String type, String size) {
        releaseNoShows();
        List<Machine> machines = machineDAO.getByTypeAndSize(type, size);
        if (machines.isEmpty()) return null;

        LocalDate lastDay = LocalDate.now().plusDays(MAX_DAYS_AHEAD);

        // Load all active bookings in the search window once, then work in memory
        List<Booking> taken = new ArrayList<>();
        for (LocalDate d = LocalDate.now(); !d.isAfter(lastDay); d = d.plusDays(1)) {
            for (Booking b : bookingDAO.getForDate(d)) {
                if (b.isActive()) taken.add(b);
            }
        }
        List<Booking> mine = user.isAdmin() ? new ArrayList<>() : activeBookingsOf(user.getUserId());

        LocalDateTime from = roundUp(LocalDateTime.now().withSecond(0).withNano(0));
        Suggestion best = null;

        for (Machine m : machines) {
            LocalDateTime t = from;
            while (!t.toLocalDate().isAfter(lastDay)) {
                LocalDateTime end = t.plusMinutes(m.getCycleMin());
                LocalDateTime open = t.toLocalDate().atTime(OPEN_HOUR, 0);
                LocalDateTime close = t.toLocalDate().atTime(CLOSE_HOUR, 0);

                if (t.isBefore(open)) { t = open; continue; }
                if (end.isAfter(close)) {
                    t = t.toLocalDate().plusDays(1).atTime(OPEN_HOUR, 0);
                    continue;
                }
                if (isMachineFree(m.getMachineId(), t, end, taken) && isUserFree(mine, t, end)) {
                    if (best == null || t.isBefore(best.getStart())) {
                        best = new Suggestion(m, t);
                    }
                    break;
                }
                t = t.plusMinutes(STEP_MIN);
            }
        }
        return best;
    }

    // ---------- Helpers ----------
    // Bookings that are Booked / In Use and have not ended yet
    private List<Booking> activeBookingsOf(int userId) {
        List<Booking> result = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (Booking b : bookingDAO.getByUser(userId)) {
            if (b.isActive() && b.getEndTime().isAfter(now)) result.add(b);
        }
        return result;
    }

    private boolean isMachineFree(int machineId, LocalDateTime start, LocalDateTime end,
                                  List<Booking> taken) {
        for (Booking b : taken) {
            if (b.getMachineId() == machineId && b.overlaps(start, end)) return false;
        }
        return true;
    }

    private boolean isUserFree(List<Booking> mine, LocalDateTime start, LocalDateTime end) {
        for (Booking b : mine) {
            if (b.overlaps(start, end)) return false;
        }
        return true;
    }

    // Rounds up to the next multiple of STEP_MIN (10:07 -> 10:10)
    private LocalDateTime roundUp(LocalDateTime t) {
        int rem = t.getMinute() % STEP_MIN;
        return rem == 0 ? t : t.plusMinutes(STEP_MIN - rem);
    }
}
