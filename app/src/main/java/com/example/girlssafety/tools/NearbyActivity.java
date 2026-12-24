package com.example.girlssafety.tools;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.example.girlssafety.R;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.LocationCard;
import com.example.girlssafety.ui.PermissionRequester;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Finds help close by through the phone's maps app, which has current places and directions. */
public class NearbyActivity extends BaseActivity {
    private LocationCard location;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.nearby_title);
        ViewGroup list = findViewById(R.id.list);
        Rows.text(list, getString(R.string.nearby_intro));
        View card = getLayoutInflater().inflate(R.layout.card_location, list, false);
        list.addView(card);
        location = new LocationCard(this, new PermissionRequester(this), card);
        Rows.add(Rows.card(list), R.drawable.ic_grid, R.string.places_title, R.string.places_row, v -> openList());
        ViewGroup places = Rows.card(list);
        place(places, R.drawable.ic_shield, R.string.place_police, "police station");
        place(places, R.drawable.ic_hospital, R.string.place_hospital, "hospital");
        place(places, R.drawable.ic_hospital, R.string.place_pharmacy, "24 hour pharmacy");
        place(places, R.drawable.ic_map, R.string.place_transit, "metro or bus station");
        place(places, R.drawable.ic_people, R.string.place_support, "women support centre");
        Rows.text(list, getString(R.string.nearby_note));
        location.locate();
    }

    /** The list asks an outside service, so the user hears that before the first time. */
    private void openList() {
        SafetyStore store = new SafetyStore(this);
        Intent screen = new Intent(this, PlacesActivity.class);
        if (store.flag("places_ok")) {
            startActivity(screen);
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.places_title).setMessage(R.string.places_consent)
                .setPositiveButton(R.string.allow_and_continue, (d, w) -> {
                    store.setFlag("places_ok", true);
                    startActivity(screen);
                })
                .setNegativeButton(R.string.not_now, null).show();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (location.fix() == null) location.locate();
    }

    private void place(ViewGroup list, int icon, int title, String query) {
        Rows.add(list, icon, title, 0, v -> {
            // 0,0 tells maps apps to search around the phone's own position.
            String center = location.fix() == null ? "0,0" : location.coordinates();
            open(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + center + "?q=" + Uri.encode(query))));
        });
    }
}
