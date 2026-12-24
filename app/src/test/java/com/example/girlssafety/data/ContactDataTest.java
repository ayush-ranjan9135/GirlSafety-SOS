package com.example.girlssafety.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.girlssafety.Contact;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class ContactDataTest {
    @Test
    public void validatesNumbers() {
        assertTrue(PhoneNumbers.isValid("+91 98765-43210"));
        assertTrue(PhoneNumbers.isValid("(022) 2345 6789"));
        assertFalse(PhoneNumbers.isValid("112"));
        assertFalse(PhoneNumbers.isValid("call me 9876543210"));
        assertFalse(PhoneNumbers.isValid("1234567890123456"));
        assertFalse(PhoneNumbers.isValid(""));
        assertFalse(PhoneNumbers.isValid(null));
    }

    @Test
    public void normalizesNumbers() {
        assertEquals("+919876543210", PhoneNumbers.normalize(" +91 98765-43210 "));
        assertEquals("9876543210", PhoneNumbers.normalize("\u096F\u096E\u096D\u096C\u096B\u096A\u0969\u0968\u0967\u0966"));
    }

    @Test
    public void recognisesTheSamePerson() {
        assertTrue(PhoneNumbers.same("+91 98765 43210", "09876543210"));
        assertFalse(PhoneNumbers.same("9876543210", "9876543211"));
    }

    @Test
    public void jsonRoundTrip() {
        List<Contact> out = ContactCodec.fromJson(ContactCodec.toJson(
                Arrays.asList(new Contact("Asha \"A\"", "9876543210"), new Contact("1234567"))));
        assertEquals(2, out.size());
        assertEquals("Asha \"A\"", out.get(0).getName());
        assertEquals("1234567", out.get(1).getLabel());
        assertTrue(ContactCodec.fromJson("broken").isEmpty());
        assertTrue(ContactCodec.fromJson(null).isEmpty());
    }

    @Test
    public void readsVersionOneCloudData() {
        List<Contact> out = ContactCodec.fromCloud(Arrays.asList("9876543210", "", null), null);
        assertEquals(1, out.size());
        assertEquals("9876543210", out.get(0).getPhoneNumber());
        assertTrue(ContactCodec.fromCloud(null, null).isEmpty());
    }

    @Test
    public void writesCloudDataVersionOneCanRead() {
        Map<String, Object> data = ContactCodec.toCloud(Collections.singletonList(new Contact("Asha", "9876543210")));
        assertEquals(Collections.singletonList("9876543210"), data.get("contacts"));
        List<Contact> back = ContactCodec.fromCloud(data.get("contacts"), data.get("people"));
        assertEquals("Asha", back.get(0).getName());
    }

    @Test
    public void mergeKeepsLocalNamesAndDropsDuplicates() {
        List<Contact> merged = ContactCodec.merge(
                Collections.singletonList(new Contact("Asha", "9876543210")),
                Arrays.asList(new Contact("+919876543210"), new Contact("1112223334")));
        assertEquals(2, merged.size());
        assertEquals("Asha", merged.get(0).getName());
    }

    @Test
    public void sessionRoundTripAndTiming() {
        SafetySession s = new SafetySession();
        s.type = SafetySession.CHECK_IN;
        s.note = "Cab";
        s.endsAt = 1000;
        s.contactsInformed = true;
        SafetySession copy = SafetySession.fromJson(s.toJson());
        assertEquals("Cab", copy.note);
        assertTrue(copy.contactsInformed);
        assertFalse(copy.isDue(999));
        assertTrue(copy.isDue(1000));
        assertFalse(copy.isOverdue(1000));
        assertTrue(copy.isOverdue(1000 + SafetySession.GRACE_MS));
        assertTrue("timers saved by an older version still raise an SOS", copy.sosIfMissed);
        s.type = SafetySession.JOURNEY;
        s.to = "Home";
        s.graceMs = 300_000;
        s.sosIfMissed = false;
        s.missedAt = 7;
        copy = SafetySession.fromJson(s.toJson());
        assertEquals("Home", copy.to);
        assertEquals(300_000, copy.graceMs);
        assertFalse(copy.sosIfMissed);
        assertEquals(7, copy.missedAt);
        assertNull(SafetySession.fromJson("{}"));
    }

    @Test
    public void fixGoesStaleAfterTwoMinutes() {
        Fix fix = new Fix(1, 2, 3, 0);
        assertTrue(fix.isFresh(Fix.FRESH_MS));
        assertFalse(fix.isFresh(Fix.FRESH_MS + 1));
        assertFalse(Fix.isFresh(null, 0));
    }

    @Test
    public void allContactFieldsSurviveStorageAndCloud() {
        Contact mother = new Contact("id1", "Meera", "+919876543210", "mother", 5, 9);
        List<Contact> list = Arrays.asList(mother, new Contact("id2", "Rahul", "9876543211", "", 6, 6));
        Map<String, Object> data = ContactCodec.toCloud(list);
        assertEquals(true, ((Map<?, ?>) ((List<?>) data.get("people")).get(0)).get("isPrimary"));
        assertEquals(false, ((Map<?, ?>) ((List<?>) data.get("people")).get(1)).get("isPrimary"));
        String json = ContactCodec.toJson(list);
        assertEquals(json, ContactCodec.toJson(ContactCodec.fromCloud(data.get("contacts"), data.get("people"))));
        assertEquals(json, ContactCodec.toJson(ContactCodec.fromJson(json)));
        assertEquals("mother", ContactCodec.fromJson(json).get(0).getRelationship());
    }

    @Test
    public void currentAndExactPositionsAreBetter() {
        long now = 1_000_000_000;
        Fix exact = new Fix(1, 1, 10, now);
        Fix rough = new Fix(1, 1, 900, now);
        Fix old = new Fix(1, 1, 5, now - 3_600_000);
        Fix older = new Fix(1, 1, 3, now - 7_200_000);
        assertEquals(exact, Fix.better(rough, exact, now));
        assertEquals(rough, Fix.better(old, rough, now));
        assertEquals(old, Fix.better(older, old, now));
        assertEquals(rough, Fix.better(null, rough, now));
        assertNull(Fix.better(null, null, now));
    }
}
