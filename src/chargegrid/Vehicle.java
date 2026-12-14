package chargegrid;

/**
 * A vehicle that wants to charge.
 * Implements Comparable so that the waiting PriorityQueue serves
 * PRIORITY vehicles first, and then the one who started waiting earlier.
 *
 * currentCharge / status / slotNo are changed by slot threads and read by
 * the main thread, so their getters/setters are synchronized.
 */
public class Vehicle implements Comparable<Vehicle> {

    private final String vehicleNo;
    private final String ownerName;
    private final int initialCharge; // verified BMS reading used for billing
    private final int claimedCharge;  // value entered by the customer
    private final int targetCharge;
    private final boolean priority;

    private int currentCharge;
    private String status;
    private int slotNo;      // 0 => no slot yet
    private int waitSeq;     // order in which vehicle entered waiting queue
    private Bill bill;

    public Vehicle(String vehicleNo, String ownerName, int currentCharge,
                   int claimedCharge, int targetCharge, boolean priority) {
        this.vehicleNo = vehicleNo;
        this.ownerName = ownerName;
        this.initialCharge = currentCharge;
        this.claimedCharge = claimedCharge;
        this.currentCharge = currentCharge;
        this.targetCharge = targetCharge;
        this.priority = priority;
        this.status = VehicleStatus.PAYMENT_PENDING;
    }

    // ---------- simple getters (final fields) ----------
    public String getVehicleNo() {
        return vehicleNo;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public int getInitialCharge() {
        return initialCharge;
    }

    public int getClaimedCharge() {
        return claimedCharge;
    }

    public boolean hasChargeMismatch() {
        return claimedCharge != initialCharge;
    }

    public int getTargetCharge() {
        return targetCharge;
    }

    public boolean isPriority() {
        return priority;
    }

    // ---------- shared (thread-safe) fields ----------
    public synchronized int getCurrentCharge() {
        return currentCharge;
    }

    /** Called by the slot thread: charge increases 1% at a time. */
    public synchronized void incrementCharge() {
        if (currentCharge < targetCharge) {
            currentCharge++;
        }
    }

    public synchronized String getStatus() {
        return status;
    }

    public synchronized void setStatus(String status) {
        this.status = status;
    }

    public synchronized int getSlotNo() {
        return slotNo;
    }

    public synchronized void setSlotNo(int slotNo) {
        this.slotNo = slotNo;
    }

    public synchronized int getWaitSeq() {
        return waitSeq;
    }

    public synchronized void setWaitSeq(int waitSeq) {
        this.waitSeq = waitSeq;
    }

    public Bill getBill() {
        return bill;
    }

    public void setBill(Bill bill) {
        this.bill = bill;
    }

    // ---------- Comparable ----------
    @Override
    public int compareTo(Vehicle other) {
        if (this.priority != other.priority) {
            return this.priority ? -1 : 1;           // priority vehicle first
        }
        return Integer.compare(this.getWaitSeq(), other.getWaitSeq()); // then FIFO
    }

    // ---------- Object methods ----------
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Vehicle)) {
            return false;
        }
        Vehicle other = (Vehicle) obj;
        return vehicleNo.equals(other.vehicleNo);
    }

    @Override
    public int hashCode() {
        return vehicleNo.hashCode();
    }

    @Override
    public String toString() {
        return vehicleNo + " (" + ownerName + ")" + (priority ? " [PRIORITY]" : "");
    }
}
