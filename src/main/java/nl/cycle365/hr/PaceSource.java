package nl.cycle365.hr;

import android.content.Context;
import android.os.Handler;
import android.os.RemoteException;
import org.json.JSONException;

/** Follows one of the Karoo's speeds, and connects again when the Karoo system restarts. */
final class PaceSource {
    private static final long RETRY_MS = 3000;
    private final Context context;
    private final Handler main;
    private final String type, field;
    private KarooConnection connection;
    private double speed = Double.NaN;

    PaceSource(Context context, Handler main, String type, String field) {
        this.context = context;
        this.main = main;
        this.type = type;
        this.field = field;
        connect.run();
    }

    String pace() { return Pace.format(speed); }

    private final Runnable connect = new Runnable() {
        @Override public void run() {
            connection = new KarooConnection(context, main) {
                @Override void onConnected() throws RemoteException, JSONException {
                    stream(type, field, new ValueListener() {
                        @Override public void onValue(double value) { speed = value; }
                    });
                }
                @Override void onGone(String problem) {
                    speed = Double.NaN;
                    close();
                    main.postDelayed(connect, RETRY_MS);
                }
            };
            connection.open();
        }
    };

    void close() {
        main.removeCallbacks(connect);
        connection.close();
    }
}
