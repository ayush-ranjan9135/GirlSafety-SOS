package com.example.girlssafety.ui;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

/** Small shared animations. All of them are skipped with "Less motion" here or "Remove animations" on the phone. */
public final class Motion {
    private static boolean reduced;

    private Motion() {
    }

    /** The user's choice in Settings. */
    public static void setReduced(boolean on) {
        reduced = on;
    }

    public static boolean isOn() {
        return !reduced && ValueAnimator.areAnimatorsEnabled();
    }

    /** Cards rise into place one after another. Views tagged "still" are never animated: SOS must be usable at once. */
    public static void enter(ViewGroup list) {
        if (!isOn()) return;
        float rise = 20 * list.getResources().getDisplayMetrics().density;
        int order = 0;
        for (int i = 0; i < list.getChildCount() && order < 8; i++) {
            View child = list.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || "still".equals(child.getTag())) continue;
            child.setAlpha(0);
            child.setTranslationY(rise);
            child.animate().alpha(1).translationY(0).setStartDelay(40L * order++).setDuration(280)
                    .setInterpolator(new DecelerateInterpolator(2)).start();
        }
    }
}
