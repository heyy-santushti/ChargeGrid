package chargegrid;

import java.util.Comparator;

/** Sorts vehicles by bill amount (low to high). */
public class BillAmountComparator implements Comparator<Vehicle> {

    @Override
    public int compare(Vehicle a, Vehicle b) {
        return Double.compare(a.getBill().getTotalAmount(), b.getBill().getTotalAmount());
    }
}
