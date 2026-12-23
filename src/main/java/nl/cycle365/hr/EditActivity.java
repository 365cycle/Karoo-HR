package nl.cycle365.hr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Name, sensor and heart rate zones of one runner. */
public final class EditActivity extends Activity {
    private final Handler handler = new Handler();
    private Runner runner;
    private EditText name, max;
    private final EditText[] zones = new EditText[Zones.COUNT];
    private TextView live, error;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            BoardRenderer.Tile t = HrHub.get(EditActivity.this).tile(runner);
            live.setTextColor(t.bpm > 0 ? Ui.LIVE : Ui.GREY);
            live.setText(runner.sensor + ": " + (t.bpm > 0 ? t.bpm + " bpm" : t.note));
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        runner = Store.byId(this, getIntent().getStringExtra("id"));
        if (runner == null) { finish(); return; }
        LinearLayout page = Ui.page(this, "Edit runner");
        live = Ui.note(this, "");
        page.addView(live);

        name = new EditText(this);
        name.setId(100);
        name.setHint("Name");
        name.setSingleLine();
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});
        name.setText(runner.name);
        style(name);
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(Ui.MATCH, Ui.px(this, 84));
        wide.setMargins(Ui.px(this, 24), 0, Ui.px(this, 24), 0);
        page.addView(name, wide);

        max = number(101, runner.maxHr);
        page.addView(Ui.section(this, "Heart rate zones"));
        page.addView(row("Max HR", 0, max));
        page.addView(Ui.button(this, "Fill zones from max", new View.OnClickListener() {
            @Override public void onClick(View v) {
                int m = value(max);
                if (m < 100 || m > Zones.MAX) { error.setText("Max HR must be between 100 and " + Zones.MAX); return; }
                int[] z = Zones.fromMax(m);
                for (int i = 0; i < Zones.COUNT; i++) zones[i].setText(String.valueOf(z[i]));
                error.setText("");
            }
        }));
        page.addView(Ui.note(this, "Each zone starts at (bpm):"));
        for (int i = 0; i < Zones.COUNT; i++) {
            zones[i] = number(110 + i, runner.zones[i]);
            page.addView(row("Zone " + (i + 1), i + 1, zones[i]));
        }
        error = Ui.note(this, "");
        error.setTextColor(0xFFD60404);
        page.addView(error);
        page.addView(Ui.section(this, "Runner"));
        Ui.corner(this, Ui.frame(this), false, R.drawable.ic_check, "Save", new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
        page.addView(Ui.button(this, "Change sensor", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(EditActivity.this, ScanActivity.class).putExtra("id", runner.id));
            }
        }));
        page.addView(Ui.button(this, "Remove runner", new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(EditActivity.this).setMessage("Remove " + runner.name + "?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Store.all(EditActivity.this).remove(runner);
                                Store.save(EditActivity.this);
                                finish();
                            }
                        }).show();
            }
        }));
    }

    private EditText number(int id, int value) {
        EditText e = new EditText(this);
        e.setId(id);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
        e.setGravity(Gravity.CENTER);
        style(e);
        e.setSelectAllOnFocus(true);
        e.setText(String.valueOf(value));
        return e;
    }

    private void style(EditText e) {
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.px(this, 32));
        e.setTextColor(Ui.INK);
    }

    /** A label, coloured like its zone on the board, and the field beside it. */
    private View row(String label, int zone, EditText field) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.px(this, 24), Ui.px(this, 4), Ui.px(this, 24), Ui.px(this, 4));
        TextView t = Ui.text(this, label, 28, zone == 0 ? Ui.INK : BoardRenderer.ink(zone));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(zone == 0 ? 0 : Ui.px(this, 18), 0, 0, 0);
        if (zone > 0) {
            android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
            d.setColor(BoardRenderer.COLORS[zone]);
            d.setCornerRadius(Ui.px(this, 12));
            t.setBackground(d);
        }
        row.addView(t, new LinearLayout.LayoutParams(0, Ui.px(this, 66), 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.px(this, 84), 1);
        p.leftMargin = Ui.px(this, 16);
        row.addView(field, p);
        return row;
    }

    private static int value(EditText e) {
        String s = e.getText().toString();
        return s.isEmpty() ? 0 : Integer.parseInt(s);
    }

    /** Null when saved, otherwise what is wrong. */
    private String save() {
        String n = name.getText().toString().trim();
        if (n.isEmpty()) return "Enter a name";
        int[] z = new int[Zones.COUNT];
        for (int i = 0; i < Zones.COUNT; i++) z[i] = value(zones[i]);
        String p = Zones.problem(z);
        if (p != null) return p;
        runner.name = n;
        runner.maxHr = value(max);
        runner.zones = z;
        Store.save(this);
        return null;
    }

    @Override public void onBackPressed() {
        final String p = save();
        if (p == null) { super.onBackPressed(); return; }
        new AlertDialog.Builder(this).setMessage(p + ". Leave without saving?")
                .setNegativeButton("Keep editing", null)
                .setPositiveButton("Leave", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { finish(); }
                }).show();
    }

    @Override protected void onStart() {
        super.onStart();
        if (runner == null) return;
        HrHub.get(this).acquire(this);
        refresh.run();
    }

    @Override protected void onStop() {
        handler.removeCallbacks(refresh);
        HrHub.get(this).release(this);
        super.onStop();
    }
}
