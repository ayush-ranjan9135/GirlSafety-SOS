package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.sos.PressDetector;
import com.example.girlssafety.sos.SosActivity;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.PermissionRequester;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/** Holds the four main tabs and listens for the volume keys on all of them. */
public class MainActivity extends BaseActivity {
    /** A tab id, to open somewhere other than home. */
    public static final String EXTRA_TAB = "tab";

    private final PressDetector detector = new PressDetector();
    private SafetyStore store;
    private PermissionRequester permissions;
    private BottomNavigationView navigation;
    private OnBackPressedCallback toHome;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        permissions = new PermissionRequester(this);
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override
            public void onFragmentViewCreated(@NonNull FragmentManager manager, @NonNull Fragment tab,
                                              @NonNull View view, @Nullable Bundle state) {
                makeRoom(tab, view);
            }
        }, false);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new SafetyStore(this);
        store.setOnboarded();
        toHome = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                openTab(R.id.tab_home);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, toHome);
        navigation = findViewById(R.id.navigation);
        View fade = findViewById(R.id.nav_fade);
        // Replaces the bar's own handling, which would make the bar taller instead of moving it up.
        ViewCompat.setOnApplyWindowInsetsListener(navigation, (v, insets) -> {
            Insets bars = bars(insets);
            ViewGroup.MarginLayoutParams place = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            int side = getResources().getDimensionPixelSize(R.dimen.page_side);
            place.setMargins(side + bars.left, 0, side + bars.right, dp(12) + bars.bottom);
            v.setLayoutParams(place);
            fade.getLayoutParams().height = navSpace() + bars.bottom;
            fade.requestLayout();
            return insets;
        });
        navigation.setOnItemSelectedListener(item -> {
            show(item.getItemId());
            return true;
        });
        if (savedInstanceState == null) openTab(getIntent().getIntExtra(EXTRA_TAB, R.id.tab_home));
    }

    @Override
    protected boolean keepsClearOfBars() {
        return false;
    }

    private static Insets bars(WindowInsetsCompat insets) {
        return insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int navSpace() {
        return getResources().getDimensionPixelSize(R.dimen.nav_space);
    }

    /** Keeps each tab clear of the status bar at the top and of the floating bar at the bottom. */
    private void makeRoom(Fragment tab, View view) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = bars(insets);
            if (tab instanceof HomeFragment) {
                // The picture runs behind the status bar; only the header moves down.
                View header = v.findViewById(R.id.header);
                header.setPadding(getResources().getDimensionPixelSize(R.dimen.text_side) + bars.left, bars.top + dp(6),
                        getResources().getDimensionPixelSize(R.dimen.page_side) + bars.right, header.getPaddingBottom());
                v.findViewById(R.id.scroll).setPadding(bars.left, 0, bars.right, bars.bottom);
                return insets;
            }
            v.setPadding(bars.left, bars.top, bars.right, 0);
            View list = v.findViewById(tab instanceof ContactsFragment ? R.id.contactRecyclerView : R.id.list);
            View button = v.findViewById(R.id.fab_add_number);
            list.setPadding(list.getPaddingLeft(), list.getPaddingTop(), list.getPaddingRight(),
                    navSpace() + bars.bottom + (button == null ? 0 : dp(72)));
            if (button != null) {
                ViewGroup.MarginLayoutParams place = (ViewGroup.MarginLayoutParams) button.getLayoutParams();
                place.bottomMargin = navSpace() + bars.bottom - dp(8);
                button.setLayoutParams(place);
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    @Override
    protected void onStart() {
        super.onStart();
        toHome.setEnabled(navigation.getSelectedItemId() != R.id.tab_home);
        GuardService.resumeIfNeeded(this, true);
    }

    void showFade(boolean on) {
        findViewById(R.id.nav_fade).setVisibility(on ? View.VISIBLE : View.INVISIBLE);
    }

    public void openTab(int tab) {
        navigation.setSelectedItemId(tab);
    }

    PermissionRequester permissions() {
        return permissions;
    }

    /** Tabs stay alive once opened, so switching is instant and keeps the scroll position. */
    private void show(int tab) {
        FragmentManager manager = getSupportFragmentManager();
        if (manager.isStateSaved()) return;
        String tag = String.valueOf(getResources().getResourceEntryName(tab));
        Fragment next = manager.findFragmentByTag(tag);
        FragmentTransaction change = manager.beginTransaction().setReorderingAllowed(true);
        if (!manager.getFragments().isEmpty()) change.setCustomAnimations(R.anim.tab_enter, R.anim.tab_exit);
        for (Fragment other : manager.getFragments()) {
            if (other != next && !other.isHidden()) change.hide(other).setMaxLifecycle(other, Lifecycle.State.STARTED);
        }
        if (next == null) {
            next = tab == R.id.tab_contacts ? new ContactsFragment() : tab == R.id.tab_tools ? new ToolsFragment()
                    : tab == R.id.tab_settings ? new SettingsFragment() : new HomeFragment();
            change.add(R.id.fragments, next, tag);
        } else {
            change.show(next).setMaxLifecycle(next, Lifecycle.State.RESUMED);
        }
        change.commit();
        if (tab != R.id.tab_home) showFade(true);
        // Home has a dark sky behind the status bar in both themes.
        WindowCompat.getInsetsController(getWindow(), navigation)
                .setAppearanceLightStatusBars(tab != R.id.tab_home && !isNight());
        toHome.setEnabled(tab != R.id.tab_home);
    }

    void startSos(String source) {
        Intent sos = new Intent(this, SosActivity.class).putExtra(SosActivity.EXTRA_SOURCE, source);
        // Ask only when nothing was decided yet; the alert screen covers every other case.
        if (!GuardService.canSendSms(this) && !store.flag("asked_sms")) {
            store.setFlag("asked_sms", true);
            permissions.sms(() -> startActivity(sos));
        } else {
            startActivity(sos);
        }
    }

    /** Volume keys also work here for people who have not turned on the accessibility trigger. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean volume = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN;
        if (volume && event.getRepeatCount() == 0 && store.volumeKeysInApp()) {
            boolean complete = detector.press(event.getEventTime());
            if (complete) startSos(GuardService.SOURCE_VOLUME);
            Fragment home = getSupportFragmentManager().findFragmentByTag("tab_home");
            if (home != null) ((HomeFragment) home).showPresses(complete ? PressDetector.PRESSES : detector.progress());
        }
        return super.onKeyDown(keyCode, event);
    }
}
