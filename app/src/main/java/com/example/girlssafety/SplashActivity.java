package com.example.girlssafety;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.example.girlssafety.data.ContactSync;
import com.example.girlssafety.data.SafetyStore;

/** Launcher entry. Goes straight on: a safety app must not make people wait for a splash screen. */
public class SplashActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // People who signed in with version 1 are already set up.
        boolean ready = new SafetyStore(this).onboarded() || ContactSync.isSignedIn();
        startActivity(new Intent(this, ready ? MainActivity.class : OnboardingActivity.class));
        finish();
    }
}
