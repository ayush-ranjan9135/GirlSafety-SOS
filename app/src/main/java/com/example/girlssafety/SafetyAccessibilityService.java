package com.example.girlssafety;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.sos.PressDetector;
import com.example.girlssafety.sos.SosActivity;

/**
 * Starts an SOS after four quick Volume Up presses in any app. It is configured to receive key presses only:
 * it gets no screen events and cannot read window content.
 */
public class SafetyAccessibilityService extends AccessibilityService {
    private final PressDetector detector = new PressDetector();

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // None are requested.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getRepeatCount() == 0 && detector.press(event.getEventTime())) {
            triggerSos();
        }
        // Never consume the key: volume keeps working normally.
        return false;
    }

    private void triggerSos() {
        GuardService.trigger(this, GuardService.SOURCE_VOLUME);
        // Shows the countdown. It also starts the service itself if Android refused the start above.
        startActivity(new Intent(this, SosActivity.class)
                .putExtra(SosActivity.EXTRA_SOURCE, GuardService.SOURCE_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
