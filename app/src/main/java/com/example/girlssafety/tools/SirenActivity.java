package com.example.girlssafety.tools;

import android.os.Bundle;

import com.example.girlssafety.R;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.RingView;
import com.google.android.material.button.MaterialButton;

public class SirenActivity extends BaseActivity {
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
        refresh();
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
