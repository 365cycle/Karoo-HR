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
 * The data fields on the ride pages. Speaks the karoo-ext protocol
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

    /** A field on a ride page. Draws itself again whenever its content changes, at most once a second. */
    private abstract class Field implements Runnable {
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

        /** Everything that is on screen, as text. */
        abstract String content();
        abstract void draw(Canvas canvas);

        void start() {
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

        void stop() { main.removeCallbacks(this); }

        @Override public void run() {
            String content = content();
            if (!content.equals(shown)) {
                Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
                draw(new Canvas(bitmap));
                RemoteViews views = new RemoteViews(getPackageName(), R.layout.field);
                views.setImageViewBitmap(R.id.board, bitmap);
                Bundle b = new Bundle();
                b.putParcelable("view", views);
                b.putString("package", getPackageName());
                try {
                    handler.onNext(b);
                    shown = content;
                } catch (RemoteException e) {
                    Log.w(TAG, "Could not update the field", e);
                }
            }
            main.postDelayed(this, 1000);
        }
    }

    /** All runners. */
    private final class BoardField extends Field {
        private List<BoardRenderer.Tile> tiles;

        BoardField(IHandler handler, JSONObject config) throws JSONException { super(handler, config); }

        @Override void start() {
            if (!preview) HrHub.get(PackExtension.this).acquire(this);
            super.start();
        }

        @Override void stop() {
            super.stop();
            HrHub.get(PackExtension.this).release(this);
        }

        @Override String content() {
            tiles = preview ? sample() : HrHub.get(PackExtension.this).tiles();
            StringBuilder key = new StringBuilder();
            for (BoardRenderer.Tile t : tiles) key.append(t.key()).append('\n');
            return key.toString();
        }

        @Override void draw(Canvas canvas) { renderer.draw(canvas, width, height, tiles); }

        private List<BoardRenderer.Tile> sample() {
            return Arrays.asList(new BoardRenderer.Tile("Runner 1", 128, 2, ""),
                    new BoardRenderer.Tile("Runner 2", 146, 3, ""), new BoardRenderer.Tile("Runner 3", 171, 5, ""));
        }
    }

    /** One of the Karoo's own speeds, shown as minutes per kilometre. */
    private final class PaceField extends Field {
        private final String name;
        private final PaceSource source;

        PaceField(IHandler handler, JSONObject config, String name, String type, String field) throws JSONException {
            super(handler, config);
            this.name = name;
            source = preview ? null : new PaceSource(PackExtension.this, main, type, field);
        }

        @Override void stop() {
            super.stop();
            if (source != null) source.close();
        }

        @Override String content() { return source == null ? "5:30" : source.pace(); }

        @Override void draw(Canvas canvas) {
            renderer.drawValue(canvas, width, height, "/km", name, content(), "88:88");
        }
    }

    /** Null for a field this app does not have. */
    private Field field(String type, IHandler h, JSONObject config) throws JSONException {
        if ("board".equals(type)) return new BoardField(h, config);
        // The momentary speed jumps around too much to run by, so pace uses the 5 second average.
        if ("pace".equals(type))
            return new PaceField(h, config, "Pace", "TYPE_5S_AVERAGE_SPEED_ID", "FIELD_5S_AVERAGE_SPEED_ID");
        if ("pace-average".equals(type))
            return new PaceField(h, config, "Avg pace", "TYPE_AVERAGE_SPEED_ID", "FIELD_AVERAGE_SPEED_ID");
        if ("pace-lap".equals(type))
            return new PaceField(h, config, "Lap pace", "TYPE_AVERAGE_SPEED_LAP_ID", "FIELD_AVERAGE_SPEED_ID");
        return null;
    }

    private final IKarooExtension.Stub binder = new IKarooExtension.Stub() {
        @Override public String libVersion() { return "1.1.10"; }

        @Override public void startView(final String id, final String typeId, final Bundle config, final IHandler h) {
            main.post(new Runnable() {
                @Override public void run() {
                    close(id);
                    try {
                        Field f = field(typeId, h, new JSONObject(config.getString("value", "")));
                        if (f == null) return;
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
