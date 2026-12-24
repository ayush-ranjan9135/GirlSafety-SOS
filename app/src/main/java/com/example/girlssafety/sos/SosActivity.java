package com.example.girlssafety.sos;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;

import com.example.girlssafety.AddNumbersActivity;
import com.example.girlssafety.Contact;
import com.example.girlssafety.R;
import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.tools.EvidenceActivity;
import com.example.girlssafety.tools.RecorderService;
import com.example.girlssafety.tools.SirenPlayer;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.ui.PermissionRequester;
import com.example.girlssafety.ui.RingView;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.util.Date;

/** Countdown, live alert status and summary. Opening this screen starts the countdown. */
public class SosActivity extends BaseActivity {
    /** Set when the screen should only show a running alert, never start one. */
    public static final String EXTRA_VIEW_ONLY = "view_only";

    /** How the SOS was started; see GuardService.SOURCE_BUTTON. */
    public static final String EXTRA_SOURCE = "source";

    /** With more people the gaps between the parts would fill the ring. */
    private static final int MAX_RING_PARTS = 10;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;
    private final Runnable tick = this::tick;
    private SafetyStore store;
    private TextView headline;
    private TextView detail;
    private TextView countdown;
    private ViewGroup recipients;
    private RingView ring;
    private long ringEndsAt;
    private int background;
    private int announcedSecond = -1;
    private boolean pendingStart;
    private boolean started;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sos);
        store = new SafetyStore(this);
        headline = findViewById(R.id.headline);
        detail = findViewById(R.id.detail);
        countdown = findViewById(R.id.countdown);
        recipients = findViewById(R.id.recipients);
        ring = findViewById(R.id.countdown_ring);
        ring.setColors(R.color.sos_ripple, R.color.on_sos, R.color.on_sos);
        ring.setBreathing(true);
        RingView reach = findViewById(R.id.reach_ring);
        reach.setColors(R.color.sos_ripple, R.color.on_sos, R.color.sos_ripple);

        findViewById(R.id.btn_cancel).setOnClickListener(v -> {
            GuardService.cancel(this);
            finish();
        });
        findViewById(R.id.btn_send_now).setOnClickListener(v -> GuardService.sendNow(this));
        findViewById(R.id.btn_safe).setOnClickListener(v -> confirmSafe());
        findViewById(R.id.btn_police).setOnClickListener(v -> dial(getString(R.string.emergency_number)));
        findViewById(R.id.btn_siren).setOnClickListener(v -> toggleSiren());
        PermissionRequester permissions = new PermissionRequester(this);
        findViewById(R.id.btn_record).setOnClickListener(v -> EvidenceActivity.toggle(this, permissions));
        findViewById(R.id.btn_other_app).setOnClickListener(v -> shareText());
        findViewById(R.id.btn_done).setOnClickListener(v -> close());
        ChipGroup situations = findViewById(R.id.situations);
        for (Situation situation : Situation.values()) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, situations, false);
            chip.setText(situation.label);
            chip.setTag(situation);
            chip.setOnClickListener(v -> {
                chip.setChecked(true);
                GuardService.tell(this, situation);
            });
            situations.addView(chip);
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Back must not leave a hidden countdown running, and must not end a live alert.
                if (Live.phase == Live.Phase.COUNTDOWN) GuardService.cancel(SosActivity.this);
                close();
            }
        });
        if (savedInstanceState == null) begin(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        begin(intent);
    }

    private void begin(Intent intent) {
        boolean running = Live.isAlertRunning() || store.sosStartedAt() != 0;
        if (running) {
            GuardService.resumeIfNeeded(this, true);
        } else if (intent.getBooleanExtra(EXTRA_VIEW_ONLY, false)) {
            if (Live.phase != Live.Phase.ENDED) finish();
        } else {
            pendingStart = true;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        Live.sosScreenVisible = true;
        Live.listen(refresh);
        refresh();
        tick();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Started here, not in onCreate: the app must be visible for the service to use location.
        if (pendingStart) {
            pendingStart = false;
            GuardService.trigger(this, getIntent().getStringExtra(EXTRA_SOURCE));
        } else if (Live.problem == Live.Problem.NO_CONTACTS && !store.contacts().isEmpty()
                || Live.problem == Live.Problem.NO_SMS_PERMISSION && GuardService.canSendSms(this)) {
            // The user came back after fixing what stopped the alert.
            GuardService.retry(this);
        }
    }

    @Override
    protected void onStop() {
        Live.sosScreenVisible = false;
        Live.unlisten(refresh);
        handler.removeCallbacks(tick);
        super.onStop();
    }

    private void close() {
        Live.dismissEnded();
        finish();
    }

    private void tick() {
        if (Live.phase == Live.Phase.COUNTDOWN) {
            long left = Math.max(0, Live.countdownEndsAt - SystemClock.elapsedRealtime());
            int seconds = (int) ((left + 999) / 1000);
            countdown.setText(String.valueOf(seconds));
            if (ringEndsAt != Live.countdownEndsAt) {
                ringEndsAt = Live.countdownEndsAt;
                // The ring starts full from whenever this screen first sees the countdown.
                ring.countDown(ringEndsAt, left);
            }
            if (seconds != announcedSecond) {
                announcedSecond = seconds;
                if (Motion.isOn()) {
                    countdown.setScaleX(1.14f);
                    countdown.setScaleY(1.14f);
                    countdown.animate().scaleX(1).scaleY(1).setDuration(260).start();
                }
                countdown.announceForAccessibility(String.valueOf(seconds));
            }
        }
        handler.postDelayed(tick, 200);
    }

    private void refresh() {
        Live.Phase phase = Live.phase;
        if (phase == Live.Phase.IDLE && started) {
            finish(); // Cancelled from the notification.
            return;
        }
        started |= phase != Live.Phase.IDLE;
        boolean counting = phase == Live.Phase.IDLE || phase == Live.Phase.COUNTDOWN;
        boolean live = phase == Live.Phase.LOCATING || phase == Live.Phase.ACTIVE;
        boolean ended = phase == Live.Phase.ENDED;

        show(R.id.countdown_area, counting);
        show(R.id.countdown_actions, counting);
        show(R.id.live_area, !counting);
        show(R.id.live_actions, live);
        show(R.id.btn_done, ended);
        show(R.id.tools, live);
        WindowCompat.getInsetsController(getWindow(), headline).setAppearanceLightStatusBars(!counting && !isNight());
        setBackground(ContextCompat.getColor(this, counting ? R.color.sos_red : R.color.background));

        if (counting) {
            headline.setText(R.string.countdown_title);
            detail.setText(store.contacts().isEmpty() ? R.string.countdown_no_contacts : R.string.countdown_text);
        } else if (phase == Live.Phase.LOCATING) {
            headline.setText(R.string.locating_title);
            detail.setText(R.string.locating_text);
        } else if (ended) {
            headline.setText(R.string.ended_title);
            detail.setText(Live.allClear == null ? R.string.ended_text_none : R.string.ended_text);
        } else {
            showActive();
        }
        showPanel(counting, ended);

        MaterialButton siren = findViewById(R.id.btn_siren);
        siren.setText(SirenPlayer.isPlaying() ? R.string.siren_stop : R.string.siren);
        show(R.id.btn_record, live || RecorderService.startedAt() != 0);
        ((MaterialButton) findViewById(R.id.btn_record)).setText(RecorderService.startedAt() != 0
                ? R.string.evidence_stop : R.string.evidence_start);
        fillRecipients(ended ? Live.allClear : Live.alert);
        showFix(live);
        showSituation(phase == Live.Phase.ACTIVE && Live.problem == Live.Problem.NONE);
    }

    /** The content switches at once; only the color behind it takes a moment to settle. */
    private void setBackground(int color) {
        View root = findViewById(R.id.root);
        if (background != 0 && background != color && Motion.isOn()) {
            ObjectAnimator.ofArgb(root, "backgroundColor", background, color).setDuration(200).start();
        } else if (background != color) {
            root.setBackgroundColor(color);
        }
        background = color;
    }

    /** On the red countdown the words stand alone; afterwards they sit on a panel in the color of the state. */
    private void showPanel(boolean counting, boolean ended) {
        View panel = findViewById(R.id.panel);
        panel.setBackgroundResource(counting ? 0 : ended ? R.drawable.panel_safe : R.drawable.panel_live);
        int space = counting ? 0 : Math.round(20 * getResources().getDisplayMetrics().density);
        panel.setPadding(space, counting ? Math.round(16 * getResources().getDisplayMetrics().density) : space,
                space, space);
        Dispatch texts = ended ? Live.allClear : Live.alert;
        boolean known = !counting && texts != null && !texts.recipients.isEmpty()
                && Live.problem == Live.Problem.NONE;
        show(R.id.reach, known);
        if (!known) return;
        // One part of the ring for each person, lit once the network has taken their text.
        RingView reach = findViewById(R.id.reach_ring);
        int total = texts.recipients.size();
        if (total <= MAX_RING_PARTS) {
            boolean[] reached = new boolean[total];
            for (int i = 0; i < total; i++) {
                Dispatch.Status status = texts.recipients.get(i).status;
                reached[i] = status == Dispatch.Status.SENT || status == Dispatch.Status.DELIVERED;
            }
            reach.setSegmentsNow(reached);
        } else {
            reach.setFraction(texts.reachedNetwork() / (float) total);
        }
        ((android.widget.ImageView) findViewById(R.id.reach_icon)).setImageResource(
                texts.reachedNetwork() == total ? R.drawable.ic_check_circle : R.drawable.ic_sms);
    }

    private void showSituation(boolean possible) {
        show(R.id.situation_area, possible);
        ChipGroup group = findViewById(R.id.situations);
        for (int i = 0; i < group.getChildCount(); i++) {
            Chip chip = (Chip) group.getChildAt(i);
            chip.setChecked(chip.getTag() == Live.situation);
        }
        TextView status = findViewById(R.id.situation_status);
        Dispatch sent = Live.situationDispatch;
        status.setText(sent == null ? getString(R.string.situation_help)
                : getString(R.string.sent_title, sent.reachedNetwork(), sent.recipients.size()));
    }

    private void showActive() {
        MaterialButton fix = findViewById(R.id.btn_fix);
        fix.setVisibility(View.GONE);
        if (Live.problem == Live.Problem.NO_CONTACTS) {
            headline.setText(R.string.not_sent_title);
            detail.setText(R.string.no_contacts_text);
            fix.setVisibility(View.VISIBLE);
            fix.setText(R.string.add_contact);
            fix.setOnClickListener(v -> startActivity(new Intent(this, AddNumbersActivity.class)));
        } else if (Live.problem == Live.Problem.NO_SMS_PERMISSION) {
            headline.setText(R.string.not_sent_title);
            detail.setText(R.string.no_sms_text);
            fix.setVisibility(View.VISIBLE);
            fix.setText(R.string.open_messages);
            fix.setOnClickListener(v -> openMessages());
        } else if (Live.alert == null) {
            headline.setText(R.string.restored_title);
            detail.setText(R.string.restored_text);
        } else {
            int total = Live.alert.recipients.size();
            int reached = Live.alert.reachedNetwork();
            if (reached == 0 && Live.alert.count(Dispatch.Status.FAILED) == total) {
                headline.setText(R.string.not_sent_title);
                detail.setText(R.string.no_signal_text);
            } else {
                headline.setText(reached == 0 ? getString(R.string.sending_title)
                        : getString(R.string.sent_title, reached, total));
                detail.setText(R.string.sent_text);
            }
        }
    }

    private void fillRecipients(Dispatch dispatch) {
        recipients.removeAllViews();
        if (dispatch == null) return;
        for (Dispatch.Recipient r : dispatch.recipients) {
            int icon = R.drawable.ic_timer;
            int color = R.color.on_surface_variant;
            int text = R.string.status_sending;
            if (r.status == Dispatch.Status.DELIVERED) {
                icon = R.drawable.ic_check_circle;
                color = R.color.safe;
                text = R.string.status_delivered;
            } else if (r.status == Dispatch.Status.SENT) {
                icon = R.drawable.ic_check_circle;
                color = R.color.on_surface_variant;
                text = R.string.status_sent;
            } else if (r.status == Dispatch.Status.FAILED) {
                icon = R.drawable.ic_error;
                color = R.color.sos_red;
                text = dispatch.retry && r.attempt < SmsSender.MAX_ATTEMPTS
                        ? R.string.status_retrying : R.string.status_failed;
            }
            String phone = r.contact.getPhoneNumber();
            String status = getString(text);
            Long seen = Live.seen.get(r.contact.getId());
            if (seen != null && dispatch == Live.alert) {
                icon = R.drawable.ic_check_circle;
                color = R.color.safe;
                status = getString(R.string.status_seen, DateFormat.getTimeInstance(DateFormat.SHORT)
                        .format(new Date(seen)));
            }
            View row = Rows.add(recipients, icon, r.contact.getLabel(), status, v -> dial(phone));
            Rows.setIcon(row, icon, color);
            ((android.widget.ImageView) row.findViewById(R.id.row_end)).setImageResource(R.drawable.ic_phone);
            row.setContentDescription(getString(R.string.recipient_description,
                    r.contact.getLabel(), status));
        }
    }

    private void showFix(boolean live) {
        TextView view = findViewById(R.id.location_status);
        Fix fix = Live.fix;
        // After a restart there is no alert to describe until the next update.
        boolean known = Live.alert != null || fix != null;
        view.setVisibility(live && known && Live.phase == Live.Phase.ACTIVE ? View.VISIBLE : View.GONE);
        String map = Live.alertMap == null ? "" : "\n" + getString(Live.alertMap.isReached()
                ? R.string.live_on : R.string.live_waiting);
        if (fix == null) {
            view.setText(getString(R.string.location_missing) + map);
            return;
        }
        String time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(fix.timeMs));
        String text = getString(R.string.location_sent, time, Math.max(1, Math.round(fix.accuracyMeters)));
        if (Live.updatesFinished) text += " " + getString(R.string.updates_finished);
        view.setText(text + map);
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void toggleSiren() {
        if (SirenPlayer.isPlaying()) SirenPlayer.stop(this);
        else SirenPlayer.start(this);
        refresh();
    }

    private void confirmSafe() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.safe_confirm_title)
                .setMessage(R.string.safe_confirm_text)
                .setPositiveButton(R.string.im_safe, (d, w) -> GuardService.markSafe(this))
                .setNegativeButton(R.string.keep_alert, null)
                .show();
    }

    private String alertText() {
        if (Live.alertText != null) return Live.alertText;
        return AlertMessages.sos("", store.name(), null, Live.fix, System.currentTimeMillis(),
                store.medicalForAlert(null), store.sosCondition(), store.sosMessage());
    }

    /** Opens the SMS app with everything filled in, so the user only has to press send. */
    private void openMessages() {
        StringBuilder numbers = new StringBuilder();
        for (Contact c : store.contacts()) {
            if (numbers.length() > 0) numbers.append(';');
            numbers.append(c.getPhoneNumber());
        }
        open(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(numbers.toString(), ";+")))
                .putExtra("sms_body", alertText()));
    }

    private void shareText() {
        open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, alertText()), null));
    }
}
