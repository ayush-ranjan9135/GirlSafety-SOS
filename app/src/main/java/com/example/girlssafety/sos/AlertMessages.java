package com.example.girlssafety.sos;

import com.example.girlssafety.data.Fix;
import com.example.girlssafety.data.SafetySession;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Wording of every text sent to contacts. Kept in plain English and in the basic SMS alphabet:
 * one accented letter or emoji would halve the length of each SMS part.
 */
public final class AlertMessages {
    /** Used until the user writes their own. */
    public static final String DEFAULT_CONDITION = "I am in an emergency and need help.";

    private AlertMessages() {
    }

    /**
     * The alert for one person.
     *
     * @param to the name the user saved for this person; may be empty
     * @param missedCheckInNote the plan of a missed check-in, or null for an SOS raised by the user
     * @param condition what is wrong in the user's words, or empty for the standard sentence
     */
    public static String sos(String to, String name, String missedCheckInNote, Fix fix, long now, String medical,
                             String condition, String ownWords) {
        StringBuilder text = new StringBuilder("EMERGENCY ALERT - GIRLS SAFETY\n").append(greeting(to)).append('\n');
        if (missedCheckInNote == null) {
            text.append(who(name)).append(" may need immediate assistance.\nEmergency condition: ")
                    .append(condition.isEmpty() ? DEFAULT_CONDITION : condition);
            if (!ownWords.isEmpty()) text.append("\nMessage: ").append(ownWords);
        } else {
            text.append(who(name)).append(" did not check in on time and may need help.");
            if (!missedCheckInNote.isEmpty()) text.append("\nPlan: ").append(missedCheckInNote);
        }
        text.append('\n').append(location(fix, now))
                .append("\nPlease call me now and help if you can. If I do not answer, call the police.");
        if (medical != null && !medical.isEmpty()) text.append("\nMedical: ").append(medical);
        return text.append("\nSent automatically by Girls Safety.").toString();
    }

    /** @param link the live map of this person, or null when there is none */
    public static String withMap(String text, String link) {
        return link == null ? text : text + "\nLive map: " + link;
    }

    private static String greeting(String to) {
        return to == null || to.trim().isEmpty() ? "Hello," : "Hello " + to.trim() + ",";
    }

    public static String sosUpdate(String name, Fix fix, long now) {
        return "SOS update, " + who(name) + ". " + location(fix, now);
    }

    public static String situation(String name, Situation situation, Fix fix, long now) {
        return "SOS update: " + who(name) + " " + situation.words + ". " + location(fix, now);
    }

    public static String safe(String name) {
        return who(name) + " has marked themselves safe. The SOS alert is over.";
    }

    public static String shareStarted(String name, Fix fix, long now, long endsAt) {
        return who(name) + " is sharing location with you until " + clock(endsAt) + ".\n" + location(fix, now);
    }

    public static String checkInStarted(String name, String note, Fix fix, long now, long endsAt) {
        return who(name) + (note.isEmpty() ? " started a check-in timer" : " is on the way: " + note)
                + ". You will get an alert if they do not check in by " + clock(endsAt) + ".\n"
                + location(fix, now);
    }

    /** Always called the last known location: soon there may be no newer one. */
    public static String lowBattery(String name, int percent, Fix fix, long now) {
        return "The phone of " + who(name) + " is at " + percent + "% battery and may switch off soon.\n"
                + (fix == null ? "Last known location not available." : "Last known location"
                + (fix.isFresh(now) ? "" : ", " + age(now - fix.timeMs) + " old") + ": " + link(fix));
    }

    /** @param toldAt when contacts would hear about a missing confirmation, which is later than the arrival time */
    public static String journeyStarted(String name, SafetySession s, Fix fix, long now, long toldAt) {
        return who(name) + " is travelling" + (s.from.isEmpty() ? "" : " from " + s.from) + " to " + s.to
                + " and expects to arrive by " + clock(s.endsAt) + "." + details(s)
                + "\nYou will get " + (s.sosIfMissed ? "an alert" : "a text") + " if they do not confirm by "
                + clock(toldAt) + ".\n" + location(fix, now);
    }

    /** Says what is known, which is only that no answer came. It must not read like an SOS. */
    public static String notConfirmed(String to, String name, SafetySession s, Fix fix, long now) {
        StringBuilder text = new StringBuilder(s.type == SafetySession.JOURNEY ? "ARRIVAL" : "CHECK-IN")
                .append(" NOT CONFIRMED - GIRLS SAFETY\n").append(greeting(to)).append('\n').append(who(name));
        if (s.type != SafetySession.JOURNEY) {
            text.append(" has not checked in (expected by ").append(clock(s.endsAt)).append(").");
        } else if (now < s.endsAt) {
            text.append(" did not answer a safety check on the way to ").append(s.to)
                    .append(" (expected by ").append(clock(s.endsAt)).append(").");
        } else {
            text.append(" has not confirmed arriving at ").append(s.to)
                    .append(" (expected by ").append(clock(s.endsAt)).append(").");
        }
        return text.append(details(s))
                .append("\nThis is not an SOS. It may only be a delay or a phone they cannot reach.\n")
                .append(location(fix, now))
                .append("\nPlease call them. If you cannot reach them and are worried, call the police.")
                .append("\nSent automatically by Girls Safety.").toString();
    }

    private static String details(SafetySession s) {
        return s.note.isEmpty() ? "" : "\nDetails: " + s.note;
    }

    public static String stillNotConfirmed(String name, SafetySession s) {
        return who(name) + (s.type == SafetySession.JOURNEY ? " has still not confirmed arriving at " + s.to
                : " has still not checked in") + ". Location sharing has now stopped. Please call them.";
    }

    public static String answered(String name, SafetySession s) {
        return who(name) + " has answered and is still on the way to " + s.to + ". Expected by " + clock(s.endsAt) + ".";
    }

    public static String cancelled(String name, SafetySession s) {
        return who(name) + " has cancelled the "
                + (s.type == SafetySession.JOURNEY ? "journey to " + s.to : "check-in timer") + ".";
    }

    public static String newTime(String name, long endsAt) {
        return who(name) + " changed their check-in time to " + clock(endsAt) + ".";
    }

    public static String sessionUpdate(String name, Fix fix, long now) {
        return who(name) + ": " + location(fix, now);
    }

    public static String extended(String name, SafetySession s) {
        return who(name) + " needs more time. New "
                + (s.type == SafetySession.JOURNEY ? "arrival" : "check-in") + " time: " + clock(s.endsAt) + ".";
    }

    public static String checkedIn(String name, SafetySession s) {
        return who(name) + (s.type == SafetySession.JOURNEY ? " has arrived safely at " + s.to + "."
                : " has checked in safely.");
    }

    public static String shareEnded(String name) {
        return who(name) + " has stopped sharing location.";
    }

    public static String test(String name) {
        return "TEST only, no emergency. " + who(name)
                + " added you as a trusted contact in the Girls Safety app. SOS alerts will come from this number.";
    }

    /** States the age of an old position instead of passing it off as current. */
    static String location(Fix fix, long now) {
        if (fix == null) return "Location not available.";
        return (fix.isFresh(now) ? "Current location: " : "Last known location, " + age(now - fix.timeMs) + " old: ")
                + link(fix);
    }

    private static String link(Fix fix) {
        String link = String.format(Locale.US, "https://maps.google.com/?q=%.5f,%.5f",
                fix.latitude, fix.longitude);
        String detail = clock(fix.timeMs);
        if (fix.accuracyMeters > 0) {
            detail = "within " + Math.max(1, Math.round(fix.accuracyMeters)) + " m, " + detail;
        }
        return link + " (" + detail + ")";
    }

    static String age(long ms) {
        long minutes = Math.max(1, ms / 60_000L);
        if (minutes < 60) return minutes + " min";
        long hours = minutes / 60;
        return hours < 48 ? hours + " hr" : hours / 24 + " days";
    }

    private static String clock(long time) {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(time));
    }

    private static String who(String name) {
        return name == null || name.trim().isEmpty() ? "Your contact" : name.trim();
    }
}
