package com.dhruv.tvhome;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Prepares 16:9 card artwork, adaptive foreground icons, accent glow, custom labels & categories. */
final class CardArt {

    private static final float RENDER = 1.2f;

    static final String ALL_APPS = "#allapps";

    static final int CAT_MEDIA = 1;
    static final int CAT_GAMES = 2;
    static final int CAT_TOOLS = 3;

    final String pkg;
    final String label;
    final Intent launch;
    final int designW;
    final int category;
    Bitmap banner;
    Bitmap icon;
    int plateTop;
    int plateBottom;
    int accent = 0xFF5B4BFF;

    private CardArt(String pkg, String label, Intent launch, int designW, int category) {
        this.pkg = pkg;
        this.label = label;
        this.launch = launch;
        this.designW = designW;
        this.category = category;
    }

    boolean isAllApps() {
        return ALL_APPS.equals(pkg);
    }

    static List<CardArt> loadAll(PackageManager pm, List<String> pkgs, int designW, Map<String, String> customLabels) {
        ArrayList<CardArt> out = new ArrayList<>();
        for (String pkg : pkgs) {
            try {
                CardArt a = load(pm, pkg, designW, customLabels);
                if (a != null) out.add(a);
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static CardArt load(PackageManager pm, String pkg, int designW, Map<String, String> customLabels) {
        Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
        if (launch == null) return null;

        String label = pkg;
        int category = CAT_TOOLS;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            label = String.valueOf(pm.getApplicationLabel(ai));
            category = classify(pkg, label, ai);
        } catch (Exception ignored) {
        }
        if (customLabels != null && customLabels.containsKey(pkg)) {
            String custom = customLabels.get(pkg);
            if (custom != null && !custom.isEmpty()) label = custom;
        }
        CardArt art = new CardArt(pkg, label, launch, designW, category);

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
        if (icon == null) return art;

        if (Build.VERSION.SDK_INT >= 26 && icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable ad = (AdaptiveIconDrawable) icon;
            Drawable bg = ad.getBackground();
            Drawable fg = ad.getForeground();
            if (fg != null) {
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

    @SuppressWarnings("deprecation")
    private static int classify(String pkg, String label, ApplicationInfo ai) {
        if (Build.VERSION.SDK_INT >= 26) {
            if (ai.category == ApplicationInfo.CATEGORY_GAME) return CAT_GAMES;
            if (ai.category == ApplicationInfo.CATEGORY_VIDEO || ai.category == ApplicationInfo.CATEGORY_AUDIO) {
                return CAT_MEDIA;
            }
        }
        if ((ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return CAT_GAMES;
        String p = (pkg + " " + label).toLowerCase();
        if (p.contains("game") || p.contains("geforce") || p.contains("crossy")
                || p.contains("redball") || p.contains("cricket") || p.contains("rider")
                || p.contains("retroarch") || p.contains("steam")) {
            return CAT_GAMES;
        }
        if (p.contains("youtube") || p.contains("netflix") || p.contains("hotstar")
                || p.contains("prime") || p.contains("spotify") || p.contains("vlc")
                || p.contains("kodi") || p.contains("plex") || p.contains("stremio")
                || p.contains("sport") || p.contains("mirror") || p.contains("music")
                || p.contains("video") || p.contains("cinema") || p.contains("sonyliv")
                || p.contains("zee5") || p.contains("jio") || p.contains("disney")
                || p.contains("apple") || p.contains("twitch") || p.contains("mxplayer")) {
            return CAT_MEDIA;
        }
        return CAT_TOOLS;
    }

    static CardArt allApps(int designW) {
        CardArt art = new CardArt(ALL_APPS, "All Apps", null, designW, CAT_TOOLS);
        art.plateTop = 0xFF3E4670;
        art.plateBottom = 0xFF1A203A;
        art.accent = 0xFF6C7BFF;
        int side = Ui.u(140f * designW / 320f * RENDER);
        Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cell = side / 4.2f;
        float gap = cell * 0.22f;
        float start = (side - (3 * cell + 2 * gap)) / 2f;
        for (int r = 0; r < 3; r++) {
            for (int col = 0; col < 3; col++) {
                p.setColor(r == 1 && col == 1 ? 0xFFFFFFFF : 0xB8FFFFFF);
                float x = start + col * (cell + gap);
                float y = start + r * (cell + gap);
                c.drawRoundRect(new RectF(x, y, x + cell, y + cell),
                        cell * 0.28f, cell * 0.28f, p);
            }
        }
        art.icon = b;
        return art;
    }

    private static int glowColor(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[1] = Math.min(1f, Math.max(hsv[1], 0.45f));
        hsv[2] = Math.min(1f, Math.max(hsv[2], 0.70f));
        return Color.HSVToColor(0xFF, hsv);
    }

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
        if (opaque >= 52) {
            int avg = averageColor(small);
            art.plateTop = lighten(avg, 1.08f);
            art.plateBottom = lighten(avg, 0.72f);
            return;
        }
        float lum = lumCount == 0 ? 0f : (lumSum / (float) lumCount) / 255f;
        if (lum > 0.55f) {
            art.plateTop = 0xFF2E3350;
            art.plateBottom = 0xFF181B2E;
        } else {
            art.plateTop = 0xFFF1F3FA;
            art.plateBottom = 0xFFC9CDDE;
        }
    }

    static int averageColor(Bitmap bmp) {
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

    private static int lighten(int color, float f) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.max(0.12f, Math.min(1f, hsv[2] * f));
        return Color.HSVToColor(0xFF, hsv);
    }
}
