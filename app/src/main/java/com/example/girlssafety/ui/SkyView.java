package com.example.girlssafety.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.LinearInterpolator;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.example.girlssafety.R;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The app's signature picture: a town under the sky of the current hour, with one lit window for each trusted
 * contact. It is drawn once and then stays still, so it costs next to nothing while the screen is open. Decorative for
 * screen readers: the number of contacts is always given as text next to it.
 */
public class SkyView extends View {
    private static final int[][] SKIES = {
            {R.color.sky_night_top, R.color.sky_night_mid, R.color.sky_night_low},
            {R.color.sky_dawn_top, R.color.sky_dawn_mid, R.color.sky_dawn_low},
            {R.color.sky_day_top, R.color.sky_day_mid, R.color.sky_day_low},
            {R.color.sky_dusk_top, R.color.sky_dusk_mid, R.color.sky_dusk_low},
    };
    private static final long LIGHT_MS = 260;
    private static final long LIGHT_GAP_MS = 110;

    private final Paint sky = new Paint();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path far = new Path();
    private final Path near = new Path();
    private final List<float[]> windows = new ArrayList<>();
    private final List<float[]> stars = new ArrayList<>();
    private final float dp;
    private final int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    private int lights;
    private int steady;
    private float elapsed = Float.MAX_VALUE;
    private float gap = LIGHT_GAP_MS;
    private ValueAnimator lighting;

    public SkyView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                // Only the lower corners are round; the upper ones are outside the view.
                float round = 32 * dp;
                outline.setRoundRect(0, -Math.round(round), view.getWidth(), view.getHeight(), round);
            }
        });
        setClipToOutline(true);
        // Kept as a picture on the graphics chip, so the moving ring above it never redraws the town.
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    static int skyAt(int hour) {
        return hour < 5 || hour >= 20 ? 0 : hour < 8 ? 1 : hour < 17 ? 2 : 3;
    }

    /** The color behind the status bar. */
    int topColor() {
        return color(SKIES[skyAt(hour)][0]);
    }

    /** One window lights up for each person. New lights come on one after another. */
    public void setLights(int count) {
        if (count == lights) return;
        int added = count - lights;
        steady = Math.min(lights, count);
        lights = count;
        if (lighting != null) lighting.cancel();
        if (added > 0 && Motion.isOn()) {
            // Many lights share the same second instead of taking longer.
            long total = LIGHT_MS + LIGHT_GAP_MS * Math.min(added, 20);
            gap = added > 20 ? LIGHT_GAP_MS * 20f / Math.min(added, Math.max(1, windows.size())) : LIGHT_GAP_MS;
            lighting = ValueAnimator.ofFloat(0, total).setDuration(total);
            lighting.setStartDelay(steady == 0 ? 250 : 0);
            lighting.setInterpolator(new LinearInterpolator());
            elapsed = 0;
            lighting.addUpdateListener(a -> {
                elapsed = (float) a.getAnimatedValue();
                invalidate();
            });
            lighting.start();
        } else {
            elapsed = Float.MAX_VALUE;
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (lighting != null) lighting.end();
        super.onDetachedFromWindow();
    }

    private int color(int id) {
        return ContextCompat.getColor(getContext(), id);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (w == 0 || h == 0) return;
        int[] colors = SKIES[skyAt(hour)];
        sky.setShader(new LinearGradient(0, 0, 0, h, new int[]{color(colors[0]), color(colors[1]), color(colors[2])},
                new float[]{0, 0.7f, 1}, Shader.TileMode.CLAMP));
        // Fixed seeds: the town is the same every time, only its lights and its sky change.
        Random random = new Random(11);
        windows.clear();
        far.reset();
        near.reset();
        for (float x = -10 * dp; x < w; ) {
            float width = (26 + random.nextInt(26)) * dp;
            building(far, x, width, h, (66 + random.nextInt(44)) * dp, random.nextInt(4));
            x += width;
        }
        for (float x = -6 * dp; x < w; ) {
            float width = (34 + random.nextInt(30)) * dp;
            float height = (44 + random.nextInt(38)) * dp;
            building(near, x, width, h, height, random.nextInt(4));
            int columns = Math.max(2, (int) (width / (15 * dp)));
            float step = width / columns;
            // The lowest rows are behind the card that overlaps the town.
            for (float y = h - height + 9 * dp; y < h - 40 * dp; y += 15 * dp) {
                for (int c = 0; c < columns; c++) {
                    float left = x + step * (c + 0.5f);
                    if (left > 8 * dp && left < w - 8 * dp) windows.add(new float[]{left, y});
                }
            }
            x += width;
        }
        Collections.shuffle(windows, new Random(5));
        stars.clear();
        Random place = new Random(3);
        for (int i = 0; i < 54; i++) {
            stars.add(new float[]{place.nextFloat() * w, place.nextFloat() * h * 0.62f,
                    (0.5f + place.nextFloat() * 0.8f) * dp, 60 + place.nextInt(130)});
        }
    }

    private void building(Path path, float x, float width, float bottom, float height, int roof) {
        float top = bottom - height;
        path.addRect(x, top, x + width, bottom, Path.Direction.CW);
        float mid = x + width / 2;
        if (roof == 0) {
            path.moveTo(x, top + 1);
            path.lineTo(mid, top - 12 * dp);
            path.lineTo(x + width, top + 1);
            path.close();
        } else if (roof == 1) {
            path.addRect(mid - width / 4, top - 7 * dp, mid + width / 4, top + 1, Path.Direction.CW);
        } else if (roof == 2) {
            path.addCircle(mid, top + 1, width / 4, Path.Direction.CW);
            path.addRect(mid - 0.6f * dp, top - width / 4 - 7 * dp, mid + 0.6f * dp, top, Path.Direction.CW);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        canvas.drawRect(0, 0, w, h, sky);
        int time = skyAt(hour);
        if (time == 0 || time == 3) {
            paint.setColor(color(R.color.white));
            for (float[] star : stars) {
                paint.setAlpha(Math.round(star[3] * (time == 0 ? 1 : 0.4f)));
                canvas.drawCircle(star[0], star[1], star[2], paint);
            }
        }
        paint.setColor(color(R.color.city_far));
        paint.setAlpha(150);
        canvas.drawPath(far, paint);
        paint.setColor(color(R.color.city_near));
        canvas.drawPath(near, paint);
        int lamp = color(R.color.lamp);
        for (int i = 0; i < windows.size(); i++) {
            float[] at = windows.get(i);
            float on = i >= lights ? 0 : i < steady ? 1
                    : Math.max(0, Math.min(1, (elapsed - (i - steady) * gap) / LIGHT_MS));
            if (on > 0) {
                paint.setColor(ColorUtils.setAlphaComponent(lamp, Math.round(26 * on)));
                canvas.drawCircle(at[0], at[1], 13 * dp, paint);
                canvas.drawCircle(at[0], at[1], 8 * dp, paint);
            }
            paint.setColor(ColorUtils.blendARGB(color(R.color.window_dark), lamp, on));
            float half = (2.2f + 0.8f * on) * dp;
            canvas.drawRoundRect(at[0] - half, at[1] - half * 1.35f, at[0] + half, at[1] + half * 1.35f, dp, dp, paint);
        }
    }
}
