package com.example.girlssafety.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.example.girlssafety.R;

/**
 * Shows the state of the location at a glance: grey when nothing is known, waves while searching, and a dot
 * inside a circle that is wider the less exact the position is. It is not a map and does not pretend to be one.
 */
public class LocationView extends View {
    public enum State {IDLE, SEARCHING, FOUND, BLOCKED}

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private State state = State.IDLE;
    private float accuracy;
    private float wave;
    private ValueAnimator animator;

    public LocationView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setState(State state, float accuracyMeters) {
        this.state = state;
        accuracy = accuracyMeters;
        update();
        invalidate();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        update();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        update();
    }

    private void update() {
        boolean run = state == State.SEARCHING && isAttachedToWindow() && isShown() && Motion.isOn();
        if (run && animator == null) {
            animator = ValueAnimator.ofFloat(0, 1).setDuration(1800);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                wave = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else if (!run && animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        int accent = ContextCompat.getColor(getContext(), state == State.BLOCKED ? R.color.warning
                : state == State.IDLE ? R.color.outline : R.color.primary);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp);
        for (int i = 1; i * 26 * dp < getWidth() / 2f + 26 * dp; i++) {
            paint.setColor(ColorUtils.setAlphaComponent(accent, Math.max(10, 64 - 9 * i)));
            canvas.drawCircle(cx, cy, i * 26 * dp, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        if (state == State.SEARCHING) {
            for (int i = 0; i < 2; i++) {
                float at = (wave + i / 2f) % 1;
                paint.setColor(ColorUtils.setAlphaComponent(accent, Math.round(70 * (1 - at))));
                canvas.drawCircle(cx, cy, (10 + 90 * at) * dp, paint);
            }
        } else if (state == State.FOUND) {
            // From 5 m to 1 km, on a logarithmic scale.
            double size = Math.log10(Math.max(5, Math.min(1000, accuracy)) / 5) / Math.log10(200);
            paint.setColor(ColorUtils.setAlphaComponent(accent, 46));
            canvas.drawCircle(cx, cy, (float) (18 + 60 * size) * dp, paint);
        }
        paint.setColor(ContextCompat.getColor(getContext(), R.color.surface));
        canvas.drawCircle(cx, cy, 11 * dp, paint);
        paint.setColor(accent);
        canvas.drawCircle(cx, cy, 7.5f * dp, paint);
    }
}
