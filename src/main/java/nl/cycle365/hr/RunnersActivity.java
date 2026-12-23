package nl.cycle365.hr;

import android.app.Activity;
import android.content.Intent;
import android.os.Handler;
import android.view.View;
import android.widget.LinearLayout;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RunnersActivity extends Activity {
    private final Handler handler = new Handler();
    private final Map<Runner, Ui.Row> rows = new LinkedHashMap<Runner, Ui.Row>();

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            for (Map.Entry<Runner, Ui.Row> e : rows.entrySet()) {
                BoardRenderer.Tile t = HrHub.get(RunnersActivity.this).tile(e.getKey());
                e.getValue().show(t.bpm == 0 ? t.note : t.zone == 0 ? "Below zone 1" : "Zone " + t.zone, t.bpm);
            }
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onStart() {
        super.onStart();
        HrHub.get(this).acquire(this);
        rows.clear();
        LinearLayout page = Ui.page(this, "Runners");
        for (final Runner r : Store.all(this)) {
            Ui.Row row = new Ui.Row(this, r.name, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(RunnersActivity.this, EditActivity.class).putExtra("id", r.id));
                }
            });
            rows.put(r, row);
            page.addView(row);
        }
        if (rows.isEmpty()) page.addView(Ui.note(this, "Tap + to add a runner."));
        if (rows.size() < Store.LIMIT)
            Ui.corner(this, Ui.frame(this), false, R.drawable.ic_plus, "Add runner", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(RunnersActivity.this, ScanActivity.class));
                }
            });
        else page.addView(Ui.note(this, "6 runners is the most this Karoo can connect to."));
        page.addView(Ui.note(this, "365cycle HR " + Ui.version(this) + " by 365cycle.nl\nFree to use, not for sale."));
        page.addView(Ui.button(this, "License", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(RunnersActivity.this, LicenseActivity.class));
            }
        }));
        refresh.run();
    }

    @Override protected void onStop() {
        handler.removeCallbacks(refresh);
        HrHub.get(this).release(this);
        super.onStop();
    }
}
