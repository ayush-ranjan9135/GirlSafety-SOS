package com.example.girlssafety.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.girlssafety.Contact;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class AccountMergeTest {
    private static final Contact MAA = contact("1", "Maa", "9876543210", 1);
    private static final Contact ASHA = contact("2", "Asha", "9876543211", 1);
    private static final Contact RAHUL = contact("3", "Rahul", "9876543212", 1);

    private static Contact contact(String id, String name, String phone, long updated) {
        return new Contact(id, name, phone, "", 1, updated);
    }

    private static String merge(List<Contact> base, List<Contact> local, List<Contact> cloud) {
        StringBuilder names = new StringBuilder();
        for (Contact c : AccountMerge.contacts(base, local, cloud)) names.append(c.getLabel()).append(' ');
        return names.toString().trim();
    }

    private static List<Contact> list(Contact... contacts) {
        return Arrays.asList(contacts);
    }

    @Test
    public void signingInAgainRestoresEverything() {
        assertEquals("Maa Asha Rahul", merge(list(), list(), list(MAA, ASHA, RAHUL)));
    }

    @Test
    public void contactsAddedOnTwoPhonesAreBothKept() {
        assertEquals("Maa Asha Rahul", merge(list(MAA), list(MAA, RAHUL), list(MAA, ASHA)));
    }

    @Test
    public void deletingWorksInBothDirections() {
        assertEquals("Maa", merge(list(MAA, ASHA), list(MAA), list(MAA, ASHA)));
        assertEquals("Maa", merge(list(MAA, ASHA), list(MAA, ASHA), list(MAA)));
    }

    @Test
    public void aContactEditedElsewhereIsNotDeleted() {
        Contact edited = contact("2", "Asha", "9999999999", 5);
        assertEquals("Maa Asha", merge(list(MAA, ASHA), list(MAA), list(MAA, edited)));
        assertEquals("Maa Asha", merge(list(MAA, ASHA), list(MAA, edited), list(MAA)));
    }

    @Test
    public void theEditedSideWinsAndThenTheNewerEdit() {
        Contact here = contact("1", "Mummy", "9876543210", 8);
        Contact there = contact("1", "Mom", "9876543210", 9);
        assertEquals("Mummy", merge(list(MAA), list(here), list(MAA)));
        assertEquals("Mom", merge(list(MAA), list(MAA), list(there)));
        assertEquals("Mom", merge(list(MAA), list(here), list(there)));
    }

    @Test
    public void theSameNumberNeverAppearsTwice() {
        Contact twin = contact("99", "Maa", "+91 98765 43210", 1);
        assertEquals("Maa", merge(list(), list(twin), list(MAA)));
    }

    @Test
    public void aNamelessCopyDoesNotReplaceANamedOne() {
        Contact nameless = new Contact("9876543210");
        assertEquals("Maa", merge(list(), list(nameless), list(MAA)));
        assertEquals("Maa", merge(list(), list(MAA), list(nameless)));
    }

    @Test
    public void aNewOrderIsKept() {
        assertEquals("Rahul Maa Asha", merge(list(MAA, ASHA, RAHUL), list(RAHUL, MAA, ASHA), list(MAA, ASHA, RAHUL)));
        assertEquals("Rahul Maa Asha", merge(list(MAA, ASHA, RAHUL), list(MAA, ASHA, RAHUL), list(RAHUL, MAA, ASHA)));
    }

    private static Map<String, Object> settings(Object... pairs) {
        Map<String, Object> out = new TreeMap<>();
        for (int i = 0; i < pairs.length; i += 2) out.put((String) pairs[i], pairs[i + 1]);
        return out;
    }

    @Test
    public void onlySettingsChangedHereReplaceTheAccounts() {
        assertEquals(settings("countdown", 10L, "name", "New"), AccountMerge.settings(
                settings("countdown", 5L, "name", "Old"), settings("countdown", 5L, "name", "New"),
                settings("countdown", 10L, "name", "Old")));
    }

    @Test
    public void onFirstSignInTheAccountWinsButMissingValuesAreAdded() {
        assertEquals(settings("blood", "B+", "name", "Priya", "sos_message", "Help"), AccountMerge.settings(null,
                settings("name", "P", "blood", "B+", "sos_message", "Help"), settings("name", "Priya", "blood", "")));
    }

    private static SosHistory.Entry event(long time, int reached) {
        SosHistory.Entry e = new SosHistory.Entry();
        e.time = time;
        e.source = "button";
        e.reached = reached;
        e.total = 3;
        return e;
    }

    @Test
    public void historyIsCombinedNewestFirstAndClearingSticks() {
        AccountData local = new AccountData(list(), settings(), list2(event(30, 2), event(10, 1)));
        AccountData cloud = new AccountData(list(), settings(), list2(event(30, 0), event(20, 3)));
        List<SosHistory.Entry> merged = AccountMerge.merge(cloud, local, cloud).history;
        assertEquals(3, merged.size());
        assertEquals(30, merged.get(0).time);
        assertEquals(2, merged.get(0).reached);
        AccountData cleared = new AccountData(list(), settings("history_cleared", 25L), list2(event(30, 2)));
        assertEquals(1, AccountMerge.merge(cloud, cleared, cloud).history.size());
    }

    private static List<SosHistory.Entry> list2(SosHistory.Entry... entries) {
        return new ArrayList<>(Arrays.asList(entries));
    }

    @Test
    public void accountDataSurvivesTheCloudAndRejectsUnknownFields() {
        AccountData data = new AccountData(list(MAA, ASHA), settings("name", "Priya", "countdown", 3L,
                "share_medical", true), list2(event(30, 2)));
        Map<String, Object> cloud = data.toCloud();
        assertTrue(data.sameAs(AccountData.fromCloud(cloud)));
        Map<Object, Object> odd = new java.util.HashMap<>(settings("name", 5L, "onboarded", true, "countdown", 3));
        assertEquals(settings("countdown", 3L), AccountData.validSettings(odd));
        assertFalse(data.sameAs(AccountData.fromCloud(null)));
    }
}
