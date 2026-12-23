package com.example.girlssafety.tools;

import android.content.Context;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Loud two-tone siren on the alarm channel, plus the flashlight. Both work without any permission. */
public final class SirenPlayer {
    private static final int RATE = 22050;
    private static AudioTrack track;
    private static int previousVolume = -1;
    private static boolean torchOn;

    private SirenPlayer() {
    }

    public static boolean isPlaying() {
        return track != null;
    }

    public static void start(Context context) {
        if (track != null) return;
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        previousVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM);
        setAlarmVolume(audio, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM));
        short[] wave = sweep();
        track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(wave.length * 2)
                .build();
        track.write(wave, 0, wave.length);
        track.setLoopPoints(0, wave.length, -1);
        track.play();
    }

    public static void stop(Context context) {
        if (track == null) return;
        track.stop();
        track.release();
        track = null;
        setAlarmVolume((AudioManager) context.getSystemService(Context.AUDIO_SERVICE), previousVolume);
    }

    private static void setAlarmVolume(AudioManager audio, int volume) {
        try {
            audio.setStreamVolume(AudioManager.STREAM_ALARM, volume, 0);
        } catch (SecurityException ignored) {
            // Do Not Disturb can block volume changes; the siren still plays at the current level.
        }
    }

    /** One second rising and falling between 800 and 1900 Hz, the range the ear hears best. */
    private static short[] sweep() {
        short[] wave = new short[RATE];
        double phase = 0;
        for (int i = 0; i < wave.length; i++) {
            double position = Math.abs(2.0 * i / wave.length - 1);
            phase += 2 * Math.PI * (1900 - 1100 * position) / RATE;
            wave[i] = (short) (Math.signum(Math.sin(phase)) * 0.35 * Short.MAX_VALUE
                    + Math.sin(phase) * 0.6 * Short.MAX_VALUE);
        }
        return wave;
    }

    public static boolean isTorchOn() {
        return torchOn;
    }

    /** @return false when the phone has no usable flash */
    public static boolean setTorch(Context context, boolean on) {
        CameraManager cameras = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        try {
            for (String id : cameras.getCameraIdList()) {
                Boolean flash = cameras.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(flash)) {
                    cameras.setTorchMode(id, on);
                    torchOn = on;
                    return true;
                }
            }
        } catch (CameraAccessException | IllegalArgumentException e) {
            return false;
        }
        return false;
    }
}
