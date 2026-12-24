package com.example.girlssafety.tools;

import android.os.Bundle;
import android.view.ViewGroup;

import com.example.girlssafety.R;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.sos.VoiceListener;
import com.example.girlssafety.sos.VoicePhrase;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.PermissionRequester;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Turns voice SOS on, sets the phrase, and lets the user practise: nothing is ever sent from this screen. */
public class VoiceActivity extends BaseActivity {
    private final Runnable refresh = this::build;
    private PermissionRequester permissions;
    private SafetyStore store;
    private boolean heard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.voice_title);
        permissions = new PermissionRequester(this);
        store = new SafetyStore(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Live.listen(refresh);
        VoiceListener.practise(this, () -> {
            heard = true;
            build();
        });
        build();
    }

    @Override
    protected void onStop() {
        Live.unlisten(refresh);
        VoiceListener.practise(this, null);
        super.onStop();
    }

    private void build() {
        ViewGroup list = findViewById(R.id.list);
        list.removeAllViews();
        Rows.text(list, getString(R.string.voice_intro));
        if (!VoiceListener.isPossible(this)) {
            Rows.add(Rows.card(list), R.drawable.ic_error, R.string.voice_impossible, R.string.voice_impossible_text, null);
            return;
        }
        boolean on = store.voiceSos() && VoiceListener.hasPermission(this);
        ViewGroup card = Rows.card(list);
        Rows.addSwitch(card, R.drawable.ic_mic, R.string.voice_title, R.string.voice_switch_text, on, this::turn);
        Rows.add(card, R.drawable.ic_edit, getString(R.string.voice_phrase), VoiceListener.phrase(this), v -> editPhrase());
        if (on) {
            Rows.header(list, R.string.voice_practice);
            card = Rows.card(list);
            VoiceListener.State state = VoiceListener.state();
            if (heard) {
                Rows.add(card, R.drawable.ic_check_circle, R.string.voice_heard, R.string.voice_heard_text, null);
            } else if (state == VoiceListener.State.LISTENING) {
                Rows.add(card, R.drawable.ic_mic, getString(R.string.voice_say, VoiceListener.phrase(this)),
                        getString(R.string.voice_say_text), null);
            } else if (state == VoiceListener.State.NO_LANGUAGE) {
                Rows.add(card, R.drawable.ic_error, R.string.voice_no_language, R.string.voice_no_language_text,
                        v -> download());
            } else {
                Rows.add(card, R.drawable.ic_timer, R.string.voice_waiting, R.string.voice_waiting_text, null);
            }
        }
        Rows.text(list, getString(R.string.voice_limits));
    }

    private void turn(boolean on) {
        heard = false;
        if (!on) {
            save(false);
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.voice_title).setMessage(R.string.voice_consent)
                .setPositiveButton(R.string.voice_agree, (d, w) -> {
                    if (VoiceListener.hasPermission(this)) save(true);
                    else permissions.microphone(() -> save(VoiceListener.hasPermission(this)));
                })
                .setNegativeButton(R.string.not_now, (d, w) -> build())
                .setOnCancelListener(d -> build()).show();
    }

    private void save(boolean on) {
        store.setVoiceSos(on);
        GuardService.updateMicrophone();
        VoiceListener.restart(this);
        build();
    }

    private void download() {
        if (VoiceListener.downloadLanguage(this)) toast(R.string.voice_downloading);
        else open(new android.content.Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS));
    }

    private void editPhrase() {
        TextInputLayout layout = (TextInputLayout) getLayoutInflater().inflate(R.layout.dialog_message, null);
        TextInputEditText field = layout.findViewById(R.id.message);
        layout.setHint(R.string.voice_phrase);
        layout.setHelperText(getString(R.string.voice_phrase_help));
        field.setText(VoiceListener.phrase(this));
        new MaterialAlertDialogBuilder(this).setTitle(R.string.voice_phrase).setView(layout)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String phrase = String.valueOf(field.getText()).trim();
                    if (!VoicePhrase.isUsable(phrase)) {
                        toast(R.string.voice_phrase_short);
                        return;
                    }
                    store.setVoicePhrase(phrase.equals(getString(R.string.voice_phrase_default)) ? "" : phrase);
                    heard = false;
                    VoiceListener.restart(this);
                    build();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }
}
