package com.example.girlssafety.tools;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.VisibleForTesting;

import com.example.girlssafety.R;
import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.Locator;
import com.example.girlssafety.data.Places;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Help nearby as a list with distance, phone number and directions. The data comes from OpenStreetMap. */
public class PlacesActivity extends BaseActivity {
    private static final int[] NAMES = {R.string.place_police, R.string.place_hospital, R.string.place_pharmacies,
            R.string.place_ambulance, R.string.place_support};
    private static final int[] ICONS = {R.drawable.ic_shield, R.drawable.ic_hospital, R.drawable.ic_hospital,
            R.drawable.ic_bell, R.drawable.ic_people};

    private final Map<Places.Kind, List<Places.Place>> found = new EnumMap<>(Places.Kind.class);
    private Places.Kind kind = Places.Kind.POLICE;
    private LinearLayout results;
    private Fix fix;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.nearby_title);
        ViewGroup list = findViewById(R.id.list);
        ChipGroup kinds = new ChipGroup(this);
        kinds.setSingleSelection(true);
        kinds.setSelectionRequired(true);
        int side = getResources().getDimensionPixelSize(R.dimen.page_side);
        kinds.setPadding(side, 0, side, 0);
        for (Places.Kind each : Places.Kind.values()) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, kinds, false);
            chip.setId(View.generateViewId());
            chip.setText(NAMES[each.ordinal()]);
            kinds.addView(chip);
            if (each == kind) kinds.check(chip.getId());
            chip.setOnClickListener(v -> {
                kind = each;
                load();
            });
        }
        list.addView(kinds);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        results.setPadding(0, getResources().getDimensionPixelSize(R.dimen.gap), 0, 0);
        list.addView(results);
        load();
    }

    private void load() {
        if (found.containsKey(kind)) {
            show(found.get(kind));
            return;
        }
        message(R.drawable.ic_timer, R.string.places_searching, 0, null);
        if (fix != null) {
            search();
            return;
        }
        Locator.locate(this, 15_000, position -> {
            if (isDestroyed()) return;
            fix = position;
            if (fix == null) message(R.drawable.ic_error, R.string.where_not_found, R.string.places_retry, v -> load());
            else search();
        });
    }

    private void search() {
        Places.Kind asked = kind;
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        boolean hindi = locale.getLanguage().equals("hi") && !locale.getScript().equals("Latn");
        Places.find(asked, fix.latitude, fix.longitude, hindi, places -> {
            if (isDestroyed()) return;
            if (places != null) found.put(asked, places);
            if (asked != kind) return;
            if (places == null) message(R.drawable.ic_error, R.string.places_failed, R.string.places_retry, v -> load());
            else show(places);
        });
    }

    private void message(int icon, int title, int text, View.OnClickListener action) {
        results.removeAllViews();
        Rows.add(Rows.card(results), icon, title, text, action);
    }

    @VisibleForTesting
    public void show(List<Places.Place> places) {
        if (places.isEmpty()) {
            message(ICONS[kind.ordinal()], R.string.places_none, R.string.places_none_text,
                    v -> startActivity(new Intent(this, HelplinesActivity.class)));
        } else {
            results.removeAllViews();
            ViewGroup card = Rows.card(results);
            for (Places.Place place : places) {
                List<String> about = new ArrayList<>();
                about.add(distance(place.meters));
                if (place.alwaysOpen) about.add(getString(R.string.places_always_open));
                if (!place.phone.isEmpty()) about.add(place.phone);
                Rows.add(card, ICONS[kind.ordinal()], name(place), String.join(" · ", about), v -> open(place));
            }
        }
        Rows.text(results, getString(R.string.places_note));
    }

    private String name(Places.Place place) {
        return place.name.isEmpty() ? getString(R.string.places_no_name) : place.name;
    }

    private String distance(double meters) {
        if (meters < 950) return getString(R.string.places_meters, Math.max(50, Math.round(meters / 50) * 50));
        NumberFormat number = NumberFormat.getInstance();
        number.setMaximumFractionDigits(1);
        return getString(R.string.places_kilometers, number.format(meters / 1000));
    }

    private void open(Places.Place place) {
        StringBuilder about = new StringBuilder(getString(R.string.places_straight, distance(place.meters)));
        if (!place.address.isEmpty()) about.append('\n').append(place.address);
        if (!place.phone.isEmpty()) about.append('\n').append(place.phone);
        if (!place.changed.isEmpty()) about.append("\n\n").append(getString(R.string.places_changed, place.changed));
        String at = String.format(Locale.US, "%.6f,%.6f", place.latitude, place.longitude);
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this).setTitle(name(place)).setMessage(about)
                .setPositiveButton(R.string.places_directions, (d, w) -> open(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("geo:" + at + "?q=" + at + Uri.encode("(" + name(place) + ")")))));
        if (!place.phone.isEmpty()) dialog.setNeutralButton(R.string.call, (d, w) -> dial(place.phone));
        dialog.setNegativeButton(R.string.back, null).show();
    }
}
