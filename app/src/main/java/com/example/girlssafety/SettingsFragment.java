package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.Evidence;
import com.example.girlssafety.data.LiveShare;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.AlertMessages;
import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.sos.SosWidget;
import com.example.girlssafety.tools.RecorderService;
import com.example.girlssafety.tools.VoiceActivity;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public class SettingsFragment extends Fragment {
    private static final int[] COUNTDOWNS = {0, 3, 5, 10};
    private static final int[] UPDATES = {0, 5, 10, 15};
    private static final int[] BATTERY = {0, 10, 15, 20, 30};
    private static final long SIGN_OUT_LIMIT_MS = 10_000;
    private static final long LINKS_LIMIT_MS = 4_000;
    private static final String[] LANGUAGES = {"", "en", "hi", "hi-Latn"};

    private SafetyStore store;
    private ViewGroup list;

    private BaseActivity host;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle state) {
        return inflater.inflate(R.layout.activity_list, parent, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        host = (BaseActivity) requireActivity();
        host.setUpTab(view.findViewById(R.id.toolbar), R.string.settings_title);
        store = new SafetyStore(host);
        list = view.findViewById(R.id.list);
    }

    @Override
    public void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        list.removeAllViews();
        addProfile();

        Rows.header(list, R.string.settings_sos);
        ViewGroup card = Rows.card(list);
        Rows.add(card, R.drawable.ic_check_circle, R.string.readiness_title, R.string.readiness_row,
                v -> go(ReadinessActivity.class));
        Rows.add(card, R.drawable.ic_timer, getString(R.string.countdown_setting), countdown(store.countdownSeconds()),
                v -> choose(R.string.countdown_setting, COUNTDOWNS, store.countdownSeconds(), this::countdown,
                        store::setCountdownSeconds));
        Rows.add(card, R.drawable.ic_volume, getString(R.string.volume_countdown_setting),
                countdown(store.volumeCountdownSeconds()),
                v -> choose(R.string.volume_countdown_setting, COUNTDOWNS, store.volumeCountdownSeconds(),
                        this::countdown, store::setVolumeCountdownSeconds));
        Rows.add(card, R.drawable.ic_error, getString(R.string.condition_setting), store.sosCondition().isEmpty()
                        ? AlertMessages.DEFAULT_CONDITION : store.sosCondition(),
                v -> editText(R.string.condition_setting, R.string.condition_help, store.sosCondition(),
                        store::setSosCondition));
        Rows.add(card, R.drawable.ic_sms, getString(R.string.message_setting), store.sosMessage().isEmpty()
                        ? getString(R.string.message_none) : store.sosMessage(),
                v -> editText(R.string.message_setting, R.string.message_help, store.sosMessage(),
                        store::setSosMessage));
        Rows.add(card, R.drawable.ic_location, getString(R.string.updates_setting), updates(store.sosUpdateMinutes()),
                v -> choose(R.string.updates_setting, UPDATES, store.sosUpdateMinutes(), this::updates,
                        store::setSosUpdateMinutes));
        Rows.addSwitch(card, R.drawable.ic_map, R.string.live_sos, R.string.live_sos_text,
                store.liveMapWithSos(), store::setLiveMapWithSos);
        Rows.addSwitch(card, R.drawable.ic_volume, R.string.siren_setting, R.string.siren_setting_text,
                store.sirenWithSos(), store::setSirenWithSos);
        Rows.addSwitch(card, R.drawable.ic_shield, R.string.volume_in_app, R.string.volume_in_app_text,
                store.volumeKeysInApp(), store::setVolumeKeysInApp);
        Rows.add(card, R.drawable.ic_mic, R.string.voice_title, R.string.voice_row, v -> go(VoiceActivity.class));
        Rows.add(card, R.drawable.ic_battery, getString(R.string.battery_setting), battery(store.batteryTextPercent()),
                v -> choose(R.string.battery_setting, BATTERY, store.batteryTextPercent(), this::battery,
                        percent -> {
                            store.setBatteryTextPercent(percent);
                            GuardService.updateBattery();
                        }));
        Rows.add(card, R.drawable.ic_grid, R.string.widget_title, R.string.widget_text, v -> {
            if (!SosWidget.offer(host)) host.toast(R.string.widget_by_hand);
        });
        Rows.add(card, R.drawable.ic_history, R.string.history_title, R.string.history_row, v -> go(HistoryActivity.class));

        Rows.header(list, R.string.settings_app);
        card = Rows.card(list);
        String language = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        Rows.add(card, R.drawable.ic_language, getString(R.string.language), languageName(language), v -> chooseLanguage());
        addThemes(card);
        Rows.addSwitch(card, R.drawable.ic_theme, R.string.less_motion, R.string.less_motion_text,
                store.lessMotion(), on -> {
                    store.setLessMotion(on);
                    Motion.setReduced(on);
                });
        Rows.add(card, R.drawable.ic_play, R.string.intro_row, R.string.intro_row_text,
                v -> startActivity(new Intent(host, IntroActivity.class).putExtra(IntroActivity.EXTRA_REPLAY, true)));
        Rows.add(card, R.drawable.ic_settings, R.string.app_permissions, R.string.app_permissions_text,
                v -> host.openAppSettings());
        Rows.add(card, R.drawable.ic_lock, R.string.privacy_title, R.string.privacy_row, v -> go(PrivacyActivity.class));

        Rows.header(list, R.string.settings_account);
        card = Rows.card(list);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Rows.add(card, R.drawable.ic_person, R.string.sign_in, R.string.sign_in_row, v -> go(LoginActivity.class));
        } else {
            Rows.add(card, R.drawable.ic_person, getString(R.string.signed_in), user.getEmail(), null);
            Rows.add(card, R.drawable.ic_exit, R.string.sign_out, R.string.sign_out_row, v -> confirmSignOut());
            Rows.add(card, R.drawable.ic_delete, R.string.delete_account, R.string.delete_account_row,
                    v -> confirmDeleteAccount(user));
        }
        Rows.add(card, R.drawable.ic_delete, R.string.erase, R.string.erase_row, v -> confirmErase());
        Rows.text(list, getString(R.string.version, versionName()));
    }

    private String versionName() {
        try {
            return host.getPackageManager().getPackageInfo(host.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private void go(Class<?> screen) {
        startActivity(new Intent(host, screen));
    }

    private void addProfile() {
        View card = getLayoutInflater().inflate(R.layout.card_profile, list, false);
        String name = store.name();
        TextView initial = card.findViewById(R.id.profile_initial);
        initial.setText(name.isEmpty() ? "+"
                : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.getDefault()));
        ((TextView) card.findViewById(R.id.profile_name)).setText(name.isEmpty()
                ? getString(R.string.profile_title) : name);
        ((TextView) card.findViewById(R.id.profile_text)).setText(name.isEmpty()
                ? R.string.profile_row : R.string.profile_title);
        card.setOnClickListener(v -> go(ProfileActivity.class));
        list.addView(card);
    }

    private void addThemes(ViewGroup card) {
        View row = getLayoutInflater().inflate(R.layout.row_theme, card, false);
        MaterialButtonToggleGroup group = row.findViewById(R.id.theme_group);
        int mode = store.theme();
        group.check(mode == AppCompatDelegate.MODE_NIGHT_YES ? R.id.theme_dark
                : mode == AppCompatDelegate.MODE_NIGHT_NO ? R.id.theme_light : R.id.theme_system);
        group.addOnButtonCheckedListener((g, id, checked) -> {
            if (!checked) return;
            int chosen = id == R.id.theme_dark ? AppCompatDelegate.MODE_NIGHT_YES
                    : id == R.id.theme_light ? AppCompatDelegate.MODE_NIGHT_NO
                    : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            store.setTheme(chosen);
            AppCompatDelegate.setDefaultNightMode(chosen);
        });
        card.addView(row);
    }

    private String countdown(int seconds) {
        return seconds == 0 ? getString(R.string.countdown_none) : getString(R.string.seconds, seconds);
    }

    private String updates(int minutes) {
        return minutes == 0 ? getString(R.string.updates_none) : getString(R.string.updates_every, minutes);
    }

    private String battery(int percent) {
        return percent == 0 ? getString(R.string.battery_never) : getString(R.string.battery_at, percent);
    }

    private void editText(int title, int help, String current, Consumer<String> save) {
        TextInputLayout layout = (TextInputLayout) getLayoutInflater().inflate(R.layout.dialog_message, null);
        TextInputEditText field = layout.findViewById(R.id.message);
        layout.setHint(title);
        layout.setHelperText(getString(help));
        field.setText(current);
        new MaterialAlertDialogBuilder(host).setTitle(title).setView(layout)
                .setPositiveButton(R.string.save, (d, w) -> {
                    save.accept(String.valueOf(field.getText()));
                    build();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private interface Label {
        String of(int value);
    }

    private void choose(int title, int[] values, int current, Label label, IntConsumer save) {
        CharSequence[] names = new CharSequence[values.length];
        int selected = 0;
        for (int i = 0; i < values.length; i++) {
            names[i] = label.of(values[i]);
            if (values[i] == current) selected = i;
        }
        new MaterialAlertDialogBuilder(host).setTitle(title)
                .setSingleChoiceItems(names, selected, (d, which) -> {
                    d.dismiss();
                    save.accept(values[which]);
                    if (getView() != null) build();
                }).show();
    }

    private String languageName(String tag) {
        if (tag.startsWith("hi-Latn")) return "Hinglish";
        if (tag.startsWith("hi")) return "हिन्दी";
        if (tag.startsWith("en")) return "English";
        return getString(R.string.language_system);
    }

    private void chooseLanguage() {
        String current = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        CharSequence[] names = new CharSequence[LANGUAGES.length];
        int selected = 0;
        for (int i = 0; i < LANGUAGES.length; i++) {
            names[i] = languageName(LANGUAGES[i]);
            if (i > 0 && current.startsWith(LANGUAGES[i])) selected = i;
        }
        new MaterialAlertDialogBuilder(host).setTitle(R.string.language)
                .setSingleChoiceItems(names, selected, (d, which) -> {
                    d.dismiss();
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(LANGUAGES[which]));
                }).show();
    }

    private void confirmSignOut() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(host).setTitle(R.string.sign_out);
        if (Live.isAlertRunning() || store.sosStartedAt() != 0 || store.session() != null) {
            // Signing out removes the contacts, who would then never hear that the user is safe.
            dialog.setMessage(R.string.sign_out_busy).setPositiveButton(R.string.ok, null).show();
            return;
        }
        dialog.setMessage(R.string.sign_out_text)
                .setPositiveButton(R.string.sign_out, (d, w) -> saveThenSignOut())
                .setNegativeButton(R.string.cancel, null).show();
    }

    /** Anything not backed up yet would be lost with the phone's copy, so upload it first. */
    private void saveThenSignOut() {
        if (!store.hasUnsyncedChanges()) {
            signOut();
            return;
        }
        host.toast(R.string.sign_out_saving);
        AccountSync.withLimit(host, SIGN_OUT_LIMIT_MS, ok -> {
            if (getView() == null) return;
            if (ok && !store.hasUnsyncedChanges()) {
                signOut();
                return;
            }
            new MaterialAlertDialogBuilder(host).setTitle(R.string.sign_out_unsaved_title)
                    .setMessage(R.string.sign_out_unsaved_text)
                    .setPositiveButton(R.string.cancel, null)
                    .setNegativeButton(R.string.sign_out_anyway, (d, w) -> signOut()).show();
        });
    }

    /** Links that ended without internet can only be deleted by this account. They also end at their set time. */
    private void signOut() {
        LiveShare.flush(host, LINKS_LIMIT_MS, ended -> finishSignOut());
    }

    private void finishSignOut() {
        RecorderService.stop(host);
        AccountSync.signOut(host);
        Live.dismissEnded();
        host.startActivities(new Intent[]{
                new Intent(host, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK),
                new Intent(host, LoginActivity.class)});
    }

    private void confirmErase() {
        new MaterialAlertDialogBuilder(host).setTitle(R.string.erase).setMessage(R.string.erase_text)
                .setPositiveButton(R.string.erase, (d, w) -> eraseAndRestart())
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void eraseAndRestart() {
        com.example.girlssafety.sos.GuardService.abandon(host);
        LiveShare.flush(host, LINKS_LIMIT_MS, ended -> finishErase());
    }

    private void finishErase() {
        RecorderService.stop(host);
        Evidence.deleteAll(host);
        AccountSync.signOut(host);
        store.clearAll();
        AppCompatDelegate.setDefaultNightMode(store.theme());
        startActivity(new Intent(host, SplashActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
        host.finish();
    }

    /** Firebase only deletes an account after a recent sign-in, so ask for the password again. */
    private void confirmDeleteAccount(FirebaseUser user) {
        TextInputLayout layout = (TextInputLayout) getLayoutInflater().inflate(R.layout.dialog_password, null);
        TextInputEditText password = layout.findViewById(R.id.password);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        AlertDialog dialog = new MaterialAlertDialogBuilder(host).setTitle(R.string.delete_account)
                .setMessage(R.string.delete_account_text).setView(layout)
                .setPositiveButton(R.string.delete_account, null)
                .setNegativeButton(R.string.cancel, null).show();
        View confirm = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        confirm.setOnClickListener(v -> {
            String value = String.valueOf(password.getText());
            if (value.isEmpty() || user.getEmail() == null) {
                layout.setError(getString(R.string.error_password_empty));
                return;
            }
            confirm.setEnabled(false);
            user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), value))
                    .onSuccessTask(done -> {
                        LiveShare.close(host, LiveShare.ALERT);
                        LiveShare.close(host, LiveShare.SESSION);
                        return AccountSync.deleteCloudCopy();
                    })
                    .onSuccessTask(done -> user.delete())
                    .addOnCompleteListener(host, task -> {
                        confirm.setEnabled(true);
                        if (task.isSuccessful()) {
                            dialog.dismiss();
                            AccountSync.detach(host);
                            host.toast(R.string.account_deleted);
                            build();
                        } else {
                            layout.setError(getString(LoginActivity.errorText(task.getException())));
                        }
                    });
        });
    }
}
