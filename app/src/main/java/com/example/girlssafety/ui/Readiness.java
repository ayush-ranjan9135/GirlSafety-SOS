package com.example.girlssafety.ui;

import android.content.ComponentName;
import android.content.Context;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.core.app.NotificationManagerCompat;

import com.example.girlssafety.BuildConfig;
import com.example.girlssafety.SafetyAccessibilityService;
import com.example.girlssafety.data.Locator;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.GuardService;

/** Checks the real state of everything an alert depends on. */
public final class Readiness {
    public final int contacts;
    public final boolean sms;
    public final boolean location;
    public final boolean locationOn;
    public final boolean notifications;
    public final boolean battery;
    public final boolean volumeTrigger;

    public Readiness(Context c) {
        contacts = new SafetyStore(c).contacts().size();
        sms = GuardService.canSendSms(c);
        location = Locator.hasPermission(c);
        locationOn = Locator.isEnabled(c);
        notifications = NotificationManagerCompat.from(c).areNotificationsEnabled();
        battery = c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName());
        volumeTrigger = isVolumeTriggerOn(c);
    }

    /** Things that stop or weaken an alert. The battery and volume-key items are optional extras. */
    public int problems() {
        return (contacts == 0 ? 1 : 0) + (sms ? 0 : 1) + (location ? 0 : 1) + (locationOn ? 0 : 1)
                + (notifications ? 0 : 1);
    }

    /** The five checks in the order the ring shows them. */
    public boolean[] checks() {
        return new boolean[]{contacts > 0, sms, location, locationOn, notifications};
    }

    private static boolean isVolumeTriggerOn(Context c) {
        if (!BuildConfig.VOLUME_EVERYWHERE) return false; // Android may still list it from the full version.
        String enabled = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) return false;
        ComponentName service = new ComponentName(c, SafetyAccessibilityService.class);
        for (String entry : enabled.split(":")) {
            if (service.equals(ComponentName.unflattenFromString(entry))) return true;
        }
        return false;
    }
}
