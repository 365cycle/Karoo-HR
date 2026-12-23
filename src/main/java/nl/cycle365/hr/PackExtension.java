package nl.cycle365.hr;

import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;
import android.widget.RemoteViews;
import io.hammerhead.karooext.aidl.IHandler;
import io.hammerhead.karooext.aidl.IKarooExtension;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The data field on the ride pages. Speaks the karoo-ext protocol
 * (github.com/hammerheadnav/karoo-ext, Apache 2.0) directly, so the app needs no libraries.
 */
public final class PackExtension extends Service {
    private static final String TAG = "PackHR";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Field> fields = new HashMap<String, Field>();

    @Override public IBinder onBind(Intent intent) { return binder; }

    @Override public void onDestroy() {
        for (Field f : fields.values()) f.stop();
        fields.clear();
        super.onDestroy();
    }

    private void close(String id) {
        Field f = fields.remove(id);
        if (f != null) f.stop();
    }

    private final class Field implements Runnable {
        final IHandler handler;
        final int width, height;
        final boolean preview;
        final BoardRenderer renderer =
                new BoardRenderer(BoardRenderer.font(PackExtension.this), "Add runners in the 365cycle HR app");
        String shown;

        Field(IHandler handler, JSONObject config) throws JSONException {
            this.handler = handler;
            JSONObject size = config.getJSONObject("viewSize");
            width = Math.max(1, size.getInt("first"));
            height = Math.max(1, size.getInt("second"));
            preview = config.optBoolean("preview", false);
        }

        void start() {
            if (!preview) HrHub.get(PackExtension.this).acquire(this);
            try {
                Bundle b = new Bundle();
                b.putString("value", "{\"type\":\"io.hammerhead.karooext.models.UpdateGraphicConfig\",\"showHeader\":false}");
                b.putString("package", getPackageName());
                handler.onNext(b);
            } catch (RemoteException e) {
                Log.w(TAG, "Ride app went away", e);
            }
            run();
        }

        void stop() {
            main.removeCallbacks(this);
            HrHub.get(PackExtension.this).release(this);
        }

        @Override public void run() {
            List<BoardRenderer.Tile> tiles = preview ? sample() : HrHub.get(PackExtension.this).tiles();
            StringBuilder key = new StringBuilder();
            for (BoardRenderer.Tile t : tiles) key.append(t.key()).append('\n');
            if (!key.toString().equals(shown)) {
                Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
                renderer.draw(new Canvas(bitmap), width, height, tiles);
                RemoteViews views = new RemoteViews(getPackageName(), R.layout.field);
                views.setImageViewBitmap(R.id.board, bitmap);
                Bundle b = new Bundle();
                b.putParcelable("view", views);
                b.putString("package", getPackageName());
                try {
                    handler.onNext(b);
                    shown = key.toString();
                } catch (RemoteException e) {
                    Log.w(TAG, "Could not update the field", e);
                }
            }
            main.postDelayed(this, 1000);
        }

        private List<BoardRenderer.Tile> sample() {
            return Arrays.asList(new BoardRenderer.Tile("Runner 1", 128, 2, ""),
                    new BoardRenderer.Tile("Runner 2", 146, 3, ""), new BoardRenderer.Tile("Runner 3", 171, 5, ""));
        }
    }

    private final IKarooExtension.Stub binder = new IKarooExtension.Stub() {
        @Override public String libVersion() { return "1.1.10"; }

        @Override public void startView(final String id, final String typeId, final Bundle config, final IHandler h) {
            main.post(new Runnable() {
                @Override public void run() {
                    if (!"board".equals(typeId)) return;
                    close(id);
                    try {
                        Field f = new Field(h, new JSONObject(config.getString("value", "")));
                        fields.put(id, f);
                        f.start();
                    } catch (JSONException e) {
                        Log.e(TAG, "Unexpected field settings", e);
                    }
                }
            });
        }

        @Override public void stopView(final String id) {
            main.post(new Runnable() { @Override public void run() { close(id); } });
        }

        // Parts of the protocol this app has no use for.
        @Override public void startScan(String id, IHandler h) {}
        @Override public void stopScan(String id) {}
        @Override public void connectDevice(String id, String uid, IHandler h) {}
        @Override public void disconnectDevice(String id) {}
        @Override public void startStream(String id, String typeId, IHandler h) {}
        @Override public void stopStream(String id) {}
        @Override public void startMap(String id, IHandler h) {}
        @Override public void stopMap(String id) {}
        @Override public void startFit(String id, IHandler h) {}
        @Override public void stopFit(String id) {}
        @Override public void onBonusAction(String actionId) {}
    };
}
