package nl.cycle365.hr;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class Runner {
    String id, name, address, sensor;
    int maxHr = 190;
    int[] zones = Zones.fromMax(190);

    JSONObject toJson() throws JSONException {
        JSONArray z = new JSONArray();
        for (int v : zones) z.put(v);
        return new JSONObject().put("id", id).put("name", name).put("address", address)
                .put("sensor", sensor).put("maxHr", maxHr).put("zones", z);
    }

    static Runner fromJson(JSONObject o) throws JSONException {
        Runner r = new Runner();
        r.id = o.getString("id");
        r.name = o.getString("name");
        r.address = o.getString("address");
        r.sensor = o.optString("sensor", "");
        r.maxHr = o.getInt("maxHr");
        JSONArray z = o.getJSONArray("zones");
        for (int i = 0; i < Zones.COUNT; i++) r.zones[i] = z.getInt(i);
        return r;
    }
}
