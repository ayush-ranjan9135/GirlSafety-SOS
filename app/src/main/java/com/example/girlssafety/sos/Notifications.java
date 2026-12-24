package com.example.girlssafety.sos;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.girlssafety.R;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.tools.EvidenceActivity;
import com.example.girlssafety.tools.RecorderService;

public final class Notifications {
    static final int ONGOING_ID = 1;
    static final int PROMPT_ID = 2;
    public static final int RECORDING_ID = 3;
    private static final String CHANNEL_ALERT = "sos";
    private static final String CHANNEL_SESSION = "session";
    private static final String CHANNEL_PROMPT = "check_in";

    private Notifications() {
    }

    public static void createChannels(Context c) {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        NotificationChannel alert = new NotificationChannel(CHANNEL_ALERT,
                c.getString(R.string.channel_sos), NotificationManager.IMPORTANCE_HIGH);
        // An SOS must not make noise that could give the user away.
        alert.setSound(null, null);
        alert.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        NotificationChannel session = new NotificationChannel(CHANNEL_SESSION,
                c.getString(R.string.channel_session), NotificationManager.IMPORTANCE_LOW);
        NotificationChannel prompt = new NotificationChannel(CHANNEL_PROMPT,
                c.getString(R.string.channel_prompt), NotificationManager.IMPORTANCE_HIGH);
        prompt.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        prompt.enableVibration(true);
        prompt.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
        manager.createNotificationChannel(alert);
        manager.createNotificationChannel(session);
        manager.createNotificationChannel(prompt);
    }

    private static NotificationCompat.Builder builder(Context c, String channel, Class<?> screen) {
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, screen).putExtra(SosActivity.EXTRA_VIEW_ONLY, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_shield)
                .setColor(ContextCompat.getColor(c, R.color.primary))
                .setContentIntent(open)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);
    }

    private static PendingIntent action(Context c, String action) {
        Intent intent = new Intent(c, GuardService.class).setAction(action);
        return PendingIntent.getForegroundService(c, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    static Notification ongoing(Context c, SafetySession session) {
        String alertChannel = Live.sosScreenVisible ? CHANNEL_SESSION : CHANNEL_ALERT;
        switch (Live.phase) {
            case COUNTDOWN:
                return builder(c, alertChannel, SosActivity.class).setOngoing(true)
                        .setContentTitle(c.getString(R.string.notif_countdown_title))
                        .setContentText(c.getString(R.string.notif_countdown_text))
                        .addAction(0, c.getString(R.string.cancel), action(c, GuardService.ACTION_CANCEL))
                        .build();
            case LOCATING:
            case ACTIVE:
                // No one-tap "I'm safe" here: ending an alert by accident is worse than one extra tap.
                return builder(c, alertChannel, SosActivity.class).setOngoing(true).setOnlyAlertOnce(true)
                        .setContentTitle(c.getString(R.string.notif_sos_title))
                        .setContentText(c.getString(R.string.notif_sos_text))
                        .build();
            default:
                break;
        }
        if (session != null) {
            boolean timed = session.isTimed();
            boolean journey = session.type == SafetySession.JOURNEY;
            boolean missed = session.missedAt != 0;
            String text = c.getString(missed ? R.string.not_confirmed_text : journey ? R.string.notif_journey_text
                    : timed ? R.string.notif_checkin_text : R.string.notif_share_text);
            if (VoiceListener.state() == VoiceListener.State.LISTENING) text += " " + c.getString(R.string.voice_listening);
            NotificationCompat.Builder b = builder(c, CHANNEL_SESSION, SessionActivity.class).setOngoing(true)
                    .setContentTitle(c.getString(missed ? R.string.not_confirmed_title : title(session)))
                    .setContentText(text).setStyle(new NotificationCompat.BigTextStyle().bigText(text)).setOnlyAlertOnce(true)
                    .setWhen(session.endsAt).setUsesChronometer(!missed).setChronometerCountDown(!missed)
                    .addAction(0, c.getString(done(session)),
                            action(c, GuardService.ACTION_SESSION_STOP));
            if (timed) b.addAction(0, c.getString(R.string.add_15), action(c, GuardService.ACTION_SESSION_EXTEND));
            return b.build();
        }
        return builder(c, CHANNEL_SESSION, SosActivity.class)
                .setContentTitle(c.getString(R.string.app_name)).build();
    }

    public static Notification recording(Context c, long since) {
        PendingIntent stop = PendingIntent.getService(c, 0, new Intent(c, RecorderService.class)
                .setAction(RecorderService.ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        return builder(c, CHANNEL_SESSION, EvidenceActivity.class).setOngoing(true).setSmallIcon(R.drawable.ic_mic)
                .setContentTitle(c.getString(R.string.evidence_running))
                .setContentText(c.getString(R.string.evidence_running_text))
                .setWhen(since).setUsesChronometer(true)
                .addAction(0, c.getString(R.string.evidence_stop), stop).build();
    }

    /** Name of what is running. */
    public static int title(SafetySession session) {
        return session.type == SafetySession.JOURNEY ? R.string.notif_journey_title
                : session.type == SafetySession.CHECK_IN ? R.string.notif_checkin_title : R.string.notif_share_title;
    }

    /** Name of the button that ends it well. */
    static int done(SafetySession session) {
        return session.type == SafetySession.JOURNEY ? R.string.arrived
                : session.type == SafetySession.CHECK_IN ? R.string.im_safe : R.string.stop_sharing;
    }

    static void askIfSafe(Context c, SafetySession session) {
        long now = System.currentTimeMillis();
        boolean onTheWay = session.isCheckDue(now);
        long left = Math.max(1, Math.round((session.dueAt() + session.graceMs - now) / 60_000.0));
        String text = c.getString(session.sosIfMissed ? R.string.prompt_text : R.string.prompt_text_calm,
                c.getString(R.string.minutes, left));
        post(c, PROMPT_ID, builder(c, CHANNEL_PROMPT, SessionActivity.class)
                .setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentTitle(c.getString(session.type == SafetySession.JOURNEY && !onTheWay
                        ? R.string.prompt_arrived : R.string.prompt_title))
                .setContentText(text)
                .addAction(0, c.getString(onTheWay ? R.string.im_ok : done(session)),
                        action(c, onTheWay ? GuardService.ACTION_SESSION_OK : GuardService.ACTION_SESSION_STOP))
                .addAction(0, c.getString(R.string.add_15), action(c, GuardService.ACTION_SESSION_EXTEND))
                .build());
    }

    /** For moments when no service is running, such as after a restart. */
    static void inform(Context c, int title, int text) {
        post(c, PROMPT_ID, builder(c, CHANNEL_PROMPT, SessionActivity.class).setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setContentTitle(c.getString(title)).setContentText(c.getString(text))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(c.getString(text))).build());
    }

    static void clearPrompt(Context c) {
        c.getSystemService(NotificationManager.class).cancel(PROMPT_ID);
    }

    private static void post(Context c, int id, Notification notification) {
        c.getSystemService(NotificationManager.class).notify(id, notification);
    }
}
