package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * 8 Minimalist Dark-Mode Architectural & Alpine Depth Wallpapers engineered specifically
 * around the centered stretched iOS 26 Liquid Glass clock (x=24..76%, y=13..56%).
 *
 * Every scene is baked ONCE off-thread at 1280x720 with ZERO runtime GPU cost (0 fps idle):
 *  - Clean, rich dark atmospheric upper sky (y=0..34%) for razor-sharp glass numeral contrast
 *  - Sculpted centered foreground silhouette rising smoothly into y=35..54% (Layer 2) so the
 *    bottom third of the tall glass clock authentically tucks behind the peak/arch/ridge
 *  - Deep obsidian lower base so the smoked iOS dark glass dock blends seamlessly
 */
final class DarkStudioWalls {

    static final String[] NAMES = {
            "Obsidian Pyramid Peak",
            "Silver Eclipse Monolith",
            "Midnight Fuji & Mist",
            "Smoked Glass Archway",
            "Nordic Black Basalt",
            "Obsidian Silk Wave",
            "Boreal Noir Spires",
            "Moonlit Charcoal Dunes"
    };

    static final class Bundle {
        final Bitmap bg;
        final Bitmap fg;
        final int tintRgb;

        Bundle(Bitmap bg, Bitmap fg, int tintRgb) {
            this.bg = bg;
            this.fg = fg;
            this.tintRgb = tintRgb;
        }
    }

    private DarkStudioWalls() {
    }

    static String nameOf(int index) {
        return NAMES[Math.floorMod(index, NAMES.length)];
    }

    static Bundle generate(int index, int w, int h, boolean withDepthMask) {
        int id = Math.floorMod(index, NAMES.length);
        Bitmap bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Bitmap fg = withDepthMask ? Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) : null;
        Canvas cb = new Canvas(bg);
        Canvas cf = fg != null ? new Canvas(fg) : null;

        int tint = 0xFFE4ECF8;
        switch (id) {
            case 0:
                renderObsidianPyramid(cb, cf, w, h);
                tint = 0xFFDCEBFF;
                break;
            case 1:
                renderSilverEclipse(cb, cf, w, h);
                tint = 0xFFF2E8DC;
                break;
            case 2:
                renderMidnightFuji(cb, cf, w, h);
                tint = 0xFFDCE4FA;
                break;
            case 3:
                renderSmokedArchway(cb, cf, w, h);
                tint = 0xFFE6ECF5;
                break;
            case 4:
                renderNordicBasalt(cb, cf, w, h);
                tint = 0xFFD0E6F2;
                break;
            case 5:
                renderObsidianSilkWave(cb, cf, w, h);
                tint = 0xFFDCE6FF;
                break;
            case 6:
                renderBorealNoir(cb, cf, w, h);
                tint = 0xFFC6F5E4;
                break;
            default:
                renderCharcoalDunes(cb, cf, w, h);
                tint = 0xFFEEDCC8;
                break;
        }

        Wallpapers.finish(bg, 0x7A49B21F ^ (id * 9973), true);
        return new Bundle(bg, fg, tint);
    }

    // ------------------------------------------------------------------ 0. Obsidian Pyramid Peak
    private static void renderObsidianPyramid(Canvas cb, Canvas cf, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF040710, 0xFF0B1426, 0xFF152238, 0xFF060910},
                new float[]{0f, 0.34f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Soft cold moonlight backlight directly behind the centered clock & summit
        p.setShader(new RadialGradient(w * 0.50f, h * 0.42f, w * 0.48f,
                new int[]{0x42A8C8F0, 0x1A486A9C, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);

        drawSubtleStars(cb, w, h, 240, 0.52f, 1009);
        drawRidge(cb, w, h, 0.62f, 0.14f, 3.2f, 5, 1103, 0xFF121C2E, 0xFF060A12, 0x26C8DEFF);

        // Centerpiece dramatic Matterhorn-style pyramid summit rising straight into y=35.5% OVER lower clock!
        if (cf != null) {
            drawCenteredMonolithPeak(cf, w, h, 0.66f, 0.31f, 0.50f, 0.16f, 1201,
                    0xFF0F1828, 0xFF04060B, 0x88E2EEFF);
        }
    }

    // ------------------------------------------------------------------ 1. Silver Eclipse Monolith
    private static void renderSilverEclipse(Canvas cb, Canvas cf, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF050507, 0xFF0E1016, 0xFF181A22, 0xFF050608},
                new float[]{0f, 0.36f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawSubtleStars(cb, w, h, 200, 0.50f, 2011);

        // Restrained platinum-warm eclipse corona behind center clock
        float cx = w * 0.50f;
        float cy = h * 0.44f;
        float r = h * 0.22f;
        p.setShader(new RadialGradient(cx, cy, r * 3.1f,
                new int[]{0x66FFF4E0, 0x2A9EB4D4, 0x0E3A4660, 0x00000000},
                new float[]{0.28f, 0.42f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        cb.drawCircle(cx, cy, r * 3.1f, p);

        p.setShader(new RadialGradient(cx, cy, r,
                new int[]{0xFF050609, 0xFF040507, 0xFF141822}, new float[]{0f, 0.88f, 1f}, Shader.TileMode.CLAMP));
        cb.drawCircle(cx, cy, r, p);
        p.setShader(null);

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(h * 0.0045f);
        rim.setColor(0xCCFFF4E0);
        cb.drawCircle(cx, cy, r * 1.005f, rim);

        if (cf != null) {
            // Razor-sharp obsidian basalt ridge rising symmetrically to tuck the lower clock behind it
            drawCenteredMonolithPeak(cf, w, h, 0.68f, 0.30f, 0.50f, 0.22f, 2113,
                    0xFF0D0F15, 0xFF030406, 0x77F5E8D4);
        }
    }

    // ------------------------------------------------------------------ 2. Midnight Fuji & Mist
    private static void renderMidnightFuji(Canvas cb, Canvas cf, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF040714, 0xFF0D1630, 0xFF1D284C, 0xFF070A14},
                new float[]{0f, 0.34f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.50f, h * 0.46f, w * 0.48f,
                new int[]{0x3EC2D6FF, 0x14506AA8, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);

        drawSubtleStars(cb, w, h, 220, 0.44f, 3001);
        // Subtle horizon mist glow
        p.setShader(new LinearGradient(0, h * 0.56f, 0, h * 0.78f,
                new int[]{0x00000000, 0x2AD2E0FA, 0x00000000}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, h * 0.56f, w, h * 0.78f, p);
        p.setShader(null);

        if (cf != null) {
            Path fuji = new Path();
            fuji.moveTo(0, h);
            fuji.lineTo(0, h * 0.68f);
            for (int x = 0; x <= w; x += 3) {
                float nx = (x / (float) w - 0.5f) * 2f;
                float absX = Math.abs(nx);
                float prof = absX < 0.062f ? 1f : (float) Math.exp(-Math.pow((absX - 0.062f) * 2.5f, 1.38));
                float micro = (Noise.ridge1D(x * 0.015f, 4, 3211) - 0.5f) * 0.012f * (1f - prof * 0.6f);
                float y = h * (0.68f - 0.34f * prof + micro);
                fuji.lineTo(x, y);
            }
            fuji.lineTo(w, h);
            fuji.close();
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, h * 0.33f, 0, h * 0.85f,
                    new int[]{0xFF141C32, 0xFF0A0E1B, 0xFF04060C}, null, Shader.TileMode.CLAMP));
            cf.drawPath(fuji, mp);

            // Moonlit frost snow cap on Fuji's upper cone
            Path snow = new Path();
            snow.moveTo(w * 0.468f, h * 0.340f);
            snow.lineTo(w * 0.532f, h * 0.340f);
            for (float frac = 0.532f; frac >= 0.468f; frac -= 0.004f) {
                float gully = Noise.ridge1D(frac * 55f, 3, 3331);
                float edge = Math.abs(frac - 0.5f) / 0.065f;
                float sy = h * (0.415f + 0.048f * gully + 0.025f * edge);
                snow.lineTo(w * (0.5f + (frac - 0.5f) * 2.4f), sy);
            }
            snow.close();
            mp.setShader(new LinearGradient(0, h * 0.34f, 0, h * 0.47f,
                    new int[]{0xBBE8F0FF, 0x558AA2CC, 0x00000000}, null, Shader.TileMode.CLAMP));
            cf.drawPath(snow, mp);
        }
    }

    // ------------------------------------------------------------------ 3. Smoked Glass Archway (Brutalist Architecture)
    private static void renderSmokedArchway(Canvas cb, Canvas cf, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF06070B, 0xFF10131C, 0xFF191E2A, 0xFF050609},
                new float[]{0f, 0.35f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Soft architectural gallery skylight column shining behind the stretched glass clock
        p.setShader(new RadialGradient(w * 0.50f, h * 0.28f, w * 0.44f,
                new int[]{0x3CE0ECFF, 0x165E7296, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Clean horizontal brushed concrete architectural plinth bands in background
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(1.5f);
        st.setColor(0x16FFFFFF);
        cb.drawLine(0, h * 0.62f, w, h * 0.62f, st);

        if (cf != null) {
            // Minimalist sculptural dark monolith dome/vault curve slicing cleanly across y=38%..56% over lower clock!
            Path dome = new Path();
            dome.moveTo(0, h);
            dome.lineTo(0, h * 0.64f);
            dome.cubicTo(w * 0.28f, h * 0.62f, w * 0.36f, h * 0.38f, w * 0.50f, h * 0.38f);
            dome.cubicTo(w * 0.64f, h * 0.38f, w * 0.72f, h * 0.62f, w, h * 0.64f);
            dome.lineTo(w, h);
            dome.close();

            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, h * 0.38f, 0, h,
                    new int[]{0xFF161A24, 0xFF0B0D13, 0xFF040508}, null, Shader.TileMode.CLAMP));
            cf.drawPath(dome, mp);

            // Razor-thin architectural catchlight along the top ridge of the monolith vault
            Path rim = new Path();
            rim.moveTo(0, h * 0.64f);
            rim.cubicTo(w * 0.28f, h * 0.62f, w * 0.36f, h * 0.38f, w * 0.50f, h * 0.38f);
            rim.cubicTo(w * 0.64f, h * 0.38f, w * 0.72f, h * 0.62f, w, h * 0.64f);
            st.setShader(new LinearGradient(w * 0.20f, 0, w * 0.80f, 0,
                    new int[]{0x08FFFFFF, 0x88FFFFFF, 0x08FFFFFF}, null, Shader.TileMode.CLAMP));
            st.setStrokeWidth(Math.max(2f, w * 0.0018f));
            cf.drawPath(rim, st);
        }
    }

    // ------------------------------------------------------------------ 4. Nordic Black Basalt
    private static void renderNordicBasalt(Canvas cb, Canvas cf, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF050A12, 0xFF102030, 0xFF1B3042, 0xFF04080E},
                new float[]{0f, 0.38f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Moody overcast Icelandic coastal mist glow
        p.setShader(new RadialGradient(w * 0.50f, h * 0.54f, w * 0.52f,
                new int[]{0x38B8D8E8, 0x14385A72, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Subtle dark sea shimmer below y=62%
        drawCalmWater(cb, w, h, 0.62f, 0xFF0A1824, 0xFF03070C, 0x30A8D2E8, 4123);

        if (cf != null) {
            // Iconic Reynisdrangar jagged basalt sea stacks rising cleanly at center-left & center-right!
            drawTwinSpires(cf, w, h, 0.64f, 4219, 0xFF0B131C, 0xFF030508, 0x55B8D8EE);
        }
    }

    // ------------------------------------------------------------------ 5. Obsidian Silk Wave
    private static void renderObsidianSilkWave(Canvas cb, Canvas cf, int w, int h) {
        // Pure domain-warped dark titanium silk baked ONCE at startup!
        int nw = 320, nh = 180;
        int[] px = new int[nw * nh];
        for (int y = 0; y < nh; y++) {
            float yf = y / (float) nh;
            int row = y * nw;
            for (int x = 0; x < nw; x++) {
                float xf = x / (float) nw;
                float wx = Noise.fbm(xf * 2.0f, yf * 2.0f, 3, 5011);
                float wy = Noise.fbm(xf * 2.0f + 4.1f, yf * 2.0f + 2.7f, 3, 5059);
                float f = Noise.fbm(xf * 2.4f + wx * 1.3f, yf * 2.4f + wy * 1.3f, 3, 5113);
                float wave = 0.5f + 0.5f * (float) Math.sin(xf * 3.5f + yf * 2.1f + f * 4.2f);
                float sheen = (float) Math.pow(wave, 3.8);

                int r = Math.min(255, (int) (7 + 16 * wy + 68 * sheen));
                int g = Math.min(255, (int) (9 + 20 * f + 74 * sheen));
                int b = Math.min(255, (int) (15 + 34 * wx + 92 * sheen));
                px[row + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap full = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        cb.drawBitmap(full, 0, 0, null);
        full.recycle();

        if (cf != null) {
            Path wave = new Path();
            wave.moveTo(0, h * 0.46f);
            wave.cubicTo(w * 0.26f, h * 0.34f, w * 0.56f, h * 0.52f, w, h * 0.38f);
            wave.lineTo(w, h);
            wave.lineTo(0, h);
            wave.close();
            Paint wp = new Paint(Paint.ANTI_ALIAS_FLAG);
            wp.setShader(new LinearGradient(0, h * 0.34f, 0, h,
                    new int[]{0xD8111624, 0xEE080B12, 0xFF040509}, null, Shader.TileMode.CLAMP));
            cf.drawPath(wave, wp);

            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(2f, w * 0.0018f));
            rim.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{0x14FFFFFF, 0x88DCE6FF, 0x14FFFFFF}, null, Shader.TileMode.CLAMP));
            Path crest = new Path();
            crest.moveTo(0, h * 0.46f);
            crest.cubicTo(w * 0.26f, h * 0.34f, w * 0.56f, h * 0.52f, w, h * 0.38f);
            cf.drawPath(crest, rim);
        }
    }

    // ------------------------------------------------------------------ 6. Boreal Noir Spires
    private static void renderBorealNoir(Canvas cb, Canvas cf, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF02060C, 0xFF05131E, 0xFF081F28, 0xFF02060A},
                new float[]{0f, 0.36f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawSubtleStars(cb, w, h, 260, 0.54f, 6101);
        Bitmap aur = renderSubtleNoirAurora(w, h, 6203);
        cb.drawBitmap(aur, 0, 0, null);
        aur.recycle();

        drawRidge(cb, w, h, 0.60f, 0.16f, 4.4f, 5, 6301, 0xFF0B1E28, 0xFF030A10, 0x3366F0C8);

        if (cf != null) {
            drawCenteredMonolithPeak(cf, w, h, 0.64f, 0.30f, 0.48f, 0.18f, 6411,
                    0xFF061118, 0xFF020508, 0x6678FAD2);
        }
    }

    // ------------------------------------------------------------------ 7. Moonlit Charcoal Dunes
    private static void renderCharcoalDunes(Canvas cb, Canvas cf, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF06070C, 0xFF14131C, 0xFF282024, 0xFF08070A},
                new float[]{0f, 0.35f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.50f, h * 0.44f, w * 0.44f,
                new int[]{0x38F2CFA8, 0x148A5E48, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);

        drawSubtleStars(cb, w, h, 180, 0.42f, 7011);
        drawDune(cb, w, h, 0.56f, 0.07f, 0.4f, 0xFF282124, 0xFF100E12, 0x26F5D4B0);

        if (cf != null) {
            // Sweeping dark charcoal S-dune crest gliding smoothly across y=39..52% over lower clock!
            drawDune(cf, w, h, 0.46f, 0.10f, 1.9f, 0xFF1B171A, 0xFF070608, 0x55F0CCA8);
            drawDune(cf, w, h, 0.62f, 0.08f, 3.8f, 0xFF110F12, 0xFF050406, 0x22E8C4A0);
        }
    }

    // ------------------------------------------------------------------ Helpers

    private static void drawCenteredMonolithPeak(Canvas c, int w, int h, float baseFrac, float peakHFrac,
                                                 float centerX, float widthSigma, int seed,
                                                 int topCol, int botCol, int rimCol) {
        Path path = new Path();
        Path crest = new Path();
        path.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 3) {
            float xf = x / (float) w;
            float mainBell = (float) Math.exp(-Math.pow((xf - centerX) / widthSigma, 2));
            float shoulderL = (float) Math.exp(-Math.pow((xf - (centerX - 0.24f)) / 0.16f, 2)) * 0.52f;
            float shoulderR = (float) Math.exp(-Math.pow((xf - (centerX + 0.24f)) / 0.16f, 2)) * 0.58f;
            float env = Math.min(1f, 0.14f + Math.max(mainBell, Math.max(shoulderL, shoulderR)));
            float r = Noise.ridge1D(xf * 5.0f, 5, seed);
            float y = h * (baseFrac - peakHFrac * (0.48f + 0.52f * r) * env);
            if (y < minY) minY = y;
            if (x == 0) { path.lineTo(0, y); crest.moveTo(0, y); }
            else { path.lineTo(x, y); crest.lineTo(x, y); }
        }
        path.lineTo(w, h);
        path.close();

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY, 0, h, new int[]{topCol, botCol}, null, Shader.TileMode.CLAMP));
        c.drawPath(path, p);

        Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
        rp.setStyle(Paint.Style.STROKE);
        rp.setStrokeWidth(Math.max(1.5f, w * 0.0016f));
        rp.setColor(rimCol);
        c.drawPath(crest, rp);
    }

    private static void drawTwinSpires(Canvas c, int w, int h, float baseFrac, int seed,
                                       int topCol, int botCol, int rimCol) {
        Path path = new Path();
        Path crest = new Path();
        path.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 3) {
            float xf = x / (float) w;
            float s1 = (float) Math.exp(-Math.pow((xf - 0.38f) / 0.09f, 2)) * 0.96f;
            float s2 = (float) Math.exp(-Math.pow((xf - 0.58f) / 0.11f, 2)) * 1.00f;
            float s3 = (float) Math.exp(-Math.pow((xf - 0.74f) / 0.08f, 2)) * 0.62f;
            float env = Math.min(1f, 0.10f + Math.max(s1, Math.max(s2, s3)));
            float r = Noise.ridge1D(xf * 6.5f, 5, seed);
            float y = h * (baseFrac - 0.30f * (0.45f + 0.55f * r) * env);
            if (y < minY) minY = y;
            if (x == 0) { path.lineTo(0, y); crest.moveTo(0, y); }
            else { path.lineTo(x, y); crest.lineTo(x, y); }
        }
        path.lineTo(w, h);
        path.close();

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY, 0, h, new int[]{topCol, botCol}, null, Shader.TileMode.CLAMP));
        c.drawPath(path, p);

        Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
        rp.setStyle(Paint.Style.STROKE);
        rp.setStrokeWidth(Math.max(1.5f, w * 0.0016f));
        rp.setColor(rimCol);
        c.drawPath(crest, rp);
    }

    private static void drawRidge(Canvas c, int w, int h, float baseFrac, float ampFrac,
                                  float freq, int octaves, int seed, int topCol, int botCol, int rimCol) {
        Path path = new Path();
        Path crest = new Path();
        path.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 4) {
            float xf = x / (float) w;
            float r = Noise.ridge1D(xf * freq, octaves, seed);
            float y = h * (baseFrac - ampFrac * r);
            if (y < minY) minY = y;
            if (x == 0) { path.lineTo(0, y); crest.moveTo(0, y); }
            else { path.lineTo(x, y); crest.lineTo(x, y); }
        }
        path.lineTo(w, h);
        path.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY, 0, h, new int[]{topCol, botCol}, null, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        if ((rimCol >>> 24) > 0) {
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStyle(Paint.Style.STROKE);
            rp.setStrokeWidth(1.4f);
            rp.setColor(rimCol);
            c.drawPath(crest, rp);
        }
    }

    private static void drawDune(Canvas c, int w, int h, float baseFrac, float ampFrac,
                                 float phase, int litCol, int darkCol, int rimCol) {
        Path pth = new Path();
        Path crest = new Path();
        pth.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 4) {
            float xf = x / (float) w;
            float y = h * (baseFrac - ampFrac * (0.62f * (float) Math.sin(xf * 3.8f + phase)
                    + 0.28f * (float) Math.cos(xf * 7.2f - phase * 0.6f)));
            if (y < minY) minY = y;
            if (x == 0) { pth.lineTo(0, y); crest.moveTo(0, y); }
            else { pth.lineTo(x, y); crest.lineTo(x, y); }
        }
        pth.lineTo(w, h);
        pth.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY, w * 0.2f, h, new int[]{litCol, darkCol}, null, Shader.TileMode.CLAMP));
        c.drawPath(pth, p);
        Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
        rp.setStyle(Paint.Style.STROKE);
        rp.setStrokeWidth(Math.max(1.5f, w * 0.0016f));
        rp.setColor(rimCol);
        c.drawPath(crest, rp);
    }

    private static void drawCalmWater(Canvas c, int w, int h, float topFrac,
                                      int topCol, int botCol, int shimmerCol, int seed) {
        float y0 = h * topFrac;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, y0, 0, h, new int[]{topCol, botCol}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, y0, w, h, p);
        p.setShader(null);
        int s = seed | 1;
        int aBase = shimmerCol >>> 24;
        int r = (shimmerCol >> 16) & 255, g = (shimmerCol >> 8) & 255, b = shimmerCol & 255;
        for (int i = 0; i < 32; i++) {
            s = nextRand(s);
            float t = i / 32f;
            float ry = y0 + t * (h - y0) * 0.85f;
            float rw = (0.14f + 0.22f * (1f - t)) * w * (0.3f + 0.7f * (((s >>> 8) & 0xFF) / 255f));
            float off = (((s & 0xFF) / 255f) - 0.5f) * w * 0.18f;
            p.setColor(Color.argb(Math.max(6, (int) (aBase * (1f - t * 0.75f))), r, g, b));
            c.drawRect(w * 0.5f + off - rw * 0.5f, ry, w * 0.5f + off + rw * 0.5f, ry + 2f, p);
        }
    }

    private static Bitmap renderSubtleNoirAurora(int w, int h, int seed) {
        int nw = 320, nh = 180;
        int[] px = new int[nw * nh];
        for (int x = 0; x < nw; x++) {
            float xf = x / (float) nw;
            float wc = 0.25f + 0.08f * (float) Math.sin(xf * 4.8f + 0.6f);
            float rays = Noise.fbm(xf * 24f, 1.5f, 3, seed + 41);
            for (int y = 0; y < (int) (nh * 0.60f); y++) {
                float yf = y / (float) nh;
                float d = wc - yf;
                float band = d > 0f
                        ? (float) Math.exp(-d * 11.5f) * Noise.smoothstep(0f, 0.025f, d)
                        : (float) Math.exp(d * 38f) * 0.55f;
                float v = Ui.clamp01(band * (0.42f + 0.90f * rays));
                if (v <= 0.01f) continue;
                float alt = Ui.clamp01(d / 0.22f);
                int r = (int) (18 + 115 * alt * alt);
                int g = (int) (220 * (1f - alt * 0.52f));
                int b = (int) (165 + 70 * alt);
                int a = Math.min(180, (int) (v * 165f));
                px[y * nw + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    private static void drawSubtleStars(Canvas c, int w, int h, int count, float maxYFrac, int seed) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int s = seed | 1;
        for (int i = 0; i < count; i++) {
            s = nextRand(s);
            float x = ((s >>> 8) & 0xFFFF) / 65535f * w;
            s = nextRand(s);
            float y = ((s >>> 8) & 0xFFFF) / 65535f * (h * maxYFrac);
            s = nextRand(s);
            float rnd = ((s >>> 8) & 0xFF) / 255f;
            float sz = 0.5f + rnd * rnd * 1.4f;
            int a = 45 + ((s >>> 16) & 0x9F);
            p.setColor(Color.argb(a, 232, 240, 255));
            c.drawCircle(x, y, sz, p);
        }
    }

    private static int nextRand(int s) {
        s ^= s << 13;
        s ^= s >>> 17;
        s ^= s << 5;
        return s;
    }
}
