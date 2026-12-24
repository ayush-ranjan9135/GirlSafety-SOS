package com.example.girlssafety.tools;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import androidx.activity.OnBackPressedCallback;

import com.example.girlssafety.R;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.ui.RingView;
import com.google.android.material.button.MaterialButton;

public class SirenActivity extends BaseActivity {
    /** One flash a second. More than three can trigger seizures. */
    private static final long BLINK_MS = 500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable blink = this::blink;
    private View light;
    private boolean white = true;
    private OnBackPressedCallback back;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_siren);
        setUpToolbar(R.string.siren_title);
        setVolumeControlStream(android.media.AudioManager.STREAM_ALARM);
        findViewById(R.id.btn_siren).setOnClickListener(v -> {
            if (SirenPlayer.isPlaying()) SirenPlayer.stop(this);
            else SirenPlayer.start(this);
            refresh();
        });
        findViewById(R.id.btn_torch).setOnClickListener(v -> {
            if (!SirenPlayer.setTorch(this, !SirenPlayer.isTorchOn())) toast(R.string.no_flash);
            refresh();
        });
        findViewById(R.id.btn_flash_screen).setOnClickListener(v -> startFlashing());
        back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                stopFlashing();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, back);
        refresh();
    }

    /** Lights up the whole screen, for phones without a flash or to be seen from the front. */
    private void startFlashing() {
        if (light != null) return;
        light = new View(this);
        light.setBackgroundColor(Color.WHITE);
        light.setContentDescription(getString(R.string.screen_flash_stop));
        light.setOnClickListener(v -> stopFlashing());
        addContentView(light, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        screen(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        back.setEnabled(true);
        toast(R.string.screen_flash_stop);
        if (Motion.isOn()) handler.postDelayed(blink, BLINK_MS);
    }

    private void blink() {
        white = !white;
        light.setBackgroundColor(white ? Color.WHITE : Color.BLACK);
        handler.postDelayed(blink, BLINK_MS);
    }

    private void stopFlashing() {
        if (light == null) return;
        handler.removeCallbacks(blink);
        ((ViewGroup) light.getParent()).removeView(light);
        light = null;
        white = true;
        screen(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        back.setEnabled(false);
    }

    private void screen(float brightness) {
        WindowManager.LayoutParams window = getWindow().getAttributes();
        window.screenBrightness = brightness;
        getWindow().setAttributes(window);
    }

    @Override
    protected void onStop() {
        stopFlashing();
        super.onStop();
    }

    private void refresh() {
        MaterialButton siren = findViewById(R.id.btn_siren);
        boolean playing = SirenPlayer.isPlaying();
        siren.setText(playing ? R.string.siren_stop : R.string.siren_start);
        RingView ring = findViewById(R.id.ring);
        ring.setColors(R.color.surface_variant, R.color.primary, R.color.primary);
        ring.setHaloColor(R.color.primary);
        ring.setFraction(playing ? 1 : 0);
        ring.setBreathing(playing);
        MaterialButton torch = findViewById(R.id.btn_torch);
        torch.setText(SirenPlayer.isTorchOn() ? R.string.torch_off : R.string.torch_on);
    }

    @Override
    protected void onDestroy() {
        // Leaving the screen must not leave a siren running with no visible way to stop it.
        if (isFinishing()) {
            SirenPlayer.stop(this);
            if (SirenPlayer.isTorchOn()) SirenPlayer.setTorch(this, false);
        }
        super.onDestroy();
    }
}
