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
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Sets up and shows a check-in timer, a journey or a location share. Only one can run at a time. */
public class SessionActivity extends BaseActivity {
    private static final String EXTRA_TYPE = "type";
    private static final int[] DURATIONS = {15, 30, 60, 120, 240, 480};
    private static final int[] INTERVALS = {10, 15, 30};
    private static final int[] GRACES = {1, 5, 10, 15};
    private static final int[] CHECKS = {0, 10, 20, 30};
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
    private ChipGroup graces;
    private ChipGroup checks;
    private MaterialSwitch sosIfMissed;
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
        boolean journey = type == SafetySession.JOURNEY;
        boolean timed = type != SafetySession.SHARE;
        setUpToolbar(pick(R.string.checkin_title, R.string.journey_title, R.string.share_title));

        ((TextView) findViewById(R.id.intro)).setText(
                pick(R.string.checkin_intro, R.string.journey_intro, R.string.share_intro));
        ((TextView) findViewById(R.id.duration_label)).setText(
                pick(R.string.checkin_duration, R.string.journey_duration, R.string.share_duration));
        TextInputLayout noteLayout = findViewById(R.id.note_layout);
        if (journey) {
            noteLayout.setHint(getString(R.string.journey_note));
            noteLayout.setHelperText(getString(R.string.journey_note_help));
        }
        show(R.id.note_layout, timed);
        show(R.id.from_layout, journey);
        show(R.id.to_layout, journey);
        show(R.id.grace_label, timed);
        show(R.id.grace, timed);
        show(R.id.sos_if_missed, timed);
        show(R.id.sos_if_missed_text, timed);
        show(R.id.checks_label, journey);
        show(R.id.checks, journey);
        graces = findViewById(R.id.grace);
        for (int minutes : GRACES) addChip(graces, minutes, minutes == store.graceMinutes(type));
        checks = findViewById(R.id.checks);
        for (int minutes : CHECKS) addChip(checks, minutes, minutes == store.journeyCheckMinutes());
        ((Chip) checks.getChildAt(0)).setText(R.string.checks_never);
        sosIfMissed = findViewById(R.id.sos_if_missed);
        sosIfMissed.setOnCheckedChangeListener((v, on) -> explainMissed());
        sosIfMissed.setChecked(store.sosIfMissed(type));
        explainMissed();
        inform = findViewById(R.id.inform);
        inform.setChecked(journey);
        show(R.id.inform, timed);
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
        start.setText(pick(R.string.checkin_start, R.string.journey_start, R.string.share_start));
        start.setOnClickListener(v -> start());
        MaterialButton stop = findViewById(R.id.btn_stop);
        stop.setText(pick(R.string.im_safe, R.string.arrived, R.string.stop_sharing));
        stop.setOnClickListener(v -> GuardService.stopSession(this));
        findViewById(R.id.btn_extend).setOnClickListener(v -> GuardService.extendSession(this));
        findViewById(R.id.btn_ok).setOnClickListener(v -> GuardService.answerCheck(this));
        findViewById(R.id.btn_pause).setOnClickListener(v -> GuardService.pauseSession(this));
        MaterialButton cancel = findViewById(R.id.btn_cancel);
        cancel.setText(journey ? R.string.cancel_journey : R.string.cancel_timer);
        cancel.setOnClickListener(v -> new MaterialAlertDialogBuilder(this).setMessage(R.string.cancel_confirm)
                .setPositiveButton(cancel.getText(), (d, w) -> GuardService.cancelSession(this))
                .setNegativeButton(R.string.keep_running, null).show());
    }

    private int pick(int checkIn, int journey, int share) {
        return type == SafetySession.CHECK_IN ? checkIn : type == SafetySession.JOURNEY ? journey : share;
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void explainMissed() {
        ((TextView) findViewById(R.id.sos_if_missed_text)).setText(sosIfMissed.isChecked()
                ? R.string.sos_if_missed_on : R.string.sos_if_missed_off);
    }

    private String text(int id) {
        return String.valueOf(((TextView) findViewById(id)).getText()).trim().replace('\n', ' ');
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
        boolean choose = type != SafetySession.CHECK_IN && contacts.size() > 1;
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
        if (type == SafetySession.JOURNEY && text(R.id.to).isEmpty()) {
            toast(R.string.journey_needs_to);
            findViewById(R.id.to).requestFocus();
        } else if (endsAt - now > MAX_MS) {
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
            session.startedAt = now;
            session.endsAt = endsAt;
            if (session.isTimed()) {
                session.note = text(R.id.note);
                session.graceMs = selected(graces) * 60_000L;
                session.sosIfMissed = sosIfMissed.isChecked();
            }
            if (type == SafetySession.JOURNEY) {
                session.from = text(R.id.from);
                session.to = text(R.id.to);
                session.checkMinutes = selected(checks);
                session.planCheck(now);
            }
            if (session.isTimed()) store.saveSessionChoices(session);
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
            long now = System.currentTimeMillis();
            boolean paused = session.isPaused(now);
            long left = session.missedAt != 0 && now >= session.endsAt ? 0
                    : session.endsAt - (paused ? session.pausedUntil : now);
            TextView time = findViewById(R.id.time_left);
            time.setText(DateUtils.formatElapsedTime(Math.max(0, left) / 1000));
            RingView ring = findViewById(R.id.ring);
            ring.setColors(R.color.hero_chip, R.color.ring_on, R.color.ring_on);
            ring.setFraction(left / (float) Math.max(1, session.endsAt - session.startedAt));
            showState(session, now);
        }
        handler.postDelayed(tick, 1000);
    }

    /** What is going on right now, and the buttons that make sense for it. */
    private void showState(SafetySession session, long now) {
        boolean timed = session.isTimed();
        boolean missed = session.missedAt != 0;
        boolean waiting = timed && !missed && session.isDue(now);
        boolean paused = session.isPaused(now);
        String text;
        if (missed) {
            text = getString(session.missedTold ? R.string.not_confirmed_text : R.string.not_confirmed_sending);
        } else if (waiting) {
            text = getString(session.sosIfMissed ? R.string.grace_text : R.string.grace_text_calm,
                    DateUtils.formatElapsedTime(Math.max(0, session.dueAt() + session.graceMs - now) / 1000));
        } else if (paused) {
            text = getString(R.string.paused_until, clock(session.pausedUntil));
        } else {
            text = getString(pick(R.string.checkin_running, R.string.journey_running, R.string.share_running),
                    clock(session.endsAt));
        }
        TextView view = findViewById(R.id.running_text);
        // Screen readers announce every change, so only change it when it is different.
        if (!text.contentEquals(view.getText())) view.setText(text);
        show(R.id.btn_ok, session.isCheckDue(now) || missed && now < session.endsAt);
        show(R.id.btn_cancel, timed);
        show(R.id.btn_pause, type == SafetySession.CHECK_IN && !missed && !waiting);
        ((MaterialButton) findViewById(R.id.btn_pause)).setText(paused ? R.string.resume : R.string.pause);
    }

    private static String clock(long time) {
        return java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new Date(time));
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
        showState(session, System.currentTimeMillis());
        List<String> plan = new ArrayList<>();
        if (!session.to.isEmpty()) {
            plan.add(session.from.isEmpty() ? getString(R.string.journey_to_only, session.to)
                    : getString(R.string.journey_route, session.from, session.to));
        }
        if (!session.note.isEmpty()) plan.add(session.note);
        if (session.nextCheckAt != 0 && session.missedAt == 0 && !session.isDue(System.currentTimeMillis())) {
            plan.add(getString(R.string.next_check, clock(session.nextCheckAt)));
        }
        TextView note = findViewById(R.id.running_note);
        note.setText(String.join("\n", plan));
        note.setVisibility(plan.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
