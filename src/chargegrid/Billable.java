package chargegrid;

/**
 * Interface (abstraction): anything that can be billed.
 */
public interface Billable {

    /** Calculates and returns the final payable amount. */
    double calculateAmount();

    /** Returns a printable bill / receipt. */
    String generateReceipt();
}
