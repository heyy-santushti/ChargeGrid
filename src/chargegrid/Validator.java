package chargegrid;

/**
 * Input validation using String methods, Character methods and wrapper classes.
 * Every method throws InvalidInputException (custom checked exception).
 */
public final class Validator {

    /** Minimum useful charging session: at least 5 percentage points. */
    public static final int MINIMUM_CHARGE_INCREASE = 5;

    private Validator() {
    }

    /** Vehicle number: 6-10 characters, letters + digits only, e.g. MH12AB1234 */
    public static String validateVehicleNo(String raw) throws InvalidInputException {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidInputException("Vehicle number cannot be empty.");
        }
        // Strings are immutable: every call below returns a NEW String
        String no = raw.trim().toUpperCase().replace(" ", "").replace("-", "");

        if (no.length() < 6 || no.length() > 10) {
            throw new InvalidInputException("Vehicle number must be 6 to 10 characters (e.g. MH12AB1234).");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < no.length(); i++) {
            char c = no.charAt(i);
            if (!Character.isLetterOrDigit(c)) {
                throw new InvalidInputException("Vehicle number can contain only letters and digits.");
            }
            if (Character.isLetter(c)) {
                hasLetter = true;
            }
            if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        if (!hasLetter || !hasDigit) {
            throw new InvalidInputException("Vehicle number must contain both letters and digits.");
        }
        return no;
    }

    /** Owner name: letters and spaces only. Returns it in Title Case. */
    public static String validateOwnerName(String raw) throws InvalidInputException {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidInputException("Owner name cannot be empty.");
        }
        String name = raw.trim();
        if (name.length() < 2 || name.length() > 30) {
            throw new InvalidInputException("Owner name must be 2 to 30 characters long.");
        }

        String[] words = name.split("\\s+");
        StringBuilder formatted = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            for (int j = 0; j < word.length(); j++) {
                if (!Character.isLetter(word.charAt(j))) {
                    throw new InvalidInputException("Owner name can contain only letters and spaces.");
                }
            }
            if (i > 0) {
                formatted.append(' ');
            }
            formatted.append(Character.toUpperCase(word.charAt(0)))
                     .append(word.substring(1).toLowerCase());
        }
        return formatted.toString();
    }

    /** Current charge: 0 to 99 (%) */
    public static int parseCurrentCharge(String text) throws InvalidInputException {
        int value = parsePercent(text, "Current charge");
        if (value < 0 || value > 99) {
            throw new InvalidInputException("Current charge must be between 0 and 99.");
        }
        return value;
    }

    /** Target charge: 1 to 100 (%) and at least 5 percentage points above BMS reading. */
    public static int parseTargetCharge(String text, int currentCharge) throws InvalidInputException {
        int value = parsePercent(text, "Target charge");
        if (value < 1 || value > 100) {
            throw new InvalidInputException("Target charge must be between 1 and 100.");
        }
        int minimumTarget = currentCharge + MINIMUM_CHARGE_INCREASE;
        if (value < minimumTarget) {
            throw new InvalidInputException("Target must be at least " + minimumTarget
                    + "% (minimum increase: " + MINIMUM_CHARGE_INCREASE + " percentage points from "
                    + currentCharge + "%).");
        }
        return value;
    }

    /** Wrapper class Integer.valueOf() + NumberFormatException handling. */
    private static int parsePercent(String text, String label) throws InvalidInputException {
        try {
            Integer value = Integer.valueOf(text.trim());
            return value.intValue();
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a whole number (without % sign).");
        }
    }
}
