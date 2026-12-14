package chargegrid;

/** Thrown when a vehicle / pending bill is not found. */
public class VehicleNotFoundException extends ChargeGridException {

    public VehicleNotFoundException(String message) {
        super(message);
    }
}
