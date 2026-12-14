package chargegrid;

import java.util.Comparator;

/** Sorts vehicles by vehicle number (A-Z). */
public class VehicleNoComparator implements Comparator<Vehicle> {

    @Override
    public int compare(Vehicle a, Vehicle b) {
        return a.getVehicleNo().compareTo(b.getVehicleNo());
    }
}
