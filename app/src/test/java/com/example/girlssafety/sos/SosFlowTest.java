package com.example.girlssafety.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;

import com.example.girlssafety.Contact;
import com.example.girlssafety.FakeFirebase;
import com.example.girlssafety.SafetyAccessibilityService;
import com.example.girlssafety.data.LiveShare;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.shadows.ShadowBroadcastPendingResult;
import org.robolectric.shadows.ShadowSubscriptionManager;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Drives the real service and SOS screen. Texts go to Robolectric's stand-in for the phone. */
@RunWith(RobolectricTestRunner.class)
public class SosFlowTest {
    private Application app;
    private SafetyStore store;
    private ServiceController<GuardService> service;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        FakeFirebase.start(app);
        store = new SafetyStore(app);
        store.clearAll();
        store.saveProfile("Priya", "", "", false);
        store.saveContacts(Arrays.asList(new Contact("Maa", "9876543210"), new Contact("Asha", "9876543211")));
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION);
        ShadowSubscriptionManager.setDefaultSmsSubscriptionId(1);
        Live.resetAlert();
        Live.sessionDispatch = null;
        Live.alertMap = null;
        Live.sessionMap = null;
    }

    @After
    public void tearDown() {
        if (service != null) service.destroy();
        Live.resetAlert();
    }

    private static String text(int person) {
        return Live.alert.recipients.get(person).text;
    }

    private void send(String action) {
        send(new Intent(app, GuardService.class).setAction(action));
    }

    private void send(Intent intent) {
        if (service == null || !GuardService.isRunning()) {
            service = Robolectric.buildService(GuardService.class, intent).create();
        }
        service.get().onStartCommand(intent, 0, 1);
    }

    private static void pass(long seconds) {
        shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS);
    }

    private void gps(double latitude, double longitude) {
        gps(latitude, longitude, 12);
    }

    private void gps(double latitude, double longitude, float accuracy) {
        LocationManager manager = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true);
        Location location = new Location(LocationManager.GPS_PROVIDER);
        location.setLatitude(latitude);
        location.setLongitude(longitude);
        location.setAccuracy(accuracy);
        location.setTime(System.currentTimeMillis());
        location.setElapsedRealtimeNanos(android.os.SystemClock.elapsedRealtimeNanos());
        shadowOf(manager).simulateLocation(location);
    }

    private SafetySession session(int type, long minutes) {
        SafetySession session = new SafetySession();
        session.type = type;
        session.note = "Cab home";
        session.startedAt = System.currentTimeMillis();
        session.endsAt = session.startedAt + minutes * 60_000L;
        store.saveSession(session);
        return session;
    }

    /** Presses the real key handler of the accessibility service, as Android does when another app is open. */
    private void pressVolumeUp(ServiceController<SafetyAccessibilityService> keys, int times, long gapMs)
            throws Exception {
        Method handler = SafetyAccessibilityService.class.getDeclaredMethod("onKeyEvent", KeyEvent.class);
        handler.setAccessible(true);
        for (int i = 0; i < times; i++) {
            long now = SystemClock.uptimeMillis();
            for (int action : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
                KeyEvent event = new KeyEvent(now, now, action, KeyEvent.KEYCODE_VOLUME_UP, 0);
                assertEquals("volume must keep working", false, handler.invoke(keys.get(), event));
            }
            shadowOf(Looper.getMainLooper()).idleFor(gapMs, TimeUnit.MILLISECONDS);
        }
    }

    private Intent nextServiceStart() {
        return shadowOf(app).getNextStartedService();
    }

    @Test
    public void fiveVolumePressesFromAnotherAppTextEveryone() throws Exception {
        gps(12.97160, 77.59460);
        store.setSosMessage("Check the hostel");
        ServiceController<SafetyAccessibilityService> keys =
                Robolectric.buildService(SafetyAccessibilityService.class).create();
        pressVolumeUp(keys, 4, 1500);
        assertNull(nextServiceStart());
        pressVolumeUp(keys, 1, 0);
        Intent trigger = nextServiceStart();
        assertNotNull(trigger);
        assertEquals(SosActivity.class.getName(), shadowOf(app).getNextStartedActivity().getComponent().getClassName());
        send(trigger);
        gps(12.97160, 77.59460);
        pass(2);
        assertEquals(Live.Phase.COUNTDOWN, Live.phase);
        // The position was found during the countdown, so the text leaves as soon as it ends.
        pass(1);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertEquals(2, Live.alert.recipients.size());
        assertTrue(text(0), text(0).contains("Check the hostel"));
        assertTrue(text(0), text(0).contains("https://maps.google.com/?q=12.97160,77.59460"));

        // Someone in panic keeps pressing.
        Dispatch first = Live.alert;
        pressVolumeUp(keys, 8, 200);
        for (Intent i = nextServiceStart(); i != null; i = nextServiceStart()) send(i);
        pass(20);
        assertSame("no second SOS", first, Live.alert);
        assertEquals(1, store.history().size());
        assertEquals(GuardService.SOURCE_VOLUME, store.history().get(0).source);
    }

    @Test
    public void volumeSosCanBeSetToSendAtOnce() {
        store.setVolumeCountdownSeconds(0);
        gps(12.97160, 77.59460);
        send(new Intent(app, GuardService.class).setAction(GuardService.ACTION_TRIGGER)
                .putExtra("value", GuardService.SOURCE_VOLUME));
        assertEquals(Live.Phase.LOCATING, Live.phase);
        gps(12.97160, 77.59460);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
    }

    @Test
    public void noLocationNeverDelaysTheTextBeyondEightSeconds() {
        send(new Intent(app, GuardService.class).setAction(GuardService.ACTION_TRIGGER)
                .putExtra("value", GuardService.SOURCE_VOLUME));
        pass(3);
        pass(6);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
    }

    @Test
    public void everySavedNumberIsTextedOnce() {
        List<Contact> many = new ArrayList<>();
        for (int i = 0; i < 25; i++) many.add(new Contact("P" + i, "98765400" + (10 + i)));
        many.add(new Contact("Same as P0", "+91 98765 40010"));
        store.saveContacts(many);
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        pass(130);
        assertEquals(25, Live.alert.recipients.size());
        for (Dispatch.Recipient r : Live.alert.recipients) assertEquals(1, r.attempt);
        assertEquals(0, Live.alert.count(Dispatch.Status.FAILED));
    }

    @Test
    public void situationIsSentOnce() {
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        Intent tell = new Intent(app, GuardService.class).setAction("situation").putExtra("value", "FOLLOWED");
        send(tell);
        Dispatch first = Live.situationDispatch;
        assertTrue(first.recipients.get(0).text, first.recipients.get(0).text.contains("Priya is being followed"));
        assertEquals(2, first.recipients.size());
        send(tell);
        assertSame(first, Live.situationDispatch);
    }

    @Test
    public void anSosFromBeforeAPhoneRestartDoesNotBlockANewOne() {
        store.setSosStartedAt(System.currentTimeMillis() - SystemClock.elapsedRealtime() - 60_000);
        store.setSosSent();
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertNotNull("everyone is texted again", Live.alert);
        assertEquals(2, Live.alert.recipients.size());
    }

    @Test
    public void anSosFromBeforeTheProcessWasKilledIsNotSentTwice() {
        store.setSosStartedAt(System.currentTimeMillis());
        store.setSosSent();
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertNull(Live.alert);
    }

    @Test
    public void nothingIsSentBeforeTheCountdownEnds() {
        send(GuardService.ACTION_TRIGGER);
        pass(4);
        assertEquals(Live.Phase.COUNTDOWN, Live.phase);
        assertNull(Live.alert);
        assertEquals(0, store.sosStartedAt());
    }

    @Test
    public void cancelStopsTheAlertForGood() {
        send(GuardService.ACTION_TRIGGER);
        pass(3);
        send(GuardService.ACTION_CANCEL);
        pass(120);
        assertEquals(Live.Phase.IDLE, Live.phase);
        assertNull(Live.alert);
    }

    @Test
    public void everyContactGetsTheLocation() {
        gps(12.97160, 77.59460);
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertEquals(2, Live.alert.recipients.size());
        assertTrue(text(0), text(0).contains("Priya may need immediate assistance"));
        assertTrue(text(0), text(0).contains("q=12.97160,77.59460"));
        for (Dispatch.Recipient r : Live.alert.recipients) assertEquals(Dispatch.Status.SENDING, r.status);
        // Handed to the phone is not the same as delivered, and must not be shown as such.
        assertEquals(0, Live.alert.reachedNetwork());
    }

    @Test
    public void withoutLocationTheAlertGoesOutAndThePositionFollows() {
        // GPS is on but has no signal.
        LocationManager manager = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true);
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertTrue(text(0), text(0).contains("Location not available"));
        assertEquals(0, Live.updatesSent);
        // The first search ends empty; a position found during a later one must still be sent.
        pass(73);
        gps(28.61390, 77.20900);
        pass(1);
        assertEquals(1, Live.updatesSent);
        assertEquals(28.61390, Live.fix.latitude, 0.00001);
    }

    @Test
    public void grantingSmsPermissionDuringAnAlertSendsIt() {
        shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS);
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertEquals(Live.Problem.NO_SMS_PERMISSION, Live.problem);
        assertNull(Live.alert);

        ActivityController<SosActivity> screen = Robolectric.buildActivity(SosActivity.class).setup();
        while (shadowOf(app).getNextStartedService() != null) { /* ignore earlier starts */ }
        screen.pause().resume();
        assertNull("must not resend while still blocked", shadowOf(app).getNextStartedService());
        screen.pause();
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS);
        screen.resume();
        Intent retry = shadowOf(app).getNextStartedService();
        assertNotNull(retry);
        assertEquals(GuardService.ACTION_RETRY, retry.getAction());
        send(retry.getAction());
        pass(9);
        assertEquals(Live.Problem.NONE, Live.problem);
        assertEquals(2, Live.alert.recipients.size());
        screen.pause().stop().destroy();
    }

    @Test
    public void aRejectedTextIsShownAsFailedAndSentAgain() {
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        Dispatch.Recipient first = Live.alert.recipients.get(0);
        SmsSender.onSent(app, Live.alert.id, 0, 1, false);
        assertEquals(Dispatch.Status.FAILED, first.status);
        pass(16);
        assertEquals(2, first.attempt);
        assertEquals(Dispatch.Status.SENDING, first.status);
        // A late report about the first try must not change the second one.
        SmsSender.onSent(app, Live.alert.id, 0, 1, false);
        assertEquals(Dispatch.Status.SENDING, first.status);
    }

    @Test
    public void endingTheAlertTellsTheContacts() {
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        send(GuardService.ACTION_SAFE);
        assertEquals(Live.Phase.ENDED, Live.phase);
        assertEquals(0, store.sosStartedAt());
        assertTrue(Live.allClear.recipients.get(0).text, Live.allClear.recipients.get(0).text.contains("safe"));
    }

    @Test
    public void missedCheckInAsksFirstThenAlertsWithThePlan() {
        session(SafetySession.CHECK_IN, 1);
        send(GuardService.ACTION_SESSION_START);
        pass(61);
        assertFalse(Live.isAlertRunning());
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        Notification prompt = shadowOf(manager).getNotification(Notifications.PROMPT_ID);
        assertNotNull(prompt);
        // Robolectric's wall clock stands still, so move the deadline instead.
        SafetySession session = store.session();
        session.endsAt -= 121_000;
        store.saveSession(session);
        pass(121);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertTrue(text(0), text(0).contains("did not check in"));
        assertTrue(text(0), text(0).contains("Cab home"));
        assertNull(store.session());
    }

    @Test
    public void checkingInPreventsTheAlert() {
        session(SafetySession.CHECK_IN, 1);
        send(GuardService.ACTION_SESSION_START);
        pass(61);
        send(GuardService.ACTION_SESSION_STOP);
        pass(300);
        assertEquals(Live.Phase.IDLE, Live.phase);
        assertNull(Live.alert);
    }

    private SafetySession journey(long minutes) {
        SafetySession session = session(SafetySession.JOURNEY, minutes);
        session.from = "Office";
        session.to = "Home";
        session.graceMs = 5 * 60_000L;
        session.sosIfMissed = false;
        store.saveSession(session);
        return session;
    }

    /** Robolectric's wall clock stands still, so move the session into the past instead. */
    private void age(long seconds) {
        SafetySession session = store.session();
        session.endsAt -= seconds * 1000;
        if (session.nextCheckAt != 0) session.nextCheckAt -= seconds * 1000;
        if (session.missedAt != 0) session.missedAt -= seconds * 1000;
        if (session.pausedUntil != 0) session.pausedUntil -= seconds * 1000;
        store.saveSession(session);
    }

    private static String told(int person) {
        return Live.sessionDispatch.recipients.get(person).text;
    }

    /** Starts a journey that nobody confirms, up to the text to the contacts. */
    private void missJourney() {
        journey(1);
        send(GuardService.ACTION_SESSION_START);
        age(61);
        pass(61);
        assertNull("the user has time to answer first", Live.sessionDispatch);
        assertNotNull(shadowOf(app.getSystemService(NotificationManager.class)).getNotification(Notifications.PROMPT_ID));
        age(300);
        pass(300);
        pass(9);
    }

    @Test
    public void anUnconfirmedArrivalIsTextedOnceAndIsNoSos() {
        missJourney();
        assertEquals(Live.Phase.IDLE, Live.phase);
        assertNull(Live.alert);
        assertEquals(0, store.history().size());
        assertEquals(2, Live.sessionDispatch.recipients.size());
        assertTrue(told(0), told(0).contains("Hello Maa,"));
        assertTrue(told(0), told(0).contains("Priya has not confirmed arriving at Home"));
        Dispatch first = Live.sessionDispatch;
        send(GuardService.ACTION_RESUME);
        pass(60);
        assertSame(first, Live.sessionDispatch);
        send(GuardService.ACTION_SESSION_STOP);
        assertTrue(told(0), told(0).contains("Priya has arrived safely at Home."));
        assertNull(store.session());
    }

    @Test
    public void moreTimeAfterAMissedArrivalStartsOver() {
        missJourney();
        send(GuardService.ACTION_SESSION_EXTEND);
        assertTrue(told(0), told(0).contains("New arrival time"));
        assertEquals(0, store.session().missedAt);
        Live.sessionDispatch = null;
        age(15 * 60 + 301);
        pass(15 * 60 + 301);
        pass(9);
        assertTrue(told(0), told(0).contains("has not confirmed arriving"));
    }

    @Test
    public void afterThreeHoursWithoutAnAnswerFollowingEnds() {
        missJourney();
        age(3 * 3600);
        pass(3 * 3600);
        assertNull(store.session());
        assertTrue(told(0), told(0).contains("has still not confirmed arriving at Home"));
    }

    @Test
    public void anUnansweredQuestionOnTheWayIsTold() {
        SafetySession session = journey(60);
        session.checkMinutes = 10;
        session.planCheck(System.currentTimeMillis());
        store.saveSession(session);
        send(GuardService.ACTION_SESSION_START);
        age(600);
        pass(600);
        send(GuardService.ACTION_SESSION_OK);
        SafetySession answered = store.session();
        assertNotNull("answering does not end the journey", answered);
        assertEquals(System.currentTimeMillis() + 600_000, answered.nextCheckAt, 1000);
        assertNull(Live.sessionDispatch);
        age(901);
        pass(901);
        pass(9);
        assertTrue(told(0), told(0).contains("did not answer a safety check on the way to Home"));
        send(GuardService.ACTION_SESSION_OK);
        assertTrue(told(0), told(0).contains("has answered and is still on the way to Home"));
        assertEquals(0, store.session().missedAt);
    }

    @Test
    public void aJourneyCanRaiseAnSosWhenTheUserWantsThat() {
        SafetySession session = journey(1);
        session.sosIfMissed = true;
        store.saveSession(session);
        send(GuardService.ACTION_SESSION_START);
        age(361);
        pass(361);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertTrue(text(0), text(0).contains("Travelling from Office to Home. Cab home"));
    }

    @Test
    public void onlyTheChosenPeopleHearAboutAJourneyAndCancellingSaysSo() {
        SafetySession session = journey(30);
        session.contactsInformed = true;
        session.people.add(store.contacts().get(1).getId());
        store.saveSession(session);
        send(GuardService.ACTION_SESSION_START);
        pass(9);
        assertEquals(1, Live.sessionDispatch.recipients.size());
        assertTrue(told(0), told(0).contains("Priya is travelling from Office to Home"));
        send(GuardService.ACTION_SESSION_CANCEL);
        assertEquals(1, Live.sessionDispatch.recipients.size());
        assertTrue(told(0), told(0).contains("has cancelled the journey to Home"));
        pass(3600);
        assertNull(Live.alert);
    }

    @Test
    public void aPausedTimerWaitsButNotForever() {
        session(SafetySession.CHECK_IN, 10);
        send(GuardService.ACTION_SESSION_START);
        long end = store.session().endsAt;
        send(GuardService.ACTION_SESSION_PAUSE);
        assertEquals(end + SafetySession.PAUSE_MS, store.session().endsAt);
        assertNotNull("the backup alarm stays", shadowOf(app.getSystemService(AlarmManager.class)).peekNextScheduledAlarm());
        send(GuardService.ACTION_SESSION_PAUSE);
        assertEquals("continuing at once changes nothing", end, store.session().endsAt, 1000);
        send(GuardService.ACTION_SESSION_PAUSE);
        age(40 * 60 + 61);
        pass(40 * 60 + 61);
        pass(9);
        assertEquals("a forgotten pause still protects", Live.Phase.ACTIVE, Live.phase);
    }

    @Test
    public void withoutTheServiceTheBackupAlarmStillTells() {
        journey(1);
        age(400);
        // Android refuses to start the service from the background.
        Context refusing = new android.content.ContextWrapper(app) {
            @Override
            public android.content.ComponentName startForegroundService(Intent intent) {
                throw new IllegalStateException("not allowed");
            }
        };
        SessionReceiver receiver = new SessionReceiver();
        BroadcastReceiver.PendingResult pending = ReflectionHelpers.callStaticMethod(ShadowBroadcastPendingResult.class,
                "create", ClassParameter.from(int.class, 0), ClassParameter.from(String.class, null),
                ClassParameter.from(android.os.Bundle.class, null), ClassParameter.from(boolean.class, false));
        ReflectionHelpers.callInstanceMethod(receiver, "setPendingResult",
                ClassParameter.from(BroadcastReceiver.PendingResult.class, pending));
        receiver.onReceive(refusing, new Intent("session_backup"));
        pass(9);
        assertTrue(told(0), told(0).contains("has not confirmed arriving at Home"));
        assertTrue(store.session().missedTold);
        assertNull(Live.alert);
    }

    private void battery(int percent, boolean charging) {
        app.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("level", percent)
                .putExtra("scale", 100).putExtra("plugged", charging ? 1 : 0));
        pass(9);
    }

    private void followedJourney() {
        SafetySession session = journey(60);
        session.startedAt -= 60_000;
        session.contactsInformed = true;
        session.people.add(store.contacts().get(0).getId());
        store.saveSession(session);
        send(GuardService.ACTION_SESSION_START);
        pass(9);
        Live.sessionDispatch = null;
    }

    @Test
    public void aLowBatteryIsToldOnceToThePeopleOfTheJourney() {
        store.setBatteryTextPercent(15);
        followedJourney();
        battery(16, false);
        battery(12, true);
        assertNull("not above the limit and not while charging", Live.sessionDispatch);
        battery(14, false);
        assertEquals(1, Live.sessionDispatch.recipients.size());
        assertTrue(told(0), told(0).contains("is at 14% battery"));
        Dispatch first = Live.sessionDispatch;
        battery(9, false);
        assertSame("only once", first, Live.sessionDispatch);
    }

    @Test
    public void aLowBatteryIsNotToldUnlessTurnedOn() {
        followedJourney();
        battery(5, false);
        assertNull(Live.sessionDispatch);
        store.setBatteryTextPercent(15);
        GuardService.updateBattery();
        pass(9);
        assertNotNull("turning it on applies to the running journey", Live.sessionDispatch);
    }

    @Test
    public void aPrivateTimerStaysPrivateWhenTheBatteryIsLow() {
        store.setBatteryTextPercent(30);
        SafetySession session = session(SafetySession.CHECK_IN, 60);
        session.startedAt -= 60_000;
        store.saveSession(session);
        send(GuardService.ACTION_SESSION_START);
        battery(5, false);
        assertNull(Live.sessionDispatch);
    }

    @Test
    public void anAppUpdateKeepsTheCheckInTimerArmed() {
        session(SafetySession.CHECK_IN, 30);
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        SessionReceiver.disarm(app);
        assertNull(shadowOf(alarms).peekNextScheduledAlarm());
        new SessionReceiver().onReceive(app, new Intent(Intent.ACTION_MY_PACKAGE_REPLACED));
        assertNotNull(shadowOf(alarms).peekNextScheduledAlarm());
        assertNotNull(store.session());
    }

    @Test
    public void withoutContactsTheScreenSaysNothingWasSent() {
        store.saveContacts(Collections.emptyList());
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(20);
        assertEquals(Live.Problem.NO_CONTACTS, Live.problem);
        assertNull(Live.alert);
    }

    @Test
    public void everyContactIsGreetedByName() {
        store.setSosCondition("Someone is following me");
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertTrue(text(0), text(0).contains("Hello Maa,"));
        assertTrue(text(1), text(1).contains("Hello Asha,"));
        for (int i = 0; i < 2; i++) assertTrue(text(i).contains("Emergency condition: Someone is following me"));
    }

    @Test
    public void aRoughPositionIsSentAndABetterOneFollows() {
        gps(12.97, 77.59, 900);
        send(GuardService.ACTION_TRIGGER);
        gps(12.97, 77.59, 900);
        pass(5);
        assertEquals("still looking for a better one", Live.Phase.LOCATING, Live.phase);
        pass(9);
        assertTrue(text(0), text(0).contains("within 900 m"));
        assertEquals(0, Live.updatesSent);
        pass(20);
        gps(12.97160, 77.59460, 15);
        pass(70);
        assertEquals(1, Live.updatesSent);
        assertEquals(15, Live.fix.accuracyMeters, 0);
    }

    @Test
    public void withoutAnAccountTheLiveMapIsSimplyLeftOut() {
        store.setLiveMapWithSos(true);
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertEquals(2, Live.alert.recipients.size());
        assertFalse(text(0), text(0).contains("Live map"));
        assertNull(Live.alertMap);
    }

    @Test
    public void everyContactGetsTheirOwnLiveLinkAndItEndsWithTheSos() {
        store.setLiveMapWithSos(true);
        Live.alertMap = LiveShare.begin(app, LiveShare.ALERT, System.currentTimeMillis() + 60_000_000,
                store.contacts(), null);
        gps(12.97160, 77.59460);
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertTrue(text(0), text(0).matches("(?s).*\nLive map: https://test\\.web\\.app/live/#[0-9A-Za-z]{22}-0"));
        assertTrue(text(1), text(1).endsWith("-1"));
        assertTrue("the plain position is always there too", text(0).contains("q=12.97160,77.59460"));
        assertFalse(Live.alertText, Live.alertText.matches("(?s).*-\\d"));
        send(GuardService.ACTION_SAFE);
        assertNull(Live.alertMap);
        assertNull("the secret is forgotten", LiveShare.restore(app, LiveShare.ALERT, null));
        assertEquals("and the online copy is marked for deletion", 1, store.liveSharesToDelete().size());
    }

    @Test
    public void someoneSeeingTheAlertIsKeptInTheHistory() {
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        Live.seen.put(store.contacts().get(1).getId(), System.currentTimeMillis());
        send(GuardService.ACTION_SAFE);
        assertEquals(1, store.history().get(0).seen);
    }

    @Test
    public void onlyTheChosenPeopleHearAboutAShare() {
        SafetySession session = session(SafetySession.SHARE, 30);
        session.contactsInformed = true;
        session.people.add(store.contacts().get(1).getId());
        store.saveSession(session);
        send(GuardService.ACTION_SESSION_START);
        pass(9);
        assertEquals(1, Live.sessionDispatch.recipients.size());
        assertEquals("Asha", Live.sessionDispatch.recipients.get(0).contact.getName());
        send(GuardService.ACTION_SESSION_STOP);
        assertEquals(1, Live.sessionDispatch.recipients.size());
        assertTrue(Live.sessionDispatch.recipients.get(0).text.contains("stopped sharing"));
    }

    @Test
    public void ifTheMapCannotStartTheShareFallsBackToTexts() {
        SafetySession session = session(SafetySession.SHARE, 30);
        session.contactsInformed = true;
        session.liveMap = true;
        store.saveSession(session);
        send(GuardService.ACTION_SESSION_START);
        pass(9);
        assertTrue(Live.sessionMapFailed);
        assertNull(Live.sessionMap);
        assertFalse(Live.sessionDispatch.recipients.get(0).text.contains("Live map"));
        assertEquals("a share must not go silent", 15, store.session().intervalMinutes);
    }

    @Test
    public void aChosenEndTimeIsTheNextTimeTheClockShowsIt() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        now.set(2026, 11, 24, 22, 30, 0);
        now.set(java.util.Calendar.MILLISECOND, 0);
        long start = now.getTimeInMillis();
        assertEquals(30 * 60_000L, SessionActivity.nextTime(23 * 60, start) - start);
        assertEquals("after midnight", 2 * 3_600_000L, SessionActivity.nextTime(30, start) - start);
        assertEquals("the same minute means tomorrow", 24 * 3_600_000L,
                SessionActivity.nextTime(22 * 60 + 30, start) - start);
    }

    @Test
    public void withLocationSwitchedOffTheAlertStillGoesOut() {
        LocationManager manager = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
        shadowOf(manager).setLocationEnabled(false);
        send(GuardService.ACTION_TRIGGER);
        pass(5);
        pass(9);
        assertEquals(2, Live.alert.recipients.size());
        assertTrue(text(0), text(0).contains("Location not available."));
    }
}
