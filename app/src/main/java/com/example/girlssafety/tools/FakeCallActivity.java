package com.example.girlssafety.tools;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.format.DateUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;

import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;

import com.example.girlssafety.R;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.io.IOException;

/**
 * Imitates an incoming call as an excuse to leave. While waiting it shows a black screen, so the phone looks
 * locked and the call can ring without Android's restrictions on opening screens from the background.
 */
public class FakeCallActivity extends BaseActivity {
    private static final int[] DELAYS = {0, 10, 30, 60, 300};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ring = this::ring;
    private final Runnable tick = this::tick;
    private MediaPlayer player;
    private Vibrator vibrator;
    private SafetyStore store;
    private ChipGroup delays;
    private long answeredAt;
    private OnBackPressedCallback back;
    private ActivityResultLauncher<PickVisualMediaRequest> choosePicture;
    private ActivityResultLauncher<Intent> chooseRingtone;
    private boolean fullPicture;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fake_call);
        setUpToolbar(R.string.fake_call_title);
        store = new SafetyStore(this);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        setVolumeControlStream(android.media.AudioManager.STREAM_RING);

        TextInputEditText name = findViewById(R.id.caller_name);
        name.setText(store.fakeCaller().isEmpty() ? getString(R.string.fake_caller_default) : store.fakeCaller());
        delays = findViewById(R.id.delays);
        for (int seconds : DELAYS) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, delays, false);
            chip.setId(View.generateViewId());
            chip.setTag(seconds);
            chip.setText(seconds == 0 ? getString(R.string.now) : seconds < 60
                    ? getString(R.string.seconds, seconds) : getString(R.string.minutes, seconds / 60));
            delays.addView(chip);
            if (seconds == 10) delays.check(chip.getId());
        }
        choosePicture = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::savePicture);
        chooseRingtone = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
            Uri uri = result.getData().getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            boolean own = uri != null && !RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE).equals(uri);
            store.setFakeRingtone(own ? uri.toString() : "");
            showOptions();
        });
        showOptions();
        findViewById(R.id.btn_start).setOnClickListener(v -> schedule());
        findViewById(R.id.btn_answer).setOnClickListener(v -> answer());
        findViewById(R.id.btn_decline).setOnClickListener(v -> finish());
        findViewById(R.id.btn_hang_up).setOnClickListener(v -> finish());
        back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                reset();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, back);
    }

    private void showOptions() {
        ViewGroup rows = findViewById(R.id.options);
        rows.removeAllViews();
        boolean picture = store.fakePicture().exists();
        Rows.add(rows, R.drawable.ic_person, getString(R.string.fake_picture),
                getString(picture ? R.string.fake_picture_set : R.string.fake_picture_none), v -> changePicture());
        if (picture) {
            Rows.addSwitch(rows, R.drawable.ic_expand, R.string.fake_full, R.string.fake_full_text,
                    store.fakeFullPicture(), store::setFakeFullPicture);
        }
        Rows.add(rows, R.drawable.ic_bell, getString(R.string.fake_ringtone), ringtoneName(), v -> changeRingtone());
    }

    private void changePicture() {
        if (!store.fakePicture().exists()) {
            pickPicture();
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.fake_picture)
                .setPositiveButton(R.string.fake_picture_change, (d, w) -> pickPicture())
                .setNegativeButton(R.string.fake_picture_remove, (d, w) -> {
                    store.fakePicture().delete();
                    showOptions();
                }).show();
    }

    /** The system picker hands over one picture, so no access to the gallery is needed. */
    private void pickPicture() {
        try {
            choosePicture.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
        } catch (ActivityNotFoundException e) {
            toast(R.string.no_app_for_action);
        }
    }

    private void savePicture(Uri uri) {
        if (uri == null) return;
        new Thread(() -> {
            boolean saved = CallerPicture.save(getApplicationContext(), uri, store.fakePicture());
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (!saved) toast(R.string.fake_picture_failed);
                showOptions();
            });
        }).start();
    }

    private Uri ringtone() {
        return store.fakeRingtone().isEmpty() ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                : Uri.parse(store.fakeRingtone());
    }

    private String ringtoneName() {
        if (store.fakeRingtone().isEmpty()) return getString(R.string.fake_ringtone_default);
        try {
            Ringtone tone = RingtoneManager.getRingtone(this, ringtone());
            String name = tone == null ? null : tone.getTitle(this);
            if (name != null) return name;
        } catch (RuntimeException e) {
            // The sound was deleted or is not readable; the phone's own ringtone is used when ringing.
        }
        return getString(R.string.fake_ringtone_default);
    }

    private void changeRingtone() {
        try {
            chooseRingtone.launch(new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, ringtone()));
        } catch (ActivityNotFoundException e) {
            toast(R.string.no_app_for_action);
        }
    }

    private void showPicture() {
        Bitmap picture = BitmapFactory.decodeFile(store.fakePicture().getPath());
        boolean full = picture != null && store.fakeFullPicture();
        for (int id : new int[]{R.id.incoming_picture, R.id.call_picture}) {
            ImageView view = findViewById(id);
            view.setImageDrawable(full || picture == null ? null : circle(picture));
            view.setVisibility(picture != null && !full ? View.VISIBLE : View.GONE);
        }
        ((ImageView) findViewById(R.id.full_picture)).setImageBitmap(full ? picture : null);
        fullPicture = full;
    }

    private Drawable circle(Bitmap picture) {
        int side = Math.min(picture.getWidth(), picture.getHeight());
        RoundedBitmapDrawable circle = RoundedBitmapDrawableFactory.create(getResources(), Bitmap.createBitmap(picture,
                (picture.getWidth() - side) / 2, (picture.getHeight() - side) / 2, side, side));
        circle.setCircular(true);
        return circle;
    }

    private void schedule() {
        showPicture();
        TextInputEditText field = findViewById(R.id.caller_name);
        String name = String.valueOf(field.getText()).trim();
        store.setFakeCaller(name);
        if (name.isEmpty()) name = getString(R.string.fake_caller_default);
        ((TextView) findViewById(R.id.incoming_name)).setText(name);
        ((TextView) findViewById(R.id.call_name)).setText(name);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        field.clearFocus();
        androidx.core.view.WindowCompat.getInsetsController(getWindow(), field)
                .hide(androidx.core.view.WindowInsetsCompat.Type.ime());
        back.setEnabled(true);
        show(R.id.waiting);
        int seconds = (int) delays.findViewById(delays.getCheckedChipId()).getTag();
        handler.postDelayed(ring, seconds * 1000L);
    }

    private void show(int visible) {
        for (int id : new int[]{R.id.setup, R.id.waiting, R.id.incoming, R.id.in_call}) {
            findViewById(id).setVisibility(id == visible ? View.VISIBLE : View.GONE);
        }
        findViewById(R.id.full_picture).setVisibility(fullPicture
                && (visible == R.id.incoming || visible == R.id.in_call) ? View.VISIBLE : View.GONE);
        boolean setup = visible == R.id.setup;
        findViewById(R.id.root).setBackgroundColor(getColor(setup ? R.color.background
                : visible == R.id.waiting ? R.color.black : R.color.call_background));
        WindowManager.LayoutParams window = getWindow().getAttributes();
        window.screenBrightness = visible == R.id.waiting ? 0.01f
                : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(window);
        androidx.core.view.WindowInsetsControllerCompat bars =
                androidx.core.view.WindowCompat.getInsetsController(getWindow(), findViewById(R.id.root));
        if (visible == R.id.waiting) {
            bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        } else {
            bars.show(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        }
        boolean night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        bars.setAppearanceLightStatusBars(setup && !night);
    }

    private void ring() {
        show(R.id.incoming);
        // A chosen ringtone can be deleted later; the call must ring all the same.
        if (!play(ringtone())) play(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
        vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 1000, 1000}, 0));
    }

    private boolean play(Uri sound) {
        player = new MediaPlayer();
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());
            player.setDataSource(this, sound);
            player.setLooping(true);
            player.prepare();
            player.start();
            return true;
        } catch (IOException | RuntimeException e) {
            releasePlayer(); // No ringtone set: the screen and vibration still work.
            return false;
        }
    }

    private void answer() {
        silence();
        answeredAt = SystemClock.elapsedRealtime();
        show(R.id.in_call);
        tick();
    }

    private void tick() {
        ((TextView) findViewById(R.id.call_time)).setText(
                DateUtils.formatElapsedTime((SystemClock.elapsedRealtime() - answeredAt) / 1000));
        handler.postDelayed(tick, 1000);
    }

    private void silence() {
        releasePlayer();
        vibrator.cancel();
    }

    private void releasePlayer() {
        if (player != null) player.release();
        player = null;
    }

    private void reset() {
        handler.removeCallbacksAndMessages(null);
        silence();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        back.setEnabled(false);
        show(R.id.setup);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        silence();
        super.onDestroy();
    }
}
