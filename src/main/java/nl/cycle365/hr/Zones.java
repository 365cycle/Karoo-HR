package nl.cycle365.hr;

/** Five zones, each defined by the lowest heart rate that belongs to it. */
final class Zones {
    static final int COUNT = 5, MIN = 30, MAX = 240;
    private static final int[] PERCENT = {50, 60, 70, 80, 90};
    private Zones() {}

    static int[] fromMax(int maxHr) {
        int[] r = new int[COUNT];
        for (int i = 0; i < COUNT; i++) r[i] = Math.round(maxHr * PERCENT[i] / 100f);
        return r;
    }

    /** 1..5, or 0 when below zone 1. */
    static int of(int bpm, int[] from) {
        int z = 0;
        while (z < COUNT && bpm >= from[z]) z++;
        return z;
    }

    /** Null when fine, otherwise a message for the user. */
    static String problem(int[] from) {
        for (int i = 0; i < COUNT; i++) {
            if (from[i] < MIN || from[i] > MAX)
                return "Zone " + (i + 1) + " must be between " + MIN + " and " + MAX;
            if (i > 0 && from[i] <= from[i - 1])
                return "Zone " + (i + 1) + " must start above zone " + i;
        }
        return null;
    }
}
