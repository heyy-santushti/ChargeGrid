package chargegrid;

/**
 * One charging slot = one worker thread (Runnable).
 *
 * Thread life cycle seen here:
 *   NEW            -> thread created but start() not called yet
 *   RUNNABLE       -> running / ready to run
 *   WAITING        -> slot is free, wait() inside the guarded block (waits for a vehicle)
 *   TIMED_WAITING  -> Thread.sleep() while charging the vehicle
 *   BLOCKED        -> waiting for the station's intrinsic lock
 *   TERMINATED     -> run() finished after shutdown
 *
 * Inter-thread communication (producer-consumer):
 *   main thread  = producer -> assign(vehicle) + notifyAll()
 *   slot thread  = consumer -> wait() in a guarded block until a vehicle arrives
 */
public class ChargingSlot implements Runnable {

    private final int slotNo;
    private final ChargingStation station;
    private final Thread thread;

    private Vehicle vehicle;          // guarded by "this" lock
    private boolean running = true;   // guarded by "this" lock

    public ChargingSlot(int slotNo, ChargingStation station) {
        this.slotNo = slotNo;
        this.station = station;
        this.thread = new Thread(this, "Slot-" + slotNo + "-Thread");
        this.thread.setDaemon(true);                 // daemon: does not block JVM exit
        this.thread.setPriority(Thread.NORM_PRIORITY);
    }

    public void start() {
        thread.start();
    }

    public int getSlotNo() {
        return slotNo;
    }

    public synchronized boolean isFree() {
        return vehicle == null;
    }

    public synchronized Vehicle getVehicle() {
        return vehicle;
    }

    /** Producer side: give a vehicle to this slot and wake up the slot thread. */
    public synchronized void assign(Vehicle v) {
        this.vehicle = v;
        v.setSlotNo(slotNo);
        v.setStatus(VehicleStatus.CHARGING);
        notifyAll();
    }

    /** Makes the slot free again. */
    public synchronized void release() {
        this.vehicle = null;
    }

    @Override
    public void run() {
        while (true) {
            Vehicle current;

            // ---- guarded block: wait until a vehicle is assigned ----
            synchronized (this) {
                while (vehicle == null && running) {
                    try {
                        wait();
                    } catch (InterruptedException e) {
                        running = false;
                    }
                }
                if (!running) {
                    return;
                }
                current = vehicle;
            }

            // ---- charging (outside the lock, so other threads are not blocked) ----
            boolean finished = chargeVehicle(current);
            if (!finished) {
                return;       // interrupted => shutting down
            }
            station.completeCharging(this, current);
        }
    }

    /** Charges 1% per MILLIS_PER_PERCENT ms. Returns false if interrupted. */
    private boolean chargeVehicle(Vehicle v) {
        while (v.getCurrentCharge() < v.getTargetCharge()) {
            try {
                Thread.sleep(ChargingStation.MILLIS_PER_PERCENT);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            v.incrementCharge();
        }
        return true;
    }

    /** Asks the slot thread to stop (flag + interrupt). */
    public void stop() {
        synchronized (this) {
            running = false;
            notifyAll();
        }
        thread.interrupt();
    }

    /** Waits (max 2 s) for the slot thread to die. */
    public void waitForStop() {
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public String getThreadInfo() {
        return String.format("%-14s state=%-13s priority=%d  daemon=%-5b alive=%b",
                thread.getName(), thread.getState(), thread.getPriority(),
                thread.isDaemon(), thread.isAlive());
    }
}
