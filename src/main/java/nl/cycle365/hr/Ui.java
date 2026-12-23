package nl.cycle365.hr;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Building blocks that copy the look of the Karoo's own screens. Sizes are pixels on its 480 wide display. */
final class Ui {
    static final int TITLE = 0xFF1A2D3D, INK = 0xFF000000, GREY = 0xFF7D7D7D, LINE = 0xFFE0E0E0, LIVE = 0xFF0DBA75,
            BACK = 0xFFA0B4BE, ACTION = 0xFF214559, WARN = 0xFFC25400, MATCH = -1, WRAP = -2;
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private Ui() {}

    static int px(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().widthPixels / 480f); }

    /** Title bar, scrolling content and the back button. Returns the column to fill. */
    static LinearLayout page(final Activity a, String title) {
        TextView t = text(a, title.toUpperCase(), 38, TITLE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        // Room at the end, so the last item can scroll clear of the round buttons.
        column.setPadding(0, 0, 0, px(a, 130));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(column);
        LinearLayout all = new LinearLayout(a);
        all.setOrientation(LinearLayout.VERTICAL);
        all.addView(t, new LinearLayout.LayoutParams(MATCH, px(a, 72)));
        all.addView(line(a));
        all.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        FrameLayout root = new FrameLayout(a);
        root.addView(all);
        a.setContentView(root);
        corner(a, root, true, R.drawable.ic_back, "Back", new View.OnClickListener() {
            @Override public void onClick(View v) { a.onBackPressed(); }
        });
        return column;
    }

    /** The Karoo's half-round button against the left or right edge. */
    static void corner(Activity a, FrameLayout root, boolean left, int icon, String label, View.OnClickListener l) {
        int size = px(a, 100), r = size / 2;
        ImageView b = new ImageView(a);
        b.setImageResource(icon);
        b.setColorFilter(left ? INK : 0xFFFFFFFF);
        int side = px(a, 29);
        b.setPadding(left ? side : px(a, 45), px(a, 37), left ? px(a, 45) : side, px(a, 37));
        b.setContentDescription(label);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(left ? BACK : ACTION);
        shape.setCornerRadii(left ? new float[]{0, 0, r, r, r, r, 0, 0} : new float[]{r, r, 0, 0, 0, 0, r, r});
        b.setBackground(ripple(shape));
        b.setOnClickListener(l);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(size, size,
                Gravity.BOTTOM | (left ? Gravity.LEFT : Gravity.RIGHT));
        p.bottomMargin = px(a, 18);
        root.addView(b, p);
    }

    /** The page's outer frame, for adding a right corner button. */
    static FrameLayout frame(Activity a) {
        return (FrameLayout) ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
    }

    private static RippleDrawable ripple(android.graphics.drawable.Drawable d) {
        return new RippleDrawable(ColorStateList.valueOf(0x33000000), d, d);
    }

    static View line(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(MATCH, px(c, 2)));
        return v;
    }

    static TextView text(Context c, String s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(c, size));
        t.setTextColor(color);
        t.setTypeface(MEDIUM);
        return t;
    }

    /** Small print with the usual page margins. */
    static TextView note(Context c, String s) {
        TextView t = text(c, s, 22, GREY);
        t.setPadding(px(c, 24), px(c, 16), px(c, 24), px(c, 8));
        return t;
    }

    static TextView section(Context c, String s) {
        TextView t = text(c, s.toUpperCase(), 23, 0xFF636363);
        t.setBackgroundColor(0xFFDDDDDD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(c, 30), 0, px(c, 30), 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(MATCH, px(c, 64)));
        return t;
    }

    /** List row like in the Karoo's sensor list: heart, name with a line below it, and a value. */
    static final class Row extends LinearLayout {
        final TextView title, detail, value;
        private final ImageView heart;

        Row(Context c, String name, OnClickListener l) {
            super(c);
            setOrientation(VERTICAL);
            LinearLayout h = new LinearLayout(c);
            h.setGravity(Gravity.CENTER_VERTICAL);
            h.setPadding(px(c, 22), 0, px(c, 24), 0);
            heart = new ImageView(c);
            heart.setImageResource(R.drawable.ic_heart);
            h.addView(heart, new LayoutParams(px(c, 38), px(c, 38)));
            LinearLayout words = new LinearLayout(c);
            words.setOrientation(VERTICAL);
            words.setPadding(px(c, 22), 0, px(c, 12), 0);
            title = text(c, name, 28, INK);
            detail = text(c, "", 22, GREY);
            for (TextView t : new TextView[]{title, detail}) {
                t.setSingleLine();
                t.setEllipsize(TextUtils.TruncateAt.END);
                words.addView(t);
            }
            h.addView(words, new LayoutParams(0, WRAP, 1));
            value = text(c, "", 34, INK);
            h.addView(value);
            h.setBackground(ripple(new android.graphics.drawable.ColorDrawable(Color.WHITE)));
            h.setOnClickListener(l);
            addView(h, new LayoutParams(MATCH, px(c, 100)));
            addView(line(c));
            show("", 0);
        }

        /** Green heart and the number when live, grey otherwise. */
        void show(String below, int bpm) {
            detail.setText(below);
            value.setText(bpm > 0 ? String.valueOf(bpm) : "");
            heart.setColorFilter(bpm > 0 ? LIVE : GREY);
        }
    }

    /** The grey-blue pill button from the Extensions page. */
    static View button(Context c, String s, View.OnClickListener l) {
        TextView b = text(c, s.toUpperCase(), 22, INK);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(BACK);
        shape.setCornerRadius(px(c, 33));
        b.setBackground(ripple(shape));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, px(c, 66));
        p.setMargins(px(c, 24), px(c, 14), px(c, 24), px(c, 6));
        b.setLayoutParams(p);
        return b;
    }

    static String version(Context c) {
        try {
            return "v" + c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
