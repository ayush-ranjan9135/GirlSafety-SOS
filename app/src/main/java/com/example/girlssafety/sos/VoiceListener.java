package com.example.girlssafety.sos;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import androidx.core.content.ContextCompat;

import com.example.girlssafety.R;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.tools.RecorderService;

import java.util.List;

/**
 * Starts an SOS when the user says their phrase. Listens only while a screen of the app is open or a timer or
 * journey runs, and only with Android's on-device recognition: the sound never leaves the phone and is not kept.
 * Everything here runs on the main thread.
 */
public final class VoiceListener {
    public enum State {
        OFF, LISTENING,
        /** The microphone or the recognition is busy; it is tried again. */
        WAITING,
        /** The phone has no offline speech pack for the language of the phrase. */
        NO_LANGUAGE
    }

    private static final String[] ENGLISH = {"en-IN", "en-US"};
    private static final String[] HINDI = {"hi-IN"};
    private static final long AGAIN_MS = 250;
    private static final long FIRST_RETRY_MS = 1_000;
    private static final long LAST_RETRY_MS = 30_000;
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    /** One object for the whole process: two of them with different answers would switch each other on and off. */
    private static final Runnable FOLLOW = () -> update(VoiceListener.app);

    private static Context app;
    private static State state = State.OFF;
    private static SpeechRecognizer recognizer;
    /** Counts the attempts, so a late answer to an earlier one is ignored. */
    private static int round;
    private static int language;
    private static long retryMs = FIRST_RETRY_MS;
    private static int openScreens;
    private static Runnable practice;

    private VoiceListener() {
    }

    /** Follows alerts, timers and journeys from now on. */
    public static void follow(Context application) {
        app = application;
        Live.listen(FOLLOW);
    }

    public static State state() {
        return state;
    }

    /** On-device recognition needs Android 12 and a phone that has it. Online recognition is never used instead. */
    public static boolean isPossible(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean isOn(Context context) {
        return new SafetyStore(context).voiceSos() && hasPermission(context) && isPossible(context);
    }

    /** Whether a running timer or journey should keep the microphone usable with the screen off. */
    static boolean isWantedFor(Context context, SafetySession session) {
        return session != null && session.isTimed() && isOn(context);
    }

    public static String phrase(Context context) {
        String own = new SafetyStore(context).voicePhrase();
        return own.isEmpty() ? context.getString(R.string.voice_phrase_default) : own;
    }

    public static void screenOpened(Context context) {
        openScreens++;
        GuardService.updateMicrophone();
        update(context);
    }

    public static void screenClosed(Context context) {
        openScreens = Math.max(0, openScreens - 1);
        update(context);
    }

    static boolean isAppOpen() {
        return openScreens > 0;
    }

    /** While set, hearing the phrase calls this instead of starting an SOS. */
    public static void practise(Context context, Runnable onHeard) {
        practice = onHeard;
        update(context);
    }

    /** Starts over with the current settings, for example after a new phrase or a language download. */
    public static void restart(Context context) {
        stop();
        update(context);
    }

    /** Starts or stops listening to match what is running now. Safe to call at any time. */
    public static void update(Context context) {
        boolean wanted = (openScreens > 0 || GuardService.hasMicrophone()) && !Live.isAlertRunning()
                && RecorderService.startedAt() == 0 && isOn(context);
        if (!wanted) stop();
        else if (state == State.OFF) {
            language = 0;
            retryMs = FIRST_RETRY_MS;
            listen(context.getApplicationContext());
        }
    }

    private static void stop() {
        round++;
        HANDLER.removeCallbacksAndMessages(null);
        if (recognizer != null) recognizer.destroy();
        recognizer = null;
        set(State.OFF);
    }

    private static void set(State now) {
        if (state == now) return;
        state = now;
        Live.changed();
    }

    static Intent request(Context context, int choice) {
        String[] languages = VoicePhrase.isHindi(phrase(context)) ? HINDI : ENGLISH;
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languages[Math.min(choice, languages.length - 1)])
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
    }

    /** Asks Android's speech service for the offline pack. @return false when this Android version cannot */
    public static boolean downloadLanguage(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !isPossible(context)) return false;
        if (recognizer == null) recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context.getApplicationContext());
        recognizer.triggerModelDownload(request(context, 0));
        return true;
    }

    private static void listen(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        int current = ++round;
        try {
            if (recognizer == null) recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
            recognizer.setRecognitionListener(new Answers(context, current));
            recognizer.startListening(request(context, language));
            // Until the recognition says that it is ready, nothing is heard.
            if (state != State.LISTENING) set(State.WAITING);
        } catch (RuntimeException e) {
            retry(context);
        }
    }

    private static void again(Context context, long delayMs) {
        round++;
        HANDLER.removeCallbacksAndMessages(null);
        HANDLER.postDelayed(() -> {
            // A permission taken away or a session that ended must stop it here too.
            update(context);
            if (state != State.OFF) listen(context);
        }, delayMs);
    }

    private static void retry(Context context) {
        if (recognizer != null) recognizer.destroy();
        recognizer = null;
        set(State.WAITING);
        again(context, retryMs);
        retryMs = Math.min(LAST_RETRY_MS, retryMs * 2);
    }

    private static void onHeard(Context context) {
        Runnable instead = practice;
        if (instead != null) {
            instead.run();
            again(context, FIRST_RETRY_MS);
            return;
        }
        stop();
        GuardService.triggerByVoice(context);
        if (openScreens > 0) {
            context.startActivity(new Intent(context, SosActivity.class)
                    .putExtra(SosActivity.EXTRA_SOURCE, GuardService.SOURCE_VOICE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    private static final class Answers implements RecognitionListener {
        private final Context context;
        private final int mine;

        Answers(Context context, int mine) {
            this.context = context;
            this.mine = mine;
        }

        private boolean heard(Bundle results) {
            List<String> texts = results == null ? null
                    : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (texts == null) return false;
            String phrase = phrase(context);
            for (String text : texts) if (VoicePhrase.isIn(text, phrase)) return true;
            return false;
        }

        @Override
        public void onReadyForSpeech(Bundle params) {
            if (mine != round) return;
            retryMs = FIRST_RETRY_MS;
            set(State.LISTENING);
        }

        @Override
        public void onPartialResults(Bundle partial) {
            if (mine == round && heard(partial)) onHeard(context);
        }

        @Override
        public void onResults(Bundle results) {
            if (mine != round) return;
            if (heard(results)) onHeard(context);
            else again(context, AGAIN_MS);
        }

        @Override
        public void onError(int error) {
            if (mine != round) return;
            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                // Nobody spoke, or it was not understood. That is the normal case.
                again(context, AGAIN_MS);
            } else if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                    || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
                if (language == 0 && !VoicePhrase.isHindi(phrase(context))) {
                    language = 1;
                    again(context, AGAIN_MS);
                } else {
                    set(State.NO_LANGUAGE);
                }
            } else {
                retry(context);
            }
        }

        @Override
        public void onBeginningOfSpeech() {
        }

        @Override
        public void onRmsChanged(float level) {
        }

        @Override
        public void onBufferReceived(byte[] buffer) {
        }

        @Override
        public void onEndOfSpeech() {
        }

        @Override
        public void onEvent(int type, Bundle params) {
        }
    }
}
