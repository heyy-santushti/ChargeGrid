package chargegrid;

/**
 * Status constants of a vehicle in the system.
 * (static final constants + private constructor => utility class)
 */
public final class VehicleStatus {

    public static final String PAYMENT_PENDING = "PAYMENT PENDING";
    public static final String CHARGING = "CHARGING";
    public static final String WAITING = "WAITING";
    public static final String COMPLETED = "COMPLETED";

    private VehicleStatus() {
    }
}
