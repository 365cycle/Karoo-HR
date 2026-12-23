package nl.cycle365.hr;

/** Speed the way runners read it: minutes and seconds per kilometre. */
final class Pace {
    static final String NONE = "-:--";
    /** Below this (about 33 min/km) somebody is standing still and the GPS is only drifting. */
    private static final double STANDING = 0.5;
    private Pace() {}

    /** From metres per second, the Karoo's unit for speed. */
    static String format(double metresPerSecond) {
        if (!(metresPerSecond >= STANDING)) return NONE; // Also covers "not a number".
        long seconds = Math.round(1000 / metresPerSecond);
        long rest = seconds % 60;
        return seconds / 60 + (rest < 10 ? ":0" : ":") + rest;
    }
}
