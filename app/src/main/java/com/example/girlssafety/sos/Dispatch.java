package com.example.girlssafety.sos;

import com.example.girlssafety.Contact;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** One message going to several people, with what the phone network has actually reported for each. */
public final class Dispatch {
    public enum Status {
        /** Handed to the phone, nothing reported yet. */
        SENDING,
        /** Accepted by the mobile network. Not proof that it arrived. */
        SENT,
        /** The recipient's network confirmed delivery. Many carriers never report this. */
        DELIVERED,
        FAILED
    }

    public static final class Recipient {
        public final Contact contact;
        /** What this person is told. */
        public final String text;
        public Status status = Status.SENDING;
        public int attempt;
        int parts;
        int partsSent;
        int partsDelivered;

        Recipient(Contact contact, String text) {
            this.contact = contact;
            this.text = text;
        }

        void begin(int parts) {
            attempt++;
            this.parts = parts;
            partsSent = 0;
            partsDelivered = 0;
            status = Status.SENDING;
        }

        void onPartSent(boolean ok) {
            if (!ok) {
                status = Status.FAILED;
            } else if (++partsSent >= parts && status == Status.SENDING) {
                status = Status.SENT;
            }
        }

        void onPartDelivered() {
            if (++partsDelivered >= parts && status != Status.FAILED) status = Status.DELIVERED;
        }
    }

    public final int id;
    public final List<Recipient> recipients = new ArrayList<>();
    /** Keep retrying failed recipients while this is true. */
    public volatile boolean retry;
    /** The alert is over: texts still waiting for their turn must not go out. */
    volatile boolean cancelled;

    Dispatch(int id, Function<Contact, String> text, List<Contact> contacts) {
        this.id = id;
        for (Contact c : contacts) recipients.add(new Recipient(c, text.apply(c)));
    }

    public int count(Status status) {
        int n = 0;
        for (Recipient r : recipients) if (r.status == status) n++;
        return n;
    }

    /** Recipients whose text at least reached the mobile network. */
    public int reachedNetwork() {
        return count(Status.SENT) + count(Status.DELIVERED);
    }

    /** 15 s, 30 s, 45 s ... capped at 2 minutes. */
    static long retryDelayMs(int attempt) {
        return Math.min(attempt * 15_000L, 120_000L);
    }
}
