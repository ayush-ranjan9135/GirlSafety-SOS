package com.example.girlssafety.sos;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.TextView;

import com.example.girlssafety.AddNumbersActivity;
import com.example.girlssafety.Contact;
import com.example.girlssafety.LoginActivity;
import com.example.girlssafety.R;
import com.example.girlssafety.data.LiveShare;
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
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Sets up and shows a check-in timer or a location share. Only one can run at a time. */
public class SessionActivity extends BaseActivity {
    private static final String EXTRA_TYPE = "type";
    private static final int[] DURATIONS = {15, 30, 60, 120, 240, 480};
    private static final int[] INTERVALS = {10, 15, 30};
    /** The service keeps the phone awake for a little longer than this. */
    private static final long MAX_MS = 12 * 60 * 60_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;
    private final Runnable tick = this::tick;
    private PermissionRequester permissions;
    private SafetyStore store;
    private int type;
    private ChipGroup durations;
    private ChipGroup intervals;
    private MaterialSwitch inform;
    private MaterialSwitch liveMap;
    private ChipGroup people;
    private Chip linkOnly;
    private Chip untilChip;
    /** Minutes since midnight chosen with "Until a time", or -1. */
    private int until = -1;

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
        untilChip = addChip(durations, 0, false);
        untilChip.setText(R.string.until_choose);
        untilChip.setOnClickListener(v -> chooseEnd());
        intervals = findViewById(R.id.intervals);
        for (int minutes : INTERVALS) addChip(intervals, minutes, minutes == 15);
        linkOnly = addChip(intervals, 0, false);
        linkOnly.setText(R.string.interval_link_only);
        people = findViewById(R.id.people);
        liveMap = findViewById(R.id.live_map);
        liveMap.setChecked(LiveShare.isPossible() && store.liveMapWithSession());
        liveMap.setOnClickListener(v -> {
            if (!LiveShare.isPossible()) askForAccount();
            else store.setLiveMapWithSession(liveMap.isChecked());
        });
        liveMap.setOnCheckedChangeListener((v, on) -> showIntervals());
        showIntervals();
        findViewById(R.id.btn_share_link).setOnClickListener(v -> shareLink());
        findViewById(R.id.btn_open_map).setOnClickListener(v -> openMap());

        MaterialButton start = findViewById(R.id.btn_start);
        start.setText(checkIn ? R.string.checkin_start : R.string.share_start);
        start.setOnClickListener(v -> start());
        MaterialButton stop = findViewById(R.id.btn_stop);
        stop.setText(checkIn ? R.string.im_safe : R.string.stop_sharing);
        stop.setOnClickListener(v -> GuardService.stopSession(this));
        findViewById(R.id.btn_extend).setOnClickListener(v -> GuardService.extendSession(this));
    }

    private Chip addChip(ChipGroup group, int minutes, boolean checked) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, group, false);
        chip.setId(View.generateViewId());
        chip.setTag(minutes);
        chip.setText(duration(minutes));
        group.addView(chip);
        if (checked) group.check(chip.getId());
        return chip;
    }

    /** Everyone is chosen until the user says otherwise. */
    private void showPeople() {
        List<Contact> contacts = store.contacts();
        boolean choose = type == SafetySession.SHARE && contacts.size() > 1;
        people.setVisibility(choose ? View.VISIBLE : View.GONE);
        findViewById(R.id.people_label).setVisibility(choose ? View.VISIBLE : View.GONE);
        Set<String> left = new HashSet<>();
        for (int i = 0; i < people.getChildCount(); i++) {
            Chip chip = (Chip) people.getChildAt(i);
            if (!chip.isChecked()) left.add((String) chip.getTag());
        }
        people.removeAllViews();
        for (Contact c : contacts) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, people, false);
            chip.setId(View.generateViewId());
            chip.setTag(c.getId());
            chip.setText(c.getLabel());
            chip.setChecked(!left.contains(c.getId()));
            people.addView(chip);
        }
    }

    private void chooseEnd() {
        Calendar soon = Calendar.getInstance();
        soon.add(Calendar.HOUR_OF_DAY, 1);
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(DateFormat.is24HourFormat(this) ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(soon.get(Calendar.HOUR_OF_DAY)).setMinute(soon.get(Calendar.MINUTE))
                .setTitleText(R.string.until_choose).build();
        picker.addOnPositiveButtonClickListener(v -> {
            until = picker.getHour() * 60 + picker.getMinute();
            untilChip.setText(getString(R.string.until_time, java.text.DateFormat
                    .getTimeInstance(java.text.DateFormat.SHORT).format(new Date(nextTime(until,
                            System.currentTimeMillis())))));
        });
        picker.addOnDismissListener(d -> {
            if (until < 0) ((Chip) durations.getChildAt(1)).setChecked(true);
        });
        picker.show(getSupportFragmentManager(), "until");
    }

    /** The next time a clock shows this, today or tomorrow. */
    static long nextTime(int minuteOfDay, long now) {
        Calendar end = Calendar.getInstance();
        end.setTimeInMillis(now);
        end.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
        end.set(Calendar.MINUTE, minuteOfDay % 60);
        end.set(Calendar.SECOND, 0);
        end.set(Calendar.MILLISECOND, 0);
        if (end.getTimeInMillis() <= now) end.add(Calendar.DAY_OF_MONTH, 1);
        return end.getTimeInMillis();
    }

    private void askForAccount() {
        liveMap.setChecked(false);
        new MaterialAlertDialogBuilder(this).setMessage(R.string.live_needs_account)
                .setPositiveButton(R.string.sign_in, (d, w) -> startActivity(new Intent(this, LoginActivity.class)))
                .setNegativeButton(R.string.not_now, null).show();
    }

    private void shareLink() {
        if (Live.sessionMap == null) return;
        open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                getString(R.string.live_share_text, Live.sessionMap.link(null))), null));
    }

    private void openMap() {
        if (Live.sessionMap == null) return;
        open(new Intent(Intent.ACTION_VIEW, Uri.parse(Live.sessionMap.link(null))));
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
        liveMap.setVisibility(visibility);
        findViewById(R.id.live_map_text).setVisibility(visibility);
        linkOnly.setVisibility(liveMap.isChecked() ? View.VISIBLE : View.GONE);
        if (!liveMap.isChecked() && linkOnly.isChecked()) intervals.check(intervals.getChildAt(1).getId());
    }

    @Override
    protected void onStart() {
        super.onStart();
        Live.listen(refresh);
        GuardService.resumeIfNeeded(this, true);
        showPeople();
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
        long now = System.currentTimeMillis();
        long endsAt = untilChip.isChecked() && until >= 0 ? nextTime(until, now) : now + selected(durations) * 60_000L;
        List<String> chosen = new ArrayList<>();
        for (int id : people.getCheckedChipIds()) chosen.add((String) people.findViewById(id).getTag());
        if (endsAt - now > MAX_MS) {
            toast(R.string.until_too_long);
        } else if (people.getVisibility() == View.VISIBLE && chosen.isEmpty()) {
            toast(R.string.people_none);
        } else if (store.contacts().isEmpty()) {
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
            session.startedAt = now;
            session.endsAt = endsAt;
            if (chosen.size() < people.getChildCount()) session.people.addAll(chosen);
            session.liveMap = informs() && liveMap.isChecked() && LiveShare.isPossible();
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
        boolean mapped = running && Live.sessionMap != null && Live.sessionMap.isReached();
        findViewById(R.id.map_actions).setVisibility(mapped ? View.VISIBLE : View.GONE);
        if (last != null) {
            String line = getString(R.string.session_text_status, last.reachedNetwork(), last.recipients.size());
            if (running && Live.sessionFix != null) {
                line += "\n" + getString(R.string.session_location_time,
                        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new Date(Live.sessionFix.timeMs)));
            }
            if (mapped) line += "\n" + getString(R.string.live_on);
            if (running && Live.sessionMapFailed) line += "\n" + getString(R.string.live_failed);
            texts.setText(line);
        }
        if (!running) return;
        ((SkyView) findViewById(R.id.sky)).setLights(session.chosenFrom(store.contacts()).size());
        String end = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new Date(session.endsAt));
        ((TextView) findViewById(R.id.running_text)).setText(getString(
                type == SafetySession.CHECK_IN ? R.string.checkin_running : R.string.share_running, end));
        TextView note = findViewById(R.id.running_note);
        note.setText(session.note);
        note.setVisibility(session.note.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
