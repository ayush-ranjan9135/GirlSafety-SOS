package com.example.girlssafety.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LivePaceTest {
    /** About 11 m per 0.0001 degrees of latitude. */
    private static Fix at(double latitude) {
        return new Fix(latitude, 77.0, 10, 0);
    }

    @Test
    public void distancesAreRight() {
        assertEquals(111_195, LivePace.meters(at(12), at(13)), 50);
    }

    @Test
    public void someoneStandingStillIsCheckedLessOften() {
        LivePace pace = new LivePace();
        assertEquals(LivePace.MOVING_MS, pace.intervalAfter(at(12), 0));
        assertEquals(LivePace.MOVING_MS, pace.intervalAfter(at(12.0001), 170_000));
        assertEquals(LivePace.STILL_MS, pace.intervalAfter(at(12.0001), 180_000));
        assertEquals("moving again", LivePace.MOVING_MS, pace.intervalAfter(at(12.001), 190_000));
    }

    @Test
    public void onlyMovementOrTimeCausesAnUpload() {
        LivePace pace = new LivePace();
        assertTrue(pace.isWorthSending(at(12), 0));
        pace.sent(at(12), 0);
        assertFalse("too soon", pace.isWorthSending(at(12.001), 5_000));
        assertTrue("moved", pace.isWorthSending(at(12.001), 10_000));
        assertFalse("did not move", pace.isWorthSending(at(12.00001), 10_000));
        assertTrue("shows that the phone is still there", pace.isWorthSending(at(12), 45_000));
    }
}
