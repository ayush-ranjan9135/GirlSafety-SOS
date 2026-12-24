package com.example.girlssafety.data;

import com.example.girlssafety.Contact;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A running location share or check-in timer. Times are wall-clock so they survive a restart. */
public final class SafetySession {
    public static final int SHARE = 0;
    public static final int CHECK_IN = 1;
    /** Time to answer "Are you safe?" before the alert goes out. */
    public static final long GRACE_MS = 60_000L;

    public int type;
    public String note = "";
    public long startedAt;
    public long endsAt;
    /** Minutes between location texts; 0 sends none. */
    public int intervalMinutes;
    /** Whether contacts were told when this started, so they are also told how it ended. */
    public boolean contactsInformed;
    /** Whether the contacts also get a link to a live map. */
    public boolean liveMap;
    /** IDs of the contacts chosen for this session. Empty means everyone. */
    public final List<String> people = new ArrayList<>();

    public boolean isDue(long now) {
        return now >= endsAt;
    }

    public boolean isOverdue(long now) {
        return now >= endsAt + GRACE_MS;
    }

    /** Contacts removed from the list since the start are left out. */
    public List<Contact> chosenFrom(List<Contact> contacts) {
        List<Contact> out = new ArrayList<>();
        for (Contact c : contacts) if (people.isEmpty() || people.contains(c.getId())) out.add(c);
        return out;
    }

    public String toJson() {
        try {
            return new JSONObject()
                    .put("type", type).put("note", note)
                    .put("startedAt", startedAt).put("endsAt", endsAt)
                    .put("interval", intervalMinutes).put("informed", contactsInformed)
                    .put("liveMap", liveMap).put("people", new JSONArray(people))
                    .toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static SafetySession fromJson(String json) {
        if (json == null) return null;
        try {
            JSONObject o = new JSONObject(json);
            SafetySession s = new SafetySession();
            s.type = o.getInt("type");
            s.note = o.optString("note");
            s.startedAt = o.getLong("startedAt");
            s.endsAt = o.getLong("endsAt");
            s.intervalMinutes = o.optInt("interval");
            s.contactsInformed = o.optBoolean("informed");
            s.liveMap = o.optBoolean("liveMap");
            JSONArray people = o.optJSONArray("people");
            for (int i = 0; people != null && i < people.length(); i++) s.people.add(people.getString(i));
            return s;
        } catch (JSONException e) {
            return null;
        }
    }
}
