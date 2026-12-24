package com.example.girlssafety.data;

/** Decides how often to look for a position and when one is worth uploading. Standing still costs little battery. */
final class LivePace {
    static final long MOVING_MS = 10_000;
    static final long STILL_MS = 45_000;
    private static final long STILL_AFTER_MS = 3 * 60_000L;
    private static final long MIN_GAP_MS = 8_000;
    private static final double MOVED_METERS = 10;
    private static final double LEFT_METERS = 30;

    private Fix sent;
    private long sentAt;
    private Fix anchor;
    private long anchoredAt;

    /** Notes where the person is and returns how long to wait between readings from now on. */
    long intervalAfter(Fix fix, long now) {
        // Readings wander while the phone lies still; only leaving the circle of doubt counts as moving.
        if (anchor == null || meters(anchor, fix) > Math.max(LEFT_METERS, anchor.accuracyMeters + fix.accuracyMeters)) {
            anchor = fix;
            anchoredAt = now;
        }
        return now - anchoredAt >= STILL_AFTER_MS ? STILL_MS : MOVING_MS;
    }

    boolean isWorthSending(Fix fix, long now) {
        if (sent == null) return true;
        if (now - sentAt < MIN_GAP_MS) return false;
        return now - sentAt >= STILL_MS - 5_000 || meters(sent, fix) >= MOVED_METERS;
    }

    void sent(Fix fix, long now) {
        sent = fix;
        sentAt = now;
    }

    static double meters(Fix a, Fix b) {
        double lat = Math.toRadians(b.latitude - a.latitude);
        double lng = Math.toRadians(b.longitude - a.longitude);
        double h = Math.pow(Math.sin(lat / 2), 2) + Math.cos(Math.toRadians(a.latitude))
                * Math.cos(Math.toRadians(b.latitude)) * Math.pow(Math.sin(lng / 2), 2);
        return 2 * 6_371_000 * Math.asin(Math.min(1, Math.sqrt(h)));
    }
}
