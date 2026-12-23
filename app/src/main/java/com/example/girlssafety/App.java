package com.example.girlssafety;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.Notifications;
import com.example.girlssafety.ui.Motion;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        SafetyStore store = new SafetyStore(this);
        AppCompatDelegate.setDefaultNightMode(store.theme());
        Motion.setReduced(store.lessMotion());
        Notifications.createChannels(this);
    }
}
