package com.example.girlssafety;

import android.os.Bundle;
import android.view.View;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.util.HashSet;
import java.util.Set;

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
        TextInputEditText allergies = findViewById(R.id.allergies);
        TextInputEditText instructions = findViewById(R.id.instructions);
        ChipGroup people = findViewById(R.id.medical_people);
        Set<String> chosen = store.medicalPeople();
        for (Contact c : store.contacts()) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, people, false);
            chip.setTag(c.getId());
            chip.setText(c.getLabel());
            chip.setChecked(chosen.isEmpty() || chosen.contains(c.getId()));
            people.addView(chip);
        }
        share.setOnCheckedChangeListener((v, on) -> people.setVisibility(on ? View.VISIBLE : View.GONE));
        people.setVisibility(store.shareMedical() ? View.VISIBLE : View.GONE);
        if (savedInstanceState == null) {
            allergies.setText(store.allergies());
            instructions.setText(store.instructions());
            name.setText(store.name());
            blood.setText(store.bloodGroup());
            medical.setText(store.medicalNotes());
            share.setChecked(store.shareMedical());
        }
        findViewById(R.id.btn_save).setOnClickListener(v -> {
            Set<String> readers = new HashSet<>();
            for (int i = 0; i < people.getChildCount(); i++) {
                Chip chip = (Chip) people.getChildAt(i);
                if (chip.isChecked()) readers.add((String) chip.getTag());
            }
            if (share.isChecked() && people.getChildCount() > 0 && readers.isEmpty()) {
                toast(R.string.people_none);
                return;
            }
            // Everyone chosen also means everyone added later.
            if (readers.size() == people.getChildCount()) readers.clear();
            store.saveMedical(String.valueOf(allergies.getText()), String.valueOf(instructions.getText()), readers);
            store.saveProfile(String.valueOf(name.getText()), String.valueOf(blood.getText()),
                    String.valueOf(medical.getText()), share.isChecked());
            toast(R.string.saved);
            finish();
        });
    }
}
