package com.example.girlssafety.ui;

import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.example.girlssafety.R;
import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.Locator;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.sos.SessionActivity;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/** Shows where the phone is, says plainly what is wrong when it cannot, and offers the one step that fixes it. */
public final class LocationCard {
    private final BaseActivity activity;
    private final PermissionRequester permissions;
    private final View card;
    private final TextView text;
    private final Button main;
    private final LocationView picture;
    private Fix fix;
    private boolean searching;

    public LocationCard(BaseActivity activity, PermissionRequester permissions, View card) {
        this.activity = activity;
        this.permissions = permissions;
        this.card = card;
        text = card.findViewById(R.id.location_text);
        main = card.findViewById(R.id.location_main);
        picture = card.findViewById(R.id.location_view);
        card.findViewById(R.id.location_share).setOnClickListener(v ->
                activity.startActivity(SessionActivity.intent(activity, SafetySession.SHARE)));
        idle();
    }

    public Fix fix() {
        return fix;
    }

    public String coordinates() {
        return String.format(Locale.US, "%.5f,%.5f", fix.latitude, fix.longitude);
    }

    private void idle() {
        picture.setState(LocationView.State.IDLE, 0);
        show(activity.getString(R.string.where_idle), R.string.find_me, this::locate);
    }

    private void show(CharSequence message, int button, Runnable action) {
        card.findViewById(R.id.location_progress).setVisibility(searching ? View.VISIBLE : View.INVISIBLE);
        text.setText(message);
        main.setEnabled(!searching);
        main.setText(button);
        main.setOnClickListener(v -> action.run());
    }

    /** Looks once. The app never follows the phone just because this card is on screen. */
    public void locate() {
        if (searching) return;
        if (!Locator.hasPermission(activity)) {
            picture.setState(LocationView.State.BLOCKED, 0);
            show(activity.getString(R.string.where_denied), R.string.allow_location,
                    () -> permissions.location(() -> {
                        if (Locator.hasPermission(activity)) locate();
                    }));
            return;
        }
        if (!Locator.isEnabled(activity)) {
            picture.setState(LocationView.State.BLOCKED, 0);
            show(activity.getString(R.string.location_off), R.string.open_settings,
                    () -> activity.open(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
            return;
        }
        searching = true;
        picture.setState(LocationView.State.SEARCHING, 0);
        show(activity.getString(R.string.locating_text_short), R.string.find_me, this::locate);
        Locator.locate(activity, 15_000, found -> {
            searching = false;
            if (activity.isDestroyed()) return;
            fix = found;
            picture.setState(found == null ? LocationView.State.IDLE : LocationView.State.FOUND,
                    found == null ? 0 : found.accuracyMeters);
            if (found == null) {
                show(activity.getString(R.string.where_not_found), R.string.find_me, this::locate);
                return;
            }
            String time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(found.timeMs));
            show(coordinates() + "\n" + activity.getString(found.isFresh(System.currentTimeMillis())
                                    ? R.string.location_now : R.string.location_old,
                            time, Math.max(1, Math.round(found.accuracyMeters))),
                    R.string.open_maps, () -> activity.open(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("geo:" + coordinates() + "?q=" + coordinates()))));
        });
    }

    /** After a trip to settings the old message may no longer be true. */
    public void onReturn() {
        if (fix == null && !searching) idle();
    }
}
