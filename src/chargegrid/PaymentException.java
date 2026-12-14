package chargegrid;

/** Thrown when the payment amount is not enough for the bill. */
public class PaymentException extends ChargeGridException {

    public PaymentException(String message) {
        super(message);
    }
}
