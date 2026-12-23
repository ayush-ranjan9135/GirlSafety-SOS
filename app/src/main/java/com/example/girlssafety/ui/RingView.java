package com.example.girlssafety.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.example.girlssafety.R;

/**
 * The app's ring. Around the SOS button it has one segment for each thing an alert depends on, lit when that
 * thing works. During a countdown it empties as time runs out. Decorative for screen readers: the same facts
 * are always given as text next to it.
 */
public class RingView extends View {
    private static final float GAP_DEGREES = 11;

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int glowColor;
    private float ringSize;
    private final RectF arc = new RectF();
    private final float stroke;
    private int trackColor;
    private int onColor;
    private int offColor;
    private boolean[] segments = new boolean[0];
    private float reveal = 1;
    private float breath;
    private boolean breathing;
    private float fraction = -1;
    private long endsAt;
    private long total;
    private ValueAnimator breather;
    private ValueAnimator revealer;

    public RingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        stroke = 7 * getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(stroke);
        ring.setStrokeCap(Paint.Cap.ROUND);
        halo.setColor(ContextCompat.getColor(context, R.color.white));
        setColors(R.color.hero_chip, R.color.ring_on, R.color.ring_off);
    }

    public void setColors(int track, int on, int off) {
        trackColor = ContextCompat.getColor(getContext(), track);
        onColor = ContextCompat.getColor(getContext(), on);
        offColor = ContextCompat.getColor(getContext(), off);
        invalidate();
    }

    public void setHaloColor(int color) {
        halo.setColor(ContextCompat.getColor(getContext(), color));
        invalidate();
    }

    /** A soft light behind the ring that swells with the breathing. Give the view room around the ring for it. */
    public void setGlow(int color, int ringSizeRes) {
        glowColor = ContextCompat.getColor(getContext(), color);
        ringSize = getResources().getDimension(ringSizeRes);
        updateGlow();
    }

    private void updateGlow() {
        if (glowColor == 0 || getWidth() == 0) return;
        glow.setShader(new RadialGradient(getWidth() / 2f, getHeight() / 2f, glowRadius(),
                new int[]{glowColor, ColorUtils.setAlphaComponent(glowColor, 90), ColorUtils.setAlphaComponent(glowColor, 0)},
                new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
        invalidate();
    }

    private float glowRadius() {
        return Math.max(ringSize, Math.min(getWidth(), getHeight())) * 0.62f;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        updateGlow();
    }

    /** One entry per check; the ring draws itself once when it first appears. */
    public void setSegments(boolean[] checks) {
        boolean first = segments.length == 0;
        segments = checks;
        fraction = -1;
        if (first && Motion.isOn()) {
            revealer = ValueAnimator.ofFloat(0, 1).setDuration(700);
            revealer.setInterpolator(new DecelerateInterpolator(1.6f));
            revealer.addUpdateListener(a -> {
                reveal = (float) a.getAnimatedValue();
                invalidate();
            });
            revealer.start();
        }
        invalidate();
    }

    /** Without the opening animation, for a screen that only refreshes. */
    public void setSegmentsNow(boolean[] checks) {
        segments = checks;
        fraction = -1;
        invalidate();
    }

    /** Part of the ring that is filled, 0 to 1. */
    public void setFraction(float value) {
        fraction = Math.max(0, Math.min(1, value));
        endsAt = 0;
        invalidate();
    }

    /** Empties until the given SystemClock.elapsedRealtime(), without needing further calls. */
    public void countDown(long endsAt, long totalMs) {
        this.endsAt = endsAt;
        total = Math.max(1, totalMs);
        fraction = 1;
        invalidate();
    }

    /** A slow, faint pulse with waves that travel out to the ring. Runs only while the view is on screen. */
    public void setBreathing(boolean on) {
        breathing = on;
        updateBreather();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        updateBreather();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (revealer != null) revealer.end();
        super.onDetachedFromWindow();
        updateBreather();
    }

    private void updateBreather() {
        boolean run = breathing && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE && Motion.isOn();
        if (run && breather == null) {
            breather = ValueAnimator.ofFloat(0, 1).setDuration(4400);
            breather.setRepeatCount(ValueAnimator.INFINITE);
            breather.setInterpolator(new LinearInterpolator());
            breather.addUpdateListener(a -> {
                breath = (float) a.getAnimatedValue();
                invalidate();
            });
            breather.start();
        } else if (!run && breather != null) {
            breather.cancel();
            breather = null;
            breath = 0;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight());
        if (ringSize > 0) size = Math.min(size, ringSize);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = size / 2 - stroke;
        float swell = (float) (1 - Math.cos(2 * Math.PI * breath)) / 2;
        if (glowColor != 0) {
            glow.setAlpha(Math.round(110 + 70 * swell));
            canvas.drawCircle(cx, cy, glowRadius(), glow);
        }
        if (breathing) {
            for (int i = 0; i < 2; i++) {
                float at = (breath + i / 2f) % 1;
                halo.setAlpha(Math.round(44 * (1 - at)));
                canvas.drawCircle(cx, cy, radius * (0.72f + 0.26f * at), halo);
            }
        }
        arc.set(cx - radius, cy - radius, cx + radius, cy + radius);
        if (fraction >= 0) {
            float part = endsAt == 0 ? fraction
                    : Math.max(0, Math.min(1, (endsAt - SystemClock.elapsedRealtime()) / (float) total));
            ring.setColor(trackColor);
            canvas.drawOval(arc, ring);
            ring.setColor(onColor);
            if (part > 0) canvas.drawArc(arc, -90, 360 * part, false, ring);
            if (endsAt != 0 && part > 0) postInvalidateOnAnimation();
            return;
        }
        if (segments.length == 0) return;
        float step = 360f / segments.length;
        float drawn = 360 * reveal;
        for (int i = 0; i < segments.length; i++) {
            float start = i * step + GAP_DEGREES / 2;
            float sweep = Math.min(step - GAP_DEGREES, drawn - start);
            if (sweep <= 0) break;
            ring.setColor(segments[i] ? onColor : offColor);
            canvas.drawArc(arc, start - 90, sweep, false, ring);
        }
    }
}
