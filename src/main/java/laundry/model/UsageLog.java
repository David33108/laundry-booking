package laundry.model;

import java.time.LocalDateTime;

public class UsageLog {
    private int logId;
    private int bookingId;
    private int actualMin;
    private LocalDateTime createdAt;
    private boolean deleted;

    public UsageLog(int logId, int bookingId, int actualMin,
                    LocalDateTime createdAt, boolean deleted) {
        this.logId = logId;
        this.bookingId = bookingId;
        this.actualMin = actualMin;
        this.createdAt = createdAt;
        this.deleted = deleted;
    }

    public int getLogId() { return logId; }
    public int getBookingId() { return bookingId; }
    public int getActualMin() { return actualMin; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isDeleted() { return deleted; }
}