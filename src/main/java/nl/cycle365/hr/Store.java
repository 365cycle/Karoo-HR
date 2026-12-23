package nl.cycle365.hr;

import android.content.Context;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** Saved runners. Main thread only. */
final class Store {
    /** Android's Bluetooth stack holds about 7 connections; leave one for the Karoo itself. */
    static final int LIMIT = 6;
    private static List<Runner> cache;
    private Store() {}

    static List<Runner> all(Context c) {
        if (cache == null) {
            cache = new ArrayList<Runner>();
            try {
                JSONArray a = new JSONArray(c.getSharedPreferences("pack", 0).getString("runners", "[]"));
                for (int i = 0; i < a.length(); i++) cache.add(Runner.fromJson(a.getJSONObject(i)));
            } catch (JSONException e) {
                Log.e("PackHR", "Could not read saved runners", e);
            }
        }
        return cache;
    }

    static Runner byId(Context c, String id) {
        for (Runner r : all(c)) if (r.id.equals(id)) return r;
        return null;
    }

    static boolean uses(Context c, String address) {
        for (Runner r : all(c)) if (r.address.equals(address)) return true;
        return false;
    }

    static void save(Context c) {
        JSONArray a = new JSONArray();
        try {
            for (Runner r : all(c)) a.put(r.toJson());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        c.getSharedPreferences("pack", 0).edit().putString("runners", a.toString()).apply();
    }
}
