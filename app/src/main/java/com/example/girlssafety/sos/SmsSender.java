package com.example.girlssafety.sos;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SmsManager;
import android.telephony.SubscriptionManager;
import android.os.SystemClock;
import android.util.Log;
import android.util.SparseArray;

import com.example.girlssafety.Contact;
import com.example.girlssafety.data.ContactCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Sends texts and records the result reported for each recipient. Main thread only. */
public final class SmsSender {
    private static final String TAG = "SmsSender";
    static final int MAX_ATTEMPTS = 15;

    private static final SparseArray<Dispatch> ACTIVE = new SparseArray<>();
    private static final SmsPacer PACER = new SmsPacer();
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static int nextId = (int) (System.currentTimeMillis() / 1000);

    private SmsSender() {
    }

    /** The same text for everyone. */
    public static Dispatch send(Context context, List<Contact> contacts, String text, boolean retry) {
        return send(context, contacts, person -> text, retry);
    }

    /** Contacts are texted in list order, each number once. */
    public static Dispatch send(Context context, List<Contact> contacts, Function<Contact, String> text,
                                boolean retry) {
        Dispatch dispatch = new Dispatch(nextId++, text,
                ContactCodec.merge(new ArrayList<>(), contacts));
        dispatch.retry = retry;
        ACTIVE.put(dispatch.id, dispatch);
        for (int i = 0; i < dispatch.recipients.size(); i++) sendTo(context.getApplicationContext(), dispatch, i);
        return dispatch;
    }

    private static void sendTo(Context context, Dispatch dispatch, int index) {
        Dispatch.Recipient recipient = dispatch.recipients.get(index);
        try {
            SmsManager sms = smsManager(context);
            ArrayList<String> parts = sms.divideMessage(recipient.text);
            recipient.begin(parts.size());
            long wait = PACER.reserve(parts.size(), SystemClock.elapsedRealtime());
            if (wait == 0) handOver(context, sms, dispatch, index, parts);
            else HANDLER.postDelayed(() -> handOver(context, sms, dispatch, index, parts), wait);
        } catch (RuntimeException e) {
            fail(context, dispatch, index, e);
        }
        Live.changed();
    }

    private static void handOver(Context context, SmsManager sms, Dispatch dispatch, int index,
                                 ArrayList<String> parts) {
        if (dispatch.cancelled) return;
        Dispatch.Recipient recipient = dispatch.recipients.get(index);
        try {
            ArrayList<PendingIntent> sent = new ArrayList<>();
            ArrayList<PendingIntent> delivered = new ArrayList<>();
            for (int part = 0; part < parts.size(); part++) {
                sent.add(statusIntent(context, dispatch.id, index, recipient.attempt, part, "sent"));
                delivered.add(statusIntent(context, dispatch.id, index, recipient.attempt, part, "delivered"));
            }
            sms.sendMultipartTextMessage(recipient.contact.getPhoneNumber(), null, parts, sent, delivered);
        } catch (RuntimeException e) {
            fail(context, dispatch, index, e);
        }
    }

    /** Missing permission, no telephony hardware or an address the phone rejects. */
    private static void fail(Context context, Dispatch dispatch, int index, RuntimeException e) {
        Log.w(TAG, "SMS could not be handed to the phone: " + e.getClass().getSimpleName());
        Dispatch.Recipient recipient = dispatch.recipients.get(index);
        if (recipient.attempt == 0) recipient.attempt = 1;
        recipient.status = Dispatch.Status.FAILED;
        scheduleRetry(context, dispatch, index);
        Live.changed();
    }

    static void onSent(Context context, int dispatchId, int index, int attempt, boolean ok) {
        Dispatch dispatch = ACTIVE.get(dispatchId);
        if (dispatch == null || index >= dispatch.recipients.size()) return;
        Dispatch.Recipient recipient = dispatch.recipients.get(index);
        if (recipient.attempt != attempt) return;
        boolean alreadyFailed = recipient.status == Dispatch.Status.FAILED;
        recipient.onPartSent(ok);
        if (!ok && !alreadyFailed) scheduleRetry(context.getApplicationContext(), dispatch, index);
        Live.changed();
    }

    static void onDelivered(int dispatchId, int index, int attempt) {
        Dispatch dispatch = ACTIVE.get(dispatchId);
        if (dispatch == null || index >= dispatch.recipients.size()) return;
        Dispatch.Recipient recipient = dispatch.recipients.get(index);
        if (recipient.attempt != attempt) return;
        recipient.onPartDelivered();
        Live.changed();
    }

    private static void scheduleRetry(Context context, Dispatch dispatch, int index) {
        Dispatch.Recipient recipient = dispatch.recipients.get(index);
        if (!dispatch.retry || recipient.attempt >= MAX_ATTEMPTS) return;
        HANDLER.postDelayed(() -> {
            if (dispatch.retry && recipient.status == Dispatch.Status.FAILED) sendTo(context, dispatch, index);
        }, Dispatch.retryDelayMs(recipient.attempt));
    }

    private static PendingIntent statusIntent(Context context, int dispatch, int index, int attempt,
                                              int part, String kind) {
        Intent intent = new Intent(context, SmsStatusReceiver.class)
                .setData(Uri.parse("sms-status://" + kind + "/" + dispatch + "/" + index + "/" + attempt + "/" + part));
        // Mutable so the system can attach the delivery report. Safe: the intent names our own receiver.
        int flags = PendingIntent.FLAG_ONE_SHOT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);
        return PendingIntent.getBroadcast(context, 0, intent, flags);
    }

    /**
     * On dual-SIM phones set to "ask every time" there is no default SMS SIM and a background send fails,
     * so fall back to the SIM used for calls or data. A negative ID means there is none.
     */
    private static SmsManager smsManager(Context context) {
        int sub = SubscriptionManager.getDefaultSmsSubscriptionId();
        if (sub < 0) sub = SubscriptionManager.getDefaultVoiceSubscriptionId();
        if (sub < 0) sub = SubscriptionManager.getDefaultDataSubscriptionId();
        boolean valid = sub >= 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager manager = context.getSystemService(SmsManager.class);
            if (manager == null) throw new IllegalStateException("No SMS service");
            return valid ? manager.createForSubscriptionId(sub) : manager;
        }
        return valid ? SmsManager.getSmsManagerForSubscriptionId(sub) : SmsManager.getDefault();
    }
}
