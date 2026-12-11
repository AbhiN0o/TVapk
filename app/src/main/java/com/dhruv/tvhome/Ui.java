package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;

/**
 * Resolution-independent sizes. Everything is designed on a 1920x1080 canvas
 * ("design px"); u() scales that to whatever the TV really reports, so the
 * layout looks the same on a 1080p or a 720p framebuffer.
 */
final class Ui {

    private static float unit = 1f;

    private Ui() {
    }

    static void init(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int w = Math.max(dm.widthPixels, dm.heightPixels);
        unit = w / 1920f;
    }

    /** Design px -> real px (rounded). */
    static int u(float designPx) {
        return Math.round(designPx * unit);
    }

    /** Design px -> real px (float). */
    static float uf(float designPx) {
        return designPx * unit;
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
