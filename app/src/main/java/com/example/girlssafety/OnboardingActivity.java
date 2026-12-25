package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.ViewFlipper;

import androidx.activity.OnBackPressedCallback;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.sos.PressDetector;
import com.example.girlssafety.ui.PermissionRequester;
import com.example.girlssafety.ui.PressDotsView;
import com.example.girlssafety.ui.Readiness;
import com.example.girlssafety.ui.SkyView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;

/** Four short steps: what the app does, your name, the volume key pattern, and the permissions an alert needs. */
public class OnboardingActivity extends BaseActivity {
    private static final int PRACTICE = 2;
    private static final int LAST_STEP = 3;

    private final PressDetector detector = new PressDetector();
    private PressDotsView dots;
    private boolean practised;

    private ViewFlipper steps;
    private Button next;
    private PermissionRequester permissions;
    private OnBackPressedCallback back;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        permissions = new PermissionRequester(this);
        steps = findViewById(R.id.steps);
        next = findViewById(R.id.btn_next);
        back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                show(step(-1));
            }
        };
        getOnBackPressedDispatcher().addCallback(this, back);
        ((SkyView) findViewById(R.id.sky)).setLights(7);
        dots = findViewById(R.id.practice_dots);
        dots.setDoneColor(R.color.safe);
        next.setOnClickListener(v -> onNext());
        findViewById(R.id.btn_skip).setOnClickListener(v -> finishOnboarding());
        findViewById(R.id.btn_have_account).setOnClickListener(v -> {
            // Usually opened from there, so go back to it instead of opening it twice.
            startActivity(LoginActivity.firstRun(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        });
        if (AccountSync.isSignedIn()) findViewById(R.id.btn_have_account).setVisibility(View.GONE);
        if (savedInstanceState == null) {
            ((TextInputEditText) findViewById(R.id.name)).setText(new SafetyStore(this).name());
        }
        show(savedInstanceState == null ? 0 : savedInstanceState.getInt("step"));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("step", steps.getDisplayedChild());
    }

    /**
     * The step before or after this one. Practice is left out when the volume key trigger is already on, because
     * the presses would then start a real SOS.
     */
    private int step(int by) {
        int step = steps.getDisplayedChild() + by;
        return step == PRACTICE && new Readiness(this).volumeTrigger ? step + by : step;
    }

    /** Practice only: nothing is sent, and the volume stays as it is. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP || steps.getDisplayedChild() != PRACTICE) {
            return super.onKeyDown(keyCode, event);
        }
        if (event.getRepeatCount() > 0 || practised) return true;
        practised = detector.press(event.getEventTime());
        if (practised) {
            dots.complete();
            dots.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            ((TextView) findViewById(R.id.practice_status)).setText(R.string.practice_done);
        } else {
            dots.setCount(detector.progress());
        }
        return true;
    }

    private void show(int step) {
        int from = steps.getDisplayedChild();
        if (Motion.isOn() && step != from) {
            steps.setInAnimation(this, step > from ? R.anim.page_open_enter : R.anim.page_close_enter);
            steps.setOutAnimation(this, step > from ? R.anim.page_open_exit : R.anim.page_close_exit);
        }
        steps.setDisplayedChild(step);
        LinearProgressIndicator progress = findViewById(R.id.step_progress);
        progress.setProgressCompat(100 * (step + 1), Motion.isOn());
        back.setEnabled(step > 0);
        next.setText(step == LAST_STEP ? R.string.allow_and_continue : R.string.next);
        ((TextView) findViewById(R.id.step_label)).setText(getString(R.string.step_of, step + 1, LAST_STEP + 1));
    }

    private void onNext() {
        int step = steps.getDisplayedChild();
        if (step == 1) {
            TextInputEditText name = findViewById(R.id.name);
            SafetyStore store = new SafetyStore(this);
            store.saveProfile(String.valueOf(name.getText()), store.bloodGroup(), store.medicalNotes(),
                    store.shareMedical());
        }
        if (step < LAST_STEP) {
            show(step(1));
        } else {
            permissions.sms(() -> permissions.location(() -> {
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    permissions.notifications(this::finishOnboarding);
                } else {
                    finishOnboarding();
                }
            }));
        }
    }

    private void finishOnboarding() {
        SafetyStore store = new SafetyStore(this);
        store.setOnboarded();
        // The welcome and account screens are left behind, so Back from home leaves the app.
        Intent home = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivities(store.contacts().isEmpty()
                ? new Intent[]{home, new Intent(this, AddNumbersActivity.class)} : new Intent[]{home});
        finish();
    }
}
