package com.example.girlssafety.sos;

import com.example.girlssafety.data.Fix;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Wording of every text sent to contacts. Kept in plain English and in the basic SMS alphabet:
 * one accented letter or emoji would halve the length of each SMS part.
 */
public final class AlertMessages {
    private AlertMessages() {
    }

    public static String sos(String name, String missedCheckInNote, Fix fix, long now, String medical,
                             String ownWords) {
        StringBuilder text = new StringBuilder("SOS! ").append(who(name));
        if (missedCheckInNote == null) {
            text.append(" needs help. This is an emergency.");
            if (!ownWords.isEmpty()) text.append('\n').append(ownWords);
        } else {
            text.append(" did not check in on time and may need help.");
            if (!missedCheckInNote.isEmpty()) text.append(" Plan: ").append(missedCheckInNote).append('.');
        }
        text.append('\n').append(location(fix, now)).append("\nCall them now. If no answer, call the police.");
        if (medical != null && !medical.isEmpty()) text.append("\nMedical: ").append(medical);
        return text.toString();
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

    public static String sessionUpdate(String name, Fix fix, long now) {
        return who(name) + ": " + location(fix, now);
    }

    public static String extended(String name, long endsAt) {
        return who(name) + " needs more time. New check-in time: " + clock(endsAt) + ".";
    }

    public static String checkedIn(String name) {
        return who(name) + " has checked in safely.";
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
        String link = String.format(Locale.US, "https://www.google.com/maps?q=%.5f,%.5f",
                fix.latitude, fix.longitude);
        String detail = clock(fix.timeMs);
        if (fix.accuracyMeters > 0) {
            detail = "within " + Math.max(1, Math.round(fix.accuracyMeters)) + " m, " + detail;
        }
        if (fix.isFresh(now)) return "Location: " + link + " (" + detail + ")";
        return "Last known location, " + age(now - fix.timeMs) + " old: " + link + " (" + detail + ")";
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
