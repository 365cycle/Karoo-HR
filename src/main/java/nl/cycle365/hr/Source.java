package nl.cycle365.hr;

/** A live heart rate that keeps itself going until closed. Listener calls are on the main thread. */
interface Source {
    void close();

    interface Listener {
        void onReady();
        /** 0 means connected, but no heartbeat. */
        void onBpm(int bpm);
        /** problem is null for an ordinary loss of signal. */
        void onGone(String problem);
    }
}
