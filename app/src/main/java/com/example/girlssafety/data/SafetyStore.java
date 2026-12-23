package com.example.girlssafety.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.girlssafety.Contact;

import java.util.List;

/**
 * Everything the app needs in an emergency, kept in app-private storage on the phone.
 * An alert therefore never waits for a network call or a login.
 */
public final class SafetyStore {
    private static final String CONTACTS = "contacts";
    private static final String CONTACTS_DIRTY = "contacts_dirty";
    private static final String SYNCED_UID = "synced_uid";
    private static final String SESSION = "session";
    private static final String SOS_STARTED = "sos_started";

    private final SharedPreferences prefs;

    public SafetyStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("safety", Context.MODE_PRIVATE);
    }

    // Contacts

    public List<Contact> contacts() {
        return ContactCodec.fromJson(prefs.getString(CONTACTS, null));
    }

    /** @param dirty true when the change still has to be backed up to the signed-in account */
    public void saveContacts(List<Contact> contacts, boolean dirty) {
        prefs.edit().putString(CONTACTS, ContactCodec.toJson(contacts))
                .putBoolean(CONTACTS_DIRTY, dirty).commit();
    }

    public boolean contactsDirty() {
        return prefs.getBoolean(CONTACTS_DIRTY, false);
    }

    public void setContactsDirty(boolean dirty) {
        prefs.edit().putBoolean(CONTACTS_DIRTY, dirty).apply();
    }

    public String syncedUid() {
        return prefs.getString(SYNCED_UID, null);
    }

    public void setSyncedUid(String uid) {
        prefs.edit().putString(SYNCED_UID, uid).apply();
    }

    // Running session and alert. commit() because the process may die right after.

    public SafetySession session() {
        return SafetySession.fromJson(prefs.getString(SESSION, null));
    }

    public void saveSession(SafetySession session) {
        prefs.edit().putString(SESSION, session == null ? null : session.toJson()).commit();
    }

    public long sosStartedAt() {
        return prefs.getLong(SOS_STARTED, 0);
    }

    public void setSosStartedAt(long time) {
        prefs.edit().putLong(SOS_STARTED, time).putBoolean("sos_sent", false).commit();
    }

    public boolean sosSent() {
        return prefs.getBoolean("sos_sent", false);
    }

    public void setSosSent() {
        prefs.edit().putBoolean("sos_sent", true).commit();
    }

    // SOS history

    public List<SosHistory.Entry> history() {
        return SosHistory.fromJson(prefs.getString("history", null));
    }

    public void addHistory(String source, boolean cancelled, int total) {
        List<SosHistory.Entry> entries = history();
        SosHistory.Entry entry = new SosHistory.Entry();
        entry.time = System.currentTimeMillis();
        entry.source = source;
        entry.cancelled = cancelled;
        entry.total = total;
        entries.add(0, entry);
        prefs.edit().putString("history", SosHistory.toJson(entries)).apply();
    }

    public void updateLatestHistory(int reached, int total) {
        List<SosHistory.Entry> entries = history();
        if (entries.isEmpty() || entries.get(0).cancelled
                || entries.get(0).reached == reached && entries.get(0).total == total) return;
        entries.get(0).reached = reached;
        entries.get(0).total = total;
        prefs.edit().putString("history", SosHistory.toJson(entries)).apply();
    }

    public void clearHistory() {
        prefs.edit().remove("history").apply();
    }

    // Profile

    public String name() {
        return prefs.getString("name", "");
    }

    public String bloodGroup() {
        return prefs.getString("blood", "");
    }

    public String medicalNotes() {
        return prefs.getString("medical", "");
    }

    /** Off until the user turns it on. */
    public boolean shareMedical() {
        return prefs.getBoolean("share_medical", false);
    }

    public void saveProfile(String name, String blood, String medical, boolean share) {
        prefs.edit().putString("name", name.trim()).putString("blood", blood.trim())
                .putString("medical", medical.trim()).putBoolean("share_medical", share).apply();
    }

    /** Medical line for the alert, or an empty string without consent. */
    public String medicalForAlert() {
        if (!shareMedical()) return "";
        String blood = bloodGroup();
        String notes = medicalNotes();
        if (blood.isEmpty()) return notes;
        return notes.isEmpty() ? "Blood group " + blood : "Blood group " + blood + ", " + notes;
    }

    // Preferences

    public int countdownSeconds() {
        return prefs.getInt("countdown", 5);
    }

    public void setCountdownSeconds(int seconds) {
        prefs.edit().putInt("countdown", seconds).apply();
    }

    /** Shorter than the button's: in a pocket nobody can see a countdown, so it only has to catch mistakes. */
    public int volumeCountdownSeconds() {
        return prefs.getInt("countdown_volume", 3);
    }

    public void setVolumeCountdownSeconds(int seconds) {
        prefs.edit().putInt("countdown_volume", seconds).apply();
    }

    /** The user's own words, added to every SOS they raise. */
    public String sosMessage() {
        return prefs.getString("sos_message", "");
    }

    public void setSosMessage(String message) {
        prefs.edit().putString("sos_message", message.trim().replace('\n', ' ')).apply();
    }

    /** Minutes between location texts during an SOS; 0 sends none. */
    public int sosUpdateMinutes() {
        return prefs.getInt("sos_updates", 10);
    }

    public void setSosUpdateMinutes(int minutes) {
        prefs.edit().putInt("sos_updates", minutes).apply();
    }

    public boolean sirenWithSos() {
        return prefs.getBoolean("sos_siren", false);
    }

    public void setSirenWithSos(boolean on) {
        prefs.edit().putBoolean("sos_siren", on).apply();
    }

    public boolean volumeKeysInApp() {
        return prefs.getBoolean("volume_in_app", true);
    }

    public void setVolumeKeysInApp(boolean on) {
        prefs.edit().putBoolean("volume_in_app", on).apply();
    }

    /** An AppCompatDelegate night mode; follows the phone until the user chooses. */
    public int theme() {
        return prefs.getInt("theme", androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public void setTheme(int mode) {
        prefs.edit().putInt("theme", mode).apply();
    }

    public boolean lessMotion() {
        return prefs.getBoolean("less_motion", false);
    }

    public void setLessMotion(boolean on) {
        prefs.edit().putBoolean("less_motion", on).apply();
    }

    public String fakeCaller() {
        return prefs.getString("fake_caller", "");
    }

    public void setFakeCaller(String name) {
        prefs.edit().putString("fake_caller", name).apply();
    }

    public boolean onboarded() {
        return prefs.getBoolean("onboarded", false);
    }

    public void setOnboarded() {
        prefs.edit().putBoolean("onboarded", true).apply();
    }

    public boolean flag(String key) {
        return prefs.getBoolean("flag_" + key, false);
    }

    public void setFlag(String key, boolean value) {
        prefs.edit().putBoolean("flag_" + key, value).apply();
    }

    public void clearAll() {
        prefs.edit().clear().commit();
    }
}
