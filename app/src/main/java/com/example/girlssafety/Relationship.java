package com.example.girlssafety;

/** Saved by key, so the word shown follows the app's language. */
public enum Relationship {
    NONE("", R.string.relation_none),
    MOTHER("mother", R.string.relation_mother),
    FATHER("father", R.string.relation_father),
    SISTER("sister", R.string.relation_sister),
    BROTHER("brother", R.string.relation_brother),
    PARTNER("partner", R.string.relation_partner),
    FRIEND("friend", R.string.relation_friend),
    RELATIVE("relative", R.string.relation_relative),
    COLLEAGUE("colleague", R.string.relation_colleague),
    OTHER("other", R.string.relation_other);

    public final String key;
    public final int label;

    Relationship(String key, int label) {
        this.key = key;
        this.label = label;
    }

    public static Relationship of(String key) {
        for (Relationship r : values()) if (r.key.equals(key)) return r;
        return OTHER;
    }
}
