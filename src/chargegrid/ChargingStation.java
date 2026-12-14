package chargegrid;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.ListIterator;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * The charging station: 4 slots, waiting queue, completed list, bills.
 *
 * Collections used (and why):
 *   ArrayList<ChargingSlot>         -> the 4 slots (indexed, fixed order)
 *   PriorityQueue<Vehicle>          -> waiting vehicles, priority vehicle served first
 *   LinkedList<Vehicle>             -> completed vehicles (insertion order, ListIterator)
 *   HashMap<String, Vehicle>        -> fast lookup of a vehicle by number
 *   HashSet<String>                 -> active vehicle numbers (no duplicates)
 *   LinkedHashMap<String, Bill>     -> unpaid bills in the order they were generated
 *   TreeMap<String, Double>         -> revenue per owner, sorted by owner name
 *   Deque<String> (ArrayDeque)      -> last 10 events (newest first)
 *
 * All methods that touch shared data are synchronized (intrinsic lock of the station),
 * because the main thread and 4 slot threads use this object together.
 * Lock order is always: station lock -> slot lock -> vehicle lock (no deadlock).
 */
public class ChargingStation {

    public static final int TOTAL_SLOTS = 4;
    public static final int MILLIS_PER_PERCENT = 150;   // charging speed (1% per 150 ms)
    private static final int MAX_LOG = 10;

    private final ArrayList<ChargingSlot> slots = new ArrayList<>();
    private final PriorityQueue<Vehicle> waitingQueue = new PriorityQueue<>();
    private final LinkedList<Vehicle> completedList = new LinkedList<>();
    private final HashMap<String, Vehicle> registry = new HashMap<>();
    private final HashSet<String> activeVehicleNos = new HashSet<>();
    private final LinkedHashMap<String, Bill> pendingBills = new LinkedHashMap<>();
    private final TreeMap<String, Double> revenueByOwner = new TreeMap<>();
    private final Deque<String> eventLog = new ArrayDeque<>();

    private final BillingRepository repository;
    private int waitCounter = 0;

    public ChargingStation(BillingRepository repository) {
        this.repository = repository;
        for (int i = 1; i <= TOTAL_SLOTS; i++) {
            slots.add(new ChargingSlot(i, this));
        }
    }

    /** Starts all slot threads. */
    public void start() {
        Iterator<ChargingSlot> it = slots.iterator();
        while (it.hasNext()) {
            it.next().start();
        }
    }

    /** Stops all slot threads and waits for them (interrupt + join). */
    public void shutdown() {
        for (ChargingSlot slot : slots) {
            slot.stop();
        }
        for (ChargingSlot slot : slots) {
            slot.waitForStop();
        }
    }

    // =====================================================================
    //  REGISTRATION & PAYMENT
    // =====================================================================

    public synchronized boolean isActive(String vehicleNo) {
        return activeVehicleNos.contains(vehicleNo);
    }

    public synchronized boolean hasActiveVehicles() {
        return !activeVehicleNos.isEmpty();
    }

    /** Registers the vehicle and generates its bill (payment pending). */
    public synchronized Bill registerVehicle(Vehicle v) throws DuplicateVehicleException {
        if (activeVehicleNos.contains(v.getVehicleNo())) {
            throw new DuplicateVehicleException("Vehicle " + v.getVehicleNo()
                    + " is already in the system (charging / waiting / bill pending).");
        }
        Bill bill = new Bill(v);
        v.setBill(bill);
        v.setStatus(VehicleStatus.PAYMENT_PENDING);

        activeVehicleNos.add(v.getVehicleNo());
        registry.put(v.getVehicleNo(), v);
        pendingBills.put(v.getVehicleNo(), bill);
        addLog("Bill #" + bill.getBillNo() + " generated for " + v);
        return bill;
    }

    public synchronized Bill getPendingBill(String vehicleNo) throws VehicleNotFoundException {
        Bill bill = pendingBills.get(vehicleNo);
        if (bill == null) {
            Vehicle v = registry.get(vehicleNo);
            if (v == null) {
                throw new VehicleNotFoundException("Vehicle " + vehicleNo
                        + " is not registered. Register it first using option 1.");
            }
            throw new VehicleNotFoundException("Vehicle " + vehicleNo + " has no unpaid bill - it is already "
                    + v.getStatus() + (v.getSlotNo() > 0 ? " (Slot " + v.getSlotNo() + ")" : "") + ".");
        }
        return bill;
    }

    /** Snapshot of all unpaid bills in the order they were generated. */
    public synchronized ArrayList<Bill> getPendingBillList() {
        return new ArrayList<>(pendingBills.values());
    }

    /** Prints unpaid bills. Returns false if there are none. */
    public synchronized boolean displayPendingBills() {
        if (pendingBills.isEmpty()) {
            System.out.println("\nNo pending bills. Register a vehicle first (option 1).");
            return false;
        }
        System.out.println("\n----- PENDING BILLS -----");
        Iterator<Map.Entry<String, Bill>> it = pendingBills.entrySet().iterator();
        while (it.hasNext()) {
            Bill b = it.next().getValue();
            System.out.println(String.format("Bill #%d | %-12s | %-18s | Rs %8.2f %s",
                    b.getBillNo(), b.getVehicle().getVehicleNo(), b.getVehicle().getOwnerName(),
                    b.getTotalAmount(), b.getVehicle().isPriority() ? "| PRIORITY" : ""));
        }
        return true;
    }

    /**
     * Pays the bill, then gives the vehicle a free slot - or puts it in the waiting queue.
     * Payment comes FIRST, slot/waiting comes AFTER payment.
     */
    public String payBill(String vehicleNo, double amountPaid)
            throws VehicleNotFoundException, PaymentException {

        Bill bill;
        Vehicle v;
        String statusAfter;
        int slotAfter;
        StringBuilder msg = new StringBuilder();

        synchronized (this) {
            bill = getPendingBill(vehicleNo);                   // may throw VehicleNotFoundException
            if (amountPaid < bill.getTotalAmount()) {
                throw new PaymentException(String.format(
                        "Insufficient amount! Bill is Rs %.2f but you entered Rs %.2f.",
                        bill.getTotalAmount(), amountPaid));
            }

            pendingBills.remove(vehicleNo);
            bill.markPaid();
            v = bill.getVehicle();

            // revenue per owner (autoboxing / unboxing of Double)
            Double old = revenueByOwner.get(v.getOwnerName());
            double updated = (old == null) ? bill.getTotalAmount() : old + bill.getTotalAmount();
            revenueByOwner.put(v.getOwnerName(), updated);

            msg.append("Payment successful for Bill #").append(bill.getBillNo()).append('.');
            double change = amountPaid - bill.getTotalAmount();
            if (change > 0.001) {
                msg.append(String.format(" Change returned: Rs %.2f.", change));
            }

            ChargingSlot free = findFreeSlot();
            if (free != null) {
                free.assign(v);
                msg.append("\n>> Vehicle assigned to SLOT ").append(free.getSlotNo())
                   .append(" - charging started!");
                addLog(v + " paid and started charging in Slot " + free.getSlotNo());
            } else {
                v.setWaitSeq(++waitCounter);
                v.setStatus(VehicleStatus.WAITING);
                waitingQueue.add(v);
                msg.append("\n>> All 4 slots are FULL. Vehicle moved to WAITING state (queue position ")
                   .append(getQueuePosition(v)).append(")");
                if (v.isPriority()) {
                    msg.append(" - priority vehicles are served first");
                }
                msg.append('.');
                addLog(v + " paid and is WAITING");
            }
            statusAfter = v.getStatus();
            slotAfter = v.getSlotNo();
        }

        // database work outside the lock so threads are not blocked by slow I/O
        repository.insertBill(bill, statusAfter, slotAfter);
        return msg.toString();
    }

    // =====================================================================
    //  CALLED BY SLOT THREADS
    // =====================================================================

    /**
     * A slot finished charging: move vehicle to COMPLETED, free the slot
     * and immediately give it to the next waiting vehicle (if any).
     */
    public void completeCharging(ChargingSlot slot, Vehicle finished) {
        Vehicle next;
        synchronized (this) {
            finished.setStatus(VehicleStatus.COMPLETED);
            completedList.add(finished);
            activeVehicleNos.remove(finished.getVehicleNo());
            slot.release();
            addLog(finished + " finished charging in Slot " + slot.getSlotNo());

            next = waitingQueue.poll();
            if (next != null) {
                slot.assign(next);
                addLog(next + " moved from WAITING to Slot " + slot.getSlotNo());
            }
        }

        System.out.println("\n[Slot " + slot.getSlotNo() + "] Charging COMPLETE for " + finished
                + " (" + finished.getCurrentCharge() + "%)");
        repository.updateStatus(finished.getBill().getBillNo(), VehicleStatus.COMPLETED, slot.getSlotNo());

        if (next != null) {
            System.out.println("[Slot " + slot.getSlotNo() + "] Waiting vehicle " + next
                    + " acquired this slot and started charging.");
            repository.updateStatus(next.getBill().getBillNo(), VehicleStatus.CHARGING, slot.getSlotNo());
        }
    }

    // =====================================================================
    //  HELPERS
    // =====================================================================

    private ChargingSlot findFreeSlot() {
        Iterator<ChargingSlot> it = slots.iterator();
        while (it.hasNext()) {
            ChargingSlot slot = it.next();
            if (slot.isFree()) {
                return slot;
            }
        }
        return null;
    }

    /** Position in the waiting queue (priority aware). Uses a copy of the queue. */
    private int getQueuePosition(Vehicle v) {
        PriorityQueue<Vehicle> copy = new PriorityQueue<>(waitingQueue);
        int position = 1;
        while (!copy.isEmpty()) {
            if (copy.poll().equals(v)) {
                return position;
            }
            position++;
        }
        return -1;
    }

    /** Newest event first; keeps only the last MAX_LOG events. */
    private void addLog(String text) {
        eventLog.addFirst(text);
        if (eventLog.size() > MAX_LOG) {
            eventLog.removeLast();
        }
    }

    // =====================================================================
    //  DISPLAY
    // =====================================================================

    public synchronized void displaySlots() {
        System.out.println("\n" + Display.line('=', 70));
        System.out.println("                      CHARGING SLOTS");
        System.out.println(Display.line('=', 70));

        Iterator<ChargingSlot> it = slots.iterator();
        while (it.hasNext()) {
            ChargingSlot slot = it.next();
            Vehicle v = slot.getVehicle();
            if (v == null) {
                System.out.println("Slot " + slot.getSlotNo() + " : [ FREE ]");
            } else {
                StringBuilder sb = new StringBuilder();
                sb.append("Slot ").append(slot.getSlotNo()).append(" : ").append(v);
                sb.append("\n         ").append(Display.progressBar(v.getCurrentCharge()));
                sb.append("  target ").append(v.getTargetCharge()).append('%');
                System.out.println(sb);
            }
        }

        System.out.println("\n----- WAITING QUEUE (next to charge first) -----");
        if (waitingQueue.isEmpty()) {
            System.out.println("No vehicle is waiting.");
        } else {
            PriorityQueue<Vehicle> copy = new PriorityQueue<>(waitingQueue);
            int pos = 1;
            while (!copy.isEmpty()) {
                Vehicle v = copy.poll();
                System.out.println(pos + ". " + v + "  | " + v.getInitialCharge() + "% -> " + v.getTargetCharge() + "%");
                pos++;
            }
        }
    }

    /** Completed vehicles, latest first (ListIterator going backwards). */
    public synchronized void displayCompleted() {
        System.out.println("\n----- COMPLETED VEHICLES (latest first) -----");
        if (completedList.isEmpty()) {
            System.out.println("No vehicle has completed charging yet.");
            return;
        }
        printCompletedHeader();
        ListIterator<Vehicle> it = completedList.listIterator(completedList.size());
        int count = 0;
        while (it.hasPrevious()) {
            printCompletedRow(it.previous());
            count++;
        }
        System.out.println("Total completed: " + count);
    }

    /** Sorted report using Comparator + Collections.sort() on a copy of the list. */
    public synchronized void displayCompletedSorted(String title, Comparator<Vehicle> comparator,
                                                    boolean descending) {
        System.out.println("\n----- COMPLETED VEHICLES " + title + " -----");
        if (completedList.isEmpty()) {
            System.out.println("No vehicle has completed charging yet.");
            return;
        }
        ArrayList<Vehicle> copy = new ArrayList<>(completedList);
        Collections.sort(copy, comparator);
        if (descending) {
            Collections.reverse(copy);
        }
        printCompletedHeader();
        Iterator<Vehicle> it = copy.iterator();
        while (it.hasNext()) {
            printCompletedRow(it.next());
        }
        Vehicle costliest = Collections.max(copy, new BillAmountComparator());
        System.out.println("Highest bill: " + costliest.getVehicleNo()
                + " (Rs " + costliest.getBill().getTotalAmount() + ")");
    }

    private void printCompletedHeader() {
        System.out.println(String.format("%-12s %-18s %-12s %-6s %-10s %s",
                "Vehicle No", "Owner", "Charged", "Slot", "Type", "Bill (Rs)"));
        System.out.println(Display.line('-', 72));
    }

    private void printCompletedRow(Vehicle v) {
        System.out.println(String.format("%-12s %-18s %-12s %-6d %-10s %.2f",
                v.getVehicleNo(), v.getOwnerName(),
                v.getInitialCharge() + "%->" + v.getCurrentCharge() + "%",
                v.getSlotNo(), v.isPriority() ? "PRIORITY" : "REGULAR",
                v.getBill().getTotalAmount()));
    }

    public synchronized void displayRevenue() {
        System.out.println("\n----- REVENUE BY OWNER (paid bills, sorted by name) -----");
        if (revenueByOwner.isEmpty()) {
            System.out.println("No payments received yet.");
            return;
        }
        double total = 0;
        Iterator<Map.Entry<String, Double>> it = revenueByOwner.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Double> entry = it.next();
            System.out.println(String.format("%-20s Rs %9.2f", entry.getKey(), entry.getValue()));
            total += entry.getValue();
        }
        System.out.println(Display.line('-', 32));
        System.out.println(String.format("%-20s Rs %9.2f", "TOTAL", total));
    }

    public synchronized void displayEventLog() {
        System.out.println("\n----- RECENT ACTIVITY (newest first) -----");
        if (eventLog.isEmpty()) {
            System.out.println("No activity yet.");
            return;
        }
        Iterator<String> it = eventLog.iterator();
        int n = 1;
        while (it.hasNext()) {
            System.out.println(n + ". " + it.next());
            n++;
        }
    }

    public synchronized void displayVehicleStatus(String vehicleNo) throws VehicleNotFoundException {
        Vehicle v = registry.get(vehicleNo);
        if (v == null) {
            throw new VehicleNotFoundException("Vehicle " + vehicleNo + " was never registered.");
        }
        System.out.println("\n----- VEHICLE STATUS -----");
        System.out.println("Vehicle No : " + v.getVehicleNo());
        System.out.println("Owner      : " + v.getOwnerName());
        System.out.println("Type       : " + (v.isPriority() ? "PRIORITY" : "REGULAR"));
        System.out.println("Charge     : " + v.getCurrentCharge() + "% (target " + v.getTargetCharge() + "%)");
        System.out.println("Bill       : #" + v.getBill().getBillNo() + "  Rs " + v.getBill().getTotalAmount()
                + (v.getBill().isPaid() ? "  [PAID]" : "  [UNPAID]"));
        System.out.println("Status     : " + v.getStatus()
                + (v.getSlotNo() > 0 ? "  (Slot " + v.getSlotNo() + ")" : ""));
    }

    /** Shows life-cycle state of each slot thread. */
    public synchronized void displayThreadStates() {
        System.out.println("\n----- SLOT THREAD MONITOR -----");
        Iterator<ChargingSlot> it = slots.iterator();
        while (it.hasNext()) {
            System.out.println(it.next().getThreadInfo());
        }
        System.out.println("(WAITING = slot idle, TIMED_WAITING = charging via sleep())");
    }
}
