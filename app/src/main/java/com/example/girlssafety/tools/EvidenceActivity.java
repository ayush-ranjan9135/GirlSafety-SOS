package com.example.girlssafety.tools;

import android.app.KeyguardManager;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaDataSource;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.example.girlssafety.R;
import com.example.girlssafety.data.Evidence;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.PermissionRequester;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Starts and stops a sound recording, and plays, saves or deletes earlier ones. */
public class EvidenceActivity extends BaseActivity {
    private static final String CHOSEN = "chosen";

    private final Runnable refresh = this::build;
    private PermissionRequester permissions;
    private ActivityResultLauncher<Intent> unlock;
    private ActivityResultLauncher<String> save;
    private boolean unlocked;
    /** The recording that is being saved while the system's file picker is open. */
    private String chosen;
    private MediaPlayer player;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.evidence_title);
        permissions = new PermissionRequester(this);
        if (savedInstanceState != null) chosen = savedInstanceState.getString(CHOSEN);
        unlock = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            unlocked = result.getResultCode() == RESULT_OK;
            build();
        });
        save = registerForActivityResult(new ActivityResultContracts.CreateDocument("audio/aac"), this::saveCopy);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(CHOSEN, chosen);
    }

    /** Starts or stops. The first time it explains what recording means before anything is recorded. */
    public static void toggle(BaseActivity activity, PermissionRequester permissions) {
        SafetyStore store = new SafetyStore(activity);
        if (RecorderService.startedAt() != 0) {
            RecorderService.stop(activity);
        } else if (!store.evidenceAgreed()) {
            new MaterialAlertDialogBuilder(activity).setTitle(R.string.evidence_title).setMessage(R.string.evidence_consent)
                    .setPositiveButton(R.string.evidence_agree, (d, w) -> {
                        store.setEvidenceAgreed();
                        toggle(activity, permissions);
                    })
                    .setNegativeButton(R.string.not_now, null).show();
        } else if (!com.example.girlssafety.sos.VoiceListener.hasPermission(activity)) {
            permissions.microphone(() -> {
                if (com.example.girlssafety.sos.VoiceListener.hasPermission(activity)) RecorderService.start(activity);
            });
        } else {
            RecorderService.start(activity);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        Live.listen(refresh);
        build();
    }

    @Override
    protected void onStop() {
        Live.unlisten(refresh);
        stopPlaying();
        // Locked again for whoever opens the app next.
        unlocked = false;
        super.onStop();
    }

    private void build() {
        ViewGroup list = findViewById(R.id.list);
        list.removeAllViews();
        Rows.text(list, getString(R.string.evidence_intro));
        long since = RecorderService.startedAt();
        ViewGroup card = Rows.card(list);
        if (since == 0) {
            Rows.add(card, R.drawable.ic_mic, getString(R.string.evidence_start), getString(RecorderService.hasFailed()
                    ? R.string.evidence_failed : R.string.evidence_start_text), v -> toggle(this, permissions));
        } else {
            Rows.setIcon(Rows.add(card, R.drawable.ic_mic, getString(R.string.evidence_stop),
                    getString(R.string.evidence_since, clock(since)), v -> toggle(this, permissions)),
                    R.drawable.ic_mic, R.color.error);
        }
        List<File> recordings = Evidence.list(this);
        // The one that is still running cannot be played yet.
        recordings.removeIf(file -> Evidence.startedAt(file) == since);
        if (!recordings.isEmpty()) {
            Rows.header(list, R.string.evidence_saved);
            card = Rows.card(list);
            if (unlocked) {
                for (File file : recordings) addRecording(card, file);
            } else {
                Rows.add(card, R.drawable.ic_lock, getString(R.string.evidence_show, recordings.size()),
                        getString(R.string.evidence_show_text), v -> askToUnlock());
            }
        }
        Rows.text(list, getString(R.string.evidence_note));
    }

    private static String clock(long time) {
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(time));
    }

    private void addRecording(ViewGroup card, File file) {
        long start = Evidence.startedAt(file);
        String title = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(new Date(start));
        String length = DateUtils.formatElapsedTime(Math.max(0, file.lastModified() - start) / 1000);
        Rows.add(card, R.drawable.ic_volume, title, getString(R.string.evidence_length, length), v ->
                new MaterialAlertDialogBuilder(this).setTitle(title)
                        .setItems(new CharSequence[]{getString(R.string.evidence_play), getString(R.string.evidence_copy),
                                getString(R.string.evidence_delete)}, (d, which) -> {
                            if (which == 0) load(file, sound -> play(title, sound));
                            else if (which == 1) confirmCopy(file);
                            else confirmDelete(file);
                        }).show());
    }

    /** Someone who picks up the unlocked phone should not find these. */
    @SuppressWarnings("deprecation")
    private void askToUnlock() {
        KeyguardManager lock = getSystemService(KeyguardManager.class);
        Intent ask = lock.createConfirmDeviceCredentialIntent(getString(R.string.evidence_title), null);
        if (ask == null) {
            // The phone has no screen lock to ask for.
            unlocked = true;
            build();
        } else {
            unlock.launch(ask);
        }
    }

    private interface Sound {
        void ready(byte[] sound);
    }

    private void load(File file, Sound next) {
        new Thread(() -> {
            byte[] sound = null;
            try {
                sound = Evidence.read(file);
            } catch (IOException | OutOfMemoryError e) {
                // Reported below.
            }
            byte[] result = sound;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (result == null) toast(R.string.evidence_unreadable);
                else next.ready(result);
            });
        }).start();
    }

    private void play(String title, byte[] sound) {
        stopPlaying();
        MediaPlayer started = new MediaPlayer();
        player = started;
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(title).setMessage(R.string.evidence_playing)
                .setPositiveButton(R.string.evidence_stop_playing, null).setOnDismissListener(d -> stopPlaying()).create();
        try {
            started.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            started.setDataSource(new InMemory(sound));
            started.setOnCompletionListener(p -> dialog.dismiss());
            started.prepare();
            started.start();
            dialog.show();
        } catch (IOException | RuntimeException e) {
            stopPlaying();
            toast(R.string.evidence_unreadable);
        }
    }

    private void stopPlaying() {
        if (player != null) player.release();
        player = null;
    }

    private void confirmCopy(File file) {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.evidence_copy).setMessage(R.string.evidence_copy_text)
                .setPositiveButton(R.string.evidence_copy, (d, w) -> {
                    chosen = file.getPath();
                    try {
                        save.launch(new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
                                .format(new Date(Evidence.startedAt(file))) + ".aac");
                    } catch (android.content.ActivityNotFoundException e) {
                        toast(R.string.no_app_for_action);
                    }
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void saveCopy(Uri target) {
        if (target == null || chosen == null) return;
        load(new File(chosen), sound -> new Thread(() -> {
            boolean ok = false;
            try (OutputStream out = getContentResolver().openOutputStream(target)) {
                if (out != null) {
                    out.write(sound);
                    ok = true;
                }
            } catch (IOException | RuntimeException e) {
                // Reported below.
            }
            int message = ok ? R.string.saved : R.string.evidence_copy_failed;
            runOnUiThread(() -> toast(message));
        }).start());
    }

    private void confirmDelete(File file) {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.evidence_delete).setMessage(R.string.evidence_delete_text)
                .setPositiveButton(R.string.evidence_delete, (d, w) -> {
                    file.delete();
                    build();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private static final class InMemory extends MediaDataSource {
        private final byte[] sound;

        InMemory(byte[] sound) {
            this.sound = sound;
        }

        @Override
        public int readAt(long position, byte[] buffer, int offset, int size) {
            if (position >= sound.length) return -1;
            int length = (int) Math.min(size, sound.length - position);
            System.arraycopy(sound, (int) position, buffer, offset, length);
            return length;
        }

        @Override
        public long getSize() {
            return sound.length;
        }

        @Override
        public void close() {
        }
    }
}
