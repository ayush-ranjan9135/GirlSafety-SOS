package com.example.girlssafety.tools;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.util.Log;

import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.example.girlssafety.data.Evidence;
import com.example.girlssafety.sos.Live;
import com.example.girlssafety.sos.Notifications;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Records sound after the user pressed Record, with a notification the whole time. Separate from the service that
 * runs an SOS, so nothing that goes wrong here can hold up or stop an alert.
 */
public class RecorderService extends Service {
    private static final String TAG = "RecorderService";
    public static final String ACTION_STOP = "stop";
    private static final long LIMIT_MS = 60 * 60_000L;

    private static long startedAt;
    private static boolean failed;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaRecorder recorder;
    private ParcelFileDescriptor input;
    private PowerManager.WakeLock wakeLock;

    /** Call from a visible screen: Android gives the microphone to nobody else. */
    public static void start(Context context) {
        failed = false;
        try {
            ContextCompat.startForegroundService(context, new Intent(context, RecorderService.class));
        } catch (IllegalStateException | SecurityException e) {
            fail(e);
        }
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, RecorderService.class));
    }

    /** Start time of the running recording, or 0. */
    public static long startedAt() {
        return startedAt;
    }

    /** Whether the last recording could not be started or stopped by itself. */
    public static boolean hasFailed() {
        return failed;
    }

    private static void fail(Exception e) {
        Log.w(TAG, "Recording failed: " + e.getClass().getSimpleName());
        failed = true;
        Live.changed();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (recorder != null) return START_NOT_STICKY;
        long now = System.currentTimeMillis();
        try {
            ServiceCompat.startForeground(this, Notifications.RECORDING_ID, Notifications.recording(this, now),
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE : 0);
            startedAt = now;
            // Voice SOS lets go of the microphone first.
            com.example.girlssafety.sos.VoiceListener.update(this);
            record(Evidence.create(this, now));
        } catch (IOException | RuntimeException e) {
            fail(e);
            stopSelf();
            return START_NOT_STICKY;
        }
        wakeLock = ((PowerManager) getSystemService(POWER_SERVICE))
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GirlsSafety:Recorder");
        wakeLock.acquire(LIMIT_MS + 60_000);
        handler.postDelayed(this::stopSelf, LIMIT_MS);
        Live.changed();
        return START_NOT_STICKY;
    }

    /** The recorder writes into a pipe and a thread encrypts what comes out, so no plain file ever exists. */
    private void record(File file) throws IOException {
        ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
        input = pipe[1];
        OutputStream sealed;
        try {
            sealed = Evidence.write(file);
        } catch (IOException e) {
            pipe[0].close();
            throw e;
        }
        Thread writer = new Thread(() -> copy(new ParcelFileDescriptor.AutoCloseInputStream(pipe[0]), sealed, file));
        writer.start();
        recorder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? new MediaRecorder(this) : new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        // The only format here that can be written into a pipe and played after being cut off.
        recorder.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioChannels(1);
        recorder.setAudioSamplingRate(16_000);
        recorder.setAudioEncodingBitRate(32_000);
        recorder.setOutputFile(input.getFileDescriptor());
        recorder.setOnErrorListener((r, what, extra) -> {
            fail(new IOException());
            stopSelf();
        });
        recorder.prepare();
        recorder.start();
    }

    private void copy(InputStream sound, OutputStream sealed, File file) {
        long total = 0;
        boolean broken = false;
        try (InputStream in = sound; OutputStream out = sealed) {
            byte[] buffer = new byte[4096];
            for (int read; (read = in.read(buffer)) > 0; total += read) out.write(buffer, 0, read);
        } catch (IOException e) {
            broken = true; // Most likely the storage is full. What was written so far stays.
        }
        if (total == 0) file.delete();
        boolean stopped = broken;
        handler.post(() -> {
            if (stopped) {
                fail(new IOException());
                stopSelf();
            }
            Live.changed();
        });
    }

    @Override
    public void onDestroy() {
        // Keeps the message of a writer that is still finishing.
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException e) {
                Log.w(TAG, "Stopped before any sound arrived");
            }
            recorder.release();
        }
        try {
            if (input != null) input.close();
        } catch (IOException ignored) {
            // The recording itself is already with the writer.
        }
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        startedAt = 0;
        Live.changed();
        super.onDestroy();
    }
}
