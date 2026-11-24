package laundry;

public class UsageLog {
    private int logId;
    private int bookingId;
    private int durationMin;
    private String createdAt;
    private boolean deleted;

    public UsageLog(int logId, int bookingId, int durationMin,
                    String createdAt, boolean deleted) {
        this.logId = logId;
        this.bookingId = bookingId;
        this.durationMin = durationMin;
        this.createdAt = createdAt;
        this.deleted = deleted;
    }

    public int getLogId() { return logId; }
    public int getBookingId() { return bookingId; }
    public int getDurationMin() { return durationMin; }
    public String getCreatedAt() { return createdAt; }
    public boolean isDeleted() { return deleted; }
}