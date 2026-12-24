package com.example.girlssafety.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** The last SOS activations, newest first. Backed up with the account, always without locations. */
public final class SosHistory {
    public static final int MAX = 20;

    public static final class Entry {
        public long time;
        public String source = "";
        public boolean cancelled;
        /** Contacts whose text reached the mobile network. */
        public int reached;
        public int total;
        /** Contacts who pressed "I have seen this" on the live map. */
        public int seen;
    }

    private SosHistory() {
    }

    public static List<Entry> fromJson(String json) {
        List<Entry> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                Entry e = new Entry();
                e.time = o.getLong("time");
                e.source = o.optString("source");
                e.cancelled = o.optBoolean("cancelled");
                e.reached = o.optInt("reached");
                e.total = o.optInt("total");
                e.seen = o.optInt("seen");
                out.add(e);
            }
        } catch (JSONException e) {
            out.clear();
        }
        return out;
    }

    public static String toJson(List<Entry> entries) {
        JSONArray array = new JSONArray();
        try {
            for (Entry e : entries.subList(0, Math.min(MAX, entries.size()))) {
                array.put(new JSONObject().put("time", e.time).put("source", e.source).put("cancelled", e.cancelled)
                        .put("reached", e.reached).put("total", e.total)
                        .put("seen", e.seen));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return array.toString();
    }
}
