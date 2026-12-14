package chargegrid;

import java.util.Scanner;

/**
 * All keyboard input goes through this class.
 * Loops until the user gives valid input.
 */
public class ConsoleInput {

    private final Scanner scanner = new Scanner(System.in);

    /** Reads one line. Unchecked exception if the input stream is closed. */
    public String readLine(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            throw new IllegalStateException("Input stream closed");
        }
        return scanner.nextLine();
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            String text = readLine(prompt);
            try {
                int value = Integer.parseInt(text.trim());
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.println("  Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  Invalid input! Type only a NUMBER (" + min + "-" + max
                        + "). Vehicle number etc. is asked AFTER you choose an option.");
            }
        }
    }

    public double readDouble(String prompt) {
        while (true) {
            String text = readLine(prompt);
            try {
                double value = Double.parseDouble(text.trim());
                if (value > 0) {
                    return value;
                }
                System.out.println("  Amount must be greater than 0.");
            } catch (NumberFormatException e) {
                System.out.println("  Invalid amount. Try again.");
            }
        }
    }

    public boolean readYesNo(String prompt) {
        while (true) {
            String text = readLine(prompt).trim();
            if (text.equalsIgnoreCase("y") || text.equalsIgnoreCase("yes")) {
                return true;
            }
            if (text.equalsIgnoreCase("n") || text.equalsIgnoreCase("no")) {
                return false;
            }
            System.out.println("  Please enter Y or N.");
        }
    }

    public void close() {
        scanner.close();
    }
}
