package laundry.model;

public class Machine {

    public static final String TYPE_WASHER = "Washer";
    public static final String TYPE_DRYER = "Dryer";
    public static final String SIZE_SMALL = "Small";
    public static final String SIZE_LARGE = "Large";
    public static final String STATUS_ACTIVE = "Active";
    public static final String STATUS_MAINTENANCE = "Maintenance";

    private int machineId;
    private String name;
    private String type;
    private String size;
    private double price;
    private int cycleMin;
    private String status;
    private boolean deleted;

    public Machine(int machineId, String name, String type, String size,
                   double price, int cycleMin, String status, boolean deleted) {
        this.machineId = machineId;
        this.name = name;
        this.type = type;
        this.size = size;
        this.price = price;
        this.cycleMin = cycleMin;
        this.status = status;
        this.deleted = deleted;
    }

    public int getMachineId() { return machineId; }
    public String getName() { return name; }
    public String getType() { return type; }
    public String getSize() { return size; }
    public double getPrice() { return price; }
    public int getCycleMin() { return cycleMin; }
    public String getStatus() { return status; }
    public boolean isDeleted() { return deleted; }

    public void setName(String name) { this.name = name; }
    public void setType(String type) { this.type = type; }
    public void setSize(String size) { this.size = size; }
    public void setPrice(double price) { this.price = price; }
    public void setCycleMin(int cycleMin) { this.cycleMin = cycleMin; }
    public void setStatus(String status) { this.status = status; }

    public boolean isMaintenance() { return STATUS_MAINTENANCE.equals(status); }

    @Override
    public String toString() {
        return name + " (RM" + String.format("%.2f", price) + ", " + cycleMin + " min)"
                + (isMaintenance() ? " [Maintenance]" : "");
    }
}
