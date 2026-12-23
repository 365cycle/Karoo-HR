package nl.cycle365.hr;

import android.content.Context;
import android.os.Handler;
import android.os.RemoteException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The heart rate the Karoo itself is using: one value, from whichever sensor the Karoo prefers.
 * Also reads the list of sensors paired to the Karoo, for the status text.
 */
final class KarooLink extends KarooConnection implements Source {
    static final String ADDRESS = "KAROO:HR";

    private final Listener listener;
    private boolean ready;
    /** Heart rate sensors paired to the Karoo, one per line. */
    String paired = "";
    /** Of those, the ANT+ ones: strap number and the name the Karoo shows. */
    final Map<Integer, String> antStraps = new HashMap<Integer, String>();
    /** The ones switched on, so the Karoo is using them and this app cannot. */
    final Set<Integer> antInUse = new HashSet<Integer>();

    KarooLink(Context context, Handler main, Listener listener) {
        super(context, main);
        this.listener = listener;
        open();
    }

    @Override void onConnected() throws RemoteException, JSONException {
        stream("TYPE_HEART_RATE_ID", "FIELD_HEART_RATE_ID", new ValueListener() {
            @Override public void onValue(double value) {
                if (!ready) { ready = true; listener.onReady(); }
                // Rounding "not a number" gives 0: no heart rate.
                long bpm = Math.round(value);
                listener.onBpm(bpm > 0 && bpm <= 250 ? (int) bpm : 0);
            }
        });
        listen("SavedDevices", new Receiver() {
            @Override void receive(JSONObject o) throws JSONException { devices(o.getJSONArray("devices")); }
        });
    }

    @Override void onGone(String problem) { listener.onGone(problem); }

    private void devices(JSONArray all) throws JSONException {
        StringBuilder s = new StringBuilder();
        antStraps.clear();
        antInUse.clear();
        for (int i = 0; i < all.length(); i++) {
            JSONObject d = all.getJSONObject(i);
            if (!d.toString().contains("HEART_RATE")) continue;
            s.append("\n").append(d.optString("name")).append(", ").append(d.optString("connectionType"))
                    .append(d.optBoolean("enabled", true) ? "" : ", off").append(" (").append(d.optString("id")).append(")");
            // The Karoo names ANT+ straps like "Heart Rate 436137".
            Matcher m = Pattern.compile("(\\d{1,7})$").matcher(d.optString("name"));
            if (d.optString("connectionType").equals("ANT_PLUS") && m.find()) {
                int number = Integer.parseInt(m.group(1)) & 0xFFFF;
                antStraps.put(number, d.optString("name"));
                if (d.optBoolean("enabled", true)) antInUse.add(number);
            }
        }
        paired = s.toString();
    }
}
