package chargegrid;

/**
 * Bill of a charging session.
 *
 *   energy charge   = (target% - current%) x RATE_PER_PERCENT
 *   priority charge = energy charge x 50% extra + flat PRIORITY_FEE   (only if priority)
 *   GST             = 18% of (energy + priority)
 */
public class Bill implements Billable {

    public static final double RATE_PER_PERCENT = 5.0;
    public static final double PRIORITY_MULTIPLIER = 1.5;
    public static final double PRIORITY_FEE = 30.0;
    public static final double GST_RATE = 0.18;

    private static int counter = 1000;      // static => shared by all bills

    private final int billNo;
    private final Vehicle vehicle;
    private double energyCharge;
    private double priorityCharge;
    private double gst;
    private final double totalAmount;
    private boolean paid;

    public Bill(Vehicle vehicle) {
        this.billNo = ++counter;
        this.vehicle = vehicle;
        this.totalAmount = calculateAmount();
        this.paid = false;
    }

    /** Used at start-up so bill numbers continue after the last one saved in DB. */
    public static void setCounter(int lastBillNo) {
        if (lastBillNo > counter) {
            counter = lastBillNo;
        }
    }

    @Override
    public double calculateAmount() {
        int percent = vehicle.getTargetCharge() - vehicle.getInitialCharge();
        energyCharge = round2(percent * RATE_PER_PERCENT);

        priorityCharge = 0;
        if (vehicle.isPriority()) {
            priorityCharge = round2(energyCharge * (PRIORITY_MULTIPLIER - 1) + PRIORITY_FEE);
        }

        double subTotal = energyCharge + priorityCharge;
        gst = round2(subTotal * GST_RATE);
        return round2(subTotal + gst);
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @Override
    public String generateReceipt() {
        int percent = vehicle.getTargetCharge() - vehicle.getInitialCharge();
        StringBuilder sb = new StringBuilder();
        String line = Display.line('=', 48);
        String thin = Display.line('-', 48);

        sb.append('\n').append(line).append('\n');
        sb.append("                CHARGEGRID - BILL\n");
        sb.append(line).append('\n');
        sb.append(String.format("Bill No      : %d%n", billNo));
        sb.append(String.format("Vehicle No   : %s%n", vehicle.getVehicleNo()));
        sb.append(String.format("Owner        : %s%n", vehicle.getOwnerName()));
        sb.append(String.format("Charging     : %d%% -> %d%%  (%d%%)%n",
                vehicle.getInitialCharge(), vehicle.getTargetCharge(), percent));
        sb.append(String.format("BMS reading  : %d%% (customer declared: %d%%)%n",
                vehicle.getInitialCharge(), vehicle.getClaimedCharge()));
        if (vehicle.hasChargeMismatch()) {
            sb.append("Verification : MISMATCH DETECTED - verified reading used\n");
        } else {
            sb.append("Verification : MATCHED\n");
        }
        sb.append(String.format("Type         : %s%n", vehicle.isPriority() ? "PRIORITY" : "REGULAR"));
        sb.append(thin).append('\n');
        sb.append(String.format("%-33s Rs %8.2f%n",
                "Energy (" + percent + "% x Rs " + RATE_PER_PERCENT + ")", energyCharge));
        if (vehicle.isPriority()) {
            sb.append(String.format("%-33s Rs %8.2f%n", "Priority (50% extra + Rs 30)", priorityCharge));
        }
        sb.append(String.format("%-33s Rs %8.2f%n", "GST (18%)", gst));
        sb.append(thin).append('\n');
        sb.append(String.format("%-33s Rs %8.2f%n", "TOTAL PAYABLE", totalAmount));
        sb.append(String.format("Status       : %s%n", paid ? "PAID" : "UNPAID"));
        sb.append(line);
        return sb.toString();
    }

    public int getBillNo() {
        return billNo;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public boolean isPaid() {
        return paid;
    }

    public void markPaid() {
        this.paid = true;
    }
}
