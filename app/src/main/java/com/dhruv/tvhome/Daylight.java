package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * A living wallpaper: the sky follows the real time of day for your location.
 * Dawn, morning, noon, golden hour, sunset, dusk, night - blended smoothly, with
 * a sun glow that travels left to right along the horizon and a faint moon at night.
 *
 * Pure maths + one 960x540 draw. No network, no GPS, no animation: it is simply
 * re-rendered every ~10 minutes while Home is on screen.
 */
final class Daylight {

    private Daylight() {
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

    static Bitmap generate(int w, int h, Calendar now, double lat, double lon) {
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

        // find the two keyframes around "now" and blend with an ease curve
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

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{top, mid, bot},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // sun glow rides along the horizon, higher at noon
        float prog = (m - sr) / (st - sr);
        prog = prog < 0f ? 0f : (prog > 1f ? 1f : prog);
        float gx = 0.12f + 0.76f * prog;
        float gy = 0.80f - 0.42f * (float) Math.sin(Math.PI * prog);
        if (glowA > 0.01f) {
            int c0 = (glow & 0x00FFFFFF) | (((int) (glowA * 255f)) << 24);
            p.setShader(new RadialGradient(gx * w, gy * h, 0.55f * w,
                    new int[]{c0, glow & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }

        // faint moon glow at night, drifting right to left through the night
        if (night > 0.05f) {
            float span = (1440f - st) + sr;
            float q = m >= st ? (m - st) / span : (m + 1440f - st) / span;
            q = q < 0f ? 0f : (q > 1f ? 1f : q);
            float mx = 0.82f - 0.60f * q;
            int c0 = 0x00BFD4FF | (((int) (0.16f * night * 255f)) << 24);
            p.setShader(new RadialGradient(mx * w, 0.24f * h, 0.30f * w,
                    new int[]{c0, 0x00BFD4FF}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }
        p.setShader(null);
        Wallpapers.finish(bmp, 0x51ED270B, true);
        return bmp;
    }

    private static Key[] keys(float sr, float st) {
        float noon = (sr + st) / 2f;
        final int NIGHT_T = 0xFF04060E, NIGHT_M = 0xFF0A1128, NIGHT_B = 0xFF020309;
        return new Key[]{
                new Key(0f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
                new Key(sr - 80f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
                new Key(sr - 35f, 0xFF0B1230, 0xFF2A2F66, 0xFF120F22, 0xFF6A5ACD, 0.25f, 0.6f),
                new Key(sr + 5f, 0xFF1D2A5C, 0xFFB5577A, 0xFF2A1420, 0xFFFF8A4C, 0.55f, 0f),
                new Key(sr + 110f, 0xFF1E4C8C, 0xFF4A84BE, 0xFF1A2F4A, 0xFFFFD58A, 0.30f, 0f),
                new Key(noon, 0xFF14508F, 0xFF2F78C0, 0xFF173553, 0xFFFFF1C2, 0.24f, 0f),
                new Key(st - 110f, 0xFF1B4A85, 0xFF4378B2, 0xFF1B3050, 0xFFFFE0A0, 0.28f, 0f),
                new Key(st - 35f, 0xFF24407A, 0xFFC77B45, 0xFF2A1810, 0xFFFFA24C, 0.50f, 0f),
                new Key(st + 8f, 0xFF1D1B4A, 0xFFB04668, 0xFF1A0C16, 0xFFFF6A4A, 0.55f, 0f),
                new Key(st + 55f, 0xFF0F1233, 0xFF3A2E66, 0xFF0A0715, 0xFF8A5CD6, 0.22f, 0.5f),
                new Key(st + 115f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
                new Key(1440f, NIGHT_T, NIGHT_M, NIGHT_B, 0, 0f, 1f),
        };
    }

    private static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * t));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * t));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * t));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
