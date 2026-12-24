package com.example.girlssafety.sos;

import android.Manifest;
import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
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
import com.example.girlssafety.R;
import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.LiveShare;
import com.example.girlssafety.data.Locator;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.tools.SirenPlayer;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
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
    static final String ACTION_SESSION_CANCEL = "session_cancel";
    /** "I'm OK" on the way, which is not the same as having arrived. */
    static final String ACTION_SESSION_OK = "session_ok";
    static final String ACTION_SESSION_PAUSE = "session_pause";
    static final String ACTION_RESUME = "resume";

    private static final String ACTION_SITUATION = "situation";
    private static final String EXTRA_VALUE = "value";

    /** How an SOS was started. Stored in the history. */
    public static final String SOURCE_BUTTON = "button";
    public static final String SOURCE_VOLUME = "volume";
    public static final String SOURCE_VOICE = "voice";
    public static final String SOURCE_WIDGET = "widget";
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
    /** A live map ends by itself after this, even if nobody ends the SOS. */
    private static final long ALERT_MAP_MS = 8 * 60 * 60_000L;
    /** A check-in map must outlast the timer, the grace period and the start of the SOS that follows. */
    private static final long CHECK_IN_MAP_EXTRA_MS = 60_000L;
    /** The user is reminded once more this long before anyone is told. */
    private static final long LAST_REMINDER_MS = 60_000L;
    private static final long MAP_START_WAIT_MS = 8_000;
    private static final int FALLBACK_INTERVAL_MINUTES = 15;
    private static final long WAKE_LOCK_MS = 13 * 60 * 60_000L;

    /** Speech is misheard more easily than a button is pressed by mistake, so there is always time to cancel. */
    private static final int MIN_VOICE_COUNTDOWN_SECONDS = 5;
    /** The same for a widget, which is easily touched while swiping between home screens. */
    private static final int MIN_WIDGET_COUNTDOWN_SECONDS = 3;
    /** The first text about a timer or journey goes out before one about the battery. */
    private static final long BATTERY_WAIT_MS = 30_000L;

    private static boolean running;
    /** The running service, for calls from this process that Android would refuse as a new start. */
    private static GuardService current;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Object alertTimers = new Object();
    private final Object sessionTimers = new Object();
    private SafetyStore store;
    private PowerManager.WakeLock wakeLock;
    private boolean updatesScheduled;
    private boolean sessionScheduled;
    private boolean tellingMissed;
    /** Whether Android lets the service use the microphone while no screen is open. */
    private boolean microphone;
    private boolean shownListening;
    private BroadcastReceiver battery;
    private String source = SOURCE_BUTTON;
    /** Position found while the countdown was running, so the alert need not wait for one. */
    private Fix early;
    private int searchId;
    private boolean retrying;
    /** Stops the stream of positions for live maps; null while there is none. */
    private Runnable stopFollowing;
    private long followInterval;
    private final Runnable recordResult = this::recordResult;
    private final Runnable showListening = this::showListening;

    // Entry points

    /** @return false when Android refused to start the service from the background */
    public static boolean trigger(Context context, String source) {
        return start(context, ACTION_TRIGGER, source);
    }

    /** Works with the screen off too, where Android would refuse to start a service. */
    static void triggerByVoice(Context context) {
        if (current == null) {
            trigger(context, SOURCE_VOICE);
            return;
        }
        current.beginCountdown(SOURCE_VOICE);
        current.refresh();
    }

    /** Applies a new battery setting to what is running now. */
    public static void updateBattery() {
        if (current == null) return;
        current.watchBattery(null);
        current.watchBattery(current.store.session());
    }

    static boolean hasMicrophone() {
        return current != null && current.microphone && current.store.session() != null
                && current.store.session().isTimed();
    }

    /** Asks for the microphone after voice SOS was turned on or the app was opened during a timer. */
    public static void updateMicrophone() {
        if (current != null && !current.microphone && VoiceListener.isWantedFor(current, current.store.session())) {
            current.goForeground();
        }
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

    public static void cancelSession(Context context) {
        start(context, ACTION_SESSION_CANCEL);
    }

    public static void answerCheck(Context context) {
        start(context, ACTION_SESSION_OK);
    }

    /** Pauses a check-in timer, or continues a paused one. */
    public static void pauseSession(Context context) {
        start(context, ACTION_SESSION_PAUSE);
    }

    /** Stops everything without texting anyone. Used when the user erases the app's data. */
    public static void abandon(Context context) {
        SirenPlayer.stop(context);
        LiveShare.close(context, LiveShare.ALERT);
        LiveShare.close(context, LiveShare.SESSION);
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
        if (askFirst && session != null && session.isTimed()
                && session.isOverdue(System.currentTimeMillis())) {
            // The user just opened the app, so ask before alerting anyone.
            session.askAgainAt(System.currentTimeMillis());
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
        current = this;
        store = new SafetyStore(this);
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GirlsSafety:Guard");
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire(WAKE_LOCK_MS);
        Live.listen(recordResult);
        Live.listen(showListening);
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
                finishSession(false);
                break;
            case ACTION_SESSION_CANCEL:
                finishSession(true);
                break;
            case ACTION_SESSION_OK:
                answerCheck();
                break;
            case ACTION_SESSION_PAUSE:
                pause();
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
        current = null;
        Live.unlisten(recordResult);
        Live.unlisten(showListening);
        watchBattery(null);
        VoiceListener.update(this);
        handler.removeCallbacksAndMessages(null);
        if (stopFollowing != null) stopFollowing.run();
        if (Live.alertMap != null) Live.alertMap.release();
        if (Live.sessionMap != null) Live.sessionMap.release();
        Live.alertMap = null;
        Live.sessionMap = null;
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
        // Android allows the microphone only to an app that is open, or that already has it.
        microphone = canLocate && VoiceListener.isWantedFor(this, store.session())
                && (microphone || VoiceListener.isAppOpen()) && goForegroundWithMicrophone(notification);
        if (microphone) return;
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

    /** Kept apart from the usual start: losing the microphone must never cost the alert its location. */
    private boolean goForegroundWithMicrophone(Notification notification) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false;
        try {
            ServiceCompat.startForeground(this, Notifications.ONGOING_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION | ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            return true;
        } catch (IllegalStateException | SecurityException e) {
            Log.w(TAG, "Microphone service type refused: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /** The notification says so whenever the app is listening. */
    private void showListening() {
        boolean listening = VoiceListener.state() == VoiceListener.State.LISTENING;
        // The recognition starts over every few seconds; only a real change is worth an update.
        if (listening == shownListening || VoiceListener.state() == VoiceListener.State.WAITING) return;
        shownListening = listening;
        if (Live.isAlertRunning() || store.session() == null) return;
        getSystemService(android.app.NotificationManager.class)
                .notify(Notifications.ONGOING_ID, Notifications.ongoing(this, store.session()));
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
        restoreMaps();
        SafetySession session = store.session();
        if (session != null && session.missedAt != 0 && !session.missedTold) tellNotConfirmed();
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
            LiveShare.close(this, LiveShare.ALERT);
        }
        Live.resetAlert();
        source = startedBy == null ? SOURCE_BUTTON : startedBy;
        early = null;
        int seconds = countdownSeconds(store, source);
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
        if (store.liveMapWithSos()) openAlertMap(store.contacts());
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
        return 1000L * countdownSeconds(store, source);
    }

    static int countdownSeconds(SafetyStore store, String source) {
        if (SOURCE_VOICE.equals(source)) return Math.max(MIN_VOICE_COUNTDOWN_SECONDS, store.countdownSeconds());
        if (SOURCE_WIDGET.equals(source)) return Math.max(MIN_WIDGET_COUNTDOWN_SECONDS, store.countdownSeconds());
        return SOURCE_VOLUME.equals(source) ? store.volumeCountdownSeconds() : store.countdownSeconds();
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
        if (store.liveMapWithSos()) openAlertMap(contacts);
        LiveShare map = Live.alertMap;
        if (map != null && fix != null) map.offer(fix, now);
        Function<Contact, String> text = person -> AlertMessages.withMap(AlertMessages.sos(person.getName(), store.name(), missedNote, fix,
                now, store.medicalForAlert(person), store.sosCondition(), store.sosMessage()),
                map == null ? null : map.link(person.getPhoneNumber().isEmpty() ? null : person));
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
            store.updateLatestHistory(Live.alert.reachedNetwork(), Live.alert.recipients.size(), Live.seen.size());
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
        closeAlertMap();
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
        Live.sessionMapFailed = false;
        scheduleSession();
        if (!session.contactsInformed || !canSendSms(this)) return;
        Locator.locate(this, LOCATION_WAIT_MS, fix -> {
            SafetySession current = store.session();
            if (current == null || current.startedAt != session.startedAt) return;
            long now = System.currentTimeMillis();
            Live.sessionFix = fix;
            String text = session.type == SafetySession.SHARE
                    ? AlertMessages.shareStarted(store.name(), fix, now, session.endsAt)
                    : session.type == SafetySession.JOURNEY
                    ? AlertMessages.journeyStarted(store.name(), session, fix, now, session.endsAt + session.graceMs)
                    : AlertMessages.checkInStarted(store.name(), session.note, fix, now,
                            session.endsAt + session.graceMs);
            if (!session.liveMap) {
                Live.sessionDispatch = SmsSender.send(this, session.chosenFrom(store.contacts()), text, true);
                return;
            }
            openSessionMap(session, fix, map -> Live.sessionDispatch = SmsSender.send(this,
                    session.chosenFrom(store.contacts()),
                    person -> AlertMessages.withMap(text, map == null ? null : map.link(person)), true));
        });
    }

    /** The link is only sent once the map works. This is no emergency, so a few seconds of waiting are fine. */
    private void openSessionMap(SafetySession session, Fix fix, Consumer<LiveShare> ready) {
        LiveShare map = LiveShare.begin(this, LiveShare.SESSION, mapEnd(session),
                session.chosenFrom(store.contacts()), null);
        Live.sessionMap = map;
        boolean[] answered = {false};
        Consumer<Boolean> once = ok -> {
            if (answered[0] || Live.sessionMap != map) return;
            answered[0] = true;
            if (ok) {
                follow();
            } else {
                closeSessionMap();
                Live.sessionMapFailed = true;
                SafetySession current = store.session();
                current.liveMap = false;
                if (current.intervalMinutes == 0) current.intervalMinutes = FALLBACK_INTERVAL_MINUTES;
                store.saveSession(current);
                scheduleSession();
            }
            ready.accept(ok ? map : null);
            Live.changed();
        };
        handler.postDelayed(() -> once.accept(false), MAP_START_WAIT_MS);
        map.start(fix, once);
    }

    private static long mapEnd(SafetySession session) {
        if (session.missedAt != 0) return session.dueAt();
        return session.endsAt + (session.isTimed() ? session.graceMs + CHECK_IN_MAP_EXTRA_MS : 0);
    }

    private void scheduleSession() {
        handler.removeCallbacksAndMessages(sessionTimers);
        SafetySession session = store.session();
        sessionScheduled = session != null;
        if (session == null) return;
        scheduleDue(session);
        scheduleSessionUpdate(session);
        watchBattery(session);
    }

    // Low battery

    /** Android reports changes by itself, so nothing is polled. Registered only if somebody would be told. */
    private void watchBattery(SafetySession session) {
        boolean wanted = session != null && session.contactsInformed && !session.batteryTold
                && store.batteryTextPercent() > 0;
        if (!wanted && battery != null) {
            unregisterReceiver(battery);
            battery = null;
        } else if (wanted && battery == null) {
            battery = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent state) {
                    onBattery(state);
                }
            };
            // Only Android itself can send this broadcast.
            registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        }
    }

    private void onBattery(Intent state) {
        SafetySession session = store.session();
        int level = state.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = state.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (battery == null || session == null || session.batteryTold || level < 0 || scale <= 0) return;
        int percent = level * 100 / scale;
        if (percent > store.batteryTextPercent() || state.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                || !canSendSms(this)) return;
        long wait = session.startedAt + BATTERY_WAIT_MS - System.currentTimeMillis();
        if (wait > 0) {
            postSession(() -> onBattery(state), wait);
            return;
        }
        session.batteryTold = true;
        store.saveSession(session);
        watchBattery(null);
        Locator.locate(this, LOCATION_WAIT_MS, found -> {
            SafetySession now = store.session();
            if (now == null || now.startedAt != session.startedAt) return;
            long time = System.currentTimeMillis();
            Live.sessionDispatch = SmsSender.send(this, now.missedAt != 0 ? followers(now)
                            : now.chosenFrom(store.contacts()), AlertMessages.lowBattery(store.name(), percent,
                            Fix.better(found, Live.sessionFix, time), time), true);
            Live.changed();
        });
    }

    /** Leaves the location texts alone: answering often must not keep pushing them back. */
    private void scheduleDue(SafetySession session) {
        handler.removeCallbacks(sessionDue);
        handler.postDelayed(sessionDue, Math.max(0, session.dueAt() - System.currentTimeMillis()));
        SessionReceiver.arm(this, session);
        // Extensions can outlast the first lock.
        wakeLock.acquire(WAKE_LOCK_MS);
    }

    private void scheduleSessionUpdate(SafetySession session) {
        if (session.intervalMinutes == 0) return;
        postSession(() -> {
            Locator.locate(this, LOCATION_WAIT_MS * 2, fix -> {
                long now = System.currentTimeMillis();
                if (store.session() == null || !Fix.isFresh(fix, now) || !canSendSms(this)) return;
                Live.sessionFix = fix;
                Live.sessionDispatch = SmsSender.send(this, session.missedAt != 0 ? followers(session)
                                : session.chosenFrom(store.contacts()),
                        AlertMessages.sessionUpdate(store.name(), fix, now), false);
            });
            scheduleSessionUpdate(session);
        }, session.intervalMinutes * 60_000L);
    }

    private void onSessionDue() {
        SafetySession session = store.session();
        if (session == null) return;
        if (session.type == SafetySession.SHARE) {
            finishSession(false);
            refresh();
            return;
        }
        long now = System.currentTimeMillis();
        if (session.missedAt != 0) {
            if (session.isDue(now)) stopFollowingMissed(session);
            else scheduleDue(session);
            refresh();
            return;
        }
        boolean noSosYet = !Live.isAlertRunning() || Live.phase == Live.Phase.COUNTDOWN;
        if (session.isOverdue(now) && !session.sosIfMissed && noSosYet) {
            session.missedAt = now;
            session.pausedUntil = 0;
            // They get to know how it ended, and where the user is until then.
            session.contactsInformed = true;
            if (session.intervalMinutes != 0 || !session.liveMap) {
                session.intervalMinutes = Math.max(session.intervalMinutes, FALLBACK_INTERVAL_MINUTES);
            }
            store.saveSession(session);
            scheduleSession();
            if (Live.sessionMap != null) Live.sessionMap.setEnd(mapEnd(session));
            tellNotConfirmed();
            refresh();
            return;
        }
        if (session.isOverdue(now)) {
            clearSession();
            if (noSosYet) {
                fire(session.plan());
                // They were following a map until now; losing it at this moment would be the worst time.
                if (session.liveMap) openAlertMap(store.contacts());
            }
            refresh();
            return;
        }
        Notifications.askIfSafe(this, session);
        long left = session.dueAt() + session.graceMs - now;
        handler.postDelayed(sessionDue, left > LAST_REMINDER_MS * 3 / 2 ? left - LAST_REMINDER_MS : left);
        Live.changed();
    }

    /** Nobody answered. That is all the contacts are told: it is not treated as an emergency. */
    private void tellNotConfirmed() {
        if (tellingMissed) return;
        if (!canSendSms(this)) {
            Notifications.inform(this, R.string.not_confirmed_title, R.string.missed_failed_text);
            return;
        }
        tellingMissed = true;
        Notifications.inform(this, R.string.not_confirmed_title, R.string.not_confirmed_text);
        Locator.locate(this, LOCATION_WAIT_MS, found -> {
            tellingMissed = false;
            SafetySession session = store.session();
            // Answered at the last second, or replaced by an SOS.
            if (session == null || session.missedAt == 0 || session.missedTold) return;
            long now = System.currentTimeMillis();
            Fix fix = Fix.better(found, Live.sessionFix, now);
            LiveShare map = Live.sessionMap;
            session.missedTold = true;
            store.saveSession(session);
            Live.sessionFix = fix;
            Live.sessionDispatch = SmsSender.send(this, followers(session), person -> AlertMessages.withMap(
                    AlertMessages.notConfirmed(person.getName(), store.name(), session, fix, now),
                    map == null ? null : map.link(person)), true);
            Live.changed();
        });
    }

    /** The chosen people, or everyone if none of them is a contact any more: somebody has to hear about it. */
    private List<Contact> followers(SafetySession session) {
        List<Contact> chosen = session.chosenFrom(store.contacts());
        return chosen.isEmpty() ? store.contacts() : chosen;
    }

    private void stopFollowingMissed(SafetySession session) {
        clearSession();
        if (canSendSms(this)) {
            Live.sessionDispatch = SmsSender.send(this, followers(session),
                    AlertMessages.stillNotConfirmed(store.name(), session), true);
        }
    }

    private void answerCheck() {
        SafetySession session = store.session();
        long now = System.currentTimeMillis();
        // At the end only "I have arrived" or more time makes sense.
        if (session == null || !session.isTimed() || now >= session.endsAt) return;
        boolean told = session.missedAt != 0 && session.missedTold;
        session.missedAt = 0;
        session.missedTold = false;
        session.planCheck(now);
        saveAnswered(session);
        if (told && canSendSms(this)) {
            Live.sessionDispatch = SmsSender.send(this, followers(session),
                    AlertMessages.answered(store.name(), session), true);
        }
    }

    private void saveAnswered(SafetySession session) {
        Notifications.clearPrompt(this);
        store.saveSession(session);
        scheduleDue(session);
        if (Live.sessionMap != null) Live.sessionMap.setEnd(mapEnd(session));
    }

    private void pause() {
        SafetySession session = store.session();
        long now = System.currentTimeMillis();
        if (session == null || session.type != SafetySession.CHECK_IN || session.missedAt != 0
                || session.isDue(now)) return;
        if (session.isPaused(now)) session.unpause(now);
        else session.pause(now);
        saveAnswered(session);
        if (session.contactsInformed && canSendSms(this)) {
            Live.sessionDispatch = SmsSender.send(this, session.chosenFrom(store.contacts()),
                    AlertMessages.newTime(store.name(), session.endsAt), true);
        }
    }

    private void extend() {
        SafetySession session = store.session();
        if (session == null) return;
        long now = System.currentTimeMillis();
        session.endsAt = Math.max(session.endsAt, now) + EXTEND_MS;
        session.missedAt = 0;
        session.missedTold = false;
        session.planCheck(now);
        saveAnswered(session);
        if (session.isTimed() && session.contactsInformed && canSendSms(this)) {
            Live.sessionDispatch = SmsSender.send(this, followers(session),
                    AlertMessages.extended(store.name(), session), true);
        }
    }

    /** The user checked in, arrived, cancelled or stopped sharing, or a share reached its end. */
    private void finishSession(boolean cancelled) {
        SafetySession session = store.session();
        if (session == null) return;
        clearSession();
        if (session.contactsInformed && canSendSms(this)) {
            Live.sessionDispatch = SmsSender.send(this, session.missedAt != 0 ? followers(session)
                            : session.chosenFrom(store.contacts()),
                    session.type == SafetySession.SHARE ? AlertMessages.shareEnded(store.name())
                            : cancelled ? AlertMessages.cancelled(store.name(), session)
                            : AlertMessages.checkedIn(store.name(), session), true);
        }
    }

    private void clearSession() {
        watchBattery(null);
        closeSessionMap();
        store.saveSession(null);
        handler.removeCallbacksAndMessages(sessionTimers);
        handler.removeCallbacks(sessionDue);
        SessionReceiver.disarm(this);
        Notifications.clearPrompt(this);
    }

    // Live maps

    /** Never waits for the internet: the link works as soon as the phone gets through. */
    private void openAlertMap(List<Contact> contacts) {
        if (Live.alertMap != null || contacts.isEmpty() || !LiveShare.isPossible()) return;
        Live.alertMap = LiveShare.begin(this, LiveShare.ALERT, System.currentTimeMillis() + ALERT_MAP_MS, contacts,
                this::onSeen);
        Live.alertMap.start(Live.fix, ok -> Live.changed());
        expireAlertMap();
        follow();
    }

    private void expireAlertMap() {
        postAlert(() -> {
            closeAlertMap();
            Live.changed();
        }, Math.max(0, Live.alertMap.endsAt() - System.currentTimeMillis()));
    }

    private void onSeen(Map<String, Long> seen) {
        // A short buzz can be felt without looking: somebody knows.
        if (seen.size() > Live.seen.size()) vibrate(200);
        Live.seen = seen;
        Live.changed();
    }

    private void restoreMaps() {
        if (Live.phase == Live.Phase.ACTIVE && Live.alertMap == null) {
            Live.alertMap = LiveShare.restore(this, LiveShare.ALERT, this::onSeen);
            if (Live.alertMap != null) expireAlertMap();
        } else if (store.sosStartedAt() == 0) {
            closeAlertMap();
        }
        if (store.session() == null) closeSessionMap();
        else if (Live.sessionMap == null) Live.sessionMap = LiveShare.restore(this, LiveShare.SESSION, null);
        follow();
    }

    private void closeAlertMap() {
        if (Live.alertMap != null) Live.alertMap.close();
        else LiveShare.close(this, LiveShare.ALERT);
        Live.alertMap = null;
        if (Live.sessionMap == null) stopFollowing();
    }

    private void closeSessionMap() {
        if (Live.sessionMap != null) Live.sessionMap.close();
        else LiveShare.close(this, LiveShare.SESSION);
        Live.sessionMap = null;
        if (Live.alertMap == null) stopFollowing();
    }

    /** One stream of positions feeds both maps. */
    private void follow() {
        if (stopFollowing != null || Live.alertMap == null && Live.sessionMap == null) return;
        stopFollowing = Locator.follow(this, followInterval = LiveShare.FIRST_INTERVAL_MS, this::onMoved);
    }

    private void onMoved(Fix fix) {
        long now = System.currentTimeMillis();
        long interval = Long.MAX_VALUE;
        for (LiveShare map : new LiveShare[]{Live.alertMap, Live.sessionMap}) {
            if (map != null) interval = Math.min(interval, map.offer(fix, now));
        }
        if (interval == Long.MAX_VALUE || interval == followInterval) return;
        stopFollowing();
        stopFollowing = Locator.follow(this, followInterval = interval, this::onMoved);
    }

    private void stopFollowing() {
        if (stopFollowing != null) stopFollowing.run();
        stopFollowing = null;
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
