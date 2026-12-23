package nl.cycle365.hr;

/** Decodes the standard Bluetooth Heart Rate Measurement (0x2A37). */
final class HeartRate {
    static final int INVALID = -1;
    private HeartRate() {}

    /** Beats per minute; 0 when the strap reports no skin contact; INVALID for a broken packet. */
    static int parse(byte[] d) {
        if (d == null || d.length < 2) return INVALID;
        int flags = d[0];
        boolean wide = (flags & 1) != 0;
        if (wide && d.length < 3) return INVALID;
        int bpm = wide ? (d[1] & 0xff) | (d[2] & 0xff) << 8 : d[1] & 0xff;
        boolean contactSupported = (flags & 4) != 0, contact = (flags & 2) != 0;
        if (contactSupported && !contact) return 0;
        return bpm > 250 ? INVALID : bpm;
    }
}
