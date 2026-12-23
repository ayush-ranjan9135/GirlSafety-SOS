package com.example.girlssafety.sos;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PressDetectorTest {
    private final PressDetector detector = new PressDetector();

    @Test
    public void fourQuickPressesTrigger() {
        assertFalse(detector.press(0));
        assertFalse(detector.press(400));
        assertFalse(detector.press(800));
        assertTrue(detector.press(1200));
    }

    /** Version 1 allowed almost two seconds between presses. That must keep working. */
    @Test
    public void fourSlowPressesTrigger() {
        assertFalse(detector.press(0));
        assertFalse(detector.press(1900));
        assertFalse(detector.press(3800));
        assertTrue(detector.press(5700));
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
        assertTrue(detector.press(5900));
    }

    @Test
    public void resetsAfterTrigger() {
        for (int i = 0; i < 4; i++) detector.press(i * 100L);
        assertFalse(detector.press(400));
    }
}
