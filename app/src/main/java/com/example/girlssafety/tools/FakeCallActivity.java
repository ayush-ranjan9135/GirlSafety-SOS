package com.example.girlssafety.tools;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.format.DateUtils;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;

import com.example.girlssafety.R;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.io.IOException;

/**
 * Imitates an incoming call as an excuse to leave. While waiting it shows a black screen, so the phone looks
 * locked and the call can ring without Android's restrictions on opening screens from the background.
 */
public class FakeCallActivity extends BaseActivity {
    private static final int[] DELAYS = {0, 10, 30, 60, 300};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ring = this::ring;
    private final Runnable tick = this::tick;
    private MediaPlayer player;
    private Vibrator vibrator;
    private SafetyStore store;
    private ChipGroup delays;
    private long answeredAt;
    private OnBackPressedCallback back;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fake_call);
        setUpToolbar(R.string.fake_call_title);
        store = new SafetyStore(this);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        setVolumeControlStream(android.media.AudioManager.STREAM_RING);

        TextInputEditText name = findViewById(R.id.caller_name);
        name.setText(store.fakeCaller().isEmpty() ? getString(R.string.fake_caller_default) : store.fakeCaller());
        delays = findViewById(R.id.delays);
        for (int seconds : DELAYS) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, delays, false);
            chip.setId(View.generateViewId());
            chip.setTag(seconds);
            chip.setText(seconds == 0 ? getString(R.string.now) : seconds < 60
                    ? getString(R.string.seconds, seconds) : getString(R.string.minutes, seconds / 60));
            delays.addView(chip);
            if (seconds == 10) delays.check(chip.getId());
        }
        findViewById(R.id.btn_start).setOnClickListener(v -> schedule());
        findViewById(R.id.btn_answer).setOnClickListener(v -> answer());
        findViewById(R.id.btn_decline).setOnClickListener(v -> finish());
        findViewById(R.id.btn_hang_up).setOnClickListener(v -> finish());
        back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                reset();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, back);
    }

    private void schedule() {
        TextInputEditText field = findViewById(R.id.caller_name);
        String name = String.valueOf(field.getText()).trim();
        store.setFakeCaller(name);
        if (name.isEmpty()) name = getString(R.string.fake_caller_default);
        ((TextView) findViewById(R.id.incoming_name)).setText(name);
        ((TextView) findViewById(R.id.call_name)).setText(name);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        field.clearFocus();
        androidx.core.view.WindowCompat.getInsetsController(getWindow(), field)
                .hide(androidx.core.view.WindowInsetsCompat.Type.ime());
        back.setEnabled(true);
        show(R.id.waiting);
        int seconds = (int) delays.findViewById(delays.getCheckedChipId()).getTag();
        handler.postDelayed(ring, seconds * 1000L);
    }

    private void show(int visible) {
        for (int id : new int[]{R.id.setup, R.id.waiting, R.id.incoming, R.id.in_call}) {
            findViewById(id).setVisibility(id == visible ? View.VISIBLE : View.GONE);
        }
        boolean setup = visible == R.id.setup;
        findViewById(R.id.root).setBackgroundColor(getColor(setup ? R.color.background
                : visible == R.id.waiting ? R.color.black : R.color.call_background));
        WindowManager.LayoutParams window = getWindow().getAttributes();
        window.screenBrightness = visible == R.id.waiting ? 0.01f
                : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(window);
        androidx.core.view.WindowInsetsControllerCompat bars =
                androidx.core.view.WindowCompat.getInsetsController(getWindow(), findViewById(R.id.root));
        if (visible == R.id.waiting) {
            bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        } else {
            bars.show(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        }
        boolean night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        bars.setAppearanceLightStatusBars(setup && !night);
    }

    private void ring() {
        show(R.id.incoming);
        player = new MediaPlayer();
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());
            player.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (IOException | IllegalStateException | SecurityException e) {
            releasePlayer(); // No ringtone set: the screen and vibration still work.
        }
        vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 1000, 1000}, 0));
    }

    private void answer() {
        silence();
        answeredAt = SystemClock.elapsedRealtime();
        show(R.id.in_call);
        tick();
    }

    private void tick() {
        ((TextView) findViewById(R.id.call_time)).setText(
                DateUtils.formatElapsedTime((SystemClock.elapsedRealtime() - answeredAt) / 1000));
        handler.postDelayed(tick, 1000);
    }

    private void silence() {
        releasePlayer();
        vibrator.cancel();
    }

    private void releasePlayer() {
        if (player != null) player.release();
        player = null;
    }

    private void reset() {
        handler.removeCallbacksAndMessages(null);
        silence();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        back.setEnabled(false);
        show(R.id.setup);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        silence();
        super.onDestroy();
    }
}
