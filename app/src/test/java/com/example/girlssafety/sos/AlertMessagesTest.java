package com.example.girlssafety.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.girlssafety.data.Fix;

import org.junit.Test;

import java.util.Locale;

public class AlertMessagesTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final Fix FRESH = new Fix(28.6139, 77.209, 20f, NOW - 5_000);
    private static final Fix OLD = new Fix(28.6139, 77.209, 20f, NOW - 25 * 60_000L);
    private static final String GSM = "@ \n!\"#%&'()*+,-./0123456789:;<=>?ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    @Test
    public void freshFixIsALocationWithLink() {
        String text = AlertMessages.sos("Priya", null, FRESH, NOW, "", "");
        assertTrue(text.startsWith("SOS! Priya needs help."));
        assertTrue(text.contains("Location: https://www.google.com/maps?q=28.61390,77.20900 (within 20 m"));
        assertFalse(text.contains("Medical"));
    }

    @Test
    public void oldFixIsLabelledWithItsAge() {
        String text = AlertMessages.sos("Priya", null, OLD, NOW, "", "");
        assertTrue(text.contains("Last known location, 25 min old: "));
        assertFalse(text.contains("\nLocation: "));
    }

    @Test
    public void missingFixIsStated() {
        assertTrue(AlertMessages.sos("", null, null, NOW, "", "").contains("Location not available."));
    }

    @Test
    public void missedCheckInCarriesThePlan() {
        String text = AlertMessages.sos("Priya", "Cab home, 4521", FRESH, NOW, "", "");
        assertTrue(text.contains("did not check in on time"));
        assertTrue(text.contains("Plan: Cab home, 4521."));
    }

    @Test
    public void medicalOnlyWhenGiven() {
        assertTrue(AlertMessages.sos("A", null, FRESH, NOW, "Blood group O+", "").endsWith("Medical: Blood group O+"));
    }

    @Test
    public void coordinatesIgnoreDeviceLanguage() {
        Locale before = Locale.getDefault();
        try {
            for (String tag : new String[]{"de-DE", "ar-EG", "hi-IN-u-nu-deva"}) {
                Locale.setDefault(Locale.forLanguageTag(tag));
                assertTrue(tag, AlertMessages.sosUpdate("A", FRESH, NOW).contains("q=28.61390,77.20900"));
            }
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    public void everyMessageUsesTheBasicSmsAlphabet() {
        String[] all = {
                AlertMessages.sos("Priya", null, FRESH, NOW, "Blood group O+", ""), AlertMessages.sos("", "Cab", OLD, NOW, "", ""),
                AlertMessages.sosUpdate("Priya", FRESH, NOW), AlertMessages.safe("Priya"), AlertMessages.test("Priya"),
                AlertMessages.shareStarted("Priya", FRESH, NOW, NOW), AlertMessages.checkedIn("Priya"),
                AlertMessages.checkInStarted("Priya", "Cab", FRESH, NOW, NOW), AlertMessages.shareEnded("Priya"),
                AlertMessages.extended("Priya", NOW), AlertMessages.sessionUpdate("Priya", OLD, NOW)};
        for (String text : all) {
            for (char c : text.toCharArray()) assertTrue("'" + c + "' in " + text, GSM.indexOf(c) >= 0);
        }
    }

    /** Repeated updates must fit one SMS so five contacts stay under Android's 30-per-30-minutes limit. */
    @Test
    public void updatesFitOneSms() {
        Fix worst = new Fix(-89.12345, -179.12345, 2000f, NOW - 60_000);
        String name = "A name that is as long as the field lets";
        assertEquals(40, name.length());
        assertTrue(AlertMessages.sosUpdate(name, worst, NOW).length() <= 160);
        assertTrue(AlertMessages.sessionUpdate(name, worst, NOW).length() <= 160);
    }

    @Test
    public void ages() {
        assertEquals("1 min", AlertMessages.age(10));
        assertEquals("59 min", AlertMessages.age(59 * 60_000L));
        assertEquals("3 hr", AlertMessages.age(3 * 3_600_000L));
        assertEquals("3 days", AlertMessages.age(72 * 3_600_000L));
    }

    @Test
    public void ownWordsAndSituationAreIncluded() {
        assertTrue(AlertMessages.sos("Priya", null, FRESH, NOW, "", "Check the cafe on MG Road")
                .contains("This is an emergency.\nCheck the cafe on MG Road\nLocation: "));
        String text = AlertMessages.situation("Priya", Situation.FOLLOWED, FRESH, NOW);
        assertTrue(text, text.startsWith("SOS update: Priya is being followed. Location: https://www.google.com/maps?q="));
    }
}
