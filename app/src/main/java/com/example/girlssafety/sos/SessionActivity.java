package com.example.girlssafety.sos;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.TextView;

import com.example.girlssafety.AddNumbersActivity;
import com.example.girlssafety.R;
import com.example.girlssafety.data.Locator;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.PermissionRequester;
import com.example.girlssafety.ui.RingView;
import com.example.girlssafety.ui.SkyView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DateFormat;
import java.util.Date;

/** Sets up and shows a check-in timer or a location share. Only one can run at a time. */
public class SessionActivity extends BaseActivity {
    private static final String EXTRA_TYPE = "type";
    private static final int[] DURATIONS = {15, 30, 60, 120, 240, 480};
    private static final int[] INTERVALS = {10, 15, 30};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;
    private final Runnable tick = this::tick;
    private PermissionRequester permissions;
    private SafetyStore store;
    private int type;
    private ChipGroup durations;
    private ChipGroup intervals;
    private MaterialSwitch inform;

    public static Intent intent(Context context, int type) {
        return new Intent(context, SessionActivity.class).putExtra(EXTRA_TYPE, type);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_session);
        permissions = new PermissionRequester(this);
        store = new SafetyStore(this);
        SafetySession running = store.session();
        type = running != null ? running.type : getIntent().getIntExtra(EXTRA_TYPE, SafetySession.CHECK_IN);
        boolean checkIn = type == SafetySession.CHECK_IN;
        setUpToolbar(checkIn ? R.string.checkin_title : R.string.share_title);

        ((TextView) findViewById(R.id.intro)).setText(checkIn ? R.string.checkin_intro : R.string.share_intro);
        ((TextView) findViewById(R.id.duration_label)).setText(checkIn
                ? R.string.checkin_duration : R.string.share_duration);
        findViewById(R.id.note_layout).setVisibility(checkIn ? View.VISIBLE : View.GONE);
        inform = findViewById(R.id.inform);
        inform.setVisibility(checkIn ? View.VISIBLE : View.GONE);
        inform.setOnCheckedChangeListener((v, on) -> showIntervals());

        durations = findViewById(R.id.durations);
        for (int minutes : DURATIONS) addChip(durations, minutes, minutes == 30);
        intervals = findViewById(R.id.intervals);
        for (int minutes : INTERVALS) addChip(intervals, minutes, minutes == 15);
        showIntervals();

        MaterialButton start = findViewById(R.id.btn_start);
        start.setText(checkIn ? R.string.checkin_start : R.string.share_start);
        start.setOnClickListener(v -> start());
        MaterialButton stop = findViewById(R.id.btn_stop);
        stop.setText(checkIn ? R.string.im_safe : R.string.stop_sharing);
        stop.setOnClickListener(v -> GuardService.stopSession(this));
        findViewById(R.id.btn_extend).setOnClickListener(v -> GuardService.extendSession(this));
    }

    private void addChip(ChipGroup group, int minutes, boolean checked) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, group, false);
        chip.setId(View.generateViewId());
        chip.setTag(minutes);
        chip.setText(duration(minutes));
        group.addView(chip);
        if (checked) group.check(chip.getId());
    }

    private String duration(int minutes) {
        return minutes < 60 ? getString(R.string.minutes, minutes)
                : getResources().getQuantityString(R.plurals.hours, minutes / 60, minutes / 60);
    }

    private int selected(ChipGroup group) {
        return (int) group.findViewById(group.getCheckedChipId()).getTag();
    }

    private boolean informs() {
        return type == SafetySession.SHARE || inform.isChecked();
    }

    private void showIntervals() {
        int visibility = informs() ? View.VISIBLE : View.GONE;
        intervals.setVisibility(visibility);
        findViewById(R.id.interval_label).setVisibility(visibility);
        findViewById(R.id.sms_cost).setVisibility(visibility);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Live.listen(refresh);
        GuardService.resumeIfNeeded(this, true);
        refresh();
        tick();
    }

    @Override
    protected void onStop() {
        Live.unlisten(refresh);
        handler.removeCallbacks(tick);
        super.onStop();
    }

    private void start() {
        if (store.contacts().isEmpty()) {
            new MaterialAlertDialogBuilder(this).setMessage(R.string.session_needs_contacts)
                    .setPositiveButton(R.string.add_contact,
                            (d, w) -> startActivity(new Intent(this, AddNumbersActivity.class)))
                    .setNegativeButton(R.string.not_now, null).show();
        } else if (!GuardService.canSendSms(this)) {
            permissions.sms(() -> {
                if (GuardService.canSendSms(this)) start();
                else toast(R.string.session_needs_sms);
            });
        } else if (!Locator.hasPermission(this)) {
            // Also required for Android to let the timer keep running in the background.
            permissions.location(() -> {
                if (Locator.hasPermission(this)) start();
                else toast(R.string.session_needs_location);
            });
        } else {
            SafetySession session = new SafetySession();
            session.type = type;
            TextInputEditText note = findViewById(R.id.note);
            session.note = type == SafetySession.CHECK_IN
                    ? String.valueOf(note.getText()).trim().replace('\n', ' ') : "";
            session.startedAt = System.currentTimeMillis();
            session.endsAt = session.startedAt + selected(durations) * 60_000L;
            session.contactsInformed = informs();
            session.intervalMinutes = informs() ? selected(intervals) : 0;
            GuardService.startSession(this, session);
            refresh();
        }
    }

    private void tick() {
        SafetySession session = store.session();
        if (session != null) {
            long left = session.endsAt - System.currentTimeMillis();
            TextView time = findViewById(R.id.time_left);
            time.setText(DateUtils.formatElapsedTime(Math.max(0, left) / 1000));
            RingView ring = findViewById(R.id.ring);
            ring.setColors(R.color.hero_chip, R.color.ring_on, R.color.ring_on);
            ring.setFraction(left / (float) Math.max(1, session.endsAt - session.startedAt));
            if (left <= 0 && type == SafetySession.CHECK_IN) {
                long grace = Math.max(0, left + SafetySession.GRACE_MS) / 1000;
                ((TextView) findViewById(R.id.running_text)).setText(getString(R.string.grace_text, grace));
            }
        }
        handler.postDelayed(tick, 1000);
    }

    private void refresh() {
        SafetySession session = store.session();
        boolean running = session != null;
        findViewById(R.id.setup).setVisibility(running ? View.GONE : View.VISIBLE);
        findViewById(R.id.running).setVisibility(running ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_start).setVisibility(running ? View.GONE : View.VISIBLE);
        TextView texts = findViewById(R.id.text_status);
        Dispatch last = Live.sessionDispatch;
        texts.setVisibility(last == null ? View.GONE : View.VISIBLE);
        if (last != null) {
            String line = getString(R.string.session_text_status, last.reachedNetwork(), last.recipients.size());
            if (running && Live.sessionFix != null) {
                line += "\n" + getString(R.string.session_location_time,
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(Live.sessionFix.timeMs)));
            }
            texts.setText(line);
        }
        if (!running) return;
        ((SkyView) findViewById(R.id.sky)).setLights(store.contacts().size());
        String end = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(session.endsAt));
        ((TextView) findViewById(R.id.running_text)).setText(getString(
                type == SafetySession.CHECK_IN ? R.string.checkin_running : R.string.share_running, end));
        TextView note = findViewById(R.id.running_note);
        note.setText(session.note);
        note.setVisibility(session.note.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
