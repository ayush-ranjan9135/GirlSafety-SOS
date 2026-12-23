package com.example.girlssafety;

import android.os.Bundle;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

/** Name and optional medical details. Kept on this phone and only added to an SOS with consent. */
public class ProfileActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        setUpToolbar(R.string.profile_title);
        SafetyStore store = new SafetyStore(this);
        TextInputEditText name = findViewById(R.id.name);
        TextInputEditText blood = findViewById(R.id.blood);
        TextInputEditText medical = findViewById(R.id.medical);
        MaterialSwitch share = findViewById(R.id.share_medical);
        if (savedInstanceState == null) {
            name.setText(store.name());
            blood.setText(store.bloodGroup());
            medical.setText(store.medicalNotes());
            share.setChecked(store.shareMedical());
        }
        findViewById(R.id.btn_save).setOnClickListener(v -> {
            store.saveProfile(String.valueOf(name.getText()), String.valueOf(blood.getText()),
                    String.valueOf(medical.getText()), share.isChecked());
            toast(R.string.saved);
            finish();
        });
    }
}
