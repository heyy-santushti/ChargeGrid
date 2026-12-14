package chargegrid;

/**
 * Small console formatting helpers (uses StringBuilder).
 */
public final class Display {

    private Display() {
    }

    /** Returns a line of the given character, e.g. ======== */
    public static String line(char ch, int length) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append(ch);
        }
        return sb.toString();
    }

    /** Returns a progress bar like [##########----------] 50% */
    public static String progressBar(int percent) {
        int filled = percent / 5;     // 20 characters total
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < 20; i++) {
            sb.append(i < filled ? '#' : '-');
        }
        sb.append("] ").append(percent).append('%');
        return sb.toString();
    }
}
