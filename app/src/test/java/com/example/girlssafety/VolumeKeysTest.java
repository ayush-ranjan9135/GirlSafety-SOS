package com.example.girlssafety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.ViewFlipper;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.sos.SosActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collections;

/** Five presses must start an SOS from every tab, and practising them during setup must never start one. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-w411dp-h891dp-xhdpi")
public class VolumeKeysTest {
    private Application app;
    private SafetyStore store;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        FakeFirebase.start(app);
        store = new SafetyStore(app);
        store.saveContacts(Collections.singletonList(new Contact("Maa", "9876543210")));
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION);
        Live.phase = Live.Phase.IDLE;
    }

    private static void press(Activity screen, long time) {
        screen.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP,
                new KeyEvent(time, time, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP, 0));
    }

    private Intent startedSos() {
        for (Intent next; (next = shadowOf(app).getNextStartedActivity()) != null; ) {
            if (next.getComponent() != null
                    && SosActivity.class.getName().equals(next.getComponent().getClassName())) return next;
        }
        return null;
    }

    @Test
    public void fivePressesStartAnSosFromEveryTab() {
        for (int tab : new int[]{R.id.tab_home, R.id.tab_contacts, R.id.tab_tools, R.id.tab_settings}) {
            Activity main = Robolectric.buildActivity(MainActivity.class,
                    new Intent(app, MainActivity.class).putExtra(MainActivity.EXTRA_TAB, tab)).setup().get();
            for (int i = 0; i < 4; i++) press(main, 1000 + i * 500);
            assertNull("four presses", startedSos());
            press(main, 3000);
            Intent sos = startedSos();
            assertNotNull("five presses", sos);
            assertEquals(GuardService.SOURCE_VOLUME, sos.getStringExtra(SosActivity.EXTRA_SOURCE));
        }
    }

    /** Google Play Protect blocks downloads that contain any of these. The full version has only the first. */
    @Test
    public void downloadVersionHasNothingThatPlayProtectBlocks() throws Exception {
        android.content.pm.PackageInfo info = app.getPackageManager().getPackageInfo(app.getPackageName(),
                android.content.pm.PackageManager.GET_SERVICES | android.content.pm.PackageManager.GET_PERMISSIONS);
        boolean accessibility = false;
        for (android.content.pm.ServiceInfo service : info.services) {
            accessibility |= Manifest.permission.BIND_ACCESSIBILITY_SERVICE.equals(service.permission);
            assertFalse(Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE.equals(service.permission));
        }
        assertEquals(BuildConfig.VOLUME_EVERYWHERE, accessibility);
        for (String permission : info.requestedPermissions) {
            assertFalse(permission, permission.equals(Manifest.permission.READ_SMS)
                    || permission.equals(Manifest.permission.RECEIVE_SMS));
        }
    }

    /** Without these types Android stops the app when an SOS or a recording starts. */
    @Test
    public void servicesKeepTheirForegroundTypes() throws Exception {
        for (Class<?> service : new Class<?>[]{GuardService.class, com.example.girlssafety.tools.RecorderService.class}) {
            assertTrue(app.getPackageManager().getServiceInfo(new android.content.ComponentName(app, service), 0)
                    .getForegroundServiceType() != 0);
        }
    }

    /** Someone may have turned the service on in the full version and then installed the download version. */
    @Test
    public void onlyTheFullVersionOffersVolumeKeysEverywhere() throws IOException {
        android.provider.Settings.Secure.putString(app.getContentResolver(),
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                new android.content.ComponentName(app, SafetyAccessibilityService.class).flattenToString());
        assertEquals(BuildConfig.VOLUME_EVERYWHERE, new com.example.girlssafety.ui.Readiness(app).volumeTrigger);
        Activity check = Robolectric.buildActivity(ReadinessActivity.class,
                new Intent(app, ReadinessActivity.class).putExtra(ReadinessActivity.EXTRA_VOLUME, true)).setup().get();
        java.util.ArrayList<View> found = new java.util.ArrayList<>();
        check.getWindow().getDecorView().findViewsWithText(found, app.getString(R.string.volume_trigger_title),
                View.FIND_VIEWS_WITH_TEXT);
        assertEquals(BuildConfig.VOLUME_EVERYWHERE, !found.isEmpty());
        assertEquals(BuildConfig.VOLUME_EVERYWHERE, org.robolectric.shadows.ShadowDialog.getLatestDialog() != null);
        Activity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertEquals(app.getString(BuildConfig.VOLUME_EVERYWHERE ? R.string.volume_card_on : R.string.volume_card_in_app),
                ((TextView) main.findViewById(R.id.volume_status)).getText().toString());
        if (!BuildConfig.VOLUME_EVERYWHERE) {
            save(main, "Download-Home");
            save(check, "Download-Check");
        }
    }

    @Test
    public void switchedOffMeansOff() {
        store.setVolumeKeysInApp(false);
        Activity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 5; i++) press(main, 1000 + i * 500);
        assertNull(startedSos());
    }

    @Test
    public void practiceNeverStartsAnSos() throws IOException {
        Activity setup = Robolectric.buildActivity(OnboardingActivity.class).setup().get();
        View next = setup.findViewById(R.id.btn_next);
        next.performClick();
        next.performClick();
        assertEquals(2, ((ViewFlipper) setup.findViewById(R.id.steps)).getDisplayedChild());
        for (int i = 0; i < 5; i++) press(setup, 1000 + i * 500);
        assertEquals(app.getString(R.string.practice_done),
                ((TextView) setup.findViewById(R.id.practice_status)).getText().toString());
        assertNull(startedSos());
        assertNull(shadowOf(app).getNextStartedService());
        assertEquals(Live.Phase.IDLE, Live.phase);
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600));
        save(setup, "Practice");
        next.performClick();
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600));
        save(setup, "Permissions");
    }

    private static void save(Activity screen, String name) throws IOException {
        View root = screen.getWindow().getDecorView();
        Bitmap picture = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(picture));
        new File("build/screens/en").mkdirs();
        try (FileOutputStream out = new FileOutputStream("build/screens/en/" + name + ".png")) {
            picture.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
