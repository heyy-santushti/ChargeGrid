package chargegrid;

/** Abstraction for obtaining a vehicle battery percentage from a sensor/BMS. */
public interface BatterySensor {
    int readBatteryPercentage(String vehicleNo) throws SensorException;
}
