package nl.cycle365.hr;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps listening to every saved runner's sensor, over ANT+ or Bluetooth.
 *
 * An ANT+ sensor that the Karoo itself is following is not available to this app: seen on a Karoo 2.
 *
 * Bluetooth: one scan finds straps; connections are made one at a time, because Android's stack is
 * unreliable when several are opened at once. A dropped strap goes back to being scanned for.
 * All state is touched on the main thread only.
 */
final class HrHub {
    static final UUID HR_SERVICE = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb");
    static final UUID HR_MEASUREMENT = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb");
    static final UUID CLIENT_CONFIG = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    static final long STALE_MS = 6000, SILENT_MS = 25000, CONNECT_TIMEOUT_MS = 20000, RETRY_MS = 3000;
    static final long SEEN_MS = 15000, MIN_SCAN_MS = 3000, IDLE_MS = 60 * 60000L;
    /** Android ignores an app that starts more than 5 scans in 30 s, and mutes scans after 30 min. */
    static final long SCAN_SPACING_MS = 6500, SCAN_RESTART_MS = 10 * 60000L;

    static final long ANT_SILENT_MS = 60000, KAROO_STALE_MS = 20000, ANT_PROBLEM_RETRY_MS = 10000;

    static final class Seen {
        String address, name;
        /** Only for Bluetooth. */
        BluetoothDevice device;
        int rssi;
        long at;
    }

    private static final class Link {
        BluetoothGatt gatt;
        /** ANT+ or the Karoo's own reading; gatt is for Bluetooth. */
        Source source;
        boolean ready;
        int bpm;
        long since, dataAt, retryAt, freshFor = STALE_MS;
    }

    private static final String TAG = "PackHR";
    private static HrHub instance;

    static HrHub get(Context c) {
        if (instance == null) instance = new HrHub(c.getApplicationContext());
        return instance;
    }

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Link> links = new HashMap<String, Link>();
    private final Map<String, Seen> seen = new HashMap<String, Seen>();
    private final Set<Object> users = new HashSet<Object>();
    private final BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private boolean running, discovering;
    private long scanAt = -SCAN_SPACING_MS, idleSince;
    private String scanProblem, antProblem;
    private AntStraps.Scan antScan;
    private AntRadio antRadio;
    /** False once channels ran out: searching and saved runners matter more than previews. */
    private boolean previews;
    private long antScanRetryAt;

    private HrHub(Context c) {
        context = c;
        BluetoothManager m = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
        adapter = m == null ? null : m.getAdapter();
    }

    // ---- What the screens use ----

    /** Connect while anyone needs readings. Connections outlive the last user by an hour. */
    void acquire(Object user) {
        users.add(user);
        if (!running) {
            running = true;
            context.startService(new Intent(context, HubService.class));
            main.post(tick);
        }
    }

    void release(Object user) {
        if (users.remove(user) && users.isEmpty()) idleSince = SystemClock.elapsedRealtime();
    }

    void setDiscovering(boolean on) {
        discovering = on;
        if (!on) {
            stopAntScan();
            if (antRadio != null) antRadio.close();
            antRadio = null;
            // A saved runner may have been refused while the search held the last channel.
            for (Link l : links.values()) if (l.source == null) l.retryAt = 0;
            return;
        }
        previews = true;
        antProblem = null;
        antScanRetryAt = 0;
        if (antRadio == null) antRadio = new AntRadio(context);
        seen.clear();
        Seen karoo = new Seen();
        karoo.address = KarooLink.ADDRESS;
        karoo.name = "Karoo heart rate";
        karoo.rssi = 100;
        seen.put(karoo.address, karoo);
    }

    /** Sensors heard recently that no runner has yet, strongest signal first. */
    List<Seen> available() {
        List<Seen> out = new ArrayList<Seen>();
        long now = SystemClock.elapsedRealtime();
        // Only Bluetooth sensors expire. The ANT+ scan reports each strap only once.
        for (Seen s : seen.values())
            if ((s.device == null || now - s.at < SEEN_MS) && !Store.uses(context, s.address)) out.add(s);
        Collections.sort(out, new java.util.Comparator<Seen>() {
            @Override public int compare(Seen a, Seen b) { return b.rssi - a.rssi; }
        });
        return out;
    }

    /** The Karoo has this ANT+ sensor switched on, which keeps this app from receiving it. */
    boolean usedByKaroo(String address) {
        Link k = links.get(KarooLink.ADDRESS);
        return AntStraps.isAnt(address) && k != null && k.source != null
                && ((KarooLink) k.source).antInUse.contains(AntStraps.number(address) & 0xFFFF);
    }

    /** Live reading of a sensor, 0 when there is none. */
    int bpm(String address) {
        Link l = links.get(address);
        return l != null && l.ready && SystemClock.elapsedRealtime() - l.dataAt < l.freshFor ? l.bpm : 0;
    }

    List<BoardRenderer.Tile> tiles() {
        List<BoardRenderer.Tile> out = new ArrayList<BoardRenderer.Tile>();
        for (Runner r : Store.all(context)) out.add(tile(r));
        return out;
    }

    BoardRenderer.Tile tile(Runner r) {
        Link l = links.get(r.address);
        boolean fresh = l != null && l.ready && l.dataAt > 0
                && SystemClock.elapsedRealtime() - l.dataAt < l.freshFor;
        if (fresh && l.bpm > 0) return new BoardRenderer.Tile(r.name, l.bpm, Zones.of(l.bpm, r.zones), "");
        String note = fresh ? "No contact" : l != null && l.gatt != null ? "Connecting…" : "Searching…";
        return new BoardRenderer.Tile(r.name, 0, 0, note);
    }

    /** Null when the radios in use are fine. */
    String problem() {
        boolean ant = false, bluetooth = false;
        for (Runner r : Store.all(context))
            if (isBluetooth(r.address)) bluetooth = true; else if (AntStraps.isAnt(r.address)) ant = true;
        if ((ant || discovering) && antProblem != null) return antProblem;
        // Bluetooth is optional: its state only matters for runners who use it.
        if (!bluetooth) return null;
        if (adapter == null) return "No Bluetooth on this device";
        if (!adapter.isEnabled()) return "Bluetooth is off";
        return scanProblem;
    }

    private static boolean isBluetooth(String address) {
        return !AntStraps.isAnt(address) && !address.equals(KarooLink.ADDRESS);
    }

    /** What each radio is doing, to find out why a sensor does not show up. */
    String status() {
        int ant = 0, bluetooth = 0;
        for (Seen s : seen.values())
            if (s.device != null) bluetooth++; else if (AntStraps.isAnt(s.address)) ant++;
        Link k = links.get(KarooLink.ADDRESS);
        KarooLink karoo = k == null ? null : (KarooLink) k.source;
        return "ANT+: " + (antProblem != null ? antProblem : antScan != null ? "searching" : "starting") + ", " + ant + " found"
                + "\nANT+ free channels: " + (antRadio == null ? "unknown" : antRadio.status())
                + "\nANT+ last answer: " + AntStraps.lastResult
                + "\nANT+ plugins: " + version("com.dsi.ant.plugins.antplus")
                + "\nANT radio service: " + version("com.dsi.ant.service.socket")
                + "\nBluetooth: " + (adapter == null || !adapter.isEnabled() ? "off (optional)"
                        : scanProblem != null ? scanProblem : bluetooth + " found")
                + "\nKaroo link: " + (k != null && k.ready ? "connected" : "not connected")
                + "\nPaired to Karoo: " + (karoo == null || karoo.paired.isEmpty() ? "unknown" : karoo.paired);
    }

    private String version(String app) {
        try {
            return context.getPackageManager().getPackageInfo(app, 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "not installed";
        }
    }

    /** Try again straight away, for example once permission was granted. */
    void retryScan() { scanProblem = null; }

    // ---- The once-a-second loop ----

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long now = SystemClock.elapsedRealtime();
            if (users.isEmpty() && now - idleSince > IDLE_MS) { shutdown(); return; }
            stepSources(now);
            try {
                stepBluetooth(now);
            } catch (SecurityException e) {
                Log.w(TAG, "Bluetooth permission missing", e);
                scanProblem = "Location permission needed";
            }
            main.postDelayed(this, 1000);
        }
    };

    /** Straps already paired to the Karoo over ANT+ can be offered without waiting for the search. */
    private void offerPaired() {
        Link k = links.get(KarooLink.ADDRESS);
        if (k == null || k.source == null) return;
        for (Map.Entry<Integer, String> e : ((KarooLink) k.source).antStraps.entrySet()) {
            boolean known = false;
            for (String a : seen.keySet())
                if (AntStraps.isAnt(a) && (AntStraps.number(a) & 0xFFFF) == e.getKey()) known = true;
            if (!known) found(e.getKey(), e.getValue());
        }
    }

    private void found(int number, String name) {
        String address = AntStraps.PREFIX + number;
        // The Karoo shows a longer number for the same strap; the last 16 bits identify it.
        Seen old = seen.get(AntStraps.PREFIX + (number & 0xFFFF));
        if (old != null && !old.address.equals(address) && !Store.uses(context, old.address)) {
            name = old.name;
            seen.remove(old.address);
        }
        Seen s = seen.get(address);
        if (s == null) seen.put(address, s = new Seen());
        s.address = address;
        if (s.name == null) s.name = name == null || name.isEmpty() ? "Heart Rate " + number : name;
    }

    /** ANT+ straps and the Karoo's own reading. */
    private void stepSources(final long now) {
        Set<String> wanted = new HashSet<String>();
        for (Runner r : Store.all(context)) if (!isBluetooth(r.address)) wanted.add(r.address);
        if (discovering) offerPaired();
        // While choosing a strap, also listen to the ones found, to show whose is whose.
        if (discovering) for (String a : seen.keySet())
            if (a.equals(KarooLink.ADDRESS) || AntStraps.isAnt(a) && previews && antScan != null
                    && wanted.size() <= Store.LIMIT) wanted.add(a);
        forgetExcept(wanted, false, now);

        if (discovering && antScan == null && now >= antScanRetryAt) {
            antScan = new AntStraps.Scan(context, main, new AntStraps.ScanListener() {
                @Override public void onFound(int number, String name) {
                    antProblem = null;
                    found(number, name);
                }
                @Override public void onStopped(String problem) {
                    antProblem = problem;
                    if (AntStraps.NO_CHANNEL.equals(problem)) previews = false;
                    stopAntScan();
                    antScanRetryAt = SystemClock.elapsedRealtime() + RETRY_MS;
                }
            });
        }

        for (String address : wanted) {
            Link l = links.get(address);
            if (l == null) links.put(address, l = new Link());
            // The plugin searches again by itself after a short loss; start over when that takes long.
            boolean ant = AntStraps.isAnt(address);
            if (ant && l.source != null && l.ready && now - Math.max(l.dataAt, l.since) > ANT_SILENT_MS) drop(l, now);
            if (l.source == null && now >= l.retryAt) connectSource(l, address, now);
        }
    }

    private void connectSource(final Link l, final String address, long now) {
        final boolean ant = AntStraps.isAnt(address);
        l.since = now;
        l.freshFor = ant ? STALE_MS : KAROO_STALE_MS;
        Source.Listener listener = new Source.Listener() {
            @Override public void onReady() {
                if (ant) antProblem = null;
                l.ready = true;
                l.since = SystemClock.elapsedRealtime();
            }
            @Override public void onBpm(int bpm) {
                l.bpm = bpm;
                l.dataAt = SystemClock.elapsedRealtime();
            }
            @Override public void onGone(String problem) {
                boolean noChannel = AntStraps.NO_CHANNEL.equals(problem);
                if (noChannel && !Store.uses(context, address)) previews = false;
                else if (ant) antProblem = problem;
                long t = SystemClock.elapsedRealtime();
                drop(l, t);
                if (problem != null && !noChannel) l.retryAt = t + ANT_PROBLEM_RETRY_MS;
            }
        };
        l.source = ant ? new AntStraps.Connection(context, main, AntStraps.number(address), listener)
                : new KarooLink(context, main, listener);
    }

    private void stopAntScan() {
        if (antScan != null) antScan.close();
        antScan = null;
    }

    /** Lets go of sensors that no runner uses any more. */
    private void forgetExcept(Set<String> wanted, boolean bluetooth, long now) {
        for (Iterator<Map.Entry<String, Link>> it = links.entrySet().iterator(); it.hasNext();) {
            Map.Entry<String, Link> e = it.next();
            if (isBluetooth(e.getKey()) == bluetooth && !wanted.contains(e.getKey())) {
                drop(e.getValue(), now);
                it.remove();
            }
        }
    }

    private void stepBluetooth(long now) {
        Set<String> wanted = new HashSet<String>();
        if (adapter == null || !adapter.isEnabled()) {
            scanner = null;
            forgetExcept(wanted, true, now);
            return;
        }
        for (Runner r : Store.all(context)) if (isBluetooth(r.address)) wanted.add(r.address);
        forgetExcept(wanted, true, now);

        boolean missing = false, connecting = false;
        for (String address : wanted) {
            Link l = links.get(address);
            if (l == null) links.put(address, l = new Link());
            if (l.gatt != null && now - (l.ready ? Math.max(l.dataAt, l.since) : l.since)
                    > (l.ready ? SILENT_MS : CONNECT_TIMEOUT_MS)) drop(l, now);
            if (l.gatt == null) missing = true;
            else if (!l.ready) connecting = true;
        }

        if (missing && !connecting && (scanner == null || now - scanAt >= MIN_SCAN_MS)) {
            // Longest-waiting first, so a strap that refuses to connect cannot hold up the others.
            String next = null;
            for (String address : wanted) {
                Link l = links.get(address);
                Seen s = seen.get(address);
                if (l.gatt == null && now >= l.retryAt && s != null && now - s.at < SEEN_MS
                        && (next == null || l.since < links.get(next).since)) next = address;
            }
            if (next != null) {
                stopScan();
                connecting = connect(links.get(next), seen.get(next).device, now);
            }
        }

        boolean scan = (missing || discovering) && !connecting;
        if (scanner != null && (!scan || now - scanAt > SCAN_RESTART_MS)) stopScan();
        if (scan && scanner == null && now - scanAt >= SCAN_SPACING_MS) startScan(now);
    }

    private void shutdown() {
        running = false;
        stopAntScan();
        stopScan();
        for (Link l : links.values()) drop(l, 0);
        links.clear();
        context.stopService(new Intent(context, HubService.class));
    }

    // ---- Scanning ----

    private void startScan(long now) {
        BluetoothLeScanner s = adapter.getBluetoothLeScanner();
        if (s == null) return;
        scanAt = now;
        // The filter matters: Android pauses unfiltered scans when the screen is off.
        s.startScan(Collections.singletonList(
                        new ScanFilter.Builder().setServiceUuid(new ParcelUuid(HR_SERVICE)).build()),
                new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback);
        scanner = s;
        scanProblem = null;
    }

    private void stopScan() {
        if (scanner == null) return;
        try {
            if (adapter.isEnabled()) scanner.stopScan(scanCallback);
        } catch (IllegalStateException e) {
            Log.w(TAG, "stopScan", e);
        }
        scanner = null;
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int type, final ScanResult result) {
            main.post(new Runnable() {
                @Override public void run() {
                    String address = result.getDevice().getAddress();
                    Seen s = seen.get(address);
                    if (s == null) seen.put(address, s = new Seen());
                    s.address = address;
                    s.device = result.getDevice();
                    String name = result.getScanRecord() == null ? null : result.getScanRecord().getDeviceName();
                    if (name == null) name = result.getDevice().getName();
                    if (name != null) s.name = name;
                    s.rssi = result.getRssi();
                    s.at = SystemClock.elapsedRealtime();
                }
            });
        }

        @Override public void onScanFailed(final int code) {
            main.post(new Runnable() {
                @Override public void run() {
                    Log.w(TAG, "Scan failed: " + code);
                    scanner = null;
                    scanProblem = "Bluetooth scan failed (" + code + ")";
                }
            });
        }
    };

    // ---- Connections ----

    private boolean connect(final Link l, BluetoothDevice device, long now) {
        l.since = now;
        l.dataAt = 0;
        l.bpm = 0;
        l.ready = false;
        l.gatt = device.connectGatt(context, false, new Callback(l), BluetoothDevice.TRANSPORT_LE);
        if (l.gatt == null) l.retryAt = now + RETRY_MS;
        return l.gatt != null;
    }

    private void drop(Link l, long now) {
        if (l.source != null) {
            l.source.close();
            l.source = null;
            l.retryAt = now + RETRY_MS;
        }
        if (l.gatt != null) {
            l.gatt.disconnect();
            l.gatt.close();
            l.gatt = null;
            l.retryAt = now + RETRY_MS;
        }
        l.ready = false;
        l.bpm = 0;
        l.dataAt = 0;
    }

    private final class Callback extends BluetoothGattCallback {
        private final Link link;
        Callback(Link link) { this.link = link; }

        /** Runs on the main thread, unless this connection has been replaced or closed since. */
        private void onMain(final BluetoothGatt gatt, final Runnable r) {
            main.post(new Runnable() {
                @Override public void run() { if (link.gatt == gatt) r.run(); }
            });
        }

        private void fail(BluetoothGatt gatt, String why) {
            Log.i(TAG, gatt.getDevice().getAddress() + ": " + why);
            drop(link, SystemClock.elapsedRealtime());
        }

        @Override public void onConnectionStateChange(final BluetoothGatt gatt, final int status, final int state) {
            onMain(gatt, new Runnable() {
                @Override public void run() {
                    if (state == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                        if (!gatt.discoverServices()) fail(gatt, "service discovery refused");
                    } else if (state == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                        fail(gatt, "disconnected, status " + status);
                    }
                }
            });
        }

        @Override public void onServicesDiscovered(final BluetoothGatt gatt, final int status) {
            onMain(gatt, new Runnable() {
                @Override public void run() {
                    BluetoothGattService s = gatt.getService(HR_SERVICE);
                    BluetoothGattCharacteristic c = s == null ? null : s.getCharacteristic(HR_MEASUREMENT);
                    BluetoothGattDescriptor d = c == null ? null : c.getDescriptor(CLIENT_CONFIG);
                    if (d == null || !gatt.setCharacteristicNotification(c, true)) {
                        fail(gatt, "no heart rate service");
                        return;
                    }
                    d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                    if (!gatt.writeDescriptor(d)) fail(gatt, "could not enable notifications");
                }
            });
        }

        @Override public void onDescriptorWrite(final BluetoothGatt gatt, BluetoothGattDescriptor d, final int status) {
            onMain(gatt, new Runnable() {
                @Override public void run() {
                    if (status != BluetoothGatt.GATT_SUCCESS) { fail(gatt, "notifications refused"); return; }
                    link.ready = true;
                    link.since = SystemClock.elapsedRealtime();
                }
            });
        }

        @Override public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic c) {
            // Read the value now: Android reuses the characteristic for the next packet.
            final int bpm = HeartRate.parse(c.getValue());
            if (bpm == HeartRate.INVALID) return;
            onMain(gatt, new Runnable() {
                @Override public void run() {
                    link.bpm = bpm;
                    link.dataAt = SystemClock.elapsedRealtime();
                }
            });
        }
    }
}
