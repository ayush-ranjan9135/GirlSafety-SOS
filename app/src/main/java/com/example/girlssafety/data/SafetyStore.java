package com.example.girlssafety.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.girlssafety.Contact;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Everything the app needs in an emergency, kept in app-private storage on the phone.
 * An alert therefore never waits for a network call or a login.
 */
public final class SafetyStore {
    private static final String CONTACTS = "contacts";
    private static final String SYNCED_UID = "synced_uid";
    private static final String OWNER_UID = "owner_uid";
    private static final String SESSION = "session";
    private static final String SOS_STARTED = "sos_started";
    static final String HISTORY_CLEARED = "history_cleared";
    /** Time of the entry that describes the running SOS. */
    private static final String HISTORY_ENTRY = "history_entry";

    /** Only on this phone, never in the account: a permission, a private phrase and files that exist here. */
    private static final String[] PHONE_ONLY = {"voice_sos", "voice_phrase", "fake_ringtone", "fake_full",
            "evidence_ok"};

    private final SharedPreferences prefs;
    private final File fakePicture;

    public SafetyStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("safety", Context.MODE_PRIVATE);
        fakePicture = new File(context.getApplicationContext().getFilesDir(), "caller.jpg");
    }

    // Contacts

    public List<Contact> contacts() {
        return ContactCodec.fromJson(prefs.getString(CONTACTS, null));
    }

    public void saveContacts(List<Contact> contacts) {
        prefs.edit().putString(CONTACTS, ContactCodec.toJson(contacts)).commit();
    }

    // Account. The "base" values are what the phone and the account agreed on last; see AccountMerge.

    /** The account this phone last synced with, or null before the first sync. */
    public String syncedUid() {
        return prefs.getString(SYNCED_UID, null);
    }

    /**
     * The account the data on this phone belongs to, or null when nobody signed in. Known from the sign-in on, so
     * data entered before the first sync can never end up in somebody else's account.
     */
    String ownerUid() {
        return prefs.getString(OWNER_UID, syncedUid());
    }

    void setOwnerUid(String uid) {
        if (!uid.equals(prefs.getString(OWNER_UID, null))) prefs.edit().putString(OWNER_UID, uid).commit();
    }

    public AccountData accountData() {
        return new AccountData(contacts(), settings(), history());
    }

    /** What was last in the account, or null before the first sync. */
    public AccountData accountBase() {
        if (syncedUid() == null) return null;
        if (!prefs.contains("base_contacts")) {
            // Synced by an earlier version, which only backed up contacts and marked unsaved changes.
            return new AccountData(prefs.getBoolean("contacts_dirty", false) ? new ArrayList<>() : contacts(),
                    settings(), new ArrayList<>());
        }
        return new AccountData(ContactCodec.fromJson(prefs.getString("base_contacts", null)),
                AccountData.settingsFromJson(prefs.getString("base_settings", null)),
                SosHistory.fromJson(prefs.getString("base_history", null)));
    }

    /** True while something on this phone is not in the account yet. */
    public boolean hasUnsyncedChanges() {
        return !prefs.contains("base_contacts") || !accountData().sameAs(accountBase());
    }

    /** @param base what the account now holds; {@code now} may already contain newer changes made on this phone */
    public void saveSynced(String uid, AccountData base, AccountData now) {
        SharedPreferences.Editor edit = prefs.edit();
        for (Map.Entry<String, Object> setting : now.settings.entrySet()) {
            Object value = setting.getValue();
            if (value instanceof Boolean) edit.putBoolean(setting.getKey(), (Boolean) value);
            else if (value instanceof String) edit.putString(setting.getKey(), (String) value);
            else if (HISTORY_CLEARED.equals(setting.getKey())) edit.putLong(setting.getKey(), (Long) value);
            else edit.putInt(setting.getKey(), ((Long) value).intValue());
        }
        edit.putString(CONTACTS, ContactCodec.toJson(now.contacts))
                .putString("history", SosHistory.toJson(now.history))
                .putString("base_contacts", ContactCodec.toJson(base.contacts))
                .putString("base_settings", AccountData.settingsToJson(base.settings))
                .putString("base_history", SosHistory.toJson(base.history))
                .putString(SYNCED_UID, uid).remove("contacts_dirty").commit();
    }

    private Map<String, Object> settings() {
        return AccountData.validSettings(prefs.getAll());
    }

    /** Removes everything that belongs to an account. The account's online copy is not touched. */
    public void clearAccount() {
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : AccountData.SETTINGS.keySet()) edit.remove(key);
        for (String key : PHONE_ONLY) edit.remove(key);
        fakePicture.delete();
        edit.remove(CONTACTS).remove("history").remove(HISTORY_ENTRY).remove("live_to_delete").remove(LiveShare.ALERT)
                .remove(LiveShare.SESSION).commit();
        detachAccount();
    }

    /** Keeps the data on this phone but forgets that it belonged to an account. */
    public void detachAccount() {
        prefs.edit().remove(SYNCED_UID).remove(OWNER_UID).remove("contacts_dirty").remove("base_contacts")
                .remove("base_settings").remove("base_history").commit();
    }

    public void onChange(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.registerOnSharedPreferenceChangeListener(listener);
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

    // Live map links; see LiveShare.

    String liveShare(String slot) {
        return prefs.getString(slot, null);
    }

    void saveLiveShare(String slot, String json) {
        prefs.edit().putString(slot, json).commit();
    }

    /** Forgets the link's secret and notes that its document still has to be deleted. */
    void endLiveShare(String slot, String documentId) {
        Set<String> waiting = liveSharesToDelete();
        waiting.add(documentId);
        prefs.edit().remove(slot).putStringSet("live_to_delete", waiting).commit();
    }

    public Set<String> liveSharesToDelete() {
        return new HashSet<>(prefs.getStringSet("live_to_delete", new HashSet<>()));
    }

    void liveShareDeleted(String documentId) {
        Set<String> waiting = liveSharesToDelete();
        if (waiting.remove(documentId)) prefs.edit().putStringSet("live_to_delete", waiting).commit();
    }

    /** Off until the user turns it on: it needs internet and uploads the position. */
    public boolean liveMapWithSos() {
        return prefs.getBoolean("live_sos", false);
    }

    public void setLiveMapWithSos(boolean on) {
        prefs.edit().putBoolean("live_sos", on).apply();
    }

    /** The last choice for a location share or timer. */
    public boolean liveMapWithSession() {
        return prefs.getBoolean("live_link", true);
    }

    public void setLiveMapWithSession(boolean on) {
        prefs.edit().putBoolean("live_link", on).apply();
    }

    // The last choices for a check-in timer or journey

    private static String key(int type, String name) {
        return (type == SafetySession.JOURNEY ? "journey_" : "timer_") + name;
    }

    public int graceMinutes(int type) {
        return prefs.getInt(key(type, "grace"), type == SafetySession.JOURNEY ? 5 : 1);
    }

    /** Being late is usually no emergency, so a journey does not raise an SOS unless the user wants it to. */
    public boolean sosIfMissed(int type) {
        return prefs.getBoolean(key(type, "sos"), type != SafetySession.JOURNEY);
    }

    public int journeyCheckMinutes() {
        return prefs.getInt("journey_checks", 0);
    }

    public void saveSessionChoices(SafetySession session) {
        SharedPreferences.Editor edit = prefs.edit()
                .putInt(key(session.type, "grace"), (int) (session.graceMs / 60_000L))
                .putBoolean(key(session.type, "sos"), session.sosIfMissed);
        if (session.type == SafetySession.JOURNEY) edit.putInt("journey_checks", session.checkMinutes);
        edit.apply();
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
        prefs.edit().putString("history", SosHistory.toJson(entries))
                .putLong(HISTORY_ENTRY, cancelled ? 0 : entry.time).apply();
    }

    public void updateLatestHistory(int reached, int total, int seen) {
        List<SosHistory.Entry> entries = history();
        long current = prefs.getLong(HISTORY_ENTRY, 0);
        for (SosHistory.Entry e : entries) {
            // Not simply the first one: the list can hold an SOS from the account's other phone.
            if (e.time != current || e.reached == reached && e.total == total && e.seen == seen) continue;
            e.reached = reached;
            e.total = total;
            e.seen = seen;
            prefs.edit().putString("history", SosHistory.toJson(entries)).apply();
        }
    }

    public void clearHistory() {
        prefs.edit().remove("history").putLong(HISTORY_CLEARED, System.currentTimeMillis()).apply();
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

    public String allergies() {
        return prefs.getString("allergies", "");
    }

    /** What helpers should know or do, in the user's words. */
    public String instructions() {
        return prefs.getString("instructions", "");
    }

    /** IDs of the contacts who may get the medical details. Empty means everyone on the list. */
    public Set<String> medicalPeople() {
        Set<String> ids = new HashSet<>();
        for (String id : prefs.getString("medical_people", "").split(",")) if (!id.isEmpty()) ids.add(id);
        return ids;
    }

    public void saveMedical(String allergies, String instructions, Set<String> people) {
        prefs.edit().putString("allergies", allergies.trim()).putString("instructions", instructions.trim())
                .putString("medical_people", String.join(",", new TreeSet<>(people))).apply();
    }

    /**
     * Medical line for one person's alert. Empty without consent, or when this person was not chosen.
     *
     * @param person null for a text that is not meant for anybody in particular
     */
    public String medicalForAlert(Contact person) {
        Set<String> chosen = medicalPeople();
        if (!shareMedical() || !chosen.isEmpty() && (person == null || !chosen.contains(person.getId()))) return "";
        List<String> parts = new ArrayList<>();
        if (!bloodGroup().isEmpty()) parts.add("Blood group " + bloodGroup());
        if (!allergies().isEmpty()) parts.add("Allergies: " + allergies());
        if (!medicalNotes().isEmpty()) parts.add(medicalNotes());
        if (!instructions().isEmpty()) parts.add("Please note: " + instructions());
        return String.join(", ", parts);
    }

    /** Whether the user has read what recording sound means. */
    public boolean evidenceAgreed() {
        return prefs.getBoolean("evidence_ok", false);
    }

    public void setEvidenceAgreed() {
        prefs.edit().putBoolean("evidence_ok", true).apply();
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

    /** What is wrong, in the user's words. Empty means the standard sentence. */
    public String sosCondition() {
        return prefs.getString("sos_condition", "");
    }

    public void setSosCondition(String condition) {
        prefs.edit().putString("sos_condition", condition.trim().replace('\n', ' ')).apply();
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

    /** The caller's picture; the file exists only when one was chosen. */
    public File fakePicture() {
        return fakePicture;
    }

    /** Address of the chosen ringtone, or empty for the phone's own. */
    public String fakeRingtone() {
        return prefs.getString("fake_ringtone", "");
    }

    public void setFakeRingtone(String uri) {
        prefs.edit().putString("fake_ringtone", uri).apply();
    }

    /** Whether the picture fills the call screen instead of a circle above the name. */
    public boolean fakeFullPicture() {
        return prefs.getBoolean("fake_full", false);
    }

    public void setFakeFullPicture(boolean on) {
        prefs.edit().putBoolean("fake_full", on).apply();
    }

    /** Off until the user turns it on. */
    public boolean voiceSos() {
        return prefs.getBoolean("voice_sos", false);
    }

    public void setVoiceSos(boolean on) {
        prefs.edit().putBoolean("voice_sos", on).apply();
    }

    /** The user's own phrase, or empty for the standard one. */
    public String voicePhrase() {
        return prefs.getString("voice_phrase", "");
    }

    public void setVoicePhrase(String phrase) {
        prefs.edit().putString("voice_phrase", phrase).apply();
    }

    /** Battery percentage at which the people of a journey, timer or share are told; 0 never tells them. */
    public int batteryTextPercent() {
        return prefs.getInt("battery_text", 0);
    }

    public void setBatteryTextPercent(int percent) {
        prefs.edit().putInt("battery_text", percent).apply();
    }

    public boolean onboarded() {
        return prefs.getBoolean("onboarded", false);
    }

    public void setOnboarded() {
        prefs.edit().putBoolean("onboarded", true).apply();
    }

    /** Whether this phone has seen or skipped the introduction. Belongs to the phone, so it survives signing out. */
    public boolean introDone() {
        return prefs.getBoolean("intro_done", false);
    }

    public void setIntroDone() {
        prefs.edit().putBoolean("intro_done", true).remove("intro_scene").apply();
    }

    /** The part an unfinished introduction goes on from. */
    public int introScene() {
        return prefs.getInt("intro_scene", 0);
    }

    public void setIntroScene(int scene) {
        prefs.edit().putInt("intro_scene", scene).apply();
    }

    public boolean flag(String key) {
        return prefs.getBoolean("flag_" + key, false);
    }

    public void setFlag(String key, boolean value) {
        prefs.edit().putBoolean("flag_" + key, value).apply();
    }

    public void clearAll() {
        fakePicture.delete();
        prefs.edit().clear().commit();
    }
}
