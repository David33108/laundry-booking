package laundry.model;

import java.time.LocalDateTime;

public class Booking {

    public static final String STATUS_BOOKED = "Booked";
    public static final String STATUS_IN_USE = "In Use";
    public static final String STATUS_COMPLETED = "Completed";
    public static final String STATUS_CANCELLED = "Cancelled";
    public static final String STATUS_NO_SHOW = "No-Show";

    private int bookingId;
    private int userId;
    private int machineId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status;
    private LocalDateTime startedAt;
    private String note;
    private boolean deleted;

    public Booking(int bookingId, int userId, int machineId, LocalDateTime startTime,
                   LocalDateTime endTime, String status, LocalDateTime startedAt,
                   String note, boolean deleted) {
        this.bookingId = bookingId;
        this.userId = userId;
        this.machineId = machineId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.startedAt = startedAt;
        this.note = note == null ? "" : note;
        this.deleted = deleted;
    }

    public int getBookingId() { return bookingId; }
    public int getUserId() { return userId; }
    public int getMachineId() { return machineId; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public String getStatus() { return status; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public String getNote() { return note; }
    public boolean isDeleted() { return deleted; }

    public void setStatus(String status) { this.status = status; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public void setNote(String note) { this.note = note == null ? "" : note; }

    // An active booking still blocks the machine (Booked or In Use)
    public boolean isActive() {
        return STATUS_BOOKED.equals(status) || STATUS_IN_USE.equals(status);
    }

    // Two bookings on the same machine overlap if each one starts before the other ends
    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return startTime.isBefore(otherEnd) && otherStart.isBefore(endTime);
    }
}
