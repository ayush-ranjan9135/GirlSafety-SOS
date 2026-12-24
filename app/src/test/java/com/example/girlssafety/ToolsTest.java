package com.example.girlssafety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.tools.SirenActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;

import java.io.IOException;
import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
public class ToolsTest {
    @Test
    public void theScreenFlashStopsOnTapAndWhenLeaving() {
        ActivityController<SirenActivity> screen = Robolectric.buildActivity(SirenActivity.class).setup();
        ViewGroup content = screen.get().findViewById(android.R.id.content);
        int normal = content.getChildCount();
        screen.get().findViewById(R.id.btn_flash_screen).performClick();
        assertEquals(normal + 1, content.getChildCount());
        assertEquals(1f, screen.get().getWindow().getAttributes().screenBrightness, 0);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
        View light = content.getChildAt(normal);
        light.performClick();
        assertEquals(normal, content.getChildCount());
        assertEquals(-1f, screen.get().getWindow().getAttributes().screenBrightness, 0);
        screen.get().findViewById(R.id.btn_flash_screen).performClick();
        screen.pause().stop();
        assertEquals(normal, content.getChildCount());
        screen.destroy();
    }

    @Test
    public void signingOutRemovesTheCallersPicture() throws IOException {
        Application app = RuntimeEnvironment.getApplication();
        SafetyStore store = new SafetyStore(app);
        assertTrue(store.fakePicture().createNewFile());
        store.setFakeRingtone("content://media/1");
        store.clearAccount();
        assertFalse(store.fakePicture().exists());
        assertEquals("", store.fakeRingtone());
    }
}
