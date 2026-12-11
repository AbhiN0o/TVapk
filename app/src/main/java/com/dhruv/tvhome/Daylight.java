package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Calendar;
import java.util.TimeZone;

/** Real-time sky mathematics from NOAA sunrise/sunset. */
final class Daylight {

    private Daylight() {
    }

    static final class SkyState {
        final int top, mid, bot, glow;
        final float glowA, night, sunX, sunY, moonX;

        SkyState(int top, int mid, int bot, int glow, float glowA, float night,
                 float sunX, float sunY, float moonX) {
            this.top = top;
            this.mid = mid;
            this.bot = bot;
            this.glow = glow;
            this.glowA = glowA;
            this.night = night;
            this.sunX = sunX;
            this.sunY = sunY;
            this.moonX = moonX;
        }
    }

    private static final class Key {
        final float min;
        final int top, mid, bot, glow;
        final float glowA, night;

        Key(float min, int top, int mid, int bot, int glow, float glowA, float night) {
            this.min = min;
            this.top = top;
            this.mid = mid;
            this.bot = bot;
            this.glow = glow;
            this.glowA = glowA;
            this.night = night;
        }
    }

    static SkyState compute(Calendar now, double lat, double lon) {
        float m = now.get(Calendar.HOUR_OF_DAY) * 60f + now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f;
        double off = TimeZone.getDefault().getOffset(now.getTimeInMillis()) / 3600000.0;
        double[] ss = Sun.sunriseSunset(lat, lon, now.get(Calendar.DAY_OF_YEAR), off);
        float sr = 6.5f * 60f;
        float st = 18.5f * 60f;
        if (ss != null && ss[1] - ss[0] > 420 && ss[0] > 120 && ss[1] < 1320) {
            sr = (float) ss[0];
            st = (float) ss[1];
        }
        Key[] k = keys(sr, st);

        int i = 0;
        while (i < k.length - 2 && m > k[i + 1].min) i++;
        Key a = k[i];
        Key b = k[i + 1];
        float t = b.min == a.min ? 0f : (m - a.min) / (b.min - a.min);
        t = t < 0f ? 0f : (t > 1f ? 1f : t);
        t = t * t * (3f - 2f * t);

        int top = lerp(a.top, b.top, t);
        int mid = lerp(a.mid, b.mid, t);
        int bot = lerp(a.bot, b.bot, t);
        int glow = lerp(a.glow, b.glow, t);
        float glowA = a.glowA + (b.glowA - a.glowA) * t;
        float night = a.night + (b.night - a.night) * t;

        float prog = (m - sr) / (st - sr);
        prog = prog < 0f ? 0f : (prog > 1f ? 1f : prog);
        float gx = 0.14f + 0.72f * prog;
        float gy = 0.72f - 0.44f * (float) Math.sin(Math.PI * prog);

        float span = (1440f - st) + sr;
        float q = m >= st ? (m - st) / span : (m + 1440f - st) / span;
        q = q < 0f ? 0f : (q > 1f ? 1f : q);
        float mx = 0.82f - 0.60f * q;

        return new SkyState(top, mid, bot, glow, glowA, night, gx, gy, mx);
    }

    static Bitmap generate(int w, int h, Calendar now, double lat, double lon) {
        SkyState s = compute(now, lat, lon);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        drawSky(c, w, h, s);
        Wallpapers.finish(bmp, 0x51ED270B, true);
        return bmp;
    }

    static void drawSky(Canvas c, int w, int h, SkyState s) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{s.top, s.mid, s.bot},
                new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        if (s.glowA > 0.01f) {
            int c0 = (s.glow & 0x00FFFFFF) | (((int) (s.glowA * 255f)) << 24);
            p.setShader(new RadialGradient(s.sunX * w, s.sunY * h, 0.55f * w,
                    new int[]{c0, s.glow & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }

        if (s.night > 0.05f) {
            int c0 = 0x00BFD4FF | (((int) (0.20f * s.night * 255f)) << 24);
            p.setShader(new RadialGradient(s.moonX * w, 0.22f * h, 0.28f * w,
                    new int[]{c0, 0x00BFD4FF}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            p.setColor(0x00E8F0FF | (((int) (0.85f * s.night * 255f)) << 24));
            c.drawCircle(s.moonX * w, 0.22f * h, w * 0.016f, p);
        }
        p.setShader(null);
    }

    private static Key[] keys(float sr, float st) {
        float noon = (sr + st) / 2f;
        final int NIGHT_T = 0xFF040714, NIGHT_M = 0xFF0C1736, NIGHT_B = 0xFF03050D;
        return new Key[]{
                new Key(0f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
                new Key(sr - 80f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
                new Key(sr - 35f, 0xFF0B1334, 0xFF2E3572, 0xFF141128, 0xFF7B68EE, 0.28f, 0.6f),
                new Key(sr + 5f, 0xFF1E2D62, 0xFFC25B7E, 0xFF2E1522, 0xFFFF8C4E, 0.58f, 0f),
                new Key(sr + 110f, 0xFF1B5299, 0xFF4E8EC9, 0xFF1A3352, 0xFFFFDC96, 0.32f, 0f),
                new Key(noon, 0xFF13559C, 0xFF3484D4, 0xFF163A5E, 0xFFFFF3CC, 0.26f, 0f),
                new Key(st - 110f, 0xFF1B4E8F, 0xFF467EBA, 0xFF1B3354, 0xFFFFE2A4, 0.30f, 0f),
                new Key(st - 35f, 0xFF24407A, 0xFFCF7E48, 0xFF2B1810, 0xFFFFA54F, 0.54f, 0f),
                new Key(st + 8f, 0xFF1E1B4E, 0xFFB8496E, 0xFF1A0C18, 0xFFFF6A4A, 0.58f, 0f),
                new Key(st + 55f, 0xFF0E1338, 0xFF3E306E, 0xFF0A0718, 0xFF8C5EE0, 0.24f, 0.5f),
                new Key(st + 115f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
                new Key(1440f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
        };
    }

    static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * t));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * t));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * t));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
