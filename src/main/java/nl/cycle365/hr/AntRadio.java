package nl.cycle365.hr;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.RemoteException;
import com.dsi.ant.AntService;
import com.dsi.ant.channel.AntChannelProvider;

/** Asks the ANT radio how many channels are free. Only for the status text; it uses no channel itself. */
final class AntRadio {
    private final Context context;
    private final boolean bound;
    private AntChannelProvider provider;
    private String state = "connecting";

    AntRadio(Context context) {
        this.context = context;
        bound = AntService.bindService(context, connection);
        if (!bound) state = "radio service not reachable";
    }

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            try {
                provider = new AntService(service).getChannelProvider();
            } catch (RemoteException e) {
                state = "no answer";
            }
        }
        @Override public void onServiceDisconnected(ComponentName name) { provider = null; state = "disconnected"; }
    };

    String status() {
        if (provider == null) return state;
        try {
            return provider.getNumChannelsAvailable() + (provider.isLegacyInterfaceInUse() ? " (radio claimed by another app)" : "");
        } catch (RemoteException e) {
            return "no answer";
        }
    }

    void close() { if (bound) context.unbindService(connection); }
}
