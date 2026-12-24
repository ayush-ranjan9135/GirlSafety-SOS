package com.example.girlssafety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.content.Intent;
import android.os.Looper;

import com.example.girlssafety.data.Evidence;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.tools.EvidenceActivity;
import com.example.girlssafety.tools.RecorderService;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.PermissionRequester;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
public class RecorderTest {
    private final Application app = RuntimeEnvironment.getApplication();

    @Test
    public void nothingIsRecordedBeforeTheUserAgreed() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        SafetyStore store = new SafetyStore(app);
        store.clearAll();
        BaseActivity screen = Robolectric.buildActivity(EvidenceActivity.class).create().get();
        PermissionRequester permissions = null;
        EvidenceActivity.toggle(screen, permissions);
        assertNull(shadowOf(app).getNextStartedService());
        androidx.appcompat.app.AlertDialog question = (androidx.appcompat.app.AlertDialog) ShadowDialog.getLatestDialog();
        assertNotNull(question);
        question.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(store.evidenceAgreed());
        Intent started = shadowOf(app).getNextStartedService();
        assertEquals(RecorderService.class.getName(), started.getComponent().getClassName());
    }

    /** The test environment has no key store, which is one way in which a recording can fail. */
    @Test
    public void aFailureIsReportedAndLeavesNothingRunning() {
        ServiceController<RecorderService> service = Robolectric.buildService(RecorderService.class,
                new Intent(app, RecorderService.class)).create();
        service.startCommand(0, 1);
        assertTrue(RecorderService.hasFailed());
        assertNotNull("the notification came first", shadowOf(service.get()).getLastForegroundNotification());
        assertTrue(shadowOf(service.get()).isStoppedBySelf());
        service.destroy();
        assertEquals(0, RecorderService.startedAt());
        assertFalse(Evidence.list(app).stream().anyMatch(file -> file.length() > 0));
    }
}
