package com.example.girlssafety;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

/** Starts Firebase with made-up settings, so tests can never reach the real project. */
public final class FakeFirebase {
    private FakeFirebase() {
    }

    public static void start(Context context) {
        if (!FirebaseApp.getApps(context).isEmpty()) return;
        FirebaseApp.initializeApp(context, new FirebaseOptions.Builder().setApplicationId("1:1:android:1")
                .setApiKey("test").setProjectId("test").build());
    }
}
