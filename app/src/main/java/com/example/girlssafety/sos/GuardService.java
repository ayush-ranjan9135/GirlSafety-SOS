package com.example.girlssafety.sos;

import android.Manifest;
import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.example.girlssafety.Contact;
import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.Locator;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.tools.SirenPlayer;

import java.util.List;
import java.util.function.Function;

/**
 * Runs the SOS alert, check-in timers and location shares. Every trigger (button, volume keys, tile,
 * missed check-in) goes through here, so they all behave the same with the screen on or off.
 */
public class GuardService extends Service {
    private static final String TAG = "GuardService";

    static final String ACTION_TRIGGER = "trigger";
    static final String ACTION_SEND_NOW = "send_now";
    static final String ACTION_CANCEL = "cancel";
    static final String ACTION_RETRY = "retry";
    static final String ACTION_SAFE = "safe";
    static final String ACTION_SESSION_START = "session_start";
    static final String ACTION_SESSION_EXTEND = "session_extend";
    static final String ACTION_SESSION_STOP = "session_stop";
    static final String ACTION_RESUME = "resume";

    private static final String ACTION_SITUATION = "situation";
    private static final String EXTRA_VALUE = "value";

    /** How an SOS was started. Stored in the history. */
    public static final String SOURCE_BUTTON = "button";
    public static final String SOURCE_VOLUME = "volume";
    static final String SOURCE_CHECK_IN = "check_in";

    private static final long LOCATION_WAIT_MS = 8_000;
    private static final long MIN_LOCATION_WAIT_MS = 3_000;
    private static final long LATE_LOCATION_WAIT_MS = 60_000;
    private static final long LATE_LOCATION_PAUSE_MS = 15_000;
    /** About half an hour of looking. Indoors, a first GPS position can take many minutes. */
    private static final int LATE_LOCATION_TRIES = 24;
    /** A position less accurate than this is sent, but a better one is still looked for. */
    private static final float USEFUL_METERS = 100;
    private static final int MAX_UPDATES = 12;
    private static final long EXTEND_MS = 15 * 60_000L;
    private static final long WAKE_LOCK_MS = 13 * 60 * 60_000L;

    private static boolean running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Object alertTimers = new Object();
    private final Object sessionTimers = new Object();
    private SafetyStore store;
    private PowerManager.WakeLock wakeLock;
    private boolean updatesScheduled;
    private boolean sessionScheduled;
    private String source = SOURCE_BUTTON;
    /** Position found while the countdown was running, so the alert need not wait for one. */
    private Fix early;
    private int searchId;
    private boolean retrying;
    private final Runnable recordResult = this::recordResult;

    // Entry points

    /** @return false when Android refused to start the service from the background */
    public static boolean trigger(Context context, String source) {
        return start(context, ACTION_TRIGGER, source);
    }

    public static void tell(Context context, Situation situation) {
        start(context, ACTION_SITUATION, situation.name());
    }

    public static void sendNow(Context context) {
        start(context, ACTION_SEND_NOW);
    }

    public static void cancel(Context context) {
        start(context, ACTION_CANCEL);
    }

    /** Sends again after the user fixed a missing permission or added a contact during an alert. */
    public static void retry(Context context) {
        start(context, ACTION_RETRY);
    }

    public static void markSafe(Context context) {
        start(context, ACTION_SAFE);
    }

    public static void startSession(Context context, SafetySession session) {
        new SafetyStore(context).saveSession(session);
        start(context, ACTION_SESSION_START);
    }

    public static void extendSession(Context context) {
        start(context, ACTION_SESSION_EXTEND);
    }

    public static void stopSession(Context context) {
        start(context, ACTION_SESSION_STOP);
    }

    /** Stops everything without texting anyone. Used when the user erases the app's data. */
    public static void abandon(Context context) {
        SirenPlayer.stop(context);
        SessionReceiver.disarm(context);
        Notifications.clearPrompt(context);
        context.stopService(new Intent(context, GuardService.class));
        Live.resetAlert();
        Live.sessionDispatch = null;
    }

    public static boolean isRunning() {
        return running;
    }

    /** Picks up an alert or session that was running when the app's process was last stopped. */
    public static boolean resumeIfNeeded(Context context, boolean askFirst) {
        SafetyStore store = new SafetyStore(context);
        if (running || (store.sosStartedAt() == 0 && store.session() == null)) return true;
        SafetySession session = store.session();
        if (askFirst && session != null && session.type == SafetySession.CHECK_IN
                && session.isOverdue(System.currentTimeMillis())) {
            // The user just opened the app, so ask before alerting anyone.
            session.endsAt = System.currentTimeMillis();
            store.saveSession(session);
        }
        return start(context, ACTION_RESUME);
    }

    private static boolean start(Context context, String action) {
        return start(context, action, null);
    }

    private static boolean start(Context context, String action, String value) {
        try {
            ContextCompat.startForegroundService(context,
                    new Intent(context, GuardService.class).setAction(action).putExtra(EXTRA_VALUE, value));
            return true;
        } catch (IllegalStateException | SecurityException e) {
            Log.w(TAG, "Service start refused for " + action + ": " + e.getClass().getSimpleName());
            return false;
        }
    }

    // Service lifecycle

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        store = new SafetyStore(this);
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GirlsSafety:Guard");
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire(WAKE_LOCK_MS);
        Live.listen(recordResult);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null || intent.getAction() == null ? ACTION_RESUME : intent.getAction();
        goForeground();
        // After the process was killed, load what was running before acting on the new request.
        if (!ACTION_TRIGGER.equals(action) && !ACTION_SESSION_START.equals(action)) restore();
        switch (action) {
            case ACTION_TRIGGER:
                beginCountdown(intent.getStringExtra(EXTRA_VALUE));
                break;
            case ACTION_SITUATION:
                tellSituation(Situation.valueOf(intent.getStringExtra(EXTRA_VALUE)));
                break;
            case ACTION_SEND_NOW:
                if (Live.phase == Live.Phase.COUNTDOWN) fire(null);
                break;
            case ACTION_CANCEL:
                cancelCountdown();
                break;
            case ACTION_RETRY:
                retryAlert();
                break;
            case ACTION_SAFE:
                endAlert();
                break;
            case ACTION_SESSION_START:
                beginSession();
                break;
            case ACTION_SESSION_EXTEND:
                extend();
                break;
            case ACTION_SESSION_STOP:
                finishSession();
                break;
            default:
                break;
        }
        refresh();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        Live.unlisten(recordResult);
        handler.removeCallbacksAndMessages(null);
        if (wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /** The no-location mode of the service may only run for about three minutes. */
    @Override
    public void onTimeout(int startId) {
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void goForeground() {
        Notification notification = Notifications.ongoing(this, store.session());
        boolean canLocate = Locator.hasPermission(this);
        if (canLocate || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                ServiceCompat.startForeground(this, Notifications.ONGOING_ID, notification,
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                                ? ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : 0);
                return;
            } catch (IllegalStateException | SecurityException e) {
                Log.w(TAG, "Location service type refused: " + e.getClass().getSimpleName());
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                ServiceCompat.startForeground(this, Notifications.ONGOING_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE);
            } catch (IllegalStateException | SecurityException e) {
                Log.w(TAG, "Short service refused: " + e.getClass().getSimpleName());
            }
        }
    }

    /** Updates the notification and screens, and stops the service once nothing is running. */
    private void refresh() {
        Live.changed();
        if (Live.isAlertRunning() || store.session() != null) {
            getSystemService(android.app.NotificationManager.class)
                    .notify(Notifications.ONGOING_ID, Notifications.ongoing(this, store.session()));
        } else {
            handler.removeCallbacksAndMessages(null);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    private void restore() {
        if (store.sosStartedAt() != 0 && Live.phase == Live.Phase.IDLE) {
            if (!store.sosSent()) {
                // Killed after the countdown but before the texts went out.
                fire(null);
            } else {
                Live.phase = Live.Phase.ACTIVE;
            }
        }
        if (Live.phase == Live.Phase.ACTIVE && !updatesScheduled) scheduleAlertUpdate();
        if (store.session() != null && !sessionScheduled) scheduleSession();
    }

    // SOS alert

    /** Pressing the keys again during an alert changes nothing, so contacts never get the same SOS twice. */
    private void beginCountdown(String startedBy) {
        if (Live.isAlertRunning()) return;
        if (store.sosStartedAt() != 0) {
            long bootedAt = System.currentTimeMillis() - SystemClock.elapsedRealtime();
            if (store.sosStartedAt() >= bootedAt) {
                restore();
                return;
            }
            // A phone restart ended that SOS long ago. This is a new emergency and must text everyone again.
            store.setSosStartedAt(0);
        }
        Live.resetAlert();
        source = startedBy == null ? SOURCE_BUTTON : startedBy;
        early = null;
        int seconds = SOURCE_VOLUME.equals(source) ? store.volumeCountdownSeconds() : store.countdownSeconds();
        if (seconds == 0) {
            fire(null);
            return;
        }
        Live.phase = Live.Phase.COUNTDOWN;
        Live.countdownEndsAt = SystemClock.elapsedRealtime() + seconds * 1000L;
        // Look for a position during the countdown, so cancelling time is not lost time.
        int search = ++searchId;
        Locator.locate(this, seconds * 1000L + LOCATION_WAIT_MS, fix -> {
            if (search == searchId) early = fix;
        });
        // A long first buzz confirms the trigger to someone who cannot look at the phone.
        vibrate(400);
        for (int i = 1; i < seconds; i++) postAlert(() -> vibrate(120), i * 1000L);
        postAlert(() -> fire(null), seconds * 1000L);
    }

    private void cancelCountdown() {
        if (Live.phase != Live.Phase.COUNTDOWN) return;
        handler.removeCallbacksAndMessages(alertTimers);
        searchId++;
        store.addHistory(source, true, 0);
        Live.resetAlert();
    }

    /** @param missedNote the plan of a missed check-in, or null for an SOS raised by the user */
    private void fire(String missedNote) {
        handler.removeCallbacksAndMessages(alertTimers);
        if (Live.phase == Live.Phase.ENDED) Live.resetAlert();
        if (missedNote != null) source = SOURCE_CHECK_IN;
        long counted = Live.phase == Live.Phase.COUNTDOWN
                ? SystemClock.elapsedRealtime() - Live.countdownEndsAt + countdownLength() : 0;
        Live.phase = Live.Phase.LOCATING;
        store.setSosStartedAt(System.currentTimeMillis());
        vibrate(700);
        if (store.sirenWithSos()) SirenPlayer.start(this);
        refresh();
        if (Fix.isFresh(early, System.currentTimeMillis())) {
            withLocation(missedNote, early);
            return;
        }
        // The countdown was already spent searching, so it counts towards the wait.
        Locator.locate(this, Math.max(MIN_LOCATION_WAIT_MS, LOCATION_WAIT_MS - counted),
                fix -> withLocation(missedNote, fix));
    }

    private long countdownLength() {
        return 1000L * (SOURCE_VOLUME.equals(source) ? store.volumeCountdownSeconds() : store.countdownSeconds());
    }

    private void withLocation(String missedNote, Fix fix) {
        if (Live.phase != Live.Phase.LOCATING) return;
        List<Contact> contacts = store.contacts();
        if (contacts.isEmpty()) {
            AccountSync.fetchForAlert(this, LOCATION_WAIT_MS, cloud -> sendAlert(missedNote, fix, cloud));
        } else {
            sendAlert(missedNote, fix, contacts);
        }
    }

    private void sendAlert(String missedNote, Fix fix, List<Contact> contacts) {
        if (Live.phase != Live.Phase.LOCATING) return;
        long now = System.currentTimeMillis();
        Live.phase = Live.Phase.ACTIVE;
        Live.problem = Live.Problem.NONE;
        Live.fix = fix;
        Function<Contact, String> text = person -> AlertMessages.sos(person.getName(), store.name(), missedNote, fix,
                now, store.medicalForAlert(), store.sosCondition(), store.sosMessage());
        Live.alertText = text.apply(new Contact(""));
        store.setSosSent();
        if (!retrying) store.addHistory(source, false, contacts.size());
        retrying = false;
        if (contacts.isEmpty()) {
            Live.problem = Live.Problem.NO_CONTACTS;
        } else if (!canSendSms(this)) {
            Live.problem = Live.Problem.NO_SMS_PERMISSION;
        } else {
            Live.alert = SmsSender.send(this, contacts, text, true);
            if (!isUseful(fix)) findLateLocation(LATE_LOCATION_TRIES);
            scheduleAlertUpdate();
        }
        refresh();
    }

    /** The alert went out without a current, usable position: keep looking and follow up as soon as there is one. */
    private void findLateLocation(int triesLeft) {
        Locator.locate(this, LATE_LOCATION_WAIT_MS, fix -> {
            if (Live.phase != Live.Phase.ACTIVE || Live.updatesSent > 0) return;
            if (isUseful(fix)) {
                sendAlertUpdate(fix);
            } else if (triesLeft > 1) {
                postAlert(() -> findLateLocation(triesLeft - 1), LATE_LOCATION_PAUSE_MS);
            }
        });
    }

    /** Current, and close enough to find someone. With only approximate location allowed it cannot get any closer. */
    private boolean isUseful(Fix fix) {
        return Fix.isFresh(fix, System.currentTimeMillis())
                && (fix.isWithin(USEFUL_METERS) || !Locator.hasPrecisePermission(this));
    }

    private void retryAlert() {
        if (Live.phase != Live.Phase.ACTIVE || Live.problem == Live.Problem.NONE) return;
        Live.phase = Live.Phase.LOCATING;
        retrying = true;
        Locator.locate(this, LOCATION_WAIT_MS, fix -> sendAlert(null, fix, store.contacts()));
    }

    private void scheduleAlertUpdate() {
        updatesScheduled = true;
        int minutes = store.sosUpdateMinutes();
        if (minutes == 0) return;
        if (Live.updatesSent >= MAX_UPDATES) {
            Live.updatesFinished = true;
            Live.changed();
            return;
        }
        postAlert(() -> {
            Locator.locate(this, LOCATION_WAIT_MS * 2, this::sendAlertUpdate);
            scheduleAlertUpdate();
        }, minutes * 60_000L);
    }

    private void sendAlertUpdate(Fix fix) {
        long now = System.currentTimeMillis();
        // An old position would mislead; skip this round and try again at the next one.
        if (Live.phase != Live.Phase.ACTIVE || !Fix.isFresh(fix, now) || !canSendSms(this)) return;
        List<Contact> contacts = alertContacts();
        if (contacts.isEmpty()) return;
        Live.fix = fix;
        Live.updatesSent++;
        SmsSender.send(this, contacts, AlertMessages.sosUpdate(store.name(), fix, now), false);
        Live.changed();
    }

    private void tellSituation(Situation situation) {
        if (Live.phase != Live.Phase.ACTIVE || situation == Live.situation || !canSendSms(this)) return;
        List<Contact> contacts = alertContacts();
        if (contacts.isEmpty()) return;
        if (Live.situationDispatch != null) Live.situationDispatch.retry = false;
        Live.situation = situation;
        // The newest known position: waiting for a better one would hold up the message.
        Live.situationDispatch = SmsSender.send(this, contacts,
                AlertMessages.situation(store.name(), situation, Live.fix, System.currentTimeMillis()), true);
    }

    private List<Contact> alertContacts() {
        List<Contact> contacts = store.contacts();
        if (contacts.isEmpty() && Live.alert != null) {
            for (Dispatch.Recipient r : Live.alert.recipients) contacts.add(r.contact);
        }
        return contacts;
    }

    private void recordResult() {
        if (Live.phase == Live.Phase.ACTIVE && Live.alert != null) {
            store.updateLatestHistory(Live.alert.reachedNetwork(), Live.alert.recipients.size());
        }
    }

    private void endAlert() {
        if (Live.phase == Live.Phase.COUNTDOWN) {
            cancelCountdown();
            return;
        }
        if (!Live.isAlertRunning()) return;
        handler.removeCallbacksAndMessages(alertTimers);
        store.setSosStartedAt(0);
        SirenPlayer.stop(this);
        // After a restart the send results are unknown, so assume the alert went out.
        boolean allFailed = Live.alert != null
                && Live.alert.count(Dispatch.Status.FAILED) == Live.alert.recipients.size();
        boolean mayHaveSent = Live.phase == Live.Phase.ACTIVE && Live.problem == Live.Problem.NONE && !allFailed;
        recordResult();
        Live.stopSending();
        if (mayHaveSent && canSendSms(this) && !store.contacts().isEmpty()) {
            Live.allClear = SmsSender.send(this, store.contacts(), AlertMessages.safe(store.name()), true);
        }
        Live.phase = Live.Phase.ENDED;
    }

    // Check-in timer and location share

    private final Runnable sessionDue = this::onSessionDue;

    private void beginSession() {
        SafetySession session = store.session();
        if (session == null) return;
        Live.sessionDispatch = null;
        Live.sessionFix = null;
        scheduleSession();
        if (!session.contactsInformed || !canSendSms(this)) return;
        Locator.locate(this, LOCATION_WAIT_MS, fix -> {
            SafetySession current = store.session();
            if (current == null || current.startedAt != session.startedAt) return;
            long now = System.currentTimeMillis();
            Live.sessionFix = fix;
            Live.sessionDispatch = SmsSender.send(this, store.contacts(), session.type == SafetySession.SHARE
                    ? AlertMessages.shareStarted(store.name(), fix, now, session.endsAt)
                    : AlertMessages.checkInStarted(store.name(), session.note, fix, now, session.endsAt), true);
        });
    }

    private void scheduleSession() {
        handler.removeCallbacksAndMessages(sessionTimers);
        handler.removeCallbacks(sessionDue);
        SafetySession session = store.session();
        sessionScheduled = session != null;
        if (session == null) return;
        handler.postDelayed(sessionDue, Math.max(0, session.endsAt - System.currentTimeMillis()));
        scheduleSessionUpdate(session);
        SessionReceiver.arm(this, session);
    }

    private void scheduleSessionUpdate(SafetySession session) {
        if (session.intervalMinutes == 0) return;
        postSession(() -> {
            Locator.locate(this, LOCATION_WAIT_MS * 2, fix -> {
                long now = System.currentTimeMillis();
                if (store.session() == null || !Fix.isFresh(fix, now) || !canSendSms(this)) return;
                Live.sessionFix = fix;
                Live.sessionDispatch = SmsSender.send(this, store.contacts(),
                        AlertMessages.sessionUpdate(store.name(), fix, now), false);
            });
            scheduleSessionUpdate(session);
        }, session.intervalMinutes * 60_000L);
    }

    private void onSessionDue() {
        SafetySession session = store.session();
        if (session == null) return;
        if (session.type == SafetySession.SHARE) {
            finishSession();
            refresh();
            return;
        }
        long now = System.currentTimeMillis();
        if (session.isOverdue(now)) {
            clearSession();
            if (!Live.isAlertRunning() || Live.phase == Live.Phase.COUNTDOWN) fire(session.note);
            refresh();
            return;
        }
        Notifications.askIfSafe(this);
        handler.postDelayed(sessionDue, session.endsAt + SafetySession.GRACE_MS - now);
        Live.changed();
    }

    private void extend() {
        SafetySession session = store.session();
        if (session == null) return;
        Notifications.clearPrompt(this);
        session.endsAt = Math.max(session.endsAt, System.currentTimeMillis()) + EXTEND_MS;
        store.saveSession(session);
        scheduleSession();
        if (session.type == SafetySession.CHECK_IN && session.contactsInformed && canSendSms(this)) {
            Live.sessionDispatch = SmsSender.send(this, store.contacts(),
                    AlertMessages.extended(store.name(), session.endsAt), true);
        }
    }

    /** The user checked in or stopped sharing, or a share reached its end. */
    private void finishSession() {
        SafetySession session = store.session();
        if (session == null) return;
        clearSession();
        if (session.contactsInformed && canSendSms(this)) {
            Live.sessionDispatch = SmsSender.send(this, store.contacts(), session.type == SafetySession.SHARE
                    ? AlertMessages.shareEnded(store.name()) : AlertMessages.checkedIn(store.name()), true);
        }
    }

    private void clearSession() {
        store.saveSession(null);
        handler.removeCallbacksAndMessages(sessionTimers);
        handler.removeCallbacks(sessionDue);
        SessionReceiver.disarm(this);
        Notifications.clearPrompt(this);
    }

    // Helpers

    private void postAlert(Runnable task, long delayMs) {
        handler.postAtTime(task, alertTimers, SystemClock.uptimeMillis() + delayMs);
    }

    private void postSession(Runnable task, long delayMs) {
        handler.postAtTime(task, sessionTimers, SystemClock.uptimeMillis() + delayMs);
    }

    private void vibrate(long ms) {
        Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null) vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    public static boolean canSendSms(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED;
    }
}
