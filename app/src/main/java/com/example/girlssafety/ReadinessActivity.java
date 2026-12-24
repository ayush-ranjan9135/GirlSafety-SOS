package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.AlertMessages;
import com.example.girlssafety.sos.Dispatch;
import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.sos.SmsSender;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.PermissionRequester;
import com.example.girlssafety.ui.Readiness;
import com.example.girlssafety.ui.RingView;
import com.example.girlssafety.ui.Rows;
import com.example.girlssafety.ui.SkyView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Shows what an alert depends on, fixes each item, and lets the user prove it with a test text. */
public class ReadinessActivity extends BaseActivity {
    /** Opens the question about the volume key trigger straight away. */
    public static final String EXTRA_VOLUME = "volume";

    private final Runnable refresh = this::refresh;
    private PermissionRequester permissions;
    private SafetyStore store;
    private ViewGroup page;
    private ViewGroup list;
    private boolean shown;
    private Dispatch test;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.readiness_title);
        permissions = new PermissionRequester(this);
        store = new SafetyStore(this);
        page = findViewById(R.id.list);
        if (BuildConfig.VOLUME_EVERYWHERE && savedInstanceState == null
                && getIntent().getBooleanExtra(EXTRA_VOLUME, false)) showVolumeTriggerDisclosure();
    }

    @Override
    protected void onStart() {
        super.onStart();
        Live.listen(refresh);
    }

    @Override
    protected void onStop() {
        Live.unlisten(refresh);
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        Readiness r = new Readiness(this);
        page.removeAllViews();
        View summary = getLayoutInflater().inflate(R.layout.view_readiness, page, false);
        RingView ring = summary.findViewById(R.id.ring);
        ((SkyView) summary.findViewById(R.id.sky)).setLights(r.contacts);
        if (shown) ring.setSegmentsNow(r.checks());
        else ring.setSegments(r.checks());
        shown = true;
        int total = r.checks().length;
        ((TextView) summary.findViewById(R.id.ready_count)).setText(getString(R.string.ready_count,
                total - r.problems(), total));
        ((TextView) summary.findViewById(R.id.ready_text)).setText(r.problems() == 0
                ? getString(R.string.status_ready)
                : getResources().getQuantityString(R.plurals.status_problems, r.problems(), r.problems()));
        page.addView(summary);
        Rows.header(page, R.string.ready_needed);
        list = Rows.card(page);
        item(r.contacts > 0, R.string.contacts_title, r.contacts > 0 ? getResources().getQuantityString(
                        R.plurals.status_contacts, r.contacts, r.contacts) : getString(R.string.status_no_contacts),
                v -> startActivity(new Intent(this, AddNumbersActivity.class)));
        item(r.sms, R.string.ready_sms, getString(R.string.ready_sms_text),
                r.sms ? null : v -> permissions.sms(this::refresh));
        item(r.location, R.string.ready_location, getString(R.string.ready_location_text),
                r.location ? null : v -> permissions.location(this::refresh));
        item(r.locationOn, R.string.ready_gps, getString(R.string.ready_gps_text),
                r.locationOn ? null : v -> open(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        item(r.notifications, R.string.ready_notifications, getString(R.string.ready_notifications_text),
                r.notifications ? null : v -> permissions.notifications(this::refresh));

        Rows.header(page, R.string.ready_recommended);
        list = Rows.card(page);
        if (BuildConfig.VOLUME_EVERYWHERE) {
            item(r.volumeTrigger, R.string.volume_trigger_title, getString(R.string.volume_trigger_summary),
                    v -> showVolumeTriggerDisclosure());
        }
        item(r.battery, R.string.ready_battery, getString(R.string.ready_battery_text),
                r.battery ? null : v -> open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        View row = Rows.add(list, R.drawable.ic_sms, getString(R.string.test_title), testStatus(),
                v -> confirmTest(r));
        if (test != null || store.flag("tested")) Rows.setIcon(row, R.drawable.ic_check_circle, testColor());

        Rows.header(page, R.string.ready_habits);
        list = Rows.card(page);
        habit("told", R.string.habit_told, R.string.habit_told_text);
        habit("tile", R.string.habit_tile, R.string.habit_tile_text);
        habit("reply", R.string.habit_plan, R.string.habit_plan_text);
    }

    private void item(boolean ok, int title, String text, View.OnClickListener fix) {
        View row = Rows.add(list, R.drawable.ic_check_circle, getString(title), text, fix);
        Rows.setIcon(row, ok ? R.drawable.ic_check_circle : R.drawable.ic_error, ok ? R.color.safe : R.color.warning);
        row.setContentDescription(getString(title) + ". "
                + getString(ok ? R.string.state_done : R.string.state_todo) + ". " + text);
    }

    private void habit(String key, int title, int text) {
        Rows.addSwitch(list, R.drawable.ic_check_circle, title, text, store.flag(key), on -> store.setFlag(key, on));
    }

    private int testColor() {
        return test == null || test.reachedNetwork() == test.recipients.size() ? R.color.safe
                : test.count(Dispatch.Status.FAILED) > 0 ? R.color.warning : R.color.on_surface_variant;
    }

    private String testStatus() {
        if (test == null) return getString(store.flag("tested") ? R.string.test_done : R.string.test_text);
        if (test.reachedNetwork() > 0) store.setFlag("tested", true);
        return getString(R.string.test_status, test.reachedNetwork(), test.recipients.size(),
                test.count(Dispatch.Status.DELIVERED), test.count(Dispatch.Status.FAILED));
    }

    private void confirmTest(Readiness r) {
        if (r.contacts == 0) {
            startActivity(new Intent(this, AddNumbersActivity.class));
        } else if (!r.sms) {
            permissions.sms(this::refresh);
        } else {
            new MaterialAlertDialogBuilder(this).setTitle(R.string.test_title)
                    .setMessage(getResources().getQuantityString(R.plurals.test_confirm, r.contacts, r.contacts))
                    .setPositiveButton(R.string.send_test, (d, w) -> {
                        if (GuardService.canSendSms(this)) {
                            test = SmsSender.send(this, store.contacts(), AlertMessages.test(store.name()), false);
                        }
                        refresh();
                    })
                    .setNegativeButton(R.string.cancel, null).show();
        }
    }

    /** Google Play requires this explanation, with a clear yes or no, before opening accessibility settings. */
    private void showVolumeTriggerDisclosure() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.volume_trigger_title)
                .setMessage(R.string.volume_disclosure)
                .setPositiveButton(R.string.agree_open_settings,
                        (d, w) -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton(R.string.no_thanks, null)
                .show();
    }
}
