package com.example.girlssafety;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.sos.Notifications;
import com.example.girlssafety.sos.SessionActivity;
import com.example.girlssafety.sos.SosActivity;
import com.example.girlssafety.tools.FakeCallActivity;
import com.example.girlssafety.tools.GuideActivity;
import com.example.girlssafety.tools.SirenActivity;
import com.example.girlssafety.ui.Avatar;
import com.example.girlssafety.ui.LocationCard;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.ui.PressDotsView;
import com.example.girlssafety.ui.Readiness;
import com.example.girlssafety.ui.RingView;
import com.example.girlssafety.ui.Rows;
import com.example.girlssafety.ui.SkyView;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * Home: the SOS button in the evening sky with its readiness ring, then the things people reach for in a hurry.
 * Each lit window in the town is one trusted contact.
 */
public class HomeFragment extends Fragment {
    private static final int MAX_PEOPLE = 8;
    private static final int[][] TIPS = {
            {R.string.guide_ride, R.string.guide_ride_text},
            {R.string.guide_followed, R.string.guide_followed_text},
            {R.string.guide_online, R.string.guide_online_text},
    };

    private final Runnable refresh = this::refresh;
    private MainActivity host;
    private SafetyStore store;
    private View root;
    private View runningRow;
    private View statusRow;
    private PressDotsView dots;
    private SkyView sky;
    private RingView ring;
    private LocationCard location;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_home, parent, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        root = view;
        host = (MainActivity) requireActivity();
        store = new SafetyStore(host);
        ring = view.findViewById(R.id.ring);
        ring.setGlow(R.color.sos_red_light, R.dimen.ring_size);
        ring.setBreathing(true);
        sky = view.findViewById(R.id.sky);
        setUpHeader();
        view.findViewById(R.id.btn_quick_exit).setOnClickListener(v -> host.quickExit());
        view.findViewById(R.id.btn_send_message).setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            host.startSos(GuardService.SOURCE_BUTTON);
        });
        quick(R.id.btn_police, R.drawable.ic_phone, R.string.call_112, R.color.avatar_1, R.color.on_avatar_1,
                v -> host.dial(getString(R.string.emergency_number)));
        quick(R.id.btn_siren, R.drawable.ic_volume, R.string.siren, R.color.avatar_2, R.color.on_avatar_2,
                v -> go(SirenActivity.class));
        quick(R.id.btn_fake_call, R.drawable.ic_call_incoming, R.string.fake_call_title, R.color.avatar_3,
                R.color.on_avatar_3, v -> go(FakeCallActivity.class));
        statusRow = Rows.add(view.findViewById(R.id.status_list), R.drawable.ic_check_circle, "", "",
                v -> go(ReadinessActivity.class));
        dots = view.findViewById(R.id.press_dots);
        runningRow = Rows.add(view.findViewById(R.id.running_list), R.drawable.ic_timer, "", "", v -> openRunning());
        location = new LocationCard(host, host.permissions(), view.findViewById(R.id.location_card));
        showTip(view.findViewById(R.id.tip));
        if (state == null) Motion.enter(view.findViewById(R.id.page));
        AccountSync.sync(host, ok -> refresh());
    }

    /** The header stays while the page scrolls; it turns solid so the status bar stays readable. */
    private void setUpHeader() {
        View header = root.findViewById(R.id.header);
        View hero = root.findViewById(R.id.hero);
        header.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (hero.getPaddingTop() == b - t) return;
            hero.post(() -> hero.setPadding(0, header.getHeight(), 0, hero.getPaddingBottom()));
        });
        ColorDrawable bar = new ColorDrawable(ContextCompat.getColor(host, R.color.hero_header));
        bar.setAlpha(0);
        header.setBackground(bar);
        float full = 72 * getResources().getDisplayMetrics().density;
        root.findViewById(R.id.scroll).setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            bar.setAlpha(Math.round(255 * Math.max(0, Math.min(1, y / full))));
            updateFade();
        });
        sky.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> v.post(this::updateFade));
    }

    /** The light fade behind the navigation bar would be a haze over the picture, so it waits for the page. */
    private void updateFade() {
        if (getView() == null || isHidden()) return;
        int page = root.findViewById(R.id.scroll).getHeight();
        int skyEnd = sky.getBottom() - root.findViewById(R.id.scroll).getScrollY();
        host.showFade(skyEnd < page - getResources().getDimensionPixelSize(R.dimen.nav_space));
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        updateFade();
    }

    private void quick(int id, int icon, int label, int back, int front, View.OnClickListener action) {
        View card = root.findViewById(id);
        ImageView image = card.findViewById(R.id.quick_icon);
        image.setImageResource(icon);
        image.setImageTintList(ContextCompat.getColorStateList(host, front));
        image.setBackgroundTintList(ContextCompat.getColorStateList(host, back));
        ((TextView) card.findViewById(R.id.quick_label)).setText(label);
        card.setOnClickListener(action);
    }

    /** Called for every volume key press while the app is open. */
    void showPresses(int count) {
        if (dots != null) dots.setCount(count);
    }

    private void go(Class<?> screen) {
        startActivity(new Intent(host, screen));
    }

    @Override
    public void onStart() {
        super.onStart();
        Live.listen(refresh);
    }

    @Override
    public void onStop() {
        Live.unlisten(refresh);
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        location.onReturn();
        refresh();
    }

    private void refresh() {
        if (getView() == null) return; // A backup can finish after the screen has closed.
        showGreeting();
        showReadiness();
        showRunning();
        showPeople();
    }

    private void showGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting = getString(hour >= 4 && hour < 12 ? R.string.greeting_morning
                : hour >= 12 && hour < 17 ? R.string.greeting_afternoon : R.string.greeting_evening);
        TextView small = root.findViewById(R.id.greeting);
        small.setText(greeting);
        small.setVisibility(store.name().isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) root.findViewById(R.id.name)).setText(store.name().isEmpty() ? greeting : store.name());
    }

    private void showReadiness() {
        Readiness ready = new Readiness(host);
        int problems = ready.problems();
        boolean ok = problems == 0;
        ring.setSegments(ready.checks());
        sky.setLights(ready.contacts);
        Rows.setIcon(statusRow, ok ? R.drawable.ic_check_circle : R.drawable.ic_error,
                ok ? R.color.safe : R.color.warning);
        ((TextView) statusRow.findViewById(R.id.row_title)).setText(ok ? getString(R.string.status_ready)
                : getResources().getQuantityString(R.plurals.status_problems, problems, problems));
        Rows.setSubtitle(statusRow, ok
                ? getResources().getQuantityString(R.plurals.status_contacts, ready.contacts, ready.contacts)
                : getString(ready.contacts == 0 ? R.string.status_no_contacts : R.string.status_fix));
        showVolumeKeys(ready.volumeTrigger);
    }

    private void showVolumeKeys(boolean everywhere) {
        ((TextView) root.findViewById(R.id.volume_status)).setText(everywhere ? R.string.volume_card_on
                : store.volumeKeysInApp() ? R.string.volume_card_in_app : R.string.volume_card_off);
        root.findViewById(R.id.volume_card).setOnClickListener(v -> startActivity(
                new Intent(host, ReadinessActivity.class).putExtra(ReadinessActivity.EXTRA_VOLUME, !everywhere)));
    }

    private void showRunning() {
        SafetySession session = store.session();
        boolean sos = Live.isAlertRunning() || store.sosStartedAt() != 0;
        root.findViewById(R.id.running_card).setVisibility(sos || session != null ? View.VISIBLE : View.GONE);
        TextView title = runningRow.findViewById(R.id.row_title);
        if (sos) {
            title.setText(R.string.running_sos);
            Rows.setIcon(runningRow, R.drawable.ic_shield, R.color.sos_red);
            Rows.setSubtitle(runningRow, getString(R.string.running_sos_text));
        } else if (session != null) {
            title.setText(session.missedAt != 0 ? R.string.not_confirmed_title : Notifications.title(session));
            Rows.setIcon(runningRow, R.drawable.ic_timer, R.color.primary);
            Rows.setSubtitle(runningRow, getString(R.string.until_time,
                    DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(session.endsAt))));
        }
    }

    private void openRunning() {
        if (Live.isAlertRunning() || store.sosStartedAt() != 0) {
            startActivity(new Intent(host, SosActivity.class).putExtra(SosActivity.EXTRA_VIEW_ONLY, true));
        } else {
            SafetySession session = store.session();
            if (session != null) startActivity(SessionActivity.intent(host, session.type));
        }
    }

    private void showPeople() {
        ViewGroup people = root.findViewById(R.id.people);
        people.removeAllViews();
        List<Contact> contacts = store.contacts();
        for (Contact c : contacts.subList(0, Math.min(MAX_PEOPLE, contacts.size()))) {
            View person = getLayoutInflater().inflate(R.layout.item_person, people, false);
            Avatar.show(person.findViewById(R.id.person_initial), c);
            ((TextView) person.findViewById(R.id.person_name)).setText(c.getLabel());
            person.setContentDescription(getString(R.string.call_named, c.getLabel()));
            person.setOnClickListener(v -> host.dial(c.getPhoneNumber()));
            people.addView(person);
        }
        View add = getLayoutInflater().inflate(R.layout.item_person, people, false);
        add.findViewById(R.id.person_initial).setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(host, R.color.surface_variant)));
        add.findViewById(R.id.person_icon).setVisibility(View.VISIBLE);
        ((TextView) add.findViewById(R.id.person_name)).setText(R.string.add);
        add.setContentDescription(getString(R.string.add_contact));
        add.setOnClickListener(v -> host.openTab(R.id.tab_contacts));
        people.addView(add);
    }

    /** One line from the offline guide, a different one each day. */
    private void showTip(ViewGroup holder) {
        int[] tip = TIPS[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % TIPS.length];
        String line = getString(tip[1]).split("\n")[0];
        Rows.add(Rows.card(holder), R.drawable.ic_book, getString(tip[0]), line, v -> go(GuideActivity.class));
    }
}
