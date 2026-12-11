package com.dhruv.tvhome;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything one dock card needs, prepared OFF the main thread:
 *  - apps that ship a TV banner: the banner, cropped to the card
 *  - everything else: a tinted "plate" colour pair + a floating icon bitmap
 *    (for adaptive icons only the foreground layer, so it can float over the
 *    plate with real parallax)
 *
 * Bitmaps are rendered ~1.2x card size so they stay sharp while focus-scaled,
 * but no bigger: 16 cards use roughly 6 MB in total.
 */
final class CardArt {

    private static final float RENDER = 1.2f;

    /** Pseudo-package of the built-in "All Apps" card. */
    static final String ALL_APPS = "#allapps";

    final String pkg;
    final String label;
    final Intent launch;
    /** Card width (design px) the bitmaps were rendered for. */
    final int designW;
    Bitmap banner;
    Bitmap icon;
    int plateTop;
    int plateBottom;
    /** Colour used for the ambient glow when this card is focused. */
    int accent = 0xFF5B4BFF;

    private CardArt(String pkg, String label, Intent launch, int designW) {
        this.pkg = pkg;
        this.label = label;
        this.launch = launch;
        this.designW = designW;
    }

    boolean isAllApps() {
        return ALL_APPS.equals(pkg);
    }

    static List<CardArt> loadAll(PackageManager pm, List<String> pkgs, int designW) {
        ArrayList<CardArt> out = new ArrayList<>();
        for (String pkg : pkgs) {
            try {
                CardArt a = load(pm, pkg, designW);
                if (a != null) out.add(a);
            } catch (Throwable ignored) {
                // One broken app must never stop the home screen from loading.
            }
        }
        return out;
    }

    private static CardArt load(PackageManager pm, String pkg, int designW) {
        Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
        if (launch == null) return null; // not installed / nothing launchable

        String label = pkg;
        try {
            label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception ignored) {
        }
        CardArt art = new CardArt(pkg, label, launch, designW);

        int cw = Ui.u(designW * RENDER);
        int ch = Ui.u(designW * 9f / 16f * RENDER);

        Drawable banner = null;
        try {
            banner = pm.getActivityBanner(launch);
        } catch (Exception ignored) {
        }
        if (banner == null) {
            try {
                banner = pm.getApplicationBanner(pkg);
            } catch (Exception ignored) {
            }
        }
        if (banner != null) {
            art.banner = renderCover(banner, cw, ch);
            art.accent = glowColor(averageColor(art.banner));
            return art;
        }

        Drawable icon = null;
        try {
            icon = pm.getActivityIcon(launch);
        } catch (Exception ignored) {
        }
        if (icon == null) {
            try {
                icon = pm.getApplicationIcon(pkg);
            } catch (Exception ignored) {
            }
        }
        if (icon == null) return art; // plain plate with the label is still fine

        if (Build.VERSION.SDK_INT >= 26 && icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable ad = (AdaptiveIconDrawable) icon;
            Drawable bg = ad.getBackground();
            Drawable fg = ad.getForeground();
            if (fg != null) {
                // The adaptive canvas is 108 units, of which 72 are visible: draw the
                // foreground at 1.5x the visible icon size.
                int s = Ui.u(140f * designW / 320f * 1.5f * RENDER);
                art.icon = renderFit(fg, s, s);
                int avg = bg != null ? averageColor(renderFit(bg, 16, 16)) : 0xFF2A2F45;
                art.plateTop = lighten(avg, 1.10f);
                art.plateBottom = lighten(avg, 0.72f);
                art.accent = glowColor(avg);
                return art;
            }
        }

        int s = Ui.u(140f * designW / 320f * RENDER);
        art.icon = renderFit(icon, s, s);
        pickPlate(art, art.icon);
        art.accent = glowColor(art.plateTop);
        return art;
    }

    /** The built-in All Apps card: a 3x3 grid of rounded squares on a soft plate. */
    static CardArt allApps(int designW) {
        CardArt art = new CardArt(ALL_APPS, "All Apps", null, designW);
        art.plateTop = 0xFF3B4268;
        art.plateBottom = 0xFF1B2038;
        art.accent = 0xFF6C7BFF;
        int side = Ui.u(140f * designW / 320f * RENDER);
        Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        float cell = side / 4.2f;
        float gap = cell * 0.22f;
        float start = (side - (3 * cell + 2 * gap)) / 2f;
        for (int r = 0; r < 3; r++) {
            for (int col = 0; col < 3; col++) {
                p.setColor(r == 1 && col == 1 ? 0xFFFFFFFF : 0xB3FFFFFF);
                float x = start + col * (cell + gap);
                float y = start + r * (cell + gap);
                c.drawRoundRect(new android.graphics.RectF(x, y, x + cell, y + cell),
                        cell * 0.28f, cell * 0.28f, p);
            }
        }
        art.icon = b;
        return art;
    }

    /** A vivid, not-too-bright version of a colour, good for a background glow. */
    private static int glowColor(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[1] = Math.min(1f, Math.max(hsv[1], 0.45f));
        hsv[2] = Math.min(1f, Math.max(hsv[2], 0.70f));
        return Color.HSVToColor(0xFF, hsv);
    }

    /** Draw d scaled to COVER w x h (centre-cropped). */
    private static Bitmap renderCover(Drawable d, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        int iw = d.getIntrinsicWidth();
        int ih = d.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) {
            iw = w;
            ih = h;
        }
        float sc = Math.max(w / (float) iw, h / (float) ih);
        int dw = Math.round(iw * sc);
        int dh = Math.round(ih * sc);
        int l = (w - dw) / 2;
        int t = (h - dh) / 2;
        d.setBounds(l, t, l + dw, t + dh);
        d.draw(c);
        return bmp;
    }

    /** Draw d scaled to FIT inside w x h (letterboxed, transparent). */
    private static Bitmap renderFit(Drawable d, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        int iw = d.getIntrinsicWidth();
        int ih = d.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) {
            d.setBounds(0, 0, w, h);
        } else {
            float sc = Math.min(w / (float) iw, h / (float) ih);
            int dw = Math.round(iw * sc);
            int dh = Math.round(ih * sc);
            int l = (w - dw) / 2;
            int t = (h - dh) / 2;
            d.setBounds(l, t, l + dw, t + dh);
        }
        d.draw(c);
        return bmp;
    }

    /**
     * Plate colours for a normal (non-adaptive) icon:
     *  - icon is mostly opaque (has its own background): plate = its average colour
     *  - icon floats on transparency: neutral dark plate (or light, for dark glyphs)
     *    so the glyph never disappears into a same-coloured plate
     */
    private static void pickPlate(CardArt art, Bitmap icon) {
        Bitmap small = Bitmap.createScaledBitmap(icon, 8, 8, true);
        int[] px = new int[64];
        small.getPixels(px, 0, 8, 0, 0, 8, 8);
        int opaque = 0;
        long lumSum = 0;
        int lumCount = 0;
        for (int p : px) {
            int a = p >>> 24;
            if (a > 200) opaque++;
            if (a > 40) {
                lumSum += (299 * ((p >> 16) & 255) + 587 * ((p >> 8) & 255) + 114 * (p & 255)) / 1000;
                lumCount++;
            }
        }
        if (opaque >= 52) { // >= ~80% opaque
            int avg = averageColor(small);
            art.plateTop = lighten(avg, 1.08f);
            art.plateBottom = lighten(avg, 0.72f);
            return;
        }
        float lum = lumCount == 0 ? 0f : (lumSum / (float) lumCount) / 255f;
        if (lum > 0.55f) { // light glyph -> dark plate
            art.plateTop = 0xFF2E3350;
            art.plateBottom = 0xFF181B2E;
        } else {             // dark glyph -> light plate
            art.plateTop = 0xFFF1F3FA;
            art.plateBottom = 0xFFC9CDDE;
        }
    }

    /** Alpha-weighted average colour of a (small) bitmap. */
    private static int averageColor(Bitmap bmp) {
        Bitmap small = (bmp.getWidth() > 8 || bmp.getHeight() > 8)
                ? Bitmap.createScaledBitmap(bmp, 8, 8, true) : bmp;
        int n = small.getWidth() * small.getHeight();
        int[] px = new int[n];
        small.getPixels(px, 0, small.getWidth(), 0, 0, small.getWidth(), small.getHeight());
        long r = 0, g = 0, b = 0, wsum = 0;
        for (int p : px) {
            int a = p >>> 24;
            if (a < 16) continue;
            r += (long) ((p >> 16) & 255) * a;
            g += (long) ((p >> 8) & 255) * a;
            b += (long) (p & 255) * a;
            wsum += a;
        }
        if (wsum == 0) return 0xFF2A2F45;
        return Color.rgb((int) (r / wsum), (int) (g / wsum), (int) (b / wsum));
    }

    /** Scale brightness (HSV value) by f, keeping hue/saturation. */
    private static int lighten(int color, float f) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.max(0.12f, Math.min(1f, hsv[2] * f));
        return Color.HSVToColor(0xFF, hsv);
    }
}
