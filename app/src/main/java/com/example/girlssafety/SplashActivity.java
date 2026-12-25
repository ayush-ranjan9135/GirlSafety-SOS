package com.example.girlssafety;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.SafetyStore;

/** Launcher entry. Goes straight on: a safety app must not make people wait for a splash screen. */
public class SplashActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // People who signed in with version 1 are already set up.
        SafetyStore store = new SafetyStore(this);
        boolean ready = store.onboarded() || AccountSync.isSignedIn();
        startActivity(ready ? new Intent(this, MainActivity.class)
                : store.introDone() ? LoginActivity.firstRun(this, LoginActivity.class)
                : new Intent(this, WelcomeActivity.class));
        finish();
    }
}
