package chargegrid;

import java.util.Comparator;

/** Sorts vehicles by owner name (A-Z, ignoring case). */
public class OwnerNameComparator implements Comparator<Vehicle> {

    @Override
    public int compare(Vehicle a, Vehicle b) {
        return a.getOwnerName().compareToIgnoreCase(b.getOwnerName());
    }
}
