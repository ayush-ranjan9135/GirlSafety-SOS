package com.example.girlssafety.data;

import com.example.girlssafety.Contact;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Everything that belongs to one account: contacts, profile, preferences and SOS history. */
public final class AccountData {
    /** The settings that are backed up, with their type. Same names on the phone and in Firestore. */
    static final Map<String, Class<?>> SETTINGS = new HashMap<>();

    static {
        for (String key : new String[]{"name", "blood", "medical", "sos_message", "sos_condition", "fake_caller",
                "allergies", "instructions", "medical_people"}) {
            SETTINGS.put(key, String.class);
        }
        for (String key : new String[]{"share_medical", "sos_siren", "volume_in_app", "less_motion",
                "live_sos", "live_link", "timer_sos", "journey_sos"}) {
            SETTINGS.put(key, Boolean.class);
        }
        for (String key : new String[]{"countdown", "countdown_volume", "sos_updates", "theme", "timer_grace", "journey_grace", "journey_checks", "battery_text",
                SafetyStore.HISTORY_CLEARED}) {
            SETTINGS.put(key, Long.class);
        }
    }

    public final List<Contact> contacts;
    public final Map<String, Object> settings;
    public final List<SosHistory.Entry> history;

    public AccountData(List<Contact> contacts, Map<String, Object> settings, List<SosHistory.Entry> history) {
        this.contacts = contacts;
        this.settings = settings;
        this.history = history;
    }

    public boolean sameAs(AccountData other) {
        return other != null && ContactCodec.toJson(contacts).equals(ContactCodec.toJson(other.contacts))
                && settings.equals(other.settings)
                && SosHistory.toJson(history).equals(SosHistory.toJson(other.history));
    }

    /** Keeps known settings of the right type and drops everything else. */
    static Map<String, Object> validSettings(Map<?, ?> raw) {
        Map<String, Object> out = new TreeMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Integer) value = ((Integer) value).longValue();
            Class<?> type = SETTINGS.get(String.valueOf(entry.getKey()));
            if (type != null && type.isInstance(value)) out.put((String) entry.getKey(), value);
        }
        return out;
    }

    static String settingsToJson(Map<String, Object> settings) {
        return new JSONObject(settings).toString();
    }

    static Map<String, Object> settingsFromJson(String json) {
        Map<String, Object> raw = new HashMap<>();
        try {
            JSONObject object = new JSONObject(json == null ? "{}" : json);
            for (Iterator<String> keys = object.keys(); keys.hasNext(); ) {
                String key = keys.next();
                raw.put(key, object.get(key));
            }
        } catch (JSONException e) {
            raw.clear();
        }
        return validSettings(raw);
    }

    public Map<String, Object> toCloud() {
        Map<String, Object> data = ContactCodec.toCloud(contacts);
        data.put("settings", new HashMap<>(settings));
        List<Map<String, Object>> events = new ArrayList<>();
        for (SosHistory.Entry e : history) {
            Map<String, Object> event = new HashMap<>();
            event.put("time", e.time);
            event.put("source", e.source);
            event.put("cancelled", e.cancelled);
            event.put("reached", e.reached);
            event.put("total", e.total);
            event.put("seen", e.seen);
            events.add(event);
        }
        data.put("history", events);
        return data;
    }

    public static AccountData fromCloud(Map<String, Object> data) {
        if (data == null) data = new HashMap<>();
        Object settings = data.get("settings");
        List<SosHistory.Entry> history = new ArrayList<>();
        if (data.get("history") instanceof List) {
            for (Object item : (List<?>) data.get("history")) {
                if (!(item instanceof Map) || !(((Map<?, ?>) item).get("time") instanceof Number)) continue;
                Map<?, ?> event = (Map<?, ?>) item;
                SosHistory.Entry e = new SosHistory.Entry();
                e.time = ((Number) event.get("time")).longValue();
                e.source = String.valueOf(event.get("source"));
                e.cancelled = Boolean.TRUE.equals(event.get("cancelled"));
                e.reached = event.get("reached") instanceof Number ? ((Number) event.get("reached")).intValue() : 0;
                e.total = event.get("total") instanceof Number ? ((Number) event.get("total")).intValue() : 0;
                e.seen = event.get("seen") instanceof Number ? ((Number) event.get("seen")).intValue() : 0;
                history.add(e);
            }
        }
        return new AccountData(ContactCodec.fromCloud(data.get("contacts"), data.get("people")),
                settings instanceof Map ? validSettings((Map<?, ?>) settings) : new TreeMap<>(), history);
    }
}
