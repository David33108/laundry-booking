package laundry.model;

public class User {

    public static final String ROLE_ADMIN = "Admin";
    public static final String ROLE_USER = "User";

    private int userId;
    private String username;
    private String passwordHash;
    private String name;
    private String roomNo;
    private String role;
    private boolean deleted;

    public User(int userId, String username, String passwordHash, String name,
                String roomNo, String role, boolean deleted) {
        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.name = name;
        this.roomNo = roomNo;
        this.role = role;
        this.deleted = deleted;
    }

    public int getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getName() { return name; }
    public String getRoomNo() { return roomNo; }
    public String getRole() { return role; }
    public boolean isDeleted() { return deleted; }
    public boolean isAdmin() { return ROLE_ADMIN.equals(role); }

    public void setName(String name) { this.name = name; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }

    @Override
    public String toString() {
        return name + " (" + roomNo + ")";
    }
}