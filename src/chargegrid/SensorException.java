package chargegrid;

/** Checked exception raised when a battery sensor cannot provide a valid reading. */
public class SensorException extends Exception {
    private static final long serialVersionUID = 1L;

    public SensorException(String message) {
        super(message);
    }
}
