package com.example.girlssafety.sos;

/**
 * Recognises five presses with less than two seconds between one press and the next, the gap the app has
 * allowed since version 1. People press slowly with a phone in a pocket or with shaking hands, so do not tighten it.
 * Accidental triggers are handled by the short countdown instead.
 */
public final class PressDetector {
    public static final int PRESSES = 5;
    public static final long MAX_GAP_MS = 2000;

    private int count;
    private long lastPress;

    /** @return true when this press completes the pattern */
    public boolean press(long timeMs) {
        count = count > 0 && timeMs - lastPress < MAX_GAP_MS ? count + 1 : 1;
        lastPress = timeMs;
        if (count < PRESSES) return false;
        count = 0;
        return true;
    }

    /** Presses counted so far, for showing progress. 0 right after the pattern was completed. */
    public int progress() {
        return count;
    }
}
