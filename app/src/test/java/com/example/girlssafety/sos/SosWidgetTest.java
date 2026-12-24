package com.example.girlssafety.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.example.girlssafety.R;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class SosWidgetTest {
    private Application app;
    private SafetyStore store;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        store = new SafetyStore(app);
        store.clearAll();
    }

    private View widget() {
        return SosWidget.views(app).apply(app, new FrameLayout(app));
    }

    private String title() {
        return ((TextView) widget().findViewById(R.id.widget_title)).getText().toString();
    }

    @Test
    public void theButtonOpensTheCountdownAndSendsNothingItself() {
        widget().findViewById(R.id.widget_sos).performClick();
        Intent opened = shadowOf(app).getNextStartedActivity();
        assertEquals(SosActivity.class.getName(), opened.getComponent().getClassName());
        assertEquals(GuardService.SOURCE_WIDGET, opened.getStringExtra(SosActivity.EXTRA_SOURCE));
    }

    @Test
    public void aTouchByMistakeCanAlwaysBeCancelled() {
        store.setCountdownSeconds(0);
        assertTrue(GuardService.countdownSeconds(store, GuardService.SOURCE_WIDGET) >= 3);
        store.setCountdownSeconds(10);
        assertEquals(10, GuardService.countdownSeconds(store, GuardService.SOURCE_WIDGET));
    }

    @Test
    public void showsWhatIsRunning() {
        assertEquals(app.getString(R.string.widget_hint), title());
        SafetySession journey = new SafetySession();
        journey.type = SafetySession.JOURNEY;
        journey.to = "Secret place";
        journey.startedAt = System.currentTimeMillis();
        journey.endsAt = journey.startedAt + 600_000;
        store.saveSession(journey);
        assertEquals(app.getString(R.string.notif_journey_title), title());
        assertEquals(View.VISIBLE, widget().findViewById(R.id.widget_time).getVisibility());
        journey.missedAt = System.currentTimeMillis();
        store.saveSession(journey);
        assertEquals(app.getString(R.string.not_confirmed_title), title());
        assertEquals(View.GONE, widget().findViewById(R.id.widget_time).getVisibility());
        store.saveSession(null);
        assertEquals(app.getString(R.string.widget_hint), title());
    }
}
