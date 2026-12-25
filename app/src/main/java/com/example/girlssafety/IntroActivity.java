package com.example.girlssafety;

import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.ui.SkyView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;

import java.io.IOException;
import java.util.Locale;

/**
 * The introduction: a short video stored in the app, with captions below it. It needs no internet, can be left at any
 * time and starts without sound. If the phone cannot play the video, the same captions become a guide to read.
 */
public class IntroActivity extends BaseActivity implements TextureView.SurfaceTextureListener {
    /** Opened from Settings: only closes at the end and does not change what the first start remembers. */
    public static final String EXTRA_REPLAY = "replay";
    private static final int TICK_MS = 200;
    /** "Previous" starts the same part again after this time, like a music player. */
    private static final int RESTART_MS = 2_500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::onTick;
    private SafetyStore store;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private MediaPlayer player;
    private Surface surface;
    private Slider slider;
    private MaterialButton play, sound;
    private boolean replay, prepared, broken, finished, wantsToPlay;
    private boolean muted = true;
    private int position;
    private int shown = -1;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_intro);
        setUpToolbar(R.string.intro_title);
        store = new SafetyStore(this);
        audio = getSystemService(AudioManager.class);
        replay = getIntent().getBooleanExtra(EXTRA_REPLAY, false);
        // Someone who asked for less motion decides for themselves when it starts.
        wantsToPlay = Motion.isOn();
        position = replay ? 0 : IntroScenes.START_MS[Math.min(store.introScene(), IntroScenes.count() - 1)];
        if (state != null) {
            position = state.getInt("position");
            wantsToPlay = state.getBoolean("playing");
            muted = state.getBoolean("muted");
            finished = state.getBoolean("finished");
        }
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        setUpControls();
        setUpStage();
        showPosition();
        showSound();
        showPlaying();
        if (finished) showFinished();
        preparePlayer();
    }

    private void setUpControls() {
        play = findViewById(R.id.btn_play);
        sound = findViewById(R.id.btn_sound);
        slider = findViewById(R.id.position);
        slider.setValueTo(IntroScenes.LENGTH_MS);
        slider.setLabelFormatter(value -> time((int) value));
        slider.addOnChangeListener((s, value, fromUser) -> {
            if (fromUser) seek((int) value);
        });
        play.setOnClickListener(v -> setPlaying(!wantsToPlay));
        sound.setOnClickListener(v -> {
            muted = !muted;
            applySound();
        });
        findViewById(R.id.btn_previous).setOnClickListener(v -> {
            int scene = IntroScenes.at(position);
            boolean restart = !broken && position - IntroScenes.START_MS[scene] > RESTART_MS;
            seek(IntroScenes.START_MS[restart ? scene : Math.max(0, scene - 1)]);
        });
        findViewById(R.id.btn_forward).setOnClickListener(v -> {
            int next = IntroScenes.at(position) + 1;
            if (next < IntroScenes.count()) seek(IntroScenes.START_MS[next]);
            else finishVideo();
        });
        findViewById(R.id.btn_replay).setOnClickListener(v -> startAgain());
        findViewById(R.id.btn_again).setOnClickListener(v -> startAgain());
        View skip = findViewById(R.id.btn_skip);
        skip.setVisibility(replay ? View.GONE : View.VISIBLE);
        skip.setOnClickListener(v -> leave(LoginActivity.class));
        MaterialButton start = findViewById(R.id.btn_start);
        start.setText(replay ? R.string.intro_close : R.string.intro_start);
        start.setOnClickListener(v -> {
            if (replay) finish();
            else leave(RegisterActivity.class);
        });
    }

    /** Leaves room for the bar, the controls and the longest caption. */
    private void setUpStage() {
        View stage = findViewById(R.id.stage);
        float density = getResources().getDisplayMetrics().density;
        android.content.res.Configuration screen = getResources().getConfiguration();
        boolean sideways = screen.screenWidthDp > screen.screenHeightDp && screen.screenHeightDp < 600;
        float height = Math.max(hasRoom() && !sideways ? 170 : 120, Math.min(
                screen.screenHeightDp - (sideways ? 220 : 490), (screen.screenWidthDp - 32) * 896 / 720f));
        if (sideways) {
            ((LinearLayout) findViewById(R.id.content)).setOrientation(LinearLayout.HORIZONTAL);
            View caption = findViewById(R.id.caption);
            LinearLayout.LayoutParams beside = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            beside.setMarginStart(Math.round(12 * density));
            caption.setLayoutParams(beside);
        }
        ViewGroup.LayoutParams size = stage.getLayoutParams();
        size.height = Math.round(height * density);
        size.width = Math.round(height * 720 / 896 * density);
        stage.setLayoutParams(size);
        ((TextureView) findViewById(R.id.video)).setSurfaceTextureListener(this);
    }

    private void preparePlayer() {
        player = new MediaPlayer();
        try (AssetFileDescriptor file = getResources().openRawResourceFd(R.raw.intro)) {
            player.setAudioAttributes(sounds());
            player.setDataSource(file.getFileDescriptor(), file.getStartOffset(), file.getLength());
            player.setOnPreparedListener(p -> {
                prepared = true;
                applySound();
                p.seekTo(position, MediaPlayer.SEEK_CLOSEST);
                if (wantsToPlay && !finished) setPlaying(true);
            });
            player.setOnCompletionListener(p -> finishVideo());
            player.setOnErrorListener((p, what, extra) -> {
                Log.w("Intro", "Video failed: " + what + " " + extra);
                showGuide();
                return true;
            });
            player.prepareAsync();
        } catch (IOException | RuntimeException e) {
            Log.w("Intro", "Video cannot be opened", e);
            showGuide();
        }
    }

    private static AudioAttributes sounds() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build();
    }

    private void setPlaying(boolean on) {
        wantsToPlay = on;
        if (prepared) {
            if (on) player.start();
            else if (player.isPlaying()) player.pause();
            applySound();
        }
        handler.removeCallbacks(tick);
        if (on) handler.postDelayed(tick, TICK_MS);
        showPlaying();
    }

    private void onTick() {
        if (!prepared || finished) return;
        if (player.isPlaying()) {
            position = player.getCurrentPosition();
            showPosition();
        }
        if (wantsToPlay) handler.postDelayed(tick, TICK_MS);
    }

    private void seek(int ms) {
        position = ms;
        if (prepared) player.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
        showPosition();
    }

    private void startAgain() {
        finished = false;
        findViewById(R.id.player).setVisibility(View.VISIBLE);
        findViewById(R.id.finished).setVisibility(View.GONE);
        shown = -1;
        seek(0);
        if (!broken) setPlaying(true);
    }

    /** Other apps' music only stops while this video is really making sound. */
    private void applySound() {
        boolean loud = !muted && wantsToPlay && prepared;
        if (loud && focus == null) {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(sounds())
                    .setOnAudioFocusChangeListener(change -> {
                        // A call or another app needs the speaker.
                        if (change < 0 && focus != null) setPlaying(false);
                    }, handler).build();
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                focus = null;
                muted = true;
            }
        } else if (!loud && focus != null) {
            AudioFocusRequest old = focus;
            focus = null;
            audio.abandonAudioFocusRequest(old);
        }
        if (prepared) player.setVolume(muted ? 0 : 1, muted ? 0 : 1);
        showSound();
    }

    private void showSound() {
        sound.setIconResource(muted ? R.drawable.ic_volume_off : R.drawable.ic_volume);
        sound.setContentDescription(getString(muted ? R.string.intro_sound_on : R.string.intro_sound_off));
    }

    private void showPlaying() {
        play.setIconResource(wantsToPlay ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(getString(wantsToPlay ? R.string.intro_pause : R.string.intro_play));
    }

    private static String time(int ms) {
        return String.format(Locale.getDefault(), "%d:%02d", ms / 60_000, ms / 1000 % 60);
    }

    private void showPosition() {
        slider.setValue(Math.max(0, Math.min(IntroScenes.LENGTH_MS, position)));
        ((TextView) findViewById(R.id.time)).setText(getString(R.string.intro_time, time(position),
                time(IntroScenes.LENGTH_MS)));
        int scene = IntroScenes.at(position);
        if (scene == shown || finished) return;
        shown = scene;
        if (!replay && !store.introDone()) store.setIntroScene(scene);
        View part = findViewById(R.id.part);
        part.setVisibility(View.VISIBLE);
        ((TextView) part).setText(getString(R.string.intro_part, scene + 1, IntroScenes.count()));
        ((TextView) findViewById(R.id.caption_title)).setText(IntroScenes.TITLES[scene]);
        ((TextView) findViewById(R.id.caption_text)).setText(IntroScenes.TEXTS[scene]);
        // With large text people scroll to the caption; do not take them away from it.
        if (hasRoom()) findViewById(R.id.scroll).scrollTo(0, 0);
        if (broken) {
            ((ImageView) findViewById(R.id.still_icon)).setImageResource(IntroScenes.ICONS[scene]);
            ((SkyView) findViewById(R.id.still_sky)).setLights(3 + scene * 4);
        }
        fadeCaption();
    }

    private void fadeCaption() {
        View caption = findViewById(R.id.caption);
        caption.animate().cancel();
        caption.setAlpha(1);
        if (!Motion.isOn()) return;
        caption.setAlpha(0);
        caption.animate().alpha(1).setDuration(220).start();
    }

    /** The same introduction without the video: previous and next go through its parts. */
    private void showGuide() {
        broken = true;
        prepared = false;
        setPlaying(false);
        releasePlayer();
        findViewById(R.id.video).setVisibility(View.GONE);
        findViewById(R.id.still).setVisibility(View.VISIBLE);
        findViewById(R.id.broken).setVisibility(View.VISIBLE);
        findViewById(R.id.timeline).setVisibility(View.GONE);
        play.setVisibility(View.GONE);
        sound.setVisibility(View.GONE);
        findViewById(R.id.btn_replay).setVisibility(View.GONE);
        shown = -1;
        showPosition();
    }

    private void finishVideo() {
        if (finished) return;
        setPlaying(false);
        finished = true;
        if (!replay) store.setIntroDone();
        showFinished();
        fadeCaption();
    }

    private void showFinished() {
        findViewById(R.id.player).setVisibility(View.GONE);
        findViewById(R.id.finished).setVisibility(View.VISIBLE);
        findViewById(R.id.part).setVisibility(View.GONE);
        ((TextView) findViewById(R.id.caption_title)).setText(R.string.intro_done);
        ((TextView) findViewById(R.id.caption_text)).setText(R.string.intro_done_text);
    }

    private void leave(Class<? extends android.app.Activity> screen) {
        store.setIntroDone();
        startActivity(LoginActivity.firstRun(this, screen));
        finish();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Off the screen it neither plays nor makes sound. It waits where it was.
        if (!isChangingConfigurations()) setPlaying(false);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("position", position);
        out.putBoolean("playing", wantsToPlay);
        out.putBoolean("muted", muted);
        out.putBoolean("finished", finished);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        wantsToPlay = false;
        prepared = false;
        applySound();
        releasePlayer();
        super.onDestroy();
    }

    private void releasePlayer() {
        if (player != null) player.release();
        player = null;
        if (surface != null) surface.release();
        surface = null;
    }

    @Override
    public void onSurfaceTextureAvailable(@NonNull SurfaceTexture texture, int width, int height) {
        if (player == null) return;
        surface = new Surface(texture);
        player.setSurface(surface);
        // Draws the picture of this moment even while the video is paused.
        if (prepared && !player.isPlaying()) player.seekTo(position, MediaPlayer.SEEK_CLOSEST);
    }

    @Override
    public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture texture, int width, int height) {
    }

    @Override
    public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture texture) {
        if (player != null) player.setSurface(null);
        if (surface != null) surface.release();
        surface = null;
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(@NonNull SurfaceTexture texture) {
    }
}
