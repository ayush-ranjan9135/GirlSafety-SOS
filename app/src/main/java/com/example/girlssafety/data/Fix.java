package com.example.girlssafety.data;

import android.location.Location;
import android.os.SystemClock;

/** One position reading, with its age and accuracy so it is never shown as better than it is. */
public final class Fix {
    /** A reading older than this is described as "last known". */
    public static final long FRESH_MS = 2 * 60_000L;

    public final double latitude;
    public final double longitude;
    public final float accuracyMeters;
    public final long timeMs;

    public Fix(double latitude, double longitude, float accuracyMeters, long timeMs) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyMeters = accuracyMeters;
        this.timeMs = timeMs;
    }

    public static Fix of(Location location) {
        if (location == null) return null;
        // The time since boot cannot be wrong; the clock in a reading can be.
        long ageMs = (SystemClock.elapsedRealtimeNanos() - location.getElapsedRealtimeNanos()) / 1_000_000;
        boolean known = location.getElapsedRealtimeNanos() > 0 && ageMs >= 0;
        return new Fix(location.getLatitude(), location.getLongitude(),
                location.hasAccuracy() ? location.getAccuracy() : 0f,
                known ? System.currentTimeMillis() - ageMs : location.getTime());
    }

    /** False when the accuracy is not known. */
    public boolean isWithin(float meters) {
        return accuracyMeters > 0 && accuracyMeters <= meters;
    }

    /** How far off the person may be by now: the error of the reading plus walking pace since it was taken. */
    private double doubt(long now) {
        return (accuracyMeters > 0 ? accuracyMeters : 500) + Math.max(0, now - timeMs) / 1000.0 * 1.5;
    }

    /** A current reading beats an old one. Among current ones the more exact wins, among old ones the newer. */
    public static Fix better(Fix a, Fix b, long now) {
        if (a == null || b == null) return a == null ? b : a;
        if (a.isFresh(now) != b.isFresh(now)) return a.isFresh(now) ? a : b;
        if (!a.isFresh(now)) return a.timeMs >= b.timeMs ? a : b;
        return a.doubt(now) <= b.doubt(now) ? a : b;
    }

    public boolean isFresh(long now) {
        return now - timeMs <= FRESH_MS;
    }

    public static boolean isFresh(Fix fix, long now) {
        return fix != null && fix.isFresh(now);
    }
}
