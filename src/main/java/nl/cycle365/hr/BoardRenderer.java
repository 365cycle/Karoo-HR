package nl.cycle365.hr;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.List;

/**
 * Draws the runners the way the Karoo draws its data fields. Shared by the full-screen board and
 * the ride data field.
 */
final class BoardRenderer {
    static final class Tile {
        final String name, note;
        final int bpm, zone;
        /** bpm 0 means no live reading; note then says why. */
        Tile(String name, int bpm, int zone, String note) {
            this.name = name; this.bpm = bpm; this.zone = zone; this.note = note;
        }
        String key() { return name + '|' + bpm + '|' + zone + '|' + note; }
    }

    static final int BLACK = 0xFF000000, WHITE = 0xFFFFFFFF, BACKGROUND = 0xFF484848, EDGE = 0xFF7D7D7D;
    /** The Karoo's own colours for five zones; index 0 is below zone 1. */
    static final int[] COLORS = {BLACK, 0xFF00B988, 0xFF60EEB2, 0xFFFFF500, 0xFFFB8C65, 0xFFD60404};
    /** Height of capitals and digits, as part of the text size, in the Karoo's typeface. */
    private static final float CAP = 0.698f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface font;
    private final String empty;

    BoardRenderer(Typeface font, String empty) {
        this.font = font;
        this.empty = empty;
    }

    static Typeface font(Context c) {
        return Typeface.createFromAsset(c.getAssets(), "fonts/PlexCondensed-Medium.ttf");
    }

    static int ink(int zone) { return zone == 0 || zone == 5 ? WHITE : BLACK; }

    void draw(Canvas c, int w, int h, List<Tile> tiles) {
        c.drawColor(BACKGROUND);
        paint.setTypeface(font);
        paint.setStyle(Paint.Style.FILL);
        int n = tiles.size();
        if (n == 0) {
            paint.setColor(WHITE);
            paint.setTextSize(fit(empty, w * 0.9f, Math.min(h * 0.4f, w * 0.08f)));
            c.drawText(empty, (w - paint.measureText(empty)) / 2, h / 2f, paint);
            return;
        }
        int cols = 1;
        float best = 0;
        for (int k = 1; k <= n; k++) {
            float s = Math.min(h / (float) rows(n, k) * 0.72f, w / (float) k * 0.55f);
            if (s > best * 1.05f) { best = s; cols = k; }
        }
        int rows = rows(n, cols);
        float gap = Math.max(2, w / 120f), edge = gap / 2;
        float cw = (w - edge * 2 - gap * (cols - 1)) / cols, ch = (h - edge * 2 - gap * (rows - 1)) / rows;
        for (int i = 0; i < n; i++) {
            float x = edge + i % cols * (cw + gap), y = edge + i / cols * (ch + gap);
            // The last tile fills whatever is left of its row.
            tile(c, x, y, i == n - 1 ? w - edge - x : cw, ch, tiles.get(i));
        }
    }

    private static int rows(int n, int cols) { return (n + cols - 1) / cols; }

    private float fit(String s, float maxW, float size) {
        paint.setTextSize(size);
        float m = paint.measureText(s);
        return m > maxW ? size * maxW / m : size;
    }

    private void tile(Canvas c, float x, float y, float w, float h, Tile t) {
        boolean live = t.bpm > 0;
        box(c, x, y, w, h, live ? t.zone : 0, !live ? "" : t.zone == 0 ? "<Z1" : "Z" + t.zone, t.name,
                live ? String.valueOf(t.bpm) : null, "888", t.note);
    }

    /** One value in a field of its own, such as the pace. Sized for widest, so digits do not jump around. */
    void drawValue(Canvas c, int w, int h, String unit, String name, String value, String widest) {
        c.drawColor(BACKGROUND);
        paint.setTypeface(font);
        paint.setStyle(Paint.Style.FILL);
        float edge = Math.max(2, w / 120f) / 2;
        box(c, edge, edge, w - edge * 2, h - edge * 2, 0, unit, name, value, widest, "");
    }

    /** Small texts at the top left and right, and below them a number, or a note when that is null. */
    private void box(Canvas c, float x, float y, float w, float h, int zone, String left, String right,
            String number, String widest, String note) {
        float radius = Math.min(20, Math.min(w, h) * 0.17f);
        RectF box = new RectF(x, y, x + w, y + h);
        paint.setColor(COLORS[zone]);
        c.drawRoundRect(box, radius, radius, paint);
        if (zone == 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1);
            paint.setColor(EDGE);
            c.drawRoundRect(box, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(ink(zone));

        // Name at the top right and the zone or unit where the Karoo has its icon.
        float pad = Math.max(4, Math.min(w, h) * 0.08f);
        float label = Math.min(h * 0.26f, 32 + Math.max(0, w - 237) * 0.08f);
        label = Math.min(label, w * 0.2f);
        float base = y + h * 0.05f + pad * 0.7f + label * CAP;
        paint.setTextSize(label);
        c.drawText(left, x + pad, base, paint);
        String name = clip(right.toUpperCase(), w - 3 * pad - paint.measureText(left));
        c.drawText(name, x + w - pad - paint.measureText(name), base, paint);

        float bottom = y + h - Math.max(4, h * 0.05f), room = bottom - base - label * 0.3f;
        if (number != null) {
            paint.setTextSize(fit(widest, w - 2 * pad, room / CAP));
            // In a tall tile the number sits midway in the room below the name.
            float slack = Math.max(0, room - paint.getTextSize() * CAP);
            c.drawText(number, x + w - pad - paint.measureText(number), bottom - slack / 2, paint);
        } else {
            paint.setTextSize(fit(note, w - 2 * pad, label * 1.1f));
            c.drawText(note, x + (w - paint.measureText(note)) / 2,
                    bottom - (room - paint.getTextSize() * CAP) / 2, paint);
        }
    }

    private String clip(String s, float maxW) {
        if (paint.measureText(s) <= maxW) return s;
        int n = s.length();
        while (n > 0 && paint.measureText(s.substring(0, n) + "…") > maxW) n--;
        return n == 0 ? "" : s.substring(0, n) + "…";
    }
}
