package laundry;

public class User {
    private int userId;
    private String name;
    private String roomNo;
    private boolean deleted;

    public User(int userId, String name, String roomNo, boolean deleted) {
        this.userId = userId;
        this.name = name;
        this.roomNo = roomNo;
        this.deleted = deleted;
    }

    public int getUserId() { return userId; }
    public String getName() { return name; }
    public String getRoomNo() { return roomNo; }
    public boolean isDeleted() { return deleted; }

    public void setName(String name) { this.name = name; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }

    @Override
    public String toString() {
        return name + " (" + roomNo + ")";
    }
}