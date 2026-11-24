package laundry;

public class Machine {
    private int machineId;
    private String type;
    private String status;
    private boolean deleted;

    public Machine(int machineId, String type, String status, boolean deleted) {
        this.machineId = machineId;
        this.type = type;
        this.status = status;
        this.deleted = deleted;
    }

    public int getMachineId() { return machineId; }
    public String getType() { return type; }
    public String getStatus() { return status; }
    public boolean isDeleted() { return deleted; }

    public void setType(String type) { this.type = type; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return "#" + machineId + " " + type;
    }
}