package com.example.girlssafety.sos;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PressDetectorTest {
    private final PressDetector detector = new PressDetector();

    @Test
    public void fiveQuickPressesTrigger() {
        assertFalse(detector.press(0));
        assertFalse(detector.press(400));
        assertFalse(detector.press(800));
        assertFalse(detector.press(1200));
        assertTrue(detector.press(1600));
    }

    /** Version 1 allowed almost two seconds between presses. That must keep working. */
    @Test
    public void fiveSlowPressesTrigger() {
        assertFalse(detector.press(0));
        assertFalse(detector.press(1900));
        assertFalse(detector.press(3800));
        assertFalse(detector.press(5700));
        assertTrue(detector.press(7600));
    }

    @Test
    public void pausesOfTwoSecondsStartOver() {
        for (int i = 0; i < 20; i++) assertFalse(detector.press(i * 2000L));
    }

    @Test
    public void lateStartStillCounts() {
        detector.press(0);
        detector.press(5000);
        detector.press(5300);
        detector.press(5600);
        detector.press(5900);
        assertTrue(detector.press(6200));
    }

    @Test
    public void resetsAfterTrigger() {
        for (int i = 0; i < 5; i++) detector.press(i * 100L);
        assertFalse(detector.press(500));
    }
}
