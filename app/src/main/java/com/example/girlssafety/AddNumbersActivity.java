package com.example.girlssafety;

import android.os.Bundle;

import com.example.girlssafety.ui.BaseActivity;

/** Trusted contacts as a screen of its own, for setup and for fixing an alert that has nobody to text. */
public class AddNumbersActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_host);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction().add(R.id.fragments, new ContactsFragment()).commit();
        }
    }
}
