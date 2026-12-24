package com.example.girlssafety;

import android.app.Activity;
import android.app.Application;
import android.content.res.Configuration;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.Notifications;
import com.example.girlssafety.sos.SosWidget;
import com.example.girlssafety.sos.VoiceListener;
import com.example.girlssafety.ui.Motion;
import com.google.firebase.auth.FirebaseAuth;

public class App extends Application {
    /** Kept in a field: preferences hold their listeners weakly. */
    private SharedPreferences.OnSharedPreferenceChangeListener listener;

    @Override
    public void onCreate() {
        super.onCreate();
        SafetyStore store = new SafetyStore(this);
        AppCompatDelegate.setDefaultNightMode(store.theme());
        Motion.setReduced(store.lessMotion());
        Notifications.createChannels(this);
        if (!BuildConfig.FIREBASE_EMULATOR.isEmpty()) {
            FirebaseAuth.getInstance().useEmulator(BuildConfig.FIREBASE_EMULATOR, 9099);
        }
        // One place for all screens: any change is backed up, and a restored look is applied.
        listener = (prefs, key) -> {
            AccountSync.changed(this);
            if ("theme".equals(key) && AppCompatDelegate.getDefaultNightMode() != store.theme()) {
                AppCompatDelegate.setDefaultNightMode(store.theme());
            }
            // Null means that everything was erased.
            if (key == null || "session".equals(key) || "sos_started".equals(key)) SosWidget.update(this);
            if ("less_motion".equals(key)) Motion.setReduced(store.lessMotion());
        };
        store.onChange(listener);
        VoiceListener.follow(this);
        // The language or the state may have changed while the app was not running.
        SosWidget.update(this);
        registerActivityLifecycleCallbacks(new ScreenCounter());
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration config) {
        super.onConfigurationChanged(config);
        SosWidget.update(this); // The language may be another one.
    }

    /** Voice SOS listens while a screen of the app is open. */
    private static final class ScreenCounter implements ActivityLifecycleCallbacks {
        @Override
        public void onActivityStarted(@NonNull Activity activity) {
            VoiceListener.screenOpened(activity);
        }

        @Override
        public void onActivityStopped(@NonNull Activity activity) {
            VoiceListener.screenClosed(activity);
        }

        @Override
        public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
        }

        @Override
        public void onActivityResumed(@NonNull Activity activity) {
        }

        @Override
        public void onActivityPaused(@NonNull Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {
        }

        @Override
        public void onActivityDestroyed(@NonNull Activity activity) {
        }
    }
}
