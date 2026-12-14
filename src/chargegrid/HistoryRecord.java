package chargegrid;

/**
 * One row of the charging_history table (ResultSet -> Java object mapping).
 */
public class HistoryRecord {

    private final int billNo;
    private final String vehicleNo;
    private String ownerName;
    private final int startCharge;
    private final int targetCharge;
    private final boolean priority;
    private final double amount;
    private int slotNo;
    private String status;
    private final String createdAt;

    public HistoryRecord(int billNo, String vehicleNo, String ownerName, int startCharge,
                         int targetCharge, boolean priority, double amount, int slotNo,
                         String status, String createdAt) {
        this.billNo = billNo;
        this.vehicleNo = vehicleNo;
        this.ownerName = ownerName;
        this.startCharge = startCharge;
        this.targetCharge = targetCharge;
        this.priority = priority;
        this.amount = amount;
        this.slotNo = slotNo;
        this.status = status;
        this.createdAt = createdAt;
    }

    public int getBillNo() {
        return billNo;
    }

    public String getVehicleNo() {
        return vehicleNo;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public void setSlotNo(int slotNo) {
        this.slotNo = slotNo;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public static String header() {
        return String.format("%-7s %-12s %-16s %-9s %-9s %-10s %-5s %-10s %s",
                "Bill#", "Vehicle", "Owner", "Charge", "Type", "Amount", "Slot", "Status", "Date/Time");
    }

    @Override
    public String toString() {
        return String.format("%-7d %-12s %-16s %-9s %-9s %-10.2f %-5s %-10s %s",
                billNo, vehicleNo, ownerName, startCharge + "->" + targetCharge + "%",
                priority ? "PRIORITY" : "REGULAR", amount,
                slotNo > 0 ? String.valueOf(slotNo) : "-", status, createdAt);
    }
}
