package com.example.girlssafety.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.girlssafety.R;

import java.util.Locale;

/**
 * Four short bars that fill as a new password gets better. A hint only: the rule is the length, and Firebase decides.
 * The same result is always given in words below the field, so the bars are hidden from screen readers.
 */
public class StrengthView extends View {
    public static final int MIN_LENGTH = 8;
    public static final int SHORT = 0;
    public static final int WEAK = 1;
    public static final int FAIR = 2;
    public static final int STRONG = 3;

    private static final String[] COMMON = {"password", "12345678", "87654321", "qwerty", "abcdefgh", "iloveyou"};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private int score;

    public StrengthView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Works on the phone only; the password is not stored, logged or sent for this. */
    public static int score(String password) {
        if (password.length() < MIN_LENGTH) return SHORT;
        String lower = password.toLowerCase(Locale.ROOT);
        for (String common : COMMON) if (lower.contains(common)) return WEAK;
        if (password.chars().distinct().count() < 5) return WEAK;
        int kinds = 0;
        if (password.chars().anyMatch(Character::isLowerCase)) kinds++;
        if (password.chars().anyMatch(Character::isUpperCase)) kinds++;
        if (password.chars().anyMatch(Character::isDigit)) kinds++;
        if (password.chars().anyMatch(c -> !Character.isLetterOrDigit(c))) kinds++;
        int points = (password.length() >= 12 ? 1 : 0) + (password.length() >= 16 ? 1 : 0) + (kinds >= 3 ? 1 : 0);
        return points == 0 ? WEAK : points == 1 ? FAIR : STRONG;
    }

    public static int text(int score) {
        return score == SHORT ? R.string.strength_short : score == WEAK ? R.string.strength_weak
                : score == FAIR ? R.string.strength_fair : R.string.strength_strong;
    }

    public void setScore(int score) {
        this.score = score;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float gap = 6 * dp;
        float width = (getWidth() - 3 * gap) / 4;
        int full = ContextCompat.getColor(getContext(), score <= WEAK ? R.color.warning
                : score == FAIR ? R.color.primary : R.color.safe);
        for (int i = 0; i < 4; i++) {
            paint.setColor(i <= score ? full : ContextCompat.getColor(getContext(), R.color.outline_variant));
            float left = getLayoutDirection() == LAYOUT_DIRECTION_RTL
                    ? getWidth() - (i + 1) * width - i * gap : i * (width + gap);
            canvas.drawRoundRect(left, 0, left + width, getHeight(), 3 * dp, 3 * dp, paint);
        }
    }
}
