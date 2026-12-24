package com.example.girlssafety.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Bundle;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import com.example.girlssafety.Contact;
import com.example.girlssafety.FakeFirebase;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowSpeechRecognizer;
import org.robolectric.shadows.ShadowSubscriptionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/** The recognition itself is Robolectric's stand-in: these tests say nothing about how well a phone hears. */
@RunWith(RobolectricTestRunner.class)
public class VoiceListenerTest {
    private Application app;
    private SafetyStore store;
    private ServiceController<GuardService> service;
    private int open;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        FakeFirebase.start(app);
        store = new SafetyStore(app);
        store.clearAll();
        store.saveContacts(Arrays.asList(new Contact("Maa", "9876543210")));
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.RECORD_AUDIO);
        ShadowSubscriptionManager.setDefaultSmsSubscriptionId(1);
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true);
        store.setVoiceSos(true);
        Live.resetAlert();
        Live.sessionDispatch = null;
    }

    @After
    public void tearDown() {
        while (open > 0) close();
        VoiceListener.practise(app, null);
        if (service != null) service.destroy();
        Live.resetAlert();
        VoiceListener.update(app);
        ShadowSpeechRecognizer.reset();
    }

    private void open() {
        open++;
        VoiceListener.screenOpened(app);
        pass(10);
    }

    private void close() {
        open--;
        VoiceListener.screenClosed(app);
    }

    private static void pass(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS);
    }

    private static ShadowSpeechRecognizer ear() {
        SpeechRecognizer latest = ShadowSpeechRecognizer.getLatestSpeechRecognizer();
        return latest == null ? null : Shadow.extract(latest);
    }

    private static void say(String words) {
        Bundle results = new Bundle();
        results.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Arrays.asList(words)));
        ear().triggerOnPartialResults(results);
        pass(10);
    }

    private void startTimer(int type) {
        SafetySession session = new SafetySession();
        session.type = type;
        session.startedAt = System.currentTimeMillis();
        session.endsAt = session.startedAt + 3_600_000;
        store.saveSession(session);
        Intent start = new Intent(app, GuardService.class).setAction(GuardService.ACTION_SESSION_START);
        service = Robolectric.buildService(GuardService.class, start).create();
        service.get().onStartCommand(start, 0, 1);
        pass(10);
    }

    @Test
    public void thePhraseStartsAnSosWithTimeToCancel() {
        store.setCountdownSeconds(0);
        startTimer(SafetySession.CHECK_IN);
        open();
        ear().triggerOnReadyForSpeech(new Bundle());
        assertEquals(VoiceListener.State.LISTENING, VoiceListener.state());
        say("what a nice day");
        assertEquals(Live.Phase.IDLE, Live.phase);
        say("help me please");
        assertEquals("even without a countdown for the button", Live.Phase.COUNTDOWN, Live.phase);
        assertEquals("it stops listening", VoiceListener.State.OFF, VoiceListener.state());
        pass(4_000);
        assertEquals(Live.Phase.COUNTDOWN, Live.phase);
        pass(1_100);
        pass(9_000);
        assertEquals(Live.Phase.ACTIVE, Live.phase);
        assertEquals(GuardService.SOURCE_VOICE, store.history().get(0).source);
    }

    @Test
    public void itIsSilentWithoutConsentPermissionOrOfflineRecognition() {
        store.setVoiceSos(false);
        open();
        assertNull(ear());
        store.setVoiceSos(true);
        shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO);
        VoiceListener.restart(app);
        assertNull(ear());
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(false);
        VoiceListener.restart(app);
        assertNull("online recognition is never used instead", ear());
    }

    @Test
    public void leavingTheAppStopsListening() {
        open();
        ShadowSpeechRecognizer ear = ear();
        assertFalse(ear.isDestroyed());
        close();
        assertEquals(VoiceListener.State.OFF, VoiceListener.state());
        assertTrue(ear.isDestroyed());
        pass(60_000);
        assertSame("and nothing starts it again", ear, ear());
    }

    @Test
    public void aTimerStartedInTheAppKeepsListeningWithTheScreenOff() {
        open();
        startTimer(SafetySession.JOURNEY);
        assertTrue((service.get().getForegroundServiceType() & ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0);
        close();
        assertTrue(VoiceListener.state() != VoiceListener.State.OFF);
        say("help me please");
        assertEquals(Live.Phase.COUNTDOWN, Live.phase);
        assertNull("no screen may open from the background", shadowOf(app).getNextStartedActivity());
    }

    @Test
    public void aTimerContinuedInTheBackgroundDoesNotTakeTheMicrophone() {
        startTimer(SafetySession.CHECK_IN);
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION, service.get().getForegroundServiceType());
        assertEquals(VoiceListener.State.OFF, VoiceListener.state());
        open();
        assertTrue("opening the app gives it back", GuardService.hasMicrophone());
    }

    @Test
    public void aLocationShareDoesNotListenInTheBackground() {
        open();
        startTimer(SafetySession.SHARE);
        close();
        assertEquals(VoiceListener.State.OFF, VoiceListener.state());
    }

    @Test
    public void practisingNeverStartsAnSos() {
        boolean[] heard = {false};
        open();
        VoiceListener.practise(app, () -> heard[0] = true);
        say("help me please");
        assertTrue(heard[0]);
        assertEquals(Live.Phase.IDLE, Live.phase);
        assertNull(shadowOf(app).getNextStartedService());
    }

    @Test
    public void silenceStartsOverAndAMissingLanguageIsReported() {
        open();
        ear().triggerOnReadyForSpeech(new Bundle());
        ear().triggerOnError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT);
        pass(300);
        assertEquals("en-IN", ear().getLastRecognizerIntent().getStringExtra(RecognizerIntent.EXTRA_LANGUAGE));
        ear().triggerOnError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE);
        pass(300);
        assertEquals("en-US", ear().getLastRecognizerIntent().getStringExtra(RecognizerIntent.EXTRA_LANGUAGE));
        ear().triggerOnError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE);
        pass(300);
        assertEquals(VoiceListener.State.NO_LANGUAGE, VoiceListener.state());
        store.setVoicePhrase("मुझे बचाओ मदद करो");
        VoiceListener.restart(app);
        assertNotNull(ear());
        assertEquals("hi-IN", ear().getLastRecognizerIntent().getStringExtra(RecognizerIntent.EXTRA_LANGUAGE));
    }

    @Test
    public void signingOutForgetsThePhrase() {
        store.setVoicePhrase("blue mango tree");
        store.clearAccount();
        assertFalse(store.voiceSos());
        assertEquals("", store.voicePhrase());
    }
}
