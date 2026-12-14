package chargegrid;

/** Thrown when a vehicle is already registered and not yet completed. */
public class DuplicateVehicleException extends ChargeGridException {

    public DuplicateVehicleException(String message) {
        super(message);
    }
}
