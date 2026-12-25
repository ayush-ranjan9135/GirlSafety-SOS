package com.example.girlssafety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.Motion;
import com.google.android.material.slider.Slider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowMediaPlayer;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The first start and the introduction video. */
@RunWith(RobolectricTestRunner.class)
public class IntroTest {
    private final List<ActivityController<?>> screens = new ArrayList<>();
    private Application app;
    private SafetyStore store;

    @Before
    public void start() {
        app = RuntimeEnvironment.getApplication();
        FakeFirebase.start(app);
        store = new SafetyStore(app);
        ShadowMediaPlayer.setMediaInfoProvider(source -> new ShadowMediaPlayer.MediaInfo(IntroScenes.LENGTH_MS, 1));
    }

    @After
    public void tidy() {
        Motion.setReduced(false);
    }

    /** Voice SOS counts the open screens, so none may stay open for the next test. */
    @After
    public void closeScreens() {
        for (ActivityController<?> screen : screens) {
            if (screen.get().isDestroyed()) continue;
            if (((androidx.lifecycle.LifecycleOwner) screen.get()).getLifecycle().getCurrentState()
                    .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) screen.pause().stop();
            screen.destroy();
        }
    }

    private static void wait(int ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private Intent started() {
        return shadowOf(app).getNextStartedActivity();
    }

    private String launch() {
        Robolectric.buildActivity(SplashActivity.class).create();
        return started().getComponent().getShortClassName();
    }

    private Activity welcome() {
        ActivityController<WelcomeActivity> screen = Robolectric.buildActivity(WelcomeActivity.class).setup();
        screens.add(screen);
        return screen.get();
    }

    private ActivityController<IntroActivity> intro(boolean replay) {
        ActivityController<IntroActivity> screen = Robolectric.buildActivity(IntroActivity.class,
                new Intent().putExtra(IntroActivity.EXTRA_REPLAY, replay)).setup();
        screens.add(screen);
        wait(300);
        return screen;
    }

    private static String text(Activity screen, int id) {
        return ((TextView) screen.findViewById(id)).getText().toString();
    }

    private void showsPart(Activity screen, int scene) {
        assertEquals(app.getString(IntroScenes.TITLES[scene]), text(screen, R.id.caption_title));
        assertEquals(app.getString(IntroScenes.TEXTS[scene]), text(screen, R.id.caption_text));
        assertEquals(app.getString(R.string.intro_part, scene + 1, 8), text(screen, R.id.part));
    }

    private static boolean visible(Activity screen, int id) {
        return screen.findViewById(id).getVisibility() == View.VISIBLE;
    }

    @Test
    public void theFirstStartWelcomesAndLaterStartsDoNot() {
        assertEquals(".WelcomeActivity", launch());
        assertEquals("Not seen and not skipped yet", ".WelcomeActivity", launch());
        Activity welcome = welcome();
        welcome.findViewById(R.id.btn_later).performClick();
        Intent next = started();
        assertEquals(".LoginActivity", next.getComponent().getShortClassName());
        assertTrue(next.getBooleanExtra(LoginActivity.EXTRA_FIRST_RUN, false));
        assertEquals(".LoginActivity", launch());
        store.setOnboarded();
        assertEquals(".MainActivity", launch());
    }

    @Test
    public void peopleWhoAlreadyUseTheAppNeverSeeIt() {
        store.setOnboarded();
        assertEquals(".MainActivity", launch());
    }

    @Test
    public void signingOutDoesNotBringItBackButErasingDoes() {
        store.setIntroDone();
        store.clearAccount();
        assertTrue(new SafetyStore(app).introDone());
        store.clearAll();
        assertFalse(new SafetyStore(app).introDone());
        assertEquals(".WelcomeActivity", launch());
    }

    @Test
    public void theWelcomeScreenReachesHelpAndTheVideo() {
        Activity welcome = welcome();
        welcome.findViewById(R.id.btn_danger).performClick();
        assertEquals("tel:112", started().getDataString());
        welcome.findViewById(R.id.btn_watch).performClick();
        assertEquals(".IntroActivity", started().getComponent().getShortClassName());
        assertFalse(store.introDone());
    }

    @Test
    public void captionsFollowTheVideoToTheEnd() {
        IntroActivity intro = intro(false).get();
        for (int i = 0; i < IntroScenes.count(); i++) {
            showsPart(intro, i);
            int end = i + 1 < IntroScenes.count() ? IntroScenes.START_MS[i + 1] : IntroScenes.LENGTH_MS;
            wait(end - IntroScenes.START_MS[i]);
        }
        wait(1_500);
        assertTrue(visible(intro, R.id.finished));
        assertFalse(visible(intro, R.id.player));
        assertTrue(store.introDone());
        intro.findViewById(R.id.btn_start).performClick();
        Intent next = started();
        assertEquals(".RegisterActivity", next.getComponent().getShortClassName());
        assertTrue(next.getBooleanExtra(LoginActivity.EXTRA_FIRST_RUN, false));
    }

    @Test
    public void pauseSeekPreviousNextAndReplay() {
        IntroActivity intro = intro(false).get();
        View play = intro.findViewById(R.id.btn_play);
        assertEquals(app.getString(R.string.intro_pause), play.getContentDescription());
        play.performClick();
        assertEquals(app.getString(R.string.intro_play), play.getContentDescription());
        String time = text(intro, R.id.time);
        wait(5_000);
        assertEquals("Paused", time, text(intro, R.id.time));
        intro.findViewById(R.id.btn_forward).performClick();
        intro.findViewById(R.id.btn_forward).performClick();
        showsPart(intro, 2);
        assertEquals("0:25 / 1:21", text(intro, R.id.time));
        assertEquals(25_000, ((Slider) intro.findViewById(R.id.position)).getValue(), 0);
        intro.findViewById(R.id.btn_previous).performClick();
        showsPart(intro, 1);
        play.performClick();
        wait(5_000);
        intro.findViewById(R.id.btn_previous).performClick();
        showsPart(intro, 1);
        assertTrue("Starts the same part again", text(intro, R.id.time).startsWith("0:09"));
        for (int i = 0; i < 7; i++) intro.findViewById(R.id.btn_forward).performClick();
        assertTrue(visible(intro, R.id.finished));
        intro.findViewById(R.id.btn_again).performClick();
        assertTrue(visible(intro, R.id.player));
        showsPart(intro, 0);
        wait(1_500);
        assertEquals("0:01 / 1:21", text(intro, R.id.time));
    }

    @Test
    public void anUnfinishedVideoGoesOnWhereItWas() {
        ActivityController<IntroActivity> screen = intro(false);
        screen.get().findViewById(R.id.btn_forward).performClick();
        screen.get().findViewById(R.id.btn_forward).performClick();
        screen.pause().stop().destroy();
        assertEquals(".WelcomeActivity", launch());
        Activity welcome = welcome();
        assertEquals(app.getString(R.string.intro_continue), text(welcome, R.id.btn_watch));
        showsPart(intro(false).get(), 2);
    }

    @Test
    public void skippingNeverComesBack() {
        IntroActivity intro = intro(false).get();
        intro.findViewById(R.id.btn_skip).performClick();
        assertEquals(".LoginActivity", started().getComponent().getShortClassName());
        assertTrue(intro.isFinishing());
        assertEquals(".LoginActivity", launch());
    }

    @Test
    public void fromSettingsItOnlyPlaysAndCloses() {
        IntroActivity intro = intro(true).get();
        assertFalse(visible(intro, R.id.btn_skip));
        for (int i = 0; i < 8; i++) intro.findViewById(R.id.btn_forward).performClick();
        assertEquals(app.getString(R.string.intro_close), text(intro, R.id.btn_start));
        intro.findViewById(R.id.btn_start).performClick();
        assertTrue(intro.isFinishing());
        assertNull(started());
        assertFalse("A replay does not count as the first time", store.introDone());
        assertEquals(0, store.introScene());
    }

    @Test
    public void itStartsSilentAndOnlyTakesTheSpeakerWhenAsked() {
        ActivityController<IntroActivity> screen = intro(false);
        AudioManager audio = app.getSystemService(AudioManager.class);
        assertNull(shadowOf(audio).getLastAudioFocusRequest());
        View sound = screen.get().findViewById(R.id.btn_sound);
        assertEquals(app.getString(R.string.intro_sound_on), sound.getContentDescription());
        sound.performClick();
        assertNotNull(shadowOf(audio).getLastAudioFocusRequest());
        assertEquals(app.getString(R.string.intro_sound_off), sound.getContentDescription());
        screen.pause().stop();
        assertNotNull("Gives the speaker back", shadowOf(audio).getLastAbandonedAudioFocusRequest());
        assertEquals(app.getString(R.string.intro_play),
                screen.get().findViewById(R.id.btn_play).getContentDescription());
    }

    @Test
    public void lessMotionWaitsForPlay() {
        Motion.setReduced(true);
        IntroActivity intro = intro(false).get();
        wait(3_000);
        assertTrue(text(intro, R.id.time).startsWith("0:00"));
        intro.findViewById(R.id.btn_play).performClick();
        wait(3_000);
        assertTrue(text(intro, R.id.time).startsWith("0:0") && !text(intro, R.id.time).startsWith("0:00"));
    }

    @Test
    public void turningThePhoneKeepsThePlace() {
        ActivityController<IntroActivity> screen = intro(false);
        screen.get().findViewById(R.id.btn_forward).performClick();
        screen.recreate();
        wait(300);
        showsPart(screen.get(), 1);
        assertEquals(app.getString(R.string.intro_pause),
                screen.get().findViewById(R.id.btn_play).getContentDescription());
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    public void sidewaysTheCaptionIsBesideTheVideo() {
        IntroActivity intro = intro(false).get();
        View caption = intro.findViewById(R.id.caption);
        View stage = intro.findViewById(R.id.stage);
        assertTrue(caption.getLeft() >= stage.getRight());
        Rect seen = new Rect();
        View title = intro.findViewById(R.id.caption_title);
        assertTrue(title.getGlobalVisibleRect(seen) && seen.height() == title.getHeight());
    }

    @Test
    public void aBrokenVideoBecomesAGuideToRead() {
        ShadowMediaPlayer.setMediaInfoProvider(source -> null);
        IntroActivity intro = intro(false).get();
        assertTrue(visible(intro, R.id.broken));
        assertFalse(visible(intro, R.id.timeline));
        assertTrue(visible(intro, R.id.btn_skip));
        for (int i = 0; i < 8; i++) {
            showsPart(intro, i);
            intro.findViewById(R.id.btn_forward).performClick();
        }
        assertTrue(visible(intro, R.id.finished));
        assertTrue(store.introDone());
    }

    /** The app, the drawing script and the finished file must agree, or captions would drift. */
    @Test
    public void theVideoFileFitsTheCaptions() throws Exception {
        String script = new String(Files.readAllBytes(Paths.get("../tools/intro-video/scenes.js")), StandardCharsets.UTF_8);
        Matcher starts = Pattern.compile("STARTS = \\[(.*?)]").matcher(script);
        assertTrue(starts.find());
        String[] seconds = starts.group(1).split(", ");
        assertEquals(IntroScenes.count(), seconds.length);
        for (int i = 0; i < seconds.length; i++) {
            assertEquals(IntroScenes.START_MS[i], Math.round(Double.parseDouble(seconds[i]) * 1000));
        }
        byte[] file;
        try (InputStream in = app.getResources().openRawResource(R.raw.intro)) {
            file = in.readAllBytes();
        }
        String content = new String(file, StandardCharsets.ISO_8859_1);
        int header = content.indexOf("mvhd");
        assertTrue("Index first, so it opens at once", header > 0 && header < content.indexOf("mdat"));
        ByteBuffer numbers = ByteBuffer.wrap(file, header + 16, 8);
        assertEquals(1000, numbers.getInt());
        assertEquals(IntroScenes.LENGTH_MS, numbers.getInt(), 60);
        assertTrue(content.contains("avc1") && content.contains("mp4a"));
        assertTrue("Small enough to download", file.length < 6_000_000);
    }
}
