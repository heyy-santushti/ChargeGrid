package chargegrid;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Simulated Battery Management System (BMS).
 * The fixed demo readings make fraud-detection scenarios repeatable.
 * Unknown vehicle numbers receive a stable simulated reading.
 * This is a college-project simulation, not a real vehicle connection.
 */
public class SimulatedBMS implements BatterySensor {
    private final Map<String, Integer> demoReadings;

    public SimulatedBMS() {
        Map<String, Integer> readings = new HashMap<String, Integer>();
        readings.put("CH01AB1234", 25);
        readings.put("PB10CD5678", 65);
        readings.put("DL8CAF0001", 40);
        // Additional repeatable demo vehicles for evaluation
        readings.put("HR26EF2345", 55);
        readings.put("RJ14GH6789", 18);
        readings.put("UP16JK4321", 72);
        readings.put("KA03LM9876", 33);
        readings.put("MH02NP2468", 47);
        readings.put("GJ01QR1357", 61);
        readings.put("TN09ST8642", 29);
        readings.put("PB11UV1122", 84);
        readings.put("CH03WX5566", 12);
        readings.put("DL01YZ7788", 93);
        demoReadings = Collections.unmodifiableMap(readings);
    }

    @Override
    public int readBatteryPercentage(String vehicleNo) throws SensorException {
        if (vehicleNo == null || vehicleNo.trim().isEmpty()) {
            throw new SensorException("BMS cannot identify a vehicle without its registration number.");
        }

        String key = vehicleNo.trim().toUpperCase();
        Integer knownReading = demoReadings.get(key);
        int reading;
        if (knownReading != null) {
            reading = knownReading.intValue();
        } else {
            // Stable value between 15% and 75%, so the same demo vehicle
            // always produces the same simulated BMS reading.
            reading = 15 + Math.floorMod(key.hashCode(), 61);
        }

        if (reading < 0 || reading > 100) {
            throw new SensorException("BMS returned an invalid battery percentage.");
        }
        return reading;
    }
}
