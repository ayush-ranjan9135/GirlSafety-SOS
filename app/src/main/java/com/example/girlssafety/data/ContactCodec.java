package com.example.girlssafety.data;

import com.example.girlssafety.Contact;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Converts contact lists to and from local storage and the Firestore document. */
public final class ContactCodec {
    private ContactCodec() {
    }

    public static String toJson(List<Contact> contacts) {
        JSONArray array = new JSONArray();
        try {
            for (Contact c : contacts) {
                array.put(new JSONObject().put("id", c.getId()).put("name", c.getName())
                        .put("phone", c.getPhoneNumber()).put("relationship", c.getRelationship())
                        .put("createdAt", c.getCreatedAt()).put("updatedAt", c.getUpdatedAt()));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return array.toString();
    }

    public static List<Contact> fromJson(String json) {
        List<Contact> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                out.add(new Contact(o.optString("id"), o.optString("name"), o.optString("phone"),
                        o.optString("relationship"), o.optLong("createdAt"), o.optLong("updatedAt")));
            }
        } catch (JSONException e) {
            out.clear();
        }
        return out;
    }

    /**
     * "contacts" stays a plain list of numbers, the format version 1 reads and writes.
     * "people" holds the full contacts. The first one is the primary contact.
     */
    public static Map<String, Object> toCloud(List<Contact> contacts) {
        List<String> numbers = new ArrayList<>();
        List<Map<String, Object>> people = new ArrayList<>();
        for (Contact c : contacts) {
            numbers.add(c.getPhoneNumber());
            Map<String, Object> person = new HashMap<>();
            person.put("id", c.getId());
            person.put("name", c.getName());
            person.put("phone", c.getPhoneNumber());
            person.put("relationship", c.getRelationship());
            person.put("isPrimary", people.isEmpty());
            person.put("createdAt", c.getCreatedAt());
            person.put("updatedAt", c.getUpdatedAt());
            people.add(person);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("contacts", numbers);
        data.put("people", people);
        return data;
    }

    public static List<Contact> fromCloud(Object numbers, Object people) {
        List<Contact> out = new ArrayList<>();
        if (!(numbers instanceof List)) return out;
        for (Object item : (List<?>) numbers) {
            if (!(item instanceof String) || ((String) item).trim().isEmpty()) continue;
            String phone = (String) item;
            Contact contact = new Contact(phone);
            if (people instanceof List) {
                for (Object p : (List<?>) people) {
                    if (!(p instanceof Map)) continue;
                    Map<?, ?> person = (Map<?, ?>) p;
                    if (!PhoneNumbers.same(text(person.get("phone")), phone)) continue;
                    contact = new Contact(text(person.get("id")), text(person.get("name")), phone,
                            text(person.get("relationship")), number(person.get("createdAt")),
                            number(person.get("updatedAt")));
                }
            }
            out.add(contact);
        }
        return out;
    }

    private static String text(Object value) {
        return value instanceof String ? (String) value : "";
    }

    private static long number(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }

    /** Union by phone number; entries in {@code first} win. */
    public static List<Contact> merge(List<Contact> first, List<Contact> second) {
        List<Contact> out = new ArrayList<>(first);
        for (Contact c : second) {
            if (indexOf(out, c.getPhoneNumber()) < 0) out.add(c);
        }
        return out;
    }

    public static int indexOf(List<Contact> contacts, String phone) {
        for (int i = 0; i < contacts.size(); i++) {
            if (PhoneNumbers.same(contacts.get(i).getPhoneNumber(), phone)) return i;
        }
        return -1;
    }
}
