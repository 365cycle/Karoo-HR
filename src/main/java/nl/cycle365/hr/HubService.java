package nl.cycle365.hr;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/** Stops Android from closing the app, and with it the connections, while the ride app is in front. */
public final class HubService extends Service {
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(1, new Notification.Builder(this)
                .setSmallIcon(R.drawable.ic_status)
                .setContentTitle("365cycle HR is connected")
                .setPriority(Notification.PRIORITY_MIN)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, BoardActivity.class),
                        PendingIntent.FLAG_IMMUTABLE))
                .build());
        return START_NOT_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
