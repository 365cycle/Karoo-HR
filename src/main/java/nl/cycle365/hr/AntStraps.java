package nl.cycle365.hr;

import android.content.Context;
import android.os.Handler;
import com.dsi.ant.plugins.antplus.pcc.AntPlusHeartRatePcc;
import com.dsi.ant.plugins.antplus.pcc.defines.DeviceState;
import com.dsi.ant.plugins.antplus.pcc.defines.EventFlag;
import com.dsi.ant.plugins.antplus.pcc.defines.RequestAccessResult;
import com.dsi.ant.plugins.antplus.pccbase.AntPluginPcc;
import com.dsi.ant.plugins.antplus.pccbase.AsyncScanController;
import com.dsi.ant.plugins.antplus.pccbase.PccReleaseHandle;
import java.math.BigDecimal;
import java.util.EnumSet;

/**
 * Talks to ANT+ straps through Garmin's ANT+ plugin library. The library calls back on its own
 * threads; everything is passed on to the main thread, and nothing arrives after close().
 */
final class AntStraps {
    static final String PREFIX = "ANT:";
    /** For the status text. */
    static volatile String lastResult = "none";
    private AntStraps() {}

    static boolean isAnt(String address) { return address.startsWith(PREFIX); }
    static int number(String address) { return Integer.parseInt(address.substring(PREFIX.length())); }

    static final String NO_CHANNEL = "No free ANT+ channel";

    interface ScanListener {
        void onFound(int number, String name);
        void onStopped(String problem);
    }

    static final class Connection implements Source {
        private final Handler main;
        private final Listener listener;
        private PccReleaseHandle<AntPlusHeartRatePcc> handle;
        private boolean closed;

        Connection(Context context, final Handler main, int number, Listener listener) {
            this.main = main;
            this.listener = listener;
            handle = AntPlusHeartRatePcc.requestAccess(context, number, 0,
                    new AntPluginPcc.IPluginAccessResultReceiver<AntPlusHeartRatePcc>() {
                        @Override public void onResultReceived(final AntPlusHeartRatePcc pcc,
                                final RequestAccessResult result, DeviceState state) {
                            main.post(new Runnable() { @Override public void run() { result(pcc, result); } });
                        }
                    },
                    new AntPluginPcc.IDeviceStateChangeReceiver() {
                        @Override public void onDeviceStateChange(DeviceState state) {
                            if (state == DeviceState.DEAD || state == DeviceState.CLOSED) gone(null);
                        }
                    });
        }

        private void result(AntPlusHeartRatePcc pcc, RequestAccessResult result) {
            if (closed) return;
            lastResult = String.valueOf(result);
            if (result != RequestAccessResult.SUCCESS || pcc == null) { gone(problem(result)); return; }
            listener.onReady();
            pcc.subscribeHeartRateDataEvent(new AntPlusHeartRatePcc.IHeartRateDataReceiver() {
                @Override public void onNewHeartRateData(long time, EnumSet<EventFlag> flags, int bpm,
                        long beats, BigDecimal beatTime, AntPlusHeartRatePcc.DataState state) {
                    // The first value may be left over from before; wait until beats are counted.
                    if (state == AntPlusHeartRatePcc.DataState.INITIAL_VALUE) return;
                    final int value = state == AntPlusHeartRatePcc.DataState.ZERO_DETECTED || bpm > 250 ? 0 : bpm;
                    main.post(new Runnable() {
                        @Override public void run() { if (!closed) listener.onBpm(value); }
                    });
                }
            });
        }

        private void gone(final String problem) {
            main.post(new Runnable() {
                @Override public void run() { if (!closed) listener.onGone(problem); }
            });
        }

        @Override public void close() {
            closed = true;
            if (handle != null) handle.close();
            handle = null;
        }
    }

    static final class Scan {
        private AsyncScanController<AntPlusHeartRatePcc> controller;
        private boolean closed;

        Scan(Context context, final Handler main, final ScanListener listener) {
            controller = AntPlusHeartRatePcc.requestAsyncScanController(context, 0,
                    new AsyncScanController.IAsyncScanResultReceiver() {
                        @Override public void onSearchResult(final AsyncScanController.AsyncScanResultDeviceInfo d) {
                            main.post(new Runnable() {
                                @Override public void run() {
                                    if (!closed) listener.onFound(d.getAntDeviceNumber(), d.getDeviceDisplayName());
                                }
                            });
                        }
                        @Override public void onSearchStopped(final RequestAccessResult reason) {
                            main.post(new Runnable() {
                                @Override public void run() { if (!closed) listener.onStopped(problem(reason)); }
                            });
                        }
                    });
        }

        void close() {
            closed = true;
            if (controller != null) controller.closeScanController();
            controller = null;
        }
    }

    private static String problem(RequestAccessResult r) {
        lastResult = String.valueOf(r);
        if (r == RequestAccessResult.DEPENDENCY_NOT_INSTALLED) return "ANT+ Plugins Service is not installed";
        if (r == RequestAccessResult.ADAPTER_NOT_DETECTED) return "ANT+ radio not available";
        if (r == RequestAccessResult.CHANNEL_NOT_AVAILABLE) return NO_CHANNEL;
        if (r == RequestAccessResult.SEARCH_TIMEOUT || r == RequestAccessResult.USER_CANCELLED
                || r == RequestAccessResult.SUCCESS) return null;
        return "ANT+ error: " + r;
    }
}
