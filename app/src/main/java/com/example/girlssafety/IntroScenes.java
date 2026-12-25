package com.example.girlssafety;

/**
 * The parts of the introduction. The video has no words, so its captions live in strings.xml and are always in the
 * user's language. The times are those of STARTS and END in tools/intro-video/scenes.js.
 */
final class IntroScenes {
    static final int[] START_MS = {0, 9_000, 25_000, 33_000, 44_000, 52_500, 62_500, 73_500};
    static final int LENGTH_MS = 81_500;
    static final int[] TITLES = {R.string.intro_0, R.string.intro_1, R.string.intro_2, R.string.intro_3,
            R.string.intro_4, R.string.intro_5, R.string.intro_6, R.string.intro_7};
    static final int[] TEXTS = {R.string.intro_0_text, R.string.intro_1_text, R.string.intro_2_text,
            R.string.intro_3_text, R.string.intro_4_text, R.string.intro_5_text, R.string.intro_6_text,
            R.string.intro_7_text};
    /** For the version to read, when the video cannot play. */
    static final int[] ICONS = {R.drawable.ic_shield, R.drawable.ic_bell, R.drawable.ic_people,
            R.drawable.ic_location, R.drawable.ic_home, R.drawable.ic_timer, R.drawable.ic_check_circle,
            R.drawable.ic_people};

    private IntroScenes() {
    }

    static int count() {
        return START_MS.length;
    }

    static int at(int ms) {
        int scene = count() - 1;
        while (scene > 0 && ms < START_MS[scene]) scene--;
        return scene;
    }
}
