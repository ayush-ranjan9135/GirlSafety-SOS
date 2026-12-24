package com.example.girlssafety.sos;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.girlssafety.Contact;
import com.example.girlssafety.R;
import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.LiveShare;
import com.example.girlssafety.data.Locator;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;

import java.util.List;
import java.util.function.Function;

/**
 * Safety net for check-in timers: if the phone maker's battery saver or a restart stopped the service,
 * a system alarm still sends the missed check-in alert.
 */
public class SessionReceiver extends BroadcastReceiver {
    private static final String ACTION_BACKUP = "session_backup";
    private static final long BACKUP_DELAY_MS = 30_000;

    static void arm(Context context, SafetySession session) {
        context.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                session.dueAt() + (session.missedAt == 0 ? session.graceMs : 0) + BACKUP_DELAY_MS, intent(context));
    }

    static void disarm(Context context) {
        context.getSystemService(AlarmManager.class).cancel(intent(context));
    }

    private static PendingIntent intent(Context context) {
        return PendingIntent.getBroadcast(context, 0,
                new Intent(context, SessionReceiver.class).setAction(ACTION_BACKUP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        SafetyStore store = new SafetyStore(context);
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            onRestart(context, store);
            return;
        }
        SafetySession session = store.session();
        if (session == null || GuardService.isRunning()) return;
        if (session.type == SafetySession.SHARE) {
            store.saveSession(null);
            LiveShare.close(context, LiveShare.SESSION);
            return;
        }
        if (GuardService.resumeIfNeeded(context, false)) return;
        if (session.missedAt != 0 && session.missedTold) {
            if (session.isDue(System.currentTimeMillis())) {
                store.saveSession(null);
                LiveShare.close(context, LiveShare.SESSION);
            }
            return;
        }
        if (!session.sosIfMissed) {
            tellWithoutService(context, store, session);
            return;
        }
        sendWithoutService(context, store, session);
    }

    /** A phone restart or an app update stopped the service. */
    private void onRestart(Context context, SafetyStore store) {
        if (store.sosStartedAt() != 0) {
            Notifications.inform(context, R.string.boot_sos_title, R.string.boot_sos_text);
            return;
        }
        SafetySession session = store.session();
        if (session == null) return;
        if (session.type == SafetySession.SHARE) {
            store.saveSession(null);
            LiveShare.close(context, LiveShare.SESSION);
            Notifications.inform(context, R.string.boot_share_title, R.string.boot_share_text);
            return;
        }
        long now = System.currentTimeMillis();
        if (session.missedAt == 0 && session.isDue(now)) {
            // The phone was off when the timer ended. Give time to unlock and answer first.
            session.askAgainAt(now + 2 * 60_000L);
            store.saveSession(session);
        }
        arm(context, session);
        Notifications.inform(context, R.string.boot_checkin_title, R.string.boot_checkin_text);
    }

    /** The session stays, so the user can still say that they arrived. */
    private void tellWithoutService(Context context, SafetyStore store, SafetySession session) {
        long due = System.currentTimeMillis();
        if (session.missedAt == 0) session.missedAt = due;
        session.contactsInformed = true;
        store.saveSession(session);
        PendingResult pending = goAsync();
        Locator.locate(context, 6_000, (Fix fix) -> {
            List<Contact> people = session.chosenFrom(store.contacts());
            if (people.isEmpty()) people = store.contacts();
            boolean possible = GuardService.canSendSms(context) && !people.isEmpty();
            if (possible) {
                session.missedTold = true;
                store.saveSession(session);
                long now = System.currentTimeMillis();
                Live.sessionDispatch = SmsSender.send(context, people, person -> AlertMessages.notConfirmed(
                        person.getName(), store.name(), session, fix, now), true);
            }
            Notifications.inform(context, R.string.not_confirmed_title,
                    possible ? R.string.not_confirmed_text : R.string.missed_failed_text);
            arm(context, session);
            pending.finish();
        });
    }

    private void sendWithoutService(Context context, SafetyStore store, SafetySession session) {
        store.saveSession(null);
        LiveShare.close(context, LiveShare.SESSION);
        store.setSosStartedAt(System.currentTimeMillis());
        store.setSosSent();
        PendingResult pending = goAsync();
        Locator.locate(context, 6_000, (Fix fix) -> {
            if (GuardService.canSendSms(context) && !store.contacts().isEmpty()) {
                Live.phase = Live.Phase.ACTIVE;
                Live.fix = fix;
                long now = System.currentTimeMillis();
                Function<Contact, String> text = person -> AlertMessages.sos(person.getName(), store.name(),
                        session.plan(), fix, now, store.medicalForAlert(person), "", "");
                Live.alertText = text.apply(new Contact(""));
                store.addHistory(GuardService.SOURCE_CHECK_IN, false, store.contacts().size());
                Live.alert = SmsSender.send(context, store.contacts(), text, true);
                Notifications.inform(context, R.string.missed_sent_title, R.string.missed_sent_text);
            } else {
                Notifications.inform(context, R.string.missed_sent_title, R.string.missed_failed_text);
            }
            pending.finish();
        });
    }
}
