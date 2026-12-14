package chargegrid;

/** Thrown when the user enters invalid data (vehicle no, name, charge %). */
public class InvalidInputException extends ChargeGridException {

    public InvalidInputException(String message) {
        super(message);
    }
}
