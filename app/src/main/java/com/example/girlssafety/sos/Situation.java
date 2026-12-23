package com.example.girlssafety.sos;

import com.example.girlssafety.R;

/** What is happening, told to contacts with one tap after the SOS has gone out, so it never delays the alert. */
public enum Situation {
    FOLLOWED(R.string.situation_followed, "is being followed"),
    ATTACKED(R.string.situation_attacked, "is being attacked"),
    TRAPPED(R.string.situation_trapped, "is being kept somewhere and cannot leave"),
    MEDICAL(R.string.situation_medical, "has a medical emergency"),
    ACCIDENT(R.string.situation_accident, "has had an accident");

    public final int label;
    /** Follows the user's name in the text. English, like all texts to contacts. */
    final String words;

    Situation(int label, String words) {
        this.label = label;
        this.words = words;
    }
}
