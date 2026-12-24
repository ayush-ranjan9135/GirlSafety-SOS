package com.example.girlssafety.sos;

import android.os.Handler;
import android.os.Looper;

import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.LiveShare;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArraySet;

/** Current alert and session state, shared by the service and the screens in this process. */
public final class Live {
    public enum Phase {IDLE, COUNTDOWN, LOCATING, ACTIVE, ENDED}

    public enum Problem {NONE, NO_CONTACTS, NO_SMS_PERMISSION}

    public static Phase phase = Phase.IDLE;
    public static Problem problem = Problem.NONE;
    /** elapsedRealtime at which the countdown fires. */
    public static long countdownEndsAt;
    public static Dispatch alert;
    /** Text of the alert, kept so it can be sent by hand if the app may not send SMS. */
    public static String alertText;
    public static Fix fix;
    public static int updatesSent;
    public static boolean updatesFinished;
    public static Dispatch allClear;
    public static Situation situation;
    public static Dispatch situationDispatch;
    /** While the SOS screen is showing, its notification must not pop up over it. */
    public static boolean sosScreenVisible;

    /** Most recent text of a running check-in or location share. */
    public static Dispatch sessionDispatch;
    public static Fix sessionFix;

    /** The live map links that are on now, or null. */
    public static LiveShare alertMap;
    public static LiveShare sessionMap;
    /** The chosen live map could not be started, so texts are sent instead. */
    public static boolean sessionMapFailed;
    /** Contact ID and time of everyone who pressed "I have seen this". Says nothing about whether help is coming. */
    public static Map<String, Long> seen = new HashMap<>();

    private static final CopyOnWriteArraySet<Runnable> LISTENERS = new CopyOnWriteArraySet<>();
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    private Live() {
    }

    static void resetAlert() {
        stopSending();
        phase = Phase.IDLE;
        problem = Problem.NONE;
        alert = null;
        alertText = null;
        fix = null;
        updatesSent = 0;
        updatesFinished = false;
        allClear = null;
        situation = null;
        situationDispatch = null;
        seen = new HashMap<>();
    }

    static void stopSending() {
        for (Dispatch dispatch : new Dispatch[]{alert, situationDispatch}) {
            if (dispatch == null) continue;
            dispatch.retry = false;
            dispatch.cancelled = true;
        }
    }

    /** Called when the user closes the summary of a finished alert. */
    public static void dismissEnded() {
        if (phase == Phase.ENDED) resetAlert();
        changed();
    }

    public static boolean isAlertRunning() {
        return phase == Phase.COUNTDOWN || phase == Phase.LOCATING || phase == Phase.ACTIVE;
    }

    public static void listen(Runnable listener) {
        LISTENERS.add(listener);
    }

    public static void unlisten(Runnable listener) {
        LISTENERS.remove(listener);
    }

    public static void changed() {
        HANDLER.post(() -> {
            for (Runnable r : LISTENERS) r.run();
        });
    }
}
