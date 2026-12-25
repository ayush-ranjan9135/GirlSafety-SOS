package com.example.girlssafety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.example.girlssafety.data.Evidence;
import com.example.girlssafety.data.Places;
import com.example.girlssafety.sos.SosWidget;
import com.example.girlssafety.tools.EvidenceActivity;
import com.example.girlssafety.tools.PlacesActivity;
import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.Dispatch;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.sos.SessionActivity;
import com.example.girlssafety.sos.SmsSender;
import com.example.girlssafety.sos.SosActivity;
import com.example.girlssafety.tools.FakeCallActivity;
import com.example.girlssafety.tools.GuideActivity;
import com.example.girlssafety.tools.HelplinesActivity;
import com.example.girlssafety.tools.NearbyActivity;
import com.example.girlssafety.tools.SirenActivity;
import com.example.girlssafety.tools.VoiceActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.ShadowSpeechRecognizer;
import org.robolectric.shadows.ShadowSubscriptionManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Opens every screen and checks that each control is at least 48dp and has a name for screen readers.
 * Pictures of all screens are written to app/build/screens for a visual check.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreensTest {
    private final List<String> problems = new ArrayList<>();

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    public void english() throws IOException {
        openAll("en");
    }

    @Test
    @Config(qualifiers = "hi-w411dp-h891dp-night-xhdpi")
    public void hindiDark() throws IOException {
        openAll("hi-dark");
    }

    @Test
    @Config(qualifiers = "en-w320dp-h534dp-xhdpi", fontScale = 1.5f)
    public void smallPhoneLargeText() throws IOException {
        openAll("small");
    }

    @Test
    @Config(qualifiers = "b+hi+Latn-w360dp-h740dp-xhdpi")
    public void hinglish() throws IOException {
        assertEquals("Wapas", RuntimeEnvironment.getApplication().getString(R.string.back));
        openAll("hinglish");
    }

    /** 1080x1920, a size Google Play accepts for screenshots. */
    @Test
    @Config(qualifiers = "en-w360dp-h640dp-xxhdpi")
    public void storeSize() throws IOException {
        openAll("store");
    }

    private void openAll(String set) throws IOException {
        Application app = RuntimeEnvironment.getApplication();
        FakeFirebase.start(app);
        SafetyStore store = new SafetyStore(app);
        store.saveProfile("Priya", "B+", "", false);
        store.saveContacts(Arrays.asList(new Contact("Maa", "9876543210"), new Contact("Asha", "9876543211")));
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION);
        store.addHistory("volume", false, 2);
        store.addHistory("button", true, 0);
        for (Class<? extends Activity> screen : Arrays.<Class<? extends Activity>>asList(OnboardingActivity.class,
                MainActivity.class, AddNumbersActivity.class, LoginActivity.class, RegisterActivity.class,
                ForgotPasswordActivity.class,
                ReadinessActivity.class, HistoryActivity.class, ProfileActivity.class, PrivacyActivity.class,
                SosActivity.class, FakeCallActivity.class, SirenActivity.class, HelplinesActivity.class,
                NearbyActivity.class, GuideActivity.class, VoiceActivity.class, EvidenceActivity.class)) {
            open(set, screen.getSimpleName(), new Intent(app, screen), screen);
        }
        open(set, "Welcome", new Intent(app, WelcomeActivity.class), WelcomeActivity.class);
        open(set, "LoginFirstRun", LoginActivity.firstRun(app, LoginActivity.class), LoginActivity.class);
        open(set, "RegisterFirstRun", LoginActivity.firstRun(app, RegisterActivity.class), RegisterActivity.class);
        open(set, "RegisterFilled", new Intent(app, RegisterActivity.class), RegisterActivity.class);
        open(set, "RegisterErrors", new Intent(app, RegisterActivity.class), RegisterActivity.class);
        open(set, "LoginBusy", new Intent(app, LoginActivity.class), LoginActivity.class);
        // Without a playable video it is a guide to read.
        open(set, "IntroGuide", new Intent(app, IntroActivity.class), IntroActivity.class);
        ShadowMediaPlayer.setMediaInfoProvider(source -> new ShadowMediaPlayer.MediaInfo(IntroScenes.LENGTH_MS, 1));
        open(set, "Intro", new Intent(app, IntroActivity.class), IntroActivity.class);
        open(set, "IntroFinished", new Intent(app, IntroActivity.class), IntroActivity.class);
        for (int tab : new int[]{R.id.tab_contacts, R.id.tab_tools, R.id.tab_settings}) {
            open(set, app.getResources().getResourceEntryName(tab),
                    new Intent(app, MainActivity.class).putExtra(MainActivity.EXTRA_TAB, tab), MainActivity.class);
        }
        store.saveProfile("Priya", "B+", "Asthma", true);
        open(set, "ProfileShared", new Intent(app, ProfileActivity.class), ProfileActivity.class);
        assertTrue(Evidence.create(app, System.currentTimeMillis() - 90_000).createNewFile());
        open(set, "EvidenceUnlocked", new Intent(app, EvidenceActivity.class), EvidenceActivity.class);
        Evidence.deleteAll(app);
        open(set, "Places", new Intent(app, PlacesActivity.class), PlacesActivity.class);
        View widget = SosWidget.views(app).apply(app, new FrameLayout(app));
        float scale = app.getResources().getDisplayMetrics().density;
        widget.measure(View.MeasureSpec.makeMeasureSpec(Math.round(240 * scale), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(Math.round(80 * scale), View.MeasureSpec.EXACTLY));
        widget.layout(0, 0, widget.getMeasuredWidth(), widget.getMeasuredHeight());
        check(set + "/Widget", widget);
        save(set, "Widget", widget);
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true);
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        store.setVoiceSos(true);
        open(set, "VoiceOn", new Intent(app, VoiceActivity.class), VoiceActivity.class);
        store.setVoiceSos(false);
        Bitmap face = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888);
        face.eraseColor(0xFFE0B040);
        for (boolean full : new boolean[]{false, true}) {
            try (FileOutputStream out = new FileOutputStream(store.fakePicture())) {
                face.compress(Bitmap.CompressFormat.JPEG, 90, out);
            }
            store.setFakeFullPicture(full);
            open(set, full ? "FakeCallFull" : "FakeCallPicture", new Intent(app, FakeCallActivity.class),
                    FakeCallActivity.class);
        }
        store.fakePicture().delete();
        SafetySession timer = new SafetySession();
        timer.type = SafetySession.CHECK_IN;
        timer.note = "Cab home";
        timer.startedAt = System.currentTimeMillis() - 600_000;
        timer.endsAt = timer.startedAt + 1_800_000;
        store.saveSession(timer);
        open(set, "Running", SessionActivity.intent(app, SafetySession.CHECK_IN), SessionActivity.class);
        store.saveSession(null);
        timer.type = SafetySession.JOURNEY;
        timer.from = "Office";
        timer.to = "Home";
        timer.checkMinutes = 5;
        timer.planCheck(System.currentTimeMillis());
        store.saveSession(timer);
        open(set, "JourneyRunning", SessionActivity.intent(app, SafetySession.JOURNEY), SessionActivity.class);
        timer.nextCheckAt = System.currentTimeMillis();
        store.saveSession(timer);
        open(set, "JourneyCheck", SessionActivity.intent(app, SafetySession.JOURNEY), SessionActivity.class);
        timer.missedAt = System.currentTimeMillis();
        timer.missedTold = true;
        store.saveSession(timer);
        open(set, "JourneyMissed", SessionActivity.intent(app, SafetySession.JOURNEY), SessionActivity.class);
        store.saveSession(null);
        open(set, "Journey", SessionActivity.intent(app, SafetySession.JOURNEY), SessionActivity.class);
        open(set, "CheckIn", SessionActivity.intent(app, SafetySession.CHECK_IN), SessionActivity.class);
        open(set, "Share", SessionActivity.intent(app, SafetySession.SHARE), SessionActivity.class);
        Live.phase = Live.Phase.COUNTDOWN;
        Live.countdownEndsAt = SystemClock.elapsedRealtime() + 5_000;
        open(set, "SosCountdown", new Intent(app, SosActivity.class), SosActivity.class);
        Live.phase = Live.Phase.ACTIVE;
        ShadowSubscriptionManager.setDefaultSmsSubscriptionId(1);
        Live.fix = new Fix(12.9716, 77.5946, 12, System.currentTimeMillis());
        Live.alert = SmsSender.send(app, store.contacts(), "SOS", false);
        Live.alert.recipients.get(0).status = Dispatch.Status.DELIVERED;
        Live.alert.recipients.get(1).status = Dispatch.Status.SENT;
        open(set, "SosActive", new Intent(app, SosActivity.class), SosActivity.class);
        Live.phase = Live.Phase.IDLE;
        assertEquals("", TextUtils.join("\n", problems));
    }

    private void open(String set, String name, Intent intent, Class<? extends Activity> type) throws IOException {
        ActivityController<? extends Activity> controller = Robolectric.buildActivity(type, intent).setup();
        if (name.startsWith("FakeCallPicture") || name.startsWith("FakeCallFull")) {
            controller.get().findViewById(R.id.btn_start).performClick();
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11));
            assertEquals(View.VISIBLE, controller.get().findViewById(R.id.incoming).getVisibility());
        }
        if (name.equals("EvidenceUnlocked")) {
            // No screen lock in the test, so one tap shows the list.
            ViewGroup list = controller.get().findViewById(R.id.list);
            tap(list, controller.get().getString(R.string.evidence_show, 1));
        }
        if (name.equals("RegisterFilled") || name.equals("RegisterErrors")) {
            boolean right = name.equals("RegisterFilled");
            ((TextView) controller.get().findViewById(R.id.email)).setText(right ? "priya@example.com" : "priya");
            ((TextView) controller.get().findViewById(R.id.password)).setText(right ? "Mango-tree-42-lamp" : "abc");
            ((TextView) controller.get().findViewById(R.id.confirm_password)).setText(right ? "Mango-tree-42-lamp" : "x");
            if (!right) controller.get().findViewById(R.id.btn_sign_up).performClick();
        }
        if (name.equals("LoginBusy")) {
            ((TextView) controller.get().findViewById(R.id.email)).setText("priya@example.com");
            ((TextView) controller.get().findViewById(R.id.password)).setText("password");
            controller.get().findViewById(R.id.btn_login).performClick();
        }
        if (name.equals("IntroFinished")) {
            for (int i = 0; i < IntroScenes.count(); i++) {
                controller.get().findViewById(R.id.btn_forward).performClick();
            }
        }
        if (name.equals("Places")) {
            Places.Place station = new Places.Place();
            station.name = "Rajendra Nagar Police Station";
            station.meters = 640;
            station.phone = "01125741234";
            station.alwaysOpen = true;
            Places.Place other = new Places.Place();
            other.meters = 2_340;
            ((PlacesActivity) controller.get()).show(Arrays.asList(station, other));
        }
        // Long enough for the opening animations to finish.
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(1200));
        View root = controller.get().getWindow().getDecorView();
        check(set + "/" + name, root);
        if (name.equals("SosCountdown")) {
            Rect visible = new Rect();
            View number = controller.get().findViewById(R.id.countdown);
            boolean shown = number.getGlobalVisibleRect(visible) && visible.height() >= number.getHeight();
            if (!shown) problems.add(set + ": the countdown number is not fully visible");
        }
        if (name.equals("MainActivity")) {
            Rect visible = new Rect();
            View sos = controller.get().findViewById(R.id.btn_send_message);
            boolean shown = sos.getGlobalVisibleRect(visible) && visible.height() >= sos.getHeight();
            if (!shown) problems.add(set + ": the SOS button is not fully visible without scrolling");
        }
        save(set, name, root);
        controller.pause().stop().destroy();
    }

    private static boolean tap(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) {
            View row = view;
            while (!row.isClickable()) row = (View) row.getParent();
            return row.performClick();
        }
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                if (tap(((ViewGroup) view).getChildAt(i), text)) return true;
            }
        }
        return false;
    }

    private static void save(String set, String name, View root) throws IOException {
        Bitmap picture = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(picture));
        File folder = new File("build/screens/" + set);
        folder.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".png"))) {
            picture.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private void check(String screen, View view) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (view.isClickable() && view.getWidth() > 0) {
            float density = view.getResources().getDisplayMetrics().density;
            String id = view.getId() == View.NO_ID || view.getId() >>> 24 != 0x7f ? view.getClass().getSimpleName()
                    : view.getResources().getResourceEntryName(view.getId());
            int limit = Math.round(48 * density);
            if (view.getHeight() < limit - 1 || view.getWidth() < limit - 1) {
                problems.add(screen + ": " + id + " is only " + Math.round(view.getWidth() / density) + "x"
                        + Math.round(view.getHeight() / density) + "dp");
            }
            if (!hasName(view)) problems.add(screen + ": " + id + " has no name for screen readers");
        }
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) check(screen, ((ViewGroup) view).getChildAt(i));
        }
    }

    private static boolean hasName(View view) {
        if (!TextUtils.isEmpty(view.getContentDescription())) return true;
        if (view instanceof TextView && (!TextUtils.isEmpty(((TextView) view).getText())
                || !TextUtils.isEmpty(((TextView) view).getHint()) || view.onCheckIsTextEditor())) return true;
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                if (hasName(((ViewGroup) view).getChildAt(i))) return true;
            }
        }
        return false;
    }
}
