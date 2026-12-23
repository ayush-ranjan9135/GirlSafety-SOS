package com.example.girlssafety.data;

import org.json.JSONException;
import org.json.JSONObject;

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

    public boolean isDue(long now) {
        return now >= endsAt;
    }

    public boolean isOverdue(long now) {
        return now >= endsAt + GRACE_MS;
    }

    public String toJson() {
        try {
            return new JSONObject()
                    .put("type", type).put("note", note)
                    .put("startedAt", startedAt).put("endsAt", endsAt)
                    .put("interval", intervalMinutes).put("informed", contactsInformed)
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
            return s;
        } catch (JSONException e) {
            return null;
        }
    }
}
