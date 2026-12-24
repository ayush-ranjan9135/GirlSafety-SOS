package com.example.girlssafety.sos;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VoicePhraseTest {
    @Test
    public void thePhraseIsFoundInsideASentence() {
        assertTrue(VoicePhrase.isIn("Oh no, help me please! Now", "help me please"));
        assertTrue(VoicePhrase.isIn("don't do that", "Dont do that"));
        assertTrue(VoicePhrase.isIn("भैया मुझे बचाओ मदद करो", "मुझे बचाओ मदद करो"));
    }

    @Test
    public void partsAndOtherWordsAreNotEnough() {
        assertFalse(VoicePhrase.isIn("help me", "help me please"));
        assertFalse(VoicePhrase.isIn("please help me", "help me please"));
        assertFalse(VoicePhrase.isIn("help me pleased", "help me please"));
        assertFalse(VoicePhrase.isIn("मुझे बचा लो", "मुझे बचाओ मदद करो"));
        assertFalse(VoicePhrase.isIn(null, "help me please"));
    }

    @Test
    public void shortPhrasesAreRefused() {
        assertFalse(VoicePhrase.isUsable("help"));
        assertFalse(VoicePhrase.isUsable("emergency"));
        assertFalse(VoicePhrase.isUsable("oh no"));
        assertFalse(VoicePhrase.isUsable("  "));
        assertTrue(VoicePhrase.isUsable("blue mango tree"));
        assertTrue(VoicePhrase.isUsable("मुझे बचाओ"));
        assertFalse("an unusable phrase never matches", VoicePhrase.isIn("help", "help"));
    }

    @Test
    public void theLanguageFollowsThePhrase() {
        assertTrue(VoicePhrase.isHindi("मुझे बचाओ"));
        assertFalse(VoicePhrase.isHindi("mujhe bachao"));
    }
}
