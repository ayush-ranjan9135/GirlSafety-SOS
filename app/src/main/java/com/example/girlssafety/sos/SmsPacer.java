package com.example.girlssafety.sos;

import java.util.ArrayDeque;

/**
 * Keeps the app under Android's limit of 30 SMS parts per minute (SmsUsageMonitor). Above it, Android holds the
 * texts until the user confirms in a dialog, which nobody can do in an emergency. Texts go out in the order asked.
 */
final class SmsPacer {
    static final int LIMIT = 30;
    static final long WINDOW_MS = 61_000;

    private static final class Slot {
        final long time;
        final int parts;

        Slot(long time, int parts) {
            this.time = time;
            this.parts = parts;
        }
    }

    private final ArrayDeque<Slot> slots = new ArrayDeque<>();

    /** Books room for a text and returns how long to wait before sending it. Usually 0. */
    long reserve(int parts, long now) {
        while (!slots.isEmpty() && slots.peekFirst().time <= now - WINDOW_MS) slots.removeFirst();
        long at = slots.isEmpty() ? now : Math.max(now, slots.peekLast().time);
        for (Slot oldest : slots) {
            if (used(at) + parts <= LIMIT) break;
            at = Math.max(at, oldest.time + WINDOW_MS);
        }
        slots.addLast(new Slot(at, parts));
        return at - now;
    }

    private int used(long at) {
        int total = 0;
        for (Slot slot : slots) if (slot.time > at - WINDOW_MS) total += slot.parts;
        return total;
    }
}
