package chargegrid;

import java.util.ArrayList;
import java.util.Iterator;

/**
 * ChargeGrid - console based EV charging slot manager.
 * Run this class (main method).
 *
 * Flow:  1) Register vehicle -> bill generated
 *        2) Pay bill         -> Slot 1-4 (if free) OR WAITING state
 *        3) When a slot finishes, the vehicle goes to COMPLETED and the
 *           free slot is acquired by the next waiting vehicle.
 */
public class ChargeGridApp {

    private final ConsoleInput input = new ConsoleInput();
    private final BillingRepository repository = new BillingRepository();
    private final ChargingStation station = new ChargingStation(repository);
    private final BatterySensor batterySensor = new SimulatedBMS();

    public static void main(String[] args) {
        new ChargeGridApp().run();
    }

    private void run() {
        printBanner();
        repository.connect();
        station.start();

        try {
            boolean exit = false;
            while (!exit) {
                showMenu();
                int choice = input.readInt("Enter your choice: ", 0, 8);
                switch (choice) {
                    case 1:
                        registerVehicle();
                        break;
                    case 2:
                        payBill();
                        break;
                    case 3:
                        station.displaySlots();
                        pause();
                        break;
                    case 4:
                        station.displayCompleted();
                        pause();
                        break;
                    case 5:
                        checkVehicleStatus();
                        pause();
                        break;
                    case 6:
                        reportsMenu();
                        break;
                    case 7:
                        historyMenu();
                        break;
                    case 8:
                        station.displayThreadStates();
                        pause();
                        break;
                    case 0:
                        if (station.hasActiveVehicles()
                                && !input.readYesNo("Some vehicles are still charging / waiting / unpaid. Exit anyway? [Y/N]: ")) {
                            break;
                        }
                        exit = true;
                        break;
                    default:
                        System.out.println("Invalid choice.");
                }
            }
        } catch (IllegalStateException e) {
            System.out.println("\nInput closed. Shutting down...");
        } finally {
            station.shutdown();
            input.close();
            System.out.println("\nThank you for using ChargeGrid. Goodbye!");
        }
    }

    private void pause() {
        input.readLine("\nPress Enter to return to the menu...");
    }

    // =====================================================================
    //  MENUS
    // =====================================================================

    private void printBanner() {
        System.out.println(Display.line('=', 50));
        System.out.println("        CHARGEGRID - EV CHARGING STATION");
        System.out.println(Display.line('=', 50));
        System.out.println("Battery verification: Simulated BMS | Rate: Rs " + Bill.RATE_PER_PERCENT + " per 1% charge | Priority: +50% + Rs "
                + Bill.PRIORITY_FEE + " | GST 18%");
    }

    private void showMenu() {
        System.out.println("\n" + Display.line('-', 50));
        System.out.println(" 1. Register vehicle & generate bill");
        System.out.println(" 2. Pay bill (get charging slot / waiting)");
        System.out.println(" 3. View slots & waiting queue");
        System.out.println(" 4. View completed vehicles");
        System.out.println(" 5. Check vehicle status");
        System.out.println(" 6. Reports");
        System.out.println(" 7. Billing history (database)");
        System.out.println(" 8. Slot thread monitor");
        System.out.println(" 0. Exit");
        System.out.println(Display.line('-', 50));
    }

    // =====================================================================
    //  1. REGISTER
    // =====================================================================

    private void registerVehicle() {
        System.out.println("\n--- New Vehicle Registration ---");
        String vehicleNo = readVehicleNo();
        String owner = readOwnerName();
        int claimed = readCurrentCharge();
        int current;
        try {
            current = batterySensor.readBatteryPercentage(vehicleNo);
        } catch (SensorException e) {
            System.out.println("BMS error: " + e.getMessage());
            System.out.println("Registration cancelled because verified battery data is required.");
            return;
        }

        System.out.println("\n--- Simulated BMS Verification ---");
        System.out.println("Customer-declared battery : " + claimed + "%");
        System.out.println("BMS detected battery      : " + current + "%");
        if (claimed != current) {
            System.out.println("WARNING: MISMATCH DETECTED. Customer input will NOT be used for billing.");
            System.out.println("Verified BMS reading " + current + "% will be used instead.");
        } else {
            System.out.println("Verification successful. Customer input matches the BMS reading.");
        }

        if (current > 100 - Validator.MINIMUM_CHARGE_INCREASE) {
            System.out.println("Registration cancelled: BMS already detected " + current
                    + "%. ChargeGrid requires at least " + Validator.MINIMUM_CHARGE_INCREASE
                    + " percentage points of charging, and the maximum target is 100%.");
            return;
        }

        int target = readTargetCharge(current);
        boolean priority = input.readYesNo(
                "Priority charging? (costs more, served first in waiting queue) [Y/N]: ");

        Vehicle vehicle = new Vehicle(vehicleNo, owner, current, claimed, target, priority);
        try {
            Bill bill = station.registerVehicle(vehicle);
            System.out.println(bill.generateReceipt());
            System.out.println("Pay this bill using option 2 to get a charging slot.");
            System.out.println("(To register another vehicle, choose option 1 again.)");
        } catch (DuplicateVehicleException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private String readVehicleNo() {
        while (true) {
            try {
                String no = Validator.validateVehicleNo(input.readLine("Vehicle number (e.g. MH12AB1234): "));
                if (station.isActive(no)) {
                    throw new DuplicateVehicleException("Vehicle " + no
                            + " is already in the system (charging / waiting / bill pending).");
                }
                return no;
            } catch (InvalidInputException | DuplicateVehicleException e) {   // multi-catch
                System.out.println("  Error: " + e.getMessage());
            }
        }
    }

    private String readOwnerName() {
        while (true) {
            try {
                return Validator.validateOwnerName(input.readLine("Owner name: "));
            } catch (InvalidInputException e) {
                System.out.println("  Error: " + e.getMessage());
            }
        }
    }

    private int readCurrentCharge() {
        while (true) {
            try {
                return Validator.parseCurrentCharge(input.readLine("Customer-declared current charge (0-99 %): "));
            } catch (InvalidInputException e) {
                System.out.println("  Error: " + e.getMessage());
            }
        }
    }

    private int readTargetCharge(int current) {
        while (true) {
            try {
                int minimumTarget = current + Validator.MINIMUM_CHARGE_INCREASE;
                return Validator.parseTargetCharge(input.readLine("Target charge (" + minimumTarget
                        + "-100 %; minimum increase " + Validator.MINIMUM_CHARGE_INCREASE + "%): "), current);
            } catch (InvalidInputException e) {
                System.out.println("  Error: " + e.getMessage());
            }
        }
    }

    // =====================================================================
    //  2. PAY BILL
    // =====================================================================

    private void payBill() {
        ArrayList<Bill> pending = station.getPendingBillList();
        if (pending.isEmpty()) {
            System.out.println("\nNo unpaid bills right now (a bill exists only after you register a vehicle).");
            if (input.readYesNo("Register a vehicle now? [Y/N]: ")) {
                registerVehicle();
            }
            return;
        }

        System.out.println("\n----- PENDING BILLS -----");
        for (int i = 0; i < pending.size(); i++) {
            Bill b = pending.get(i);
            System.out.println(String.format("%d. Bill #%d | %-12s | %-16s | Rs %8.2f %s",
                    i + 1, b.getBillNo(), b.getVehicle().getVehicleNo(), b.getVehicle().getOwnerName(),
                    b.getTotalAmount(), b.getVehicle().isPriority() ? "| PRIORITY" : ""));
        }

        try {
            Bill bill = null;
            while (bill == null) {
                String choice = input.readLine("\nSelect bill number (1-" + pending.size()
                        + ") or type vehicle number  [0 = cancel]: ").trim();
                if (choice.equals("0")) {
                    System.out.println("Payment cancelled.");
                    return;
                }
                try {
                    bill = findBill(pending, choice);
                } catch (InvalidInputException | VehicleNotFoundException e) {
                    System.out.println("  Error: " + e.getMessage());
                }
            }
            String vehicleNo = bill.getVehicle().getVehicleNo();
            System.out.println(bill.generateReceipt());

            while (true) {
                String text = input.readLine(String.format(
                        "Amount in Rs (just press Enter to pay Rs %.2f, 0 = cancel): ", bill.getTotalAmount())).trim();
                if (text.equals("0")) {
                    System.out.println("Payment cancelled.");
                    return;
                }
                double amount;
                if (text.isEmpty()) {
                    amount = bill.getTotalAmount();
                } else {
                    text = text.toLowerCase().replace("rs", "").replace(",", ".").trim();
                    try {
                        amount = Double.parseDouble(text);
                    } catch (NumberFormatException e) {
                        System.out.println("  Invalid amount. Type a number like 300.90");
                        continue;
                    }
                }
                try {
                    System.out.println("\n" + station.payBill(vehicleNo, amount));
                    return;
                } catch (PaymentException e) {
                    System.out.println("  Error: " + e.getMessage() + " Try again.");
                }
            }
        } catch (VehicleNotFoundException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /** Finds the bill from a list number (1..n) or a vehicle number. Returns null for "0" (cancel). */
    private Bill findBill(ArrayList<Bill> pending, String choice)
            throws InvalidInputException, VehicleNotFoundException {
        if (choice.equals("0")) {
            return null;
        }
        boolean allDigits = !choice.isEmpty();
        for (int i = 0; i < choice.length(); i++) {
            if (!Character.isDigit(choice.charAt(i))) {
                allDigits = false;
            }
        }
        if (allDigits) {
            int index = Integer.parseInt(choice);
            if (index >= 1 && index <= pending.size()) {
                return pending.get(index - 1);
            }
            throw new InvalidInputException("Choose a bill number between 1 and " + pending.size() + ".");
        }
        return station.getPendingBill(Validator.validateVehicleNo(choice));
    }

    // =====================================================================
    //  5. STATUS
    // =====================================================================

    private void checkVehicleStatus() {
        try {
            String vehicleNo = Validator.validateVehicleNo(input.readLine("\nEnter vehicle number: "));
            station.displayVehicleStatus(vehicleNo);
        } catch (InvalidInputException | VehicleNotFoundException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // =====================================================================
    //  6. REPORTS
    // =====================================================================

    private void reportsMenu() {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- REPORTS ---");
            System.out.println(" 1. Completed vehicles sorted by vehicle number");
            System.out.println(" 2. Completed vehicles sorted by owner name");
            System.out.println(" 3. Completed vehicles sorted by bill amount (high to low)");
            System.out.println(" 4. Revenue by owner");
            System.out.println(" 5. Recent activity");
            System.out.println(" 0. Back");
            int choice = input.readInt("Enter your choice: ", 0, 5);
            switch (choice) {
                case 1:
                    station.displayCompletedSorted("BY VEHICLE NO", new VehicleNoComparator(), false);
                    break;
                case 2:
                    station.displayCompletedSorted("BY OWNER NAME", new OwnerNameComparator(), false);
                    break;
                case 3:
                    station.displayCompletedSorted("BY BILL AMOUNT (HIGH TO LOW)", new BillAmountComparator(), true);
                    break;
                case 4:
                    station.displayRevenue();
                    break;
                case 5:
                    station.displayEventLog();
                    break;
                case 0:
                    back = true;
                    break;
                default:
                    break;
            }
        }
    }

    // =====================================================================
    //  7. DATABASE HISTORY (JDBC CRUD)
    // =====================================================================

    private void historyMenu() {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- BILLING HISTORY (DATABASE) ---");
            System.out.println(" 1. View all records");
            System.out.println(" 2. Search by vehicle number");
            System.out.println(" 3. Update owner name of a vehicle");
            System.out.println(" 4. Delete records of a vehicle");
            System.out.println(" 0. Back");
            int choice = input.readInt("Enter your choice: ", 0, 4);

            try {
                switch (choice) {
                    case 1:
                        printRecords(repository.findAll());
                        break;
                    case 2: {
                        String no = Validator.validateVehicleNo(input.readLine("Vehicle number: "));
                        printRecords(repository.findByVehicle(no));
                        break;
                    }
                    case 3: {
                        String no = Validator.validateVehicleNo(input.readLine("Vehicle number: "));
                        String name = Validator.validateOwnerName(input.readLine("New owner name: "));
                        int rows = repository.updateOwnerName(no, name);
                        System.out.println(rows + " record(s) updated.");
                        break;
                    }
                    case 4: {
                        String no = Validator.validateVehicleNo(input.readLine("Vehicle number: "));
                        if (input.readYesNo("Delete ALL records of " + no + "? [Y/N]: ")) {
                            int rows = repository.deleteByVehicle(no);
                            System.out.println(rows + " record(s) deleted.");
                        }
                        break;
                    }
                    case 0:
                        back = true;
                        break;
                    default:
                        break;
                }
            } catch (InvalidInputException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void printRecords(ArrayList<HistoryRecord> records) {
        if (records.isEmpty()) {
            System.out.println("No records found.");
            return;
        }
        System.out.println("\n" + HistoryRecord.header());
        System.out.println(Display.line('-', 105));
        Iterator<HistoryRecord> it = records.iterator();
        while (it.hasNext()) {
            System.out.println(it.next());
        }
        System.out.println(records.size() + " record(s).");
    }
}
