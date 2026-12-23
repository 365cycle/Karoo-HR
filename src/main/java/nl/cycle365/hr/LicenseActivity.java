package nl.cycle365.hr;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** What people may and may not do with the app, with the full licenses below. */
public final class LicenseActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.page(this, "License");
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        logo.setContentDescription("365cycle.nl");
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.px(this, 260), Ui.px(this, 260));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = Ui.px(this, 16);
        page.addView(logo, p);
        page.addView(Ui.note(this, "365cycle HR " + Ui.version(this) + "\n© 2026 365cycle.nl"));

        page.addView(Ui.section(this, "Allowed"));
        item(page, "Use the app for free");
        item(page, "Use it while coaching, also when you are paid for that");
        item(page, "Change the app and share it for free, under this same license");

        page.addView(Ui.section(this, "Not allowed"));
        item(page, "Sell the app");
        item(page, "Sell a changed version, or an app that contains a substantial part of it");
        item(page, "Share it without its license");

        page.addView(Ui.note(this, "The app comes without any warranty. It is not a medical device. "
                + "This is a summary: the full license applies."));

        page.addView(Ui.section(this, "Full texts"));
        text(page, "365cycle HR license", "LICENSE.txt");
        text(page, "Karoo extensions, SRAM LLC", "LICENSE-karoo-ext.txt");
        text(page, "ANT+ libraries, Garmin", "LICENSE-ANT.txt");
        text(page, "IBM Plex typeface", "fonts/LICENSE-IBM-Plex.txt");
    }

    private void item(LinearLayout page, String s) {
        TextView t = Ui.text(this, s, 26, Ui.INK);
        t.setPadding(Ui.px(this, 24), Ui.px(this, 16), Ui.px(this, 24), Ui.px(this, 16));
        page.addView(t);
        page.addView(Ui.line(this));
    }

    /** A button that opens and closes the text below it. */
    private void text(LinearLayout page, String title, final String file) {
        final TextView body = Ui.text(this, "", 18, Ui.INK);
        body.setPadding(Ui.px(this, 24), Ui.px(this, 8), Ui.px(this, 24), Ui.px(this, 16));
        body.setVisibility(View.GONE);
        page.addView(Ui.button(this, title, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (body.length() == 0) body.setText(read(file));
                body.setVisibility(body.getVisibility() == View.GONE ? View.VISIBLE : View.GONE);
            }
        }));
        page.addView(body);
    }

    private String read(String file) {
        try {
            InputStream in = getAssets().open(file);
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int n; (n = in.read(buffer)) > 0;) out.write(buffer, 0, n);
                return out.toString("UTF-8");
            } finally {
                in.close();
            }
        } catch (IOException e) {
            Log.e("PackHR", "Missing " + file, e);
            return "This text is missing. See the LICENSE file that comes with the source.";
        }
    }
}
