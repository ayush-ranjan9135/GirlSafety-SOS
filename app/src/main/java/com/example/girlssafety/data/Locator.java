package com.example.girlssafety.data;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.util.function.Consumer;

/** One-shot position lookup with a hard time limit. Falls back to the platform provider without Play services. */
public final class Locator {
    private static final long PLATFORM_AFTER_MS = 2_000;

    private Locator() {
    }

    public static boolean hasPermission(Context context) {
        return granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
                || granted(context, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    private static boolean granted(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isEnabled(Context context) {
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        return manager != null && LocationManagerCompat.isLocationEnabled(manager);
    }

    /**
     * Calls back once: with a current fix as soon as there is one, or at the time limit with the newest
     * known position, or with null.
     */
    @SuppressLint("MissingPermission")
    public static void locate(Context context, long timeoutMs, Consumer<Fix> callback) {
        Handler handler = new Handler(Looper.getMainLooper());
        if (!hasPermission(context)) {
            handler.post(() -> callback.accept(null));
            return;
        }
        Search search = new Search(callback);
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        try {
            for (String provider : manager.getProviders(true)) search.offerOld(manager.getLastKnownLocation(provider));
        } catch (SecurityException ignored) {
            // Permission withdrawn between the check and the call.
        }
        handler.postDelayed(search::finish, timeoutMs);
        // Play services can also hang without answering.
        handler.postDelayed(() -> fromPlatform(context, manager, search), PLATFORM_AFTER_MS);
        try {
            FusedLocationProviderClient client = LocationServices.getFusedLocationProviderClient(context);
            client.getLastLocation().addOnSuccessListener(search::offerOld);
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, search.token.getToken())
                    .addOnSuccessListener(location -> {
                        // Play services answers null when it cannot find a position; the phone's own GPS still may.
                        if (location == null) fromPlatform(context, manager, search);
                        else search.offerCurrent(location);
                    })
                    .addOnFailureListener(e -> fromPlatform(context, manager, search));
        } catch (RuntimeException e) {
            fromPlatform(context, manager, search);
        }
    }

    @SuppressLint("MissingPermission")
    private static void fromPlatform(Context context, LocationManager manager, Search search) {
        if (search.finished || search.platformAsked) return;
        search.platformAsked = true;
        try {
            for (String provider : manager.getProviders(true)) {
                LocationManagerCompat.getCurrentLocation(manager, provider, (CancellationSignal) null,
                        ContextCompat.getMainExecutor(context), search::offerCurrent);
            }
        } catch (RuntimeException ignored) {
            // The time limit still delivers whatever is known.
        }
    }

    private static final class Search {
        final CancellationTokenSource token = new CancellationTokenSource();
        private final Consumer<Fix> callback;
        private Fix best;
        private boolean finished;
        private boolean platformAsked;

        Search(Consumer<Fix> callback) {
            this.callback = callback;
        }

        void offerOld(Location location) {
            Fix fix = Fix.of(location);
            if (fix != null && (best == null || fix.timeMs > best.timeMs)) best = fix;
        }

        void offerCurrent(Location location) {
            if (location == null) return;
            offerOld(location);
            if (Fix.isFresh(best, System.currentTimeMillis())) finish();
        }

        void finish() {
            if (finished) return;
            finished = true;
            token.cancel();
            callback.accept(best);
        }
    }
}
