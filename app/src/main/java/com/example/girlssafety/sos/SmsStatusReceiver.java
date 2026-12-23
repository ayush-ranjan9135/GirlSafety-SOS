package com.example.girlssafety.sos;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.telephony.SmsMessage;

import java.util.List;

/** Receives send and delivery results for texts this app sent. */
public class SmsStatusReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Uri data = intent.getData();
        if (data == null) return;
        List<String> path = data.getPathSegments();
        if (path.size() != 4) return;
        int dispatch = Integer.parseInt(path.get(0));
        int recipient = Integer.parseInt(path.get(1));
        int attempt = Integer.parseInt(path.get(2));
        if ("sent".equals(data.getHost())) {
            SmsSender.onSent(context, dispatch, recipient, attempt, getResultCode() == Activity.RESULT_OK);
        } else if (isDelivered(intent)) {
            SmsSender.onDelivered(dispatch, recipient, attempt);
        }
    }

    /** A status report can also say "still trying" or "failed"; only status 0 means it arrived. */
    private static boolean isDelivered(Intent intent) {
        byte[] pdu = intent.getByteArrayExtra("pdu");
        if (pdu == null) return false;
        try {
            SmsMessage report = SmsMessage.createFromPdu(pdu, intent.getStringExtra("format"));
            return report != null && report.getStatus() == 0;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
