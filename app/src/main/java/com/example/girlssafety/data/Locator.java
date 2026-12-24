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

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationListenerCompat;
import androidx.core.location.LocationManagerCompat;
import androidx.core.location.LocationRequestCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.function.Consumer;

/** Finds the best position it can within a hard time limit. Falls back to the platform provider without Play services. */
public final class Locator {
    private static final long PLATFORM_AFTER_MS = 2_000;
    /** Good enough to stop searching. The first reading is often a cell tower, hundreds of meters off. */
    private static final float GOOD_METERS = 50;
    private static final long JUST_NOW_MS = 15_000;

    private Locator() {
    }

    public static boolean hasPermission(Context context) {
        return granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
                || granted(context, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    public static boolean hasPrecisePermission(Context context) {
        return granted(context, Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private static boolean granted(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isEnabled(Context context) {
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        return manager != null && LocationManagerCompat.isLocationEnabled(manager);
    }

    /**
     * Calls back once: as soon as there is a current position within 50 m, or at the time limit with the best one
     * so far, or with null. The best one may be old; {@link Fix#isFresh} tells.
     */
    @SuppressLint("MissingPermission")
    public static void locate(Context context, long timeoutMs, Consumer<Fix> callback) {
        Handler handler = new Handler(Looper.getMainLooper());
        if (!hasPermission(context)) {
            handler.post(() -> callback.accept(null));
            return;
        }
        Search search = new Search(callback, hasPrecisePermission(context));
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
            // A stream, because readings get more exact during the first seconds.
            LocationCallback stream = new LocationCallback() {
                @Override
                public void onLocationResult(@NonNull LocationResult result) {
                    for (Location location : result.getLocations()) search.offerCurrent(location);
                }
            };
            search.stop = () -> client.removeLocationUpdates(stream);
            client.requestLocationUpdates(new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000).build(),
                            stream, Looper.getMainLooper())
                    .addOnFailureListener(e -> fromPlatform(context, manager, search));
        } catch (RuntimeException e) {
            fromPlatform(context, manager, search);
        }
    }

    /**
     * Keeps reporting positions until the returned task is run. For live maps.
     *
     * @param intervalMs the wished time between two readings; the longer, the less battery it takes
     */
    @SuppressLint("MissingPermission")
    public static Runnable follow(Context context, long intervalMs, Consumer<Fix> callback) {
        if (!hasPermission(context)) return () -> { };
        Handler handler = new Handler(Looper.getMainLooper());
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        boolean[] state = {false, false}; // stopped, platform provider in use
        LocationListenerCompat platform = location -> {
            if (!state[0]) callback.accept(Fix.of(location));
        };
        Runnable usePlatform = () -> {
            if (state[0] || state[1]) return;
            state[1] = true;
            LocationRequestCompat request = new LocationRequestCompat.Builder(intervalMs)
                    .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build();
            try {
                for (String provider : manager.getProviders(true)) {
                    if (LocationManager.PASSIVE_PROVIDER.equals(provider)) continue;
                    LocationManagerCompat.requestLocationUpdates(manager, provider, request, platform,
                            Looper.getMainLooper());
                }
            } catch (RuntimeException ignored) {
                // Permission withdrawn. The map then shows how old the last position is.
            }
        };
        LocationCallback fused = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult result) {
                handler.removeCallbacks(usePlatform);
                Location location = result.getLastLocation();
                if (!state[0] && location != null) callback.accept(Fix.of(location));
            }
        };
        FusedLocationProviderClient[] client = {null};
        // Play services can hang without answering.
        handler.postDelayed(usePlatform, intervalMs * 2);
        try {
            client[0] = LocationServices.getFusedLocationProviderClient(context);
            client[0].requestLocationUpdates(new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
                            .build(), fused, Looper.getMainLooper()).addOnFailureListener(e -> usePlatform.run());
        } catch (RuntimeException e) {
            usePlatform.run();
        }
        return () -> {
            state[0] = true;
            handler.removeCallbacks(usePlatform);
            manager.removeUpdates(platform);
            if (client[0] != null) client[0].removeLocationUpdates(fused);
        };
    }

    @SuppressLint("MissingPermission")
    private static void fromPlatform(Context context, LocationManager manager, Search search) {
        if (search.finished || search.platformAsked) return;
        search.platformAsked = true;
        // getCurrentLocation answers once, perhaps with a rough reading from seconds ago. Keep listening for better ones.
        LocationListenerCompat stream = search::offerCurrent;
        Runnable stopOther = search.stop;
        search.stop = () -> {
            stopOther.run();
            manager.removeUpdates(stream);
        };
        LocationRequestCompat request = new LocationRequestCompat.Builder(1_000)
                .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build();
        try {
            for (String provider : manager.getProviders(true)) {
                if (search.finished) return;
                if (!LocationManager.PASSIVE_PROVIDER.equals(provider)) {
                    LocationManagerCompat.requestLocationUpdates(manager, provider, request, stream,
                            Looper.getMainLooper());
                }
                LocationManagerCompat.getCurrentLocation(manager, provider, (CancellationSignal) null,
                        ContextCompat.getMainExecutor(context), search::offerCurrent);
            }
        } catch (RuntimeException ignored) {
            // The time limit still delivers whatever is known.
        }
    }

    private static final class Search {
        private final Consumer<Fix> callback;
        private final boolean precise;
        private Runnable stop = () -> { };
        private Fix best;
        private boolean finished;
        private boolean platformAsked;

        Search(Consumer<Fix> callback, boolean precise) {
            this.callback = callback;
            this.precise = precise;
        }

        void offerOld(Location location) {
            best = Fix.better(best, Fix.of(location), System.currentTimeMillis());
        }

        void offerCurrent(Location location) {
            if (location == null || finished) return;
            offerOld(location);
            Fix fix = Fix.of(location);
            boolean good = fix.isWithin(GOOD_METERS) || !precise;
            if (good && System.currentTimeMillis() - fix.timeMs <= JUST_NOW_MS) finish();
        }

        void finish() {
            if (finished) return;
            finished = true;
            stop.run();
            callback.accept(best);
        }
    }
}
