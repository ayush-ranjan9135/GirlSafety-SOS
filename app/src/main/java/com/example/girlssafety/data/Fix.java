package com.example.girlssafety.data;

import android.location.Location;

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
        return location == null ? null : new Fix(location.getLatitude(), location.getLongitude(),
                location.hasAccuracy() ? location.getAccuracy() : 0f, location.getTime());
    }

    public boolean isFresh(long now) {
        return now - timeMs <= FRESH_MS;
    }

    public static boolean isFresh(Fix fix, long now) {
        return fix != null && fix.isFresh(now);
    }
}
