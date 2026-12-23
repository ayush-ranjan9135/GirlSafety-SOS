package com.example.girlssafety.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import androidx.core.content.ContextCompat;

import com.example.girlssafety.R;
import com.example.girlssafety.sos.PressDetector;

/** Four dots that fill as Volume Up is pressed, so people can see the pattern being recognised. */
public class PressDotsView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable clear = () -> show(0);
    private final float dp;
    private int count;
    private float pop = 1;
    private int doneColor = R.color.sos_red;
    private ValueAnimator popper;

    public PressDotsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** The color of all four dots once the pattern is complete. */
    public void setDoneColor(int color) {
        doneColor = color;
    }

    /** Fills this many dots and empties them when the time for the next press has passed. */
    public void setCount(int presses) {
        show(presses);
        postDelayed(clear, PressDetector.MAX_GAP_MS);
    }

    /** Fills all dots and leaves them filled. */
    public void complete() {
        show(PressDetector.PRESSES);
    }

    private void show(int presses) {
        removeCallbacks(clear);
        if (popper != null) popper.end();
        boolean more = presses > count;
        count = presses;
        if (more && Motion.isOn()) {
            popper = ValueAnimator.ofFloat(0.4f, 1).setDuration(220);
            popper.setInterpolator(new OvershootInterpolator(3));
            popper.addUpdateListener(a -> {
                pop = (float) a.getAnimatedValue();
                invalidate();
            });
            popper.start();
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(clear);
        if (popper != null) popper.end();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float step = getWidth() / (float) PressDetector.PRESSES;
        float radius = Math.min(step, getHeight()) * 0.34f;
        boolean done = count >= PressDetector.PRESSES;
        for (int i = 0; i < PressDetector.PRESSES; i++) {
            boolean on = i < count;
            float x = step * (i + 0.5f);
            paint.setStyle(on ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(2 * dp);
            paint.setColor(ContextCompat.getColor(getContext(), !on ? R.color.outline
                    : done ? doneColor : R.color.primary));
            canvas.drawCircle(x, getHeight() / 2f, radius * (on && i == count - 1 ? pop : 1) * (on ? 1 : 0.85f), paint);
        }
    }
}
