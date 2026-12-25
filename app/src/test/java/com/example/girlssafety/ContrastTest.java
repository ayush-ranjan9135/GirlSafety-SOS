package com.example.girlssafety;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Text colors must stay readable: 4.5:1 for text, 3:1 for very large text and graphics (WCAG AA). */
@RunWith(RobolectricTestRunner.class)
public class ContrastTest {
    private static final int[][] TEXT = {
            {R.color.on_primary, R.color.primary}, {R.color.on_primary_container, R.color.primary_container},
            {R.color.on_secondary_container, R.color.secondary_container}, {R.color.on_surface, R.color.surface},
            {R.color.on_surface_variant, R.color.surface}, {R.color.on_surface_variant, R.color.background},
            {R.color.on_surface_variant, R.color.surface_variant}, {R.color.primary, R.color.background},
            {R.color.primary, R.color.surface}, {R.color.on_hero, R.color.hero_top},
            {R.color.on_hero_soft, R.color.hero_top}, {R.color.on_sos, R.color.sos_red},
            {R.color.on_avatar_1, R.color.avatar_1}, {R.color.on_avatar_2, R.color.avatar_2},
            {R.color.on_avatar_3, R.color.avatar_3}, {R.color.on_avatar_4, R.color.avatar_4},
            {R.color.background, R.color.safe}, {R.color.on_sos, R.color.panel_live_end},
            {R.color.on_sos, R.color.panel_safe}, {R.color.on_hero, R.color.sky_night_mid},
            {R.color.on_hero, R.color.sky_dawn_mid}, {R.color.on_hero, R.color.sky_day_mid},
            {R.color.on_hero, R.color.sky_dusk_mid}, {R.color.on_hero_soft, R.color.sky_night_top},
            {R.color.on_hero_soft, R.color.sky_dawn_top}, {R.color.on_hero_soft, R.color.sky_day_top},
            {R.color.on_hero_soft, R.color.sky_dusk_top}, {R.color.on_hero_soft, R.color.hero_header},
            {R.color.on_hero_soft, R.color.sky_night_mid}, {R.color.on_hero_soft, R.color.sky_dawn_mid},
            {R.color.on_hero_soft, R.color.sky_day_mid}, {R.color.on_hero_soft, R.color.sky_dusk_mid},
            {R.color.error, R.color.background}, {R.color.city_near, R.color.lamp}, {R.color.on_surface, R.color.surface_variant},
    };
    private static final int[][] LARGE = {
            {R.color.on_sos, R.color.sos_red_light}, {R.color.ring_on, R.color.hero_top},
            {R.color.ring_off, R.color.hero_top}, {R.color.sos_red, R.color.surface},
            {R.color.safe, R.color.surface}, {R.color.warning, R.color.surface},
            {R.color.safe, R.color.background}, {R.color.warning, R.color.background},
            {R.color.outline, R.color.background},
    };

    @Test
    public void light() {
        check();
    }

    @Test
    @Config(qualifiers = "night")
    public void dark() {
        check();
    }

    private void check() {
        assertEquals("", failures(TEXT, 4.5) + failures(LARGE, 3));
    }

    private String failures(int[][] pairs, double least) {
        Context context = RuntimeEnvironment.getApplication();
        StringBuilder out = new StringBuilder();
        for (int[] pair : pairs) {
            double ratio = ColorUtils.calculateContrast(ContextCompat.getColor(context, pair[0]),
                    ContextCompat.getColor(context, pair[1]));
            if (ratio < least) {
                out.append(context.getResources().getResourceEntryName(pair[0])).append(" on ")
                        .append(context.getResources().getResourceEntryName(pair[1])).append(": ").append(ratio)
                        .append('\n');
            }
        }
        return out.toString();
    }
}
