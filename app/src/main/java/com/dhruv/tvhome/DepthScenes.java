package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Calendar;

/**
 * 8 procedural 3-layer Apple-style Depth Wallpapers (baked once off main thread):
 *   - bg     : opaque 960x540 sky / stars / aurora / distant mountains / lighting
 *   - fg     : transparent 960x540 foreground peaks/silhouettes occluding the lower clock
 *   - clouds : transparent 1190x540 volumetric translucent cloud & mist deck drifting on GPU
 */
final class DepthScenes {

    static final String[] NAMES = {
            "Alpine Clouds (Live Sky)",
            "Cloud Sanctuary",
            "Nordic Aurora",
            "Sunset Ridge",
            "Ocean Twilight",
            "Sakura Dusk",
            "Orbital Horizon",
            "Liquid Glass Waves"
    };

    static final class Bundle {
        final Bitmap bg;
        final Bitmap fg;
        final Bitmap clouds;

        Bundle(Bitmap bg, Bitmap fg, Bitmap clouds) {
            this.bg = bg;
            this.fg = fg;
            this.clouds = clouds;
        }
    }

    private DepthScenes() {
    }

    static String nameOf(int index) {
        return NAMES[Math.floorMod(index, NAMES.length)];
    }

    static Bundle generate(int index, int w, int h, Calendar now, double lat, double lon,
                           boolean withDepthMask, int weatherCloudPct) {
        int id = Math.floorMod(index, NAMES.length);
        Bitmap bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Bitmap fg = withDepthMask ? Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) : null;
        int cw = Math.round(w * 1.24f);
        Bitmap clouds = withDepthMask ? Bitmap.createBitmap(cw, h, Bitmap.Config.ARGB_8888) : null;

        Canvas cb = new Canvas(bg);
        Canvas cf = fg != null ? new Canvas(fg) : null;
        Canvas cc = clouds != null ? new Canvas(clouds) : null;

        switch (id) {
            case 0:
                renderAlpineLive(cb, cf, cc, w, h, cw, now, lat, lon, weatherCloudPct);
                break;
            case 1:
                renderCloudSanctuary(cb, cf, cc, w, h, cw);
                break;
            case 2:
                renderNordicAurora(cb, cf, cc, w, h, cw);
                break;
            case 3:
                renderSunsetRidge(cb, cf, cc, w, h, cw);
                break;
            case 4:
                renderOceanTwilight(cb, cf, cc, w, h, cw);
                break;
            case 5:
                renderSakuraDusk(cb, cf, cc, w, h, cw);
                break;
            case 6:
                renderOrbitalHorizon(cb, cf, cc, w, h, cw);
                break;
            default:
                renderLiquidGlass(cb, cf, cc, w, h, cw);
                break;
        }

        finishDepthBg(bg, 0x9E3779B1 ^ (id * 104729));
        return new Bundle(bg, fg, clouds);
    }

    static Bitmap generatePhotoClouds(int w, int h) {
        int cw = Math.round(w * 1.24f);
        Bitmap clouds = Bitmap.createBitmap(cw, h, Bitmap.Config.ARGB_8888);
        Canvas cc = new Canvas(clouds);
        drawCloudDeck(cc, cw, h, 0.30f, 0.52f, 0xFFDCE8FF, 0xFF7B90B8, 0.58f, 4123);
        return clouds;
    }

    private static void renderAlpineLive(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw,
                                         Calendar now, double lat, double lon, int weatherCloudPct) {
        Daylight.SkyState s = Daylight.compute(now, lat, lon);
        Daylight.drawSky(cb, w, h, s);
        if (s.night > 0.15f) drawStars(cb, w, h, 140, 0.52f, s.night, 7711);

        int farColor = Daylight.lerp(0xFF284872, 0xFF0A1328, s.night);
        int farBot = Daylight.lerp(0xFF162A48, 0xFF050A18, s.night);
        drawMountainRange(cb, w, h,
                new float[]{0.0f, 0.12f, 0.25f, 0.38f, 0.52f, 0.67f, 0.81f, 0.92f, 1.0f},
                new float[]{0.56f, 0.44f, 0.50f, 0.39f, 0.47f, 0.38f, 0.48f, 0.42f, 0.54f},
                farColor, farBot, 0x00000000);

        if (cf != null) {
            int peakTop = Daylight.lerp(0xFF1F3658, 0xFF080F22, s.night);
            int peakBot = Daylight.lerp(0xFF0B1426, 0xFF03060E, s.night);
            int snowRim = Daylight.lerp(0x88E8F4FF, 0x448AB4FF, s.night);
            drawMountainRange(cf, w, h,
                    new float[]{0.0f, 0.09f, 0.20f, 0.32f, 0.44f, 0.50f, 0.58f, 0.72f, 0.84f, 0.94f, 1.0f},
                    new float[]{0.64f, 0.52f, 0.59f, 0.42f, 0.35f, 0.30f, 0.39f, 0.34f, 0.49f, 0.45f, 0.62f},
                    peakTop, peakBot, snowRim);
        }

        if (cc != null) {
            int cloudTop = Daylight.lerp(0xFFF6FAFF, 0xFF8AA8D8, s.night);
            int cloudBase = Daylight.lerp(0xFF8CAAD0, 0xFF203056, s.night);
            float density = weatherCloudPct >= 0 ? (0.48f + 0.38f * (weatherCloudPct / 100f)) : 0.74f;
            drawCloudDeck(cc, cw, h, 0.28f, 0.51f, cloudTop, cloudBase, density, 1009);
        }
    }

    private static void renderCloudSanctuary(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF0B1033, 0xFF282466, 0xFF7A447B, 0xFF1B1434},
                new float[]{0f, 0.38f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.52f, h * 0.36f, w * 0.55f,
                new int[]{0x75FFB48A, 0x35C76BA8, 0x00000000}, new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStars(cb, w, h, 110, 0.35f, 0.85f, 2027);
        drawCloudDeck(cb, w, h, 0.38f, 0.64f, 0xFFE9C2E8, 0xFF452866, 0.55f, 2099);

        if (cf != null) {
            drawCloudDeck(cf, w, h, 0.31f, 0.56f, 0xFFFFE4DA, 0xFF5D3A7D, 0.78f, 2113);
        }
        if (cc != null) {
            drawCloudDeck(cc, cw, h, 0.26f, 0.48f, 0xFFFFF0E8, 0xFF8C62AA, 0.74f, 2207);
        }
    }

    private static void renderNordicAurora(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF020812, 0xFF061E2C, 0xFF0B2F3A, 0xFF040B14},
                new float[]{0f, 0.40f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStars(cb, w, h, 180, 0.56f, 1f, 3109);
        drawAuroraRibbon(cb, w, h, 0.08f, 0.28f, 0x8800F5A8, 0x4400C8FF);
        drawAuroraRibbon(cb, w, h, 0.16f, 0.38f, 0x7026FFA6, 0x509B5CFF);
        drawAuroraRibbon(cb, w, h, 0.04f, 0.22f, 0x5500D2FF, 0x44C44DFF);

        drawMountainRange(cb, w, h,
                new float[]{0f, 0.18f, 0.36f, 0.55f, 0.74f, 0.89f, 1f},
                new float[]{0.58f, 0.45f, 0.52f, 0.42f, 0.49f, 0.43f, 0.56f},
                0xFF0E2B3A, 0xFF040D16, 0x3300E5B0);

        if (cf != null) {
            drawMountainRange(cf, w, h,
                    new float[]{0f, 0.10f, 0.22f, 0.35f, 0.47f, 0.54f, 0.65f, 0.77f, 0.88f, 1f},
                    new float[]{0.60f, 0.47f, 0.54f, 0.38f, 0.31f, 0.37f, 0.33f, 0.44f, 0.40f, 0.58f},
                    0xFF071722, 0xFF02070C, 0x5556FFC6);
            drawPineRidge(cf, w, h, 0.46f, 0xFF030B12, 3313);
        }
        if (cc != null) {
            drawCloudDeck(cc, cw, h, 0.30f, 0.49f, 0xFF8CFFDD, 0xFF144B5C, 0.45f, 3407);
        }
    }

    private static void renderSunsetRidge(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF170B2C, 0xFF5D1D4D, 0xFFD95B43, 0xFF28101A},
                new float[]{0f, 0.34f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.50f, h * 0.44f, w * 0.42f,
                new int[]{0xCCFFE596, 0x66FF8547, 0x00FF5733}, new float[]{0f, 0.35f, 1f},
                Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        p.setShader(null);
        p.setColor(0xEEFFF0BD);
        cb.drawCircle(w * 0.50f, h * 0.42f, w * 0.055f, p);

        drawMountainRange(cb, w, h,
                new float[]{0f, 0.16f, 0.30f, 0.48f, 0.66f, 0.84f, 1f},
                new float[]{0.56f, 0.47f, 0.51f, 0.45f, 0.49f, 0.44f, 0.55f},
                0xFF6A2444, 0xFF2A0F1F, 0x55FFA86A);

        if (cf != null) {
            drawMountainRange(cf, w, h,
                    new float[]{0f, 0.12f, 0.24f, 0.34f, 0.43f, 0.51f, 0.60f, 0.70f, 0.82f, 0.92f, 1f},
                    new float[]{0.62f, 0.48f, 0.52f, 0.38f, 0.33f, 0.39f, 0.31f, 0.40f, 0.48f, 0.43f, 0.60f},
                    0xFF2D1022, 0xFF10060D, 0x77FFB070);
        }
        if (cc != null) {
            drawCloudDeck(cc, cw, h, 0.28f, 0.48f, 0xFFFFCFA6, 0xFF8C3654, 0.64f, 4129);
        }
    }

    private static void renderOceanTwilight(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF031022, 0xFF0A3256, 0xFF155E7E, 0xFF041422},
                new float[]{0f, 0.42f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStars(cb, w, h, 120, 0.44f, 0.75f, 5051);

        p.setShader(new RadialGradient(w * 0.50f, h * 0.58f, w * 0.52f,
                new int[]{0x6664E8FF, 0x2226A6D1, 0x00000000}, new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        p.setShader(new LinearGradient(0, h * 0.58f, 0, h,
                new int[]{0xFF0C3E5E, 0xFF041A2C, 0xFF020B14}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, h * 0.58f, w, h, p);

        p.setShader(null);
        for (int i = 0; i < 18; i++) {
            float ry = h * (0.60f + i * 0.02f);
            float rw = w * (0.28f - i * 0.011f);
            if (rw <= 0f) break;
            p.setColor(Color.argb(42 - i * 2, 160, 238, 255));
            cb.drawRoundRect(w * 0.50f - rw, ry, w * 0.50f + rw, ry + h * 0.005f, 4f, 4f, p);
        }

        if (cf != null) {
            drawMountainRange(cf, w, h,
                    new float[]{0f, 0.14f, 0.27f, 0.39f, 0.50f, 0.63f, 0.78f, 0.90f, 1f},
                    new float[]{0.44f, 0.36f, 0.45f, 0.56f, 0.59f, 0.55f, 0.39f, 0.35f, 0.46f},
                    0xFF072338, 0xFF020D18, 0x447AEBFF);
        }
        if (cc != null) {
            drawCloudDeck(cc, cw, h, 0.27f, 0.49f, 0xFFC4F3FF, 0xFF1F5D7E, 0.65f, 5209);
        }
    }

    private static void renderSakuraDusk(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF121336, 0xFF3A255E, 0xFFB85C84, 0xFF1A1024},
                new float[]{0f, 0.38f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStars(cb, w, h, 90, 0.36f, 0.7f, 6011);

        p.setShader(new RadialGradient(w * 0.66f, h * 0.24f, w * 0.34f,
                new int[]{0x66FFD4E8, 0x22FF92BA, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        if (cf != null) {
            Path fuji = new Path();
            fuji.moveTo(0, h);
            fuji.lineTo(0, h * 0.62f);
            fuji.quadTo(w * 0.28f, h * 0.56f, w * 0.45f, h * 0.31f);
            fuji.lineTo(w * 0.55f, h * 0.31f);
            fuji.quadTo(w * 0.72f, h * 0.56f, w, h * 0.62f);
            fuji.lineTo(w, h);
            fuji.close();
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, h * 0.31f, 0, h,
                    new int[]{0xFF302350, 0xFF17112B, 0xFF0A0716}, null, Shader.TileMode.CLAMP));
            cf.drawPath(fuji, mp);

            Path cap = new Path();
            cap.moveTo(w * 0.45f, h * 0.31f);
            cap.lineTo(w * 0.55f, h * 0.31f);
            cap.lineTo(w * 0.60f, h * 0.395f);
            cap.lineTo(w * 0.54f, h * 0.375f);
            cap.lineTo(w * 0.50f, h * 0.405f);
            cap.lineTo(w * 0.46f, h * 0.375f);
            cap.lineTo(w * 0.40f, h * 0.395f);
            cap.close();
            mp.setShader(new LinearGradient(0, h * 0.31f, 0, h * 0.41f,
                    new int[]{0xE6FFF4FA, 0x99F3C4DC}, null, Shader.TileMode.CLAMP));
            cf.drawPath(cap, mp);
        }
        if (cc != null) {
            drawCloudDeck(cc, cw, h, 0.29f, 0.51f, 0xFFFFD8EC, 0xFF703B6A, 0.64f, 6199);
        }
    }

    private static void renderOrbitalHorizon(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF010206, 0xFF030714, 0xFF050D22, 0xFF010205},
                new float[]{0f, 0.45f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStars(cb, w, h, 240, 0.60f, 1f, 7001);

        float cx = w * 0.50f;
        float cy = h * 2.25f;
        float rOuter = h * 1.92f;
        p.setShader(new RadialGradient(cx, cy, rOuter,
                new int[]{0xFF02040B, 0xFF040C1E, 0xFF1A6EFF, 0xCC7BE4FF, 0x00000000},
                new float[]{0.86f, 0.92f, 0.955f, 0.975f, 1.0f}, Shader.TileMode.CLAMP));
        cb.drawCircle(cx, cy, rOuter, p);

        if (cf != null) {
            Paint planet = new Paint(Paint.ANTI_ALIAS_FLAG);
            planet.setShader(new RadialGradient(cx, cy, h * 1.86f,
                    new int[]{0xFF02040A, 0xFF050D1E, 0x882480FF},
                    new float[]{0.86f, 0.975f, 1.0f}, Shader.TileMode.CLAMP));
            cf.drawCircle(cx, cy, h * 1.855f, planet);
        }
        if (cc != null) {
            drawCloudDeck(cc, cw, h, 0.29f, 0.44f, 0xFF9BEAFF, 0xFF1D4F9C, 0.38f, 7127);
        }
    }

    private static void renderLiquidGlass(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xFF090E26, 0xFF192252, 0xFF28184A, 0xFF070A18},
                new float[]{0f, 0.38f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawOrb(cb, w * 0.24f, h * 0.26f, w * 0.42f, 0x663B82F6);
        drawOrb(cb, w * 0.78f, h * 0.28f, w * 0.44f, 0x60A855F7);
        drawOrb(cb, w * 0.50f, h * 0.78f, w * 0.48f, 0x5006B6D4);

        if (cf != null) {
            Path wave = new Path();
            wave.moveTo(0, h * 0.43f);
            wave.cubicTo(w * 0.28f, h * 0.28f, w * 0.62f, h * 0.50f, w, h * 0.35f);
            wave.lineTo(w, h);
            wave.lineTo(0, h);
            wave.close();
            Paint wp = new Paint(Paint.ANTI_ALIAS_FLAG);
            wp.setShader(new LinearGradient(0, h * 0.30f, 0, h,
                    new int[]{0x66FFFFFF, 0x266A82FB, 0x990A0E20},
                    new float[]{0f, 0.24f, 1f}, Shader.TileMode.CLAMP));
            cf.drawPath(wave, wp);

            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(2f, w * 0.0025f));
            rim.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{0x33FFFFFF, 0xBBFFFFFF, 0x3393C5FD}, null, Shader.TileMode.CLAMP));
            Path crest = new Path();
            crest.moveTo(0, h * 0.43f);
            crest.cubicTo(w * 0.28f, h * 0.28f, w * 0.62f, h * 0.50f, w, h * 0.35f);
            cf.drawPath(crest, rim);
        }
        if (cc != null) {
            drawCloudDeck(cc, cw, h, 0.28f, 0.48f, 0xFFE8F0FF, 0xFF5B6CE6, 0.36f, 8111);
        }
    }

    private static void drawOrb(Canvas c, float cx, float cy, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(cx, cy, r,
                new int[]{color, color & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
    }

    private static void drawStars(Canvas c, int w, int h, int count, float maxYFrac, float alphaScale, int seed) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int s = seed | 1;
        for (int i = 0; i < count; i++) {
            s = nextRand(s);
            float x = ((s >>> 8) & 0xFFFF) / 65535f * w;
            s = nextRand(s);
            float y = ((s >>> 8) & 0xFFFF) / 65535f * (h * maxYFrac);
            s = nextRand(s);
            float size = 0.7f + (((s >>> 8) & 0xFF) / 255f) * 1.4f;
            int a = (int) ((75 + ((s >>> 16) & 0x9F)) * alphaScale);
            if (a > 255) a = 255;
            p.setColor(Color.argb(a, 232, 242, 255));
            c.drawCircle(x, y, size, p);
        }
    }

    private static void drawAuroraRibbon(Canvas c, int w, int h, float topFrac, float botFrac,
                                         int topColor, int botColor) {
        Path path = new Path();
        path.moveTo(-w * 0.05f, h * (topFrac + 0.08f));
        path.cubicTo(w * 0.25f, h * (topFrac - 0.04f), w * 0.55f, h * (botFrac + 0.06f), w * 1.05f, h * topFrac);
        path.lineTo(w * 1.05f, h * (botFrac + 0.12f));
        path.cubicTo(w * 0.55f, h * (botFrac + 0.22f), w * 0.25f, h * (topFrac + 0.14f), -w * 0.05f, h * (botFrac + 0.08f));
        path.close();

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, h * topFrac, 0, h * (botFrac + 0.18f),
                new int[]{0x00000000, topColor, botColor, 0x00000000},
                new float[]{0f, 0.32f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
    }

    private static void drawMountainRange(Canvas c, int w, int h, float[] xs, float[] ys,
                                          int topColor, int botColor, int rimColor) {
        Path path = new Path();
        path.moveTo(0, h);
        path.lineTo(xs[0] * w, ys[0] * h);
        for (int i = 1; i < xs.length; i++) path.lineTo(xs[i] * w, ys[i] * h);
        path.lineTo(w, h);
        path.close();

        float minY = 1f;
        for (float y : ys) if (y < minY) minY = y;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY * h, 0, h,
                new int[]{topColor, botColor}, null, Shader.TileMode.CLAMP));
        c.drawPath(path, p);

        if ((rimColor >>> 24) > 0) {
            Path crest = new Path();
            crest.moveTo(xs[0] * w, ys[0] * h);
            for (int i = 1; i < xs.length; i++) crest.lineTo(xs[i] * w, ys[i] * h);
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStyle(Paint.Style.STROKE);
            rp.setStrokeWidth(Math.max(1.5f, w * 0.002f));
            rp.setColor(rimColor);
            c.drawPath(crest, rp);
        }
    }

    private static void drawPineRidge(Canvas c, int w, int h, float baseFrac, int color, int seed) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        int s = seed | 1;
        Path tree = new Path();
        int count = 42;
        for (int i = 0; i < count; i++) {
            s = nextRand(s);
            float x = (i / (float) (count - 1)) * w + (((s & 0xFF) / 255f) - 0.5f) * (w * 0.02f);
            s = nextRand(s);
            float th = h * (0.045f + ((s & 0xFF) / 255f) * 0.055f);
            float tw = th * 0.42f;
            float base = h * (baseFrac + 0.07f * (float) Math.sin(i * 0.35));
            tree.reset();
            tree.moveTo(x, base - th);
            tree.lineTo(x + tw, base + h * 0.06f);
            tree.lineTo(x - tw, base + h * 0.06f);
            tree.close();
            c.drawPath(tree, p);
        }
    }

    private static void drawCloudDeck(Canvas c, int w, int h, float topFrac, float botFrac,
                                      int litColor, int shadowColor, float density, int seed) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int s = seed | 1;
        int clusters = 16;
        for (int i = 0; i < clusters; i++) {
            s = nextRand(s);
            float cx = ((i + 0.3f) / clusters) * w + ((((s & 0xFF) / 255f) - 0.5f) * w * 0.07f);
            s = nextRand(s);
            float cy = h * (topFrac + (((s & 0xFF) / 255f) * (botFrac - topFrac)));
            s = nextRand(s);
            float rx = w * (0.09f + (((s & 0xFF) / 255f) * 0.09f));
            float ry = rx * 0.46f;

            int aShadow = Math.min(220, (int) (130 * density));
            drawCloudPuff(c, p, cx, cy + ry * 0.25f, rx, ry, shadowColor, aShadow);

            int aLit = Math.min(235, (int) (165 * density));
            drawCloudPuff(c, p, cx - rx * 0.14f, cy - ry * 0.16f, rx * 0.86f, ry * 0.78f, litColor, aLit);
            drawCloudPuff(c, p, cx + rx * 0.22f, cy - ry * 0.05f, rx * 0.74f, ry * 0.70f, litColor, (int) (aLit * 0.82f));
        }
    }

    private static void drawCloudPuff(Canvas c, Paint p, float cx, float cy, float rx, float ry,
                                      int rgb, int maxAlpha) {
        int c0 = (rgb & 0x00FFFFFF) | (maxAlpha << 24);
        int c1 = (rgb & 0x00FFFFFF) | ((maxAlpha / 2) << 24);
        int c2 = rgb & 0x00FFFFFF;
        c.save();
        c.translate(cx, cy);
        c.scale(1f, ry / rx);
        p.setShader(new RadialGradient(0, 0, rx,
                new int[]{c0, c1, c2}, new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(0, 0, rx, p);
        c.restore();
    }

    private static void finishDepthBg(Bitmap bmp, int seed) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x38000000, 0x00000000, 0x00000000, 0x70000000},
                new float[]{0f, 0.28f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.76f,
                new int[]{0x00000000, 0x00000000, 0x45000000}, new float[]{0f, 0.62f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        Wallpapers.dither(bmp, seed);
    }

    private static int nextRand(int s) {
        s ^= s << 13;
        s ^= s >>> 17;
        s ^= s << 5;
        return s;
    }
}
