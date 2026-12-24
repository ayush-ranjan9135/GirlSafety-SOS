package com.example.girlssafety.sos;

import java.util.Locale;

/** Compares the user's emergency phrase with what the phone understood. */
public final class VoicePhrase {
    private static final int MIN_LETTERS = 8;

    private VoicePhrase() {
    }

    /** Two words or more, so that a single word in a conversation or on TV is not enough. */
    public static boolean isUsable(String phrase) {
        String plain = plain(phrase);
        return plain.contains(" ") && plain.replace(" ", "").length() >= MIN_LETTERS;
    }

    /** True when the words of the phrase were said in order, with nothing in between. */
    public static boolean isIn(String heard, String phrase) {
        return isUsable(phrase) && heard != null && (" " + plain(heard) + " ").contains(" " + plain(phrase) + " ");
    }

    public static boolean isHindi(String phrase) {
        return phrase.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.DEVANAGARI);
    }

    private static String plain(String text) {
        // Vowel signs in Hindi are marks, not letters.
        return text.toLowerCase(Locale.ROOT).replaceAll("['\u2019]", "").replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").trim();
    }
}
