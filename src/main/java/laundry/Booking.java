package laundry;

public class Booking {
    private int bookingId;
    private int userId;
    private int machineId;
    private String bookingDate;
    private int timeSlot;
    private boolean deleted;

    public Booking(int bookingId, int userId, int machineId,
                   String bookingDate, int timeSlot, boolean deleted) {
        this.bookingId = bookingId;
        this.userId = userId;
        this.machineId = machineId;
        this.bookingDate = bookingDate;
        this.timeSlot = timeSlot;
        this.deleted = deleted;
    }

    public int getBookingId() { return bookingId; }
    public int getUserId() { return userId; }
    public int getMachineId() { return machineId; }
    public String getBookingDate() { return bookingDate; }
    public int getTimeSlot() { return timeSlot; }
    public boolean isDeleted() { return deleted; }

    public void setMachineId(int machineId) { this.machineId = machineId; }
    public void setBookingDate(String bookingDate) { this.bookingDate = bookingDate; }
    public void setTimeSlot(int timeSlot) { this.timeSlot = timeSlot; }

    // Example: slot 8 -> "08:00 - 09:00"
    public String getSlotLabel() {
        return String.format("%02d:00 - %02d:00", timeSlot, timeSlot + 1);
    }
}