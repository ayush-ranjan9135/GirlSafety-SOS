package com.example.girlssafety.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SmsPacerTest {
    private final SmsPacer pacer = new SmsPacer();

    @Test
    public void tenPeopleGetThreePartsAtOnce() {
        for (int i = 0; i < 10; i++) assertEquals(0, pacer.reserve(3, 1000));
        assertEquals(SmsPacer.WINDOW_MS, pacer.reserve(3, 1000));
    }

    @Test
    public void neverMoreThanTheLimitInAnyMinute() {
        long[] times = new long[50];
        for (int i = 0; i < 50; i++) times[i] = i * 10 + pacer.reserve(2, i * 10);
        for (long start : times) {
            int parts = 0;
            for (long t : times) if (t >= start && t < start + 60_000) parts += 2;
            assertTrue(parts + " parts", parts <= SmsPacer.LIMIT);
        }
        assertTrue(times[49] < 4 * SmsPacer.WINDOW_MS);
    }

    @Test
    public void roomReturnsAfterAMinute() {
        for (int i = 0; i < 10; i++) pacer.reserve(3, 0);
        assertEquals(0, pacer.reserve(3, SmsPacer.WINDOW_MS));
    }
}
