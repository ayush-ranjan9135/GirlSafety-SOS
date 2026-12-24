package com.example.girlssafety.data;

import com.example.girlssafety.Contact;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A running location share, check-in timer or journey. Times are wall-clock so they survive a restart. */
public final class SafetySession {
    public static final int SHARE = 0;
    public static final int CHECK_IN = 1;
    public static final int JOURNEY = 2;
    /** Time to answer "Are you safe?" before anyone is told, unless the user chose another. */
    public static final long GRACE_MS = 60_000L;
    /** How long contacts can keep following somebody who did not confirm. */
    public static final long FOLLOW_MS = 3 * 60 * 60_000L;
    /** A pause ends by itself, so a forgotten one does not leave the user unprotected. */
    public static final long PAUSE_MS = 30 * 60_000L;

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
    /** Where a journey starts and ends, in the user's words. The start may be empty. */
    public String from = "";
    public String to = "";
    public long graceMs = GRACE_MS;
    /** Whether no answer raises a full SOS, or only tells the chosen contacts that nothing was confirmed. */
    public boolean sosIfMissed = true;
    /** Minutes between questions on the way; 0 asks only at the end. */
    public int checkMinutes;
    public long nextCheckAt;
    /** While paused, {@link #endsAt} already includes the longest possible pause. */
    public long pausedUntil;
    /** When the contacts were told that nothing was confirmed, or 0. */
    public long missedAt;
    /** Whether that text went out; false after a crash in between. */
    public boolean missedTold;
    /** Whether contacts were told that the battery is low, so they hear it only once. */
    public boolean batteryTold;

    /** Whether contacts are told when the user does not answer in time. */
    public boolean isTimed() {
        return type != SHARE;
    }

    /** When something has to happen next: a question to the user, or the end. */
    public long dueAt() {
        if (missedAt != 0) return missedAt + FOLLOW_MS;
        return nextCheckAt == 0 ? endsAt : Math.min(nextCheckAt, endsAt);
    }

    public boolean isDue(long now) {
        return now >= dueAt();
    }

    public boolean isOverdue(long now) {
        return missedAt == 0 && now >= dueAt() + graceMs;
    }

    /** True while the user is asked something before the end of the journey. */
    public boolean isCheckDue(long now) {
        return missedAt == 0 && now < endsAt && isDue(now);
    }

    public boolean isPaused(long now) {
        return pausedUntil > now;
    }

    public void pause(long now) {
        pausedUntil = now + PAUSE_MS;
        endsAt += PAUSE_MS;
    }

    public void unpause(long now) {
        if (isPaused(now)) endsAt -= pausedUntil - now;
        pausedUntil = 0;
    }

    /** Plans the next question, unless the time to answer it would run into the end. */
    public void planCheck(long now) {
        long next = now + checkMinutes * 60_000L;
        nextCheckAt = checkMinutes == 0 || next + graceMs >= endsAt ? 0 : next;
    }

    /** Gives the user a new chance to answer a question that ran out while nobody could see it. */
    public void askAgainAt(long time) {
        if (missedAt != 0) return;
        if (nextCheckAt != 0 && nextCheckAt < time) nextCheckAt = time;
        if (endsAt < time) endsAt = time;
    }

    /** The plan for a text to contacts. */
    public String plan() {
        if (type != JOURNEY) return note;
        return "Travelling" + (from.isEmpty() ? "" : " from " + from) + " to " + to
                + (note.isEmpty() ? "" : ". " + note);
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
                    .put("from", from).put("to", to).put("grace", graceMs).put("sos", sosIfMissed)
                    .put("checks", checkMinutes).put("nextCheck", nextCheckAt).put("paused", pausedUntil)
                    .put("missed", missedAt).put("missedTold", missedTold).put("batteryTold", batteryTold)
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
            s.from = o.optString("from");
            s.to = o.optString("to");
            s.graceMs = o.optLong("grace", GRACE_MS);
            s.sosIfMissed = o.optBoolean("sos", true);
            s.checkMinutes = o.optInt("checks");
            s.nextCheckAt = o.optLong("nextCheck");
            s.pausedUntil = o.optLong("paused");
            s.missedAt = o.optLong("missed");
            s.missedTold = o.optBoolean("missedTold");
            s.batteryTold = o.optBoolean("batteryTold");
            JSONArray people = o.optJSONArray("people");
            for (int i = 0; people != null && i < people.length(); i++) s.people.add(people.getString(i));
            return s;
        } catch (JSONException e) {
            return null;
        }
    }
}
