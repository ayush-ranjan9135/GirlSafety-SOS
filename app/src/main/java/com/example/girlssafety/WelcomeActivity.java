package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.ui.SkyView;
import com.google.android.material.button.MaterialButton;

/** The first screen after installing: watch the introduction or go straight on. Shown until one of them is done. */
public class WelcomeActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);
        ((SkyView) findViewById(R.id.sky)).setLights(12);
        findViewById(R.id.btn_watch).setOnClickListener(v -> startActivity(new Intent(this, IntroActivity.class)));
        findViewById(R.id.btn_later).setOnClickListener(v -> {
            new SafetyStore(this).setIntroDone();
            startActivity(LoginActivity.firstRun(this, LoginActivity.class));
        });
        findViewById(R.id.btn_danger).setOnClickListener(v -> dial(getString(R.string.emergency_number)));
        if (!hasRoom()) shrinkPicture();
        makeRoom();
        if (savedInstanceState == null) Motion.enter((ViewGroup) findViewById(R.id.welcome_greeting));
    }

    @Override
    protected void onStart() {
        super.onStart();
        ((MaterialButton) findViewById(R.id.btn_watch)).setText(new SafetyStore(this).introScene() > 0
                ? R.string.intro_continue : R.string.intro_watch);
    }

    @Override
    protected boolean keepsClearOfBars() {
        return false;
    }

    /** With large text or on a small phone, the choices matter more than the picture. */
    private void shrinkPicture() {
        float density = getResources().getDisplayMetrics().density;
        View logo = findViewById(R.id.welcome_logo);
        logo.getLayoutParams().width = logo.getLayoutParams().height = Math.round(64 * density);
        View greeting = findViewById(R.id.welcome_greeting);
        greeting.setPadding(greeting.getPaddingLeft(), Math.round(16 * density), greeting.getPaddingRight(),
                Math.round(100 * density));
    }

    private void makeRoom() {
        View greeting = findViewById(R.id.welcome_greeting);
        View choices = findViewById(R.id.welcome_choices);
        WindowCompat.getInsetsController(getWindow(), greeting).setAppearanceLightStatusBars(false);
        int side = greeting.getPaddingLeft();
        int top = greeting.getPaddingTop();
        int bottom = choices.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.welcome_scroll), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            greeting.setPadding(side + bars.left, top + bars.top, side + bars.right, greeting.getPaddingBottom());
            choices.setPadding(side + bars.left, choices.getPaddingTop(), side + bars.right, bottom + bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
