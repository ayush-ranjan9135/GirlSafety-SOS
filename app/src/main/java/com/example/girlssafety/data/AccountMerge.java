package com.example.girlssafety.data;

import com.example.girlssafety.Contact;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Combines changes made on this phone with changes made elsewhere. Comparing both with what they last agreed on
 * ("base") shows who changed what, so an edit on one phone never undoes an edit on another. When it is unclear
 * whether a contact should go, it stays: one text too many is better than one too few.
 */
public final class AccountMerge {
    private AccountMerge() {
    }

    /** @param base null when this phone's data was never part of the account */
    public static AccountData merge(AccountData base, AccountData local, AccountData cloud) {
        List<Contact> contacts = contacts(base == null ? new ArrayList<>() : base.contacts, local.contacts,
                cloud.contacts);
        Map<String, Object> settings = settings(base == null ? null : base.settings, local.settings, cloud.settings);
        return new AccountData(contacts, settings, history(local.history, cloud.history, settings));
    }

    static List<Contact> contacts(List<Contact> baseList, List<Contact> localList, List<Contact> cloudList) {
        Map<String, Contact> base = byId(baseList);
        Map<String, Contact> cloud = byId(cloudList);
        Map<String, Contact> local = new LinkedHashMap<>();
        for (Contact c : localList) {
            // The same number may have been added on two phones under different IDs.
            int twin = cloud.containsKey(c.getId()) ? -1 : ContactCodec.indexOf(cloudList, c.getPhoneNumber());
            if (twin >= 0) {
                String id = cloudList.get(twin).getId();
                if (base.containsKey(c.getId())) base.put(id, base.get(c.getId()));
                c = c.withId(id);
            }
            local.put(c.getId(), c);
        }

        Map<String, Contact> kept = new LinkedHashMap<>();
        boolean localOrder = !order(baseList, local).equals(order(localList, base));
        for (Contact c : localOrder ? local.values() : cloud.values()) kept.put(c.getId(), null);
        for (Contact c : localOrder ? cloud.values() : local.values()) kept.putIfAbsent(c.getId(), null);
        List<Contact> out = new ArrayList<>();
        for (String id : kept.keySet()) {
            Contact c = pick(base.get(id), local.get(id), cloud.get(id));
            if (c != null) out.add(c);
        }
        return ContactCodec.merge(new ArrayList<>(), out);
    }

    private static Contact pick(Contact base, Contact local, Contact cloud) {
        if (local == null) return base == null || !cloud.sameDetails(base) ? cloud : null;
        if (cloud == null) return base == null || !local.sameDetails(base) ? local : null;
        if (local.sameDetails(cloud)) return cloud;
        if (base != null && local.sameDetails(base)) return cloud;
        if (base != null && cloud.sameDetails(base)) return local;
        if (local.getName().isEmpty() != cloud.getName().isEmpty()) return local.getName().isEmpty() ? cloud : local;
        return local.getUpdatedAt() >= cloud.getUpdatedAt() ? local : cloud;
    }

    private static Map<String, Contact> byId(List<Contact> contacts) {
        Map<String, Contact> out = new LinkedHashMap<>();
        for (Contact c : contacts) out.put(c.getId(), c);
        return out;
    }

    /** IDs in list order, limited to those also in {@code other}. */
    private static List<String> order(List<Contact> list, Map<String, Contact> other) {
        List<String> ids = new ArrayList<>();
        for (Contact c : list) if (other.containsKey(c.getId())) ids.add(c.getId());
        return ids;
    }

    static Map<String, Object> settings(Map<String, Object> base, Map<String, Object> local,
                                        Map<String, Object> cloud) {
        Map<String, Object> out = new TreeMap<>(cloud);
        for (Map.Entry<String, Object> setting : local.entrySet()) {
            String key = setting.getKey();
            Object value = setting.getValue();
            boolean empty = !cloud.containsKey(key) || "".equals(cloud.get(key)) && base == null;
            boolean changedHere = base != null && !value.equals(base.get(key));
            if (empty || changedHere) out.put(key, value);
        }
        return out;
    }

    private static List<SosHistory.Entry> history(List<SosHistory.Entry> local, List<SosHistory.Entry> cloud,
                                                  Map<String, Object> settings) {
        Object cleared = settings.get(SafetyStore.HISTORY_CLEARED);
        long after = cleared instanceof Long ? (Long) cleared : 0;
        TreeMap<Long, SosHistory.Entry> byTime = new TreeMap<>(java.util.Collections.reverseOrder());
        for (SosHistory.Entry e : cloud) if (e.time > after) byTime.put(e.time, e);
        for (SosHistory.Entry e : local) {
            SosHistory.Entry other = byTime.get(e.time);
            if (other != null) e.seen = other.seen = Math.max(e.seen, other.seen);
            if (e.time > after && (other == null || e.reached >= other.reached)) byTime.put(e.time, e);
        }
        List<SosHistory.Entry> out = new ArrayList<>(byTime.values());
        return new ArrayList<>(out.subList(0, Math.min(SosHistory.MAX, out.size())));
    }
}
