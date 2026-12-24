package com.example.girlssafety.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.SafetySession;

import org.junit.Test;

import java.util.Locale;

public class AlertMessagesTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final Fix FRESH = new Fix(28.6139, 77.209, 20f, NOW - 5_000);
    private static final Fix OLD = new Fix(28.6139, 77.209, 20f, NOW - 25 * 60_000L);
    private static final String GSM = "@ \n!\"#%&'()*+,-./0123456789:;<=>?ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    @Test
    public void freshFixIsALocationWithLink() {
        String text = AlertMessages.sos("Rahul", "Priya", null, FRESH, NOW, "", "", "");
        assertTrue(text, text.contains("\nPriya may need immediate assistance.\n"));
        assertTrue(text.contains("Current location: https://maps.google.com/?q=28.61390,77.20900 (within 20 m"));
        assertFalse(text.contains("Medical"));
    }

    @Test
    public void oldFixIsLabelledWithItsAge() {
        String text = AlertMessages.sos("Rahul", "Priya", null, OLD, NOW, "", "", "");
        assertTrue(text.contains("Last known location, 25 min old: "));
        assertFalse(text.contains("Current location"));
    }

    @Test
    public void missingFixIsStated() {
        assertTrue(AlertMessages.sos("Rahul", "", null, null, NOW, "", "", "").contains("Location not available."));
    }

    @Test
    public void missedCheckInCarriesThePlan() {
        String text = AlertMessages.sos("Rahul", "Priya", "Cab home, 4521", FRESH, NOW, "", "", "");
        assertTrue(text.contains("did not check in on time"));
        assertTrue(text.contains("Plan: Cab home, 4521"));
    }

    @Test
    public void medicalOnlyWhenGiven() {
        assertTrue(AlertMessages.sos("Rahul", "A", null, FRESH, NOW, "Blood group O+", "", "").contains("\nMedical: Blood group O+\n"));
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
                AlertMessages.sos("Rahul", "Priya", null, FRESH, NOW, "Blood group O+", "", ""), AlertMessages.sos("Rahul", "", "Cab", OLD, NOW, "", "", ""),
                AlertMessages.sosUpdate("Priya", FRESH, NOW), AlertMessages.safe("Priya"), AlertMessages.test("Priya"),
                AlertMessages.shareStarted("Priya", FRESH, NOW, NOW), AlertMessages.checkedIn("Priya", new SafetySession()),
                AlertMessages.checkInStarted("Priya", "Cab", FRESH, NOW, NOW), AlertMessages.shareEnded("Priya"),
                AlertMessages.extended("Priya", new SafetySession()), AlertMessages.sessionUpdate("Priya", OLD, NOW),
                AlertMessages.journeyStarted("Priya", journey(), FRESH, NOW, NOW), AlertMessages.answered("Priya", journey()),
                AlertMessages.notConfirmed("Rahul", "Priya", journey(), OLD, NOW), AlertMessages.newTime("Priya", NOW),
                AlertMessages.notConfirmed("Rahul", "Priya", new SafetySession(), null, NOW),
                AlertMessages.stillNotConfirmed("Priya", journey()), AlertMessages.cancelled("Priya", journey()),
                AlertMessages.lowBattery("Priya", 14, OLD, NOW), AlertMessages.lowBattery("Priya", 14, null, NOW)};
        for (String text : all) {
            for (char c : text.toCharArray()) assertTrue("'" + c + "' in " + text, GSM.indexOf(c) >= 0);
        }
    }

    private static SafetySession journey() {
        SafetySession s = new SafetySession();
        s.type = SafetySession.JOURNEY;
        s.from = "Office";
        s.to = "Home";
        s.note = "Cab 4521";
        s.endsAt = NOW - 300_000;
        return s;
    }

    @Test
    public void aMissedArrivalIsNotPassedOffAsAnEmergency() {
        String late = AlertMessages.notConfirmed("Maa", "Priya", journey(), OLD, NOW);
        assertTrue(late, late.startsWith("ARRIVAL NOT CONFIRMED"));
        assertTrue(late, late.contains("Priya has not confirmed arriving at Home (expected by "));
        assertTrue(late, late.contains("This is not an SOS."));
        assertTrue(late, late.contains("Last known location, "));
        assertTrue(late, !late.contains("EMERGENCY"));
        SafetySession early = journey();
        early.endsAt = NOW + 300_000;
        assertTrue(AlertMessages.notConfirmed("Maa", "Priya", early, OLD, NOW)
                .contains("did not answer a safety check on the way to Home"));
    }

    @Test
    public void theLowBatteryTextNeverCallsAPositionCurrent() {
        String fresh = AlertMessages.lowBattery("Priya", 14, FRESH, NOW);
        assertTrue(fresh, fresh.contains("The phone of Priya is at 14% battery"));
        assertTrue(fresh, fresh.contains("Last known location: https://maps.google.com/?q=28.61390,77.20900"));
        assertTrue(!fresh.contains("Current"));
        assertTrue(AlertMessages.lowBattery("Priya", 14, OLD, NOW).contains(" old: https"));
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
        assertTrue(AlertMessages.sos("Rahul", "Priya", null, FRESH, NOW, "", "", "Check the cafe on MG Road")
                .contains("need help.\nMessage: Check the cafe on MG Road\nCurrent location: "));
        String text = AlertMessages.situation("Priya", Situation.FOLLOWED, FRESH, NOW);
        assertTrue(text, text.startsWith("SOS update: Priya is being followed. Current location: https://maps.google.com/?q="));
    }

    @Test
    public void theWholeAlertReadsAsAgreed() {
        String text = AlertMessages.sos("Rahul", "Ayush", null, FRESH, NOW, "", "", "");
        assertTrue(text, text.startsWith("EMERGENCY ALERT - GIRLS SAFETY\nHello Rahul,\nAyush may need immediate "
                + "assistance.\nEmergency condition: I am in an emergency and need help.\nCurrent location: "));
        assertTrue(text, text.endsWith("\nSent automatically by Girls Safety."));
        // Three SMS parts. More would slow down long contact lists.
        assertTrue(text.length() + " characters", text.length() <= 3 * 153);
    }

    @Test
    public void theUsersConditionReplacesTheStandardOne() {
        String text = AlertMessages.sos("Mother", "Ayush", null, FRESH, NOW, "", "I have asthma attacks", "");
        assertTrue(text, text.contains("Hello Mother,") && text.contains("condition: I have asthma attacks\n"));
        assertFalse(text.contains("I am in an emergency"));
    }

    @Test
    public void contactsWithoutANameAreStillGreeted() {
        assertTrue(AlertMessages.sos("", "Ayush", null, FRESH, NOW, "", "", "").contains("\nHello,\n"));
    }
}
