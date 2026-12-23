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
import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** A connection to the Karoo's own data, following the karoo-ext protocol. Main thread only. */
abstract class KarooConnection {
    private static final String TAG = "PackHR", MODELS = "io.hammerhead.karooext.models.";
    private static int count;

    private final Context context;
    private final Handler main;
    private final int number = ++count;
    private final List<String> consumers = new ArrayList<String>();
    private IKarooSystem karoo;
    private boolean closed, bound;

    KarooConnection(Context context, Handler main) {
        this.context = context;
        this.main = main;
    }

    /** Ask for data here, with stream() and listen(). */
    abstract void onConnected() throws RemoteException, JSONException;
    /** Not called after close(). problem is null for an ordinary loss of connection. */
    abstract void onGone(String problem);

    final void open() {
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
                onConnected();
            } catch (RemoteException e) {
                gone(null);
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override public void onServiceDisconnected(ComponentName name) { gone(null); }
    };

    interface ValueListener {
        /** Not a number while the Karoo has no value. */
        void onValue(double value);
    }

    /** Follow one of the Karoo's data types, such as TYPE_HEART_RATE_ID. */
    final void stream(String type, final String field, final ValueListener listener)
            throws RemoteException, JSONException {
        listen("stream", new JSONObject().put("type", MODELS + "OnStreamState.StartStreaming")
                .put("dataTypeId", type), new Receiver() {
            @Override void receive(JSONObject o) throws JSONException {
                JSONObject state = o.getJSONObject("state");
                double value = Double.NaN;
                if (state.optString("type").endsWith("Streaming"))
                    value = state.getJSONObject("dataPoint").getJSONObject("values").optDouble(field);
                listener.onValue(value);
            }
        });
    }

    /** Follow another event, named after its karoo-ext class. */
    final void listen(String event, Receiver receiver) throws RemoteException, JSONException {
        listen(event, new JSONObject().put("type", MODELS + event + ".Params"), receiver);
    }

    private void listen(String name, JSONObject request, Receiver receiver) throws RemoteException {
        String id = "cycle365hr-" + number + "-" + consumers.size() + "-" + name;
        consumers.add(id);
        Bundle b = new Bundle();
        b.putString("value", request.toString());
        b.putString("package", context.getPackageName());
        karoo.addEventConsumer(id, b, receiver);
    }

    abstract class Receiver extends IHandler.Stub {
        abstract void receive(JSONObject o) throws JSONException;

        @Override public void onNext(final Bundle b) {
            final String value = b.getString("value");
            main.post(new Runnable() {
                @Override public void run() {
                    if (closed || value == null) return;
                    try {
                        receive(new JSONObject(value));
                    } catch (JSONException e) {
                        Log.w(TAG, "Unexpected message from Karoo: " + value, e);
                    }
                }
            });
        }
        @Override public void onError(String message) { Log.w(TAG, "Karoo: " + message); }
        @Override public void onComplete() {}
    }

    private void gone(final String problem) {
        main.post(new Runnable() { @Override public void run() { if (!closed) onGone(problem); } });
    }

    public void close() {
        closed = true;
        if (karoo != null) {
            try {
                for (String id : consumers) karoo.removeEventConsumer(id);
            } catch (RemoteException e) {
                Log.i(TAG, "Karoo system already gone");
            }
        }
        karoo = null;
        if (bound) context.unbindService(connection);
        bound = false;
    }
}
