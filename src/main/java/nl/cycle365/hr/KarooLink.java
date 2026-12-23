package nl.cycle365.hr;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import io.hammerhead.karooext.aidl.IHandler;
import io.hammerhead.karooext.aidl.IKarooSystem;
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
final class KarooLink implements Source {
    static final String ADDRESS = "KAROO:HR";
    private static final String MODELS = "io.hammerhead.karooext.models.";

    private final Context context;
    private final Handler main;
    private final Listener listener;
    private IKarooSystem karoo;
    private boolean closed, bound, ready;
    /** Heart rate sensors paired to the Karoo, one per line. */
    String paired = "";
    /** Of those, the ANT+ ones: strap number and the name the Karoo shows. */
    final Map<Integer, String> antStraps = new HashMap<Integer, String>();
    /** The ones switched on, so the Karoo is using them and this app cannot. */
    final Set<Integer> antInUse = new HashSet<Integer>();

    KarooLink(Context context, Handler main, Listener listener) {
        this.context = context;
        this.main = main;
        this.listener = listener;
        Intent i = new Intent("KarooSystem");
        i.setComponent(new ComponentName("io.hammerhead.appstore", "io.hammerhead.appstore.service.AppStoreService"));
        i.putExtra("package", context.getPackageName());
        bound = context.bindService(i, connection, Context.BIND_AUTO_CREATE);
        if (!bound) gone("Karoo system not reachable");
    }

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            if (closed) return;
            karoo = IKarooSystem.Stub.asInterface(service);
            try {
                karoo.addEventConsumer("cycle365hr-hr", request(new JSONObject()
                        .put("type", MODELS + "OnStreamState.StartStreaming")
                        .put("dataTypeId", "TYPE_HEART_RATE_ID")), new Receiver() {
                    @Override void receive(JSONObject o) throws JSONException { state(o.getJSONObject("state")); }
                });
                karoo.addEventConsumer("cycle365hr-devices", request(new JSONObject()
                        .put("type", MODELS + "SavedDevices.Params")), new Receiver() {
                    @Override void receive(JSONObject o) throws JSONException { devices(o.getJSONArray("devices")); }
                });
            } catch (RemoteException e) {
                gone(null);
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override public void onServiceDisconnected(ComponentName name) { gone(null); }
    };

    private Bundle request(JSONObject o) {
        Bundle b = new Bundle();
        b.putString("value", o.toString());
        b.putString("package", context.getPackageName());
        return b;
    }

    private abstract class Receiver extends IHandler.Stub {
        abstract void receive(JSONObject o) throws JSONException;

        @Override public void onNext(final Bundle b) {
            final String value = b.getString("value");
            main.post(new Runnable() {
                @Override public void run() {
                    if (closed || value == null) return;
                    try {
                        receive(new JSONObject(value));
                    } catch (JSONException e) {
                        Log.w("PackHR", "Unexpected message from Karoo: " + value, e);
                    }
                }
            });
        }
        @Override public void onError(String message) { Log.w("PackHR", "Karoo: " + message); }
        @Override public void onComplete() {}
    }

    private void state(JSONObject state) throws JSONException {
        if (!ready) { ready = true; listener.onReady(); }
        int bpm = 0;
        if (state.optString("type").endsWith("Streaming")) {
            JSONObject values = state.getJSONObject("dataPoint").getJSONObject("values");
            bpm = (int) Math.round(values.optDouble("FIELD_HEART_RATE_ID", 0));
        }
        listener.onBpm(bpm > 0 && bpm <= 250 ? bpm : 0);
    }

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

    private void gone(final String problem) {
        main.post(new Runnable() { @Override public void run() { if (!closed) listener.onGone(problem); } });
    }

    @Override public void close() {
        closed = true;
        if (karoo != null) {
            try {
                karoo.removeEventConsumer("cycle365hr-hr");
                karoo.removeEventConsumer("cycle365hr-devices");
            } catch (RemoteException e) {
                Log.i("PackHR", "Karoo system already gone");
            }
        }
        karoo = null;
        if (bound) context.unbindService(connection);
        bound = false;
    }
}
