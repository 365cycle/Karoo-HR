package nl.cycle365.hr;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pick a sensor: for a new runner, or as a replacement when "id" is given. */
public final class ScanActivity extends Activity {
    private final Handler handler = new Handler();
    private final Map<String, Ui.Row> rows = new HashMap<String, Ui.Row>();
    private LinearLayout list;
    private TextView status, details;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            HrHub hub = HrHub.get(ScanActivity.this);
            List<HrHub.Seen> found = hub.available();
            // Rows are only ever added, so nothing moves under a finger about to tap.
            for (HrHub.Seen s : found) {
                final String address = s.address;
                final String name = s.name == null ? "Heart rate sensor" : s.name;
                Ui.Row b = rows.get(address);
                if (b == null) {
                    b = new Ui.Row(ScanActivity.this, name, new View.OnClickListener() {
                        @Override public void onClick(View v) { pick(address, name); }
                    });
                    rows.put(address, b);
                    list.addView(b);
                }
                int bpm = hub.bpm(address);
                b.title.setText(name);
                if (address.equals(KarooLink.ADDRESS)) b.show("The sensor the Karoo uses", bpm);
                else if (s.device == null) b.show(bpm == 0 && hub.usedByKaroo(address) ? "Turn off in Karoo first"
                        : "ANT+ " + AntStraps.number(address), bpm);
                else b.show("Bluetooth, " + (s.rssi > -65 ? "very close" : s.rssi > -80 ? "nearby" : "far away"), 0);
            }
            String p = hub.problem();
            status.setText(p != null ? p : rows.size() < 2 ? "Searching…" : "Tap the runner's sensor");
            details.setText(hub.status());
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.page(this, "Find sensor");
        status = Ui.note(this, "");
        status.setTextColor(Ui.WARN);
        page.addView(status);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        page.addView(list);
        page.addView(Ui.note(this, "Watches must be broadcasting their heart rate. Turn the sensor off in the "
                + "Karoo's own sensor list first: it can be used by the Karoo or by this app, not both. "
                + "Bluetooth is only needed for Bluetooth sensors."));
        page.addView(Ui.section(this, "Status"));
        details = Ui.note(this, "");
        page.addView(details);
    }

    private void pick(String address, String sensor) {
        String id = getIntent().getStringExtra("id");
        Runner r = id == null ? null : Store.byId(this, id);
        if (Store.uses(this, address)) return;
        if (r == null) {
            if (Store.all(this).size() >= Store.LIMIT) { finish(); return; }
            r = new Runner();
            r.id = UUID.randomUUID().toString();
            r.name = "Runner " + (Store.all(this).size() + 1);
            Store.all(this).add(r);
            startActivity(new Intent(this, EditActivity.class).putExtra("id", r.id));
        }
        r.address = address;
        r.sensor = sensor;
        Store.save(this);
        finish();
    }

    @Override protected void onStart() {
        super.onStart();
        HrHub.get(this).acquire(this);
        HrHub.get(this).setDiscovering(true);
        refresh.run();
    }

    @Override protected void onStop() {
        handler.removeCallbacks(refresh);
        HrHub.get(this).setDiscovering(false);
        HrHub.get(this).release(this);
        super.onStop();
    }
}
