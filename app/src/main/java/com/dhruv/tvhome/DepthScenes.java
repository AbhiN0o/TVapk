package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Calendar;

/**
 * 8 Insane Purpose-Built Layered Depth Worlds engineered specifically around the giant
 * stretched iOS 26 Liquid Glass Clock:
 *   - Every single scene has a dramatic Foreground Layer 2 cutting cleanly across y=32%..56%
 *     so the giant glass clock rises authentically FROM BEHIND a Black Hole, Cyberpunk
 *     skyscrapers, Blood Moon spires, Astral Portal ring, or Floating Islands!
 *   - Every scene exports primary + secondary reactive glass-clock light colors and a
 *     paired DynamicEffectLayer ambient animation ID.
 */
final class DepthScenes {

    static final int FX_NONE = 0;
    static final int FX_BLACK_HOLE = 1;
    static final int FX_CYBERPUNK = 2;
    static final int FX_ECLIPSE = 3;
    static final int FX_PORTAL = 4;
    static final int FX_AURORA = 5;
    static final int FX_SKY_ISLANDS = 6;
    static final int FX_BIOLUM = 7;
    static final int FX_OBSIDIAN = 8;

    static final String[] NAMES = {
            "Gargantua Black Hole",
            "Cyberpunk Neo-Tokyo",
            "Blood Moon Eclipse",
            "Astral Stargate Portal",
            "Boreal Aurora & Dolomites",
            "Floating Sky Islands",
            "Bioluminescent Abyss",
            "Liquid Obsidian (App-Reactive)"
    };

    static final class Bundle {
        final Bitmap bg;
        final Bitmap fg;
        final Bitmap clouds;
        final int accentPrimary;
        final int accentSecondary;
        final int dynamicFx;
        final boolean reactsToFocusApp;

        Bundle(Bitmap bg, Bitmap fg, Bitmap clouds, int accentPrimary, int accentSecondary,
               int dynamicFx, boolean reactsToFocusApp) {
            this.bg = bg;
            this.fg = fg;
            this.clouds = clouds;
            this.accentPrimary = accentPrimary;
            this.accentSecondary = accentSecondary;
            this.dynamicFx = dynamicFx;
            this.reactsToFocusApp = reactsToFocusApp;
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

        int acc1 = 0xFFE8F4FF;
        int acc2 = 0xFF9AC8FF;
        int fx = FX_NONE;
        boolean focusReact = false;

        switch (id) {
            case 0:
                renderGargantuaBlackHole(cb, cf, cc, w, h, cw);
                acc1 = 0xFFFFD89B; acc2 = 0xFFFF8C42; fx = FX_BLACK_HOLE;
                break;
            case 1:
                renderCyberpunkTokyo(cb, cf, cc, w, h, cw);
                acc1 = 0xFF56F0FF; acc2 = 0xFFFF4DE3; fx = FX_CYBERPUNK;
                break;
            case 2:
                renderBloodMoonEclipse(cb, cf, cc, w, h, cw);
                acc1 = 0xFFFF9671; acc2 = 0xFFFF3860; fx = FX_ECLIPSE;
                break;
            case 3:
                renderAstralPortal(cb, cf, cc, w, h, cw);
                acc1 = 0xFF7CF7FF; acc2 = 0xFF4F8CFF; fx = FX_PORTAL;
                break;
            case 4:
                renderBorealAurora(cb, cf, cc, w, h, cw);
                acc1 = 0xFF6BFFCE; acc2 = 0xFFA47BFF; fx = FX_AURORA;
                break;
            case 5:
                renderFloatingSkyIslands(cb, cf, cc, w, h, cw);
                acc1 = 0xFFFFD5A8; acc2 = 0xFFE882B4; fx = FX_SKY_ISLANDS;
                break;
            case 6:
                renderBioluminescentAbyss(cb, cf, cc, w, h, cw);
                acc1 = 0xFF4FFFE8; acc2 = 0xFF1E90FF; fx = FX_BIOLUM;
                break;
            default:
                renderLiquidObsidian(cb, cf, cc, w, h, cw);
                acc1 = 0xFFE8F2FF; acc2 = 0xFF7B9CFF; fx = FX_OBSIDIAN; focusReact = true;
                break;
        }

        finishCinematicBg(bg, 0x9E3779B1 ^ (id * 104729));
        return new Bundle(bg, fg, clouds, acc1, acc2, fx, focusReact);
    }

    static Bitmap generatePhotoMist(int w, int h) {
        int cw = Math.round(w * 1.24f);
        return renderFbmCloudBand(cw, h, 0.25f, 0.50f,
                0xFFEAF2FF, 0xFF7B94BA, 0.36f, 4123);
    }

    // ================================================================== 0. GARGANTUA BLACK HOLE
    private static void renderGargantuaBlackHole(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        cb.drawColor(0xFF020206);

        // Deep subtle gravitational space dust nebula behind Gargantua
        Bitmap neb = renderCosmicNebula(w, h, 0xFF3A1A0E, 0xFF16102B, 9001);
        cb.drawBitmap(neb, 0, 0, null);
        neb.recycle();
        drawStarfield(cb, w, h, 340, 0.78f, 1f, 9011);

        float cx = w * 0.50f;
        float cy = h * 0.52f;
        float holeR = h * 0.205f;
        float diskRx = w * 0.44f;
        float diskRy = h * 0.088f;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);

        // Wide relativistic orange-amber bloom lighting up the entire cosmos behind the glass clock!
        p.setShader(new RadialGradient(cx, cy, w * 0.48f,
                new int[]{0xBBFFAE4C, 0x58E85D1A, 0x1E6A2044, 0x00000000},
                new float[]{0f, 0.28f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        cb.drawCircle(cx, cy, w * 0.48f, p);
        p.setShader(null);

        // Upper & lower gravitationally lensed Einstein Halo Arcs (warped back-side of accretion disk!)
        cb.save();
        cb.translate(cx, cy);
        cb.rotate(-6.5f);
        for (int i = 0; i < 9; i++) {
            float f = i / 8f;
            float r = holeR * (1.03f + f * 0.52f);
            int col = Daylight.lerp(0xFFFFF4D6, 0xFFCC4A10, f);
            int a = (int) ((1f - f) * (1f - f) * 210f);
            st.setColor((a << 24) | (col & 0x00FFFFFF));
            st.setStrokeWidth(h * (0.018f * (1f - f * 0.55f)));
            cb.drawCircle(0, 0, r, st);
        }
        // Back-half of equatorial swirling accretion disk (behind the Event Horizon)
        for (int i = 0; i < 16; i++) {
            float f = i / 15f;
            float rx = holeR * 1.15f + (diskRx - holeR * 1.15f) * f;
            float ry = holeR * 0.24f + (diskRy - holeR * 0.24f) * f;
            int col = Daylight.lerp(0xFFFFF6DC, 0xFF9C2E0C, f);
            int a = (int) ((1f - f * 0.78f) * 190f);
            st.setColor((a << 24) | (col & 0x00FFFFFF));
            st.setStrokeWidth(h * (0.020f * (1f - f * 0.45f)));
            cb.drawArc(new RectF(-rx, -ry, rx, ry), 180f, 180f, false, st);
        }
        cb.restore();

        // LAYER 2 FOREGROUND: Pitch-black Event Horizon + blazing Front Accretion Ring cutting OVER the lower clock!
        if (cf != null) {
            cf.save();
            cf.translate(cx, cy);
            cf.rotate(-6.5f);

            // Pitch-black Event Horizon sphere rising cleanly up to y=31.5% (tucking the giant clock behind it!)
            Paint bh = new Paint(Paint.ANTI_ALIAS_FLAG);
            bh.setShader(new RadialGradient(0, 0, holeR * 1.03f,
                    new int[]{0xFF000000, 0xFF000000, 0xFF06040A, 0x00000000},
                    new float[]{0f, 0.90f, 0.97f, 1f}, Shader.TileMode.CLAMP));
            cf.drawCircle(0, 0, holeR * 1.03f, bh);

            // Blazing razor-sharp golden Photon Ring right along the Event Horizon rim
            st.setColor(0xEEFFF5D8);
            st.setStrokeWidth(h * 0.0055f);
            cf.drawCircle(0, 0, holeR * 0.99f, st);

            // Front half of swirling glowing equatorial accretion plasma crossing IN FRONT of the black hole!
            for (int i = 0; i < 18; i++) {
                float f = i / 17f;
                float rx = holeR * 1.12f + (diskRx - holeR * 1.12f) * f;
                float ry = holeR * 0.24f + (diskRy - holeR * 0.24f) * f;
                int col = Daylight.lerp(0xFFFFF8E2, 0xFFB83A0E, f);
                int a = (int) ((1f - f * 0.72f) * 235f);
                st.setColor((a << 24) | (col & 0x00FFFFFF));
                st.setStrokeWidth(h * (0.022f * (1f - f * 0.45f)));
                cf.drawArc(new RectF(-rx, -ry, rx, ry), -6f, 192f, false, st);
            }
            cf.restore();
        }

        if (cc != null) {
            Bitmap plasmaMist = renderFbmCloudBand(cw, h, 0.36f, 0.64f, 0xFFFFC682, 0xFF5C1E14, 0.42f, 9091);
            cc.drawBitmap(plasmaMist, 0, 0, null);
            plasmaMist.recycle();
        }
    }

    // ================================================================== 1. CYBERPUNK NEO-TOKYO
    private static void renderCyberpunkTokyo(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF050716, 0xFF14113A, 0xFF33144F, 0xFF0E091E},
                new float[]{0f, 0.34f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Twin neon city haze blooms (cyan left, electric magenta right)
        p.setShader(new RadialGradient(w * 0.25f, h * 0.56f, w * 0.44f,
                new int[]{0x6000E5FF, 0x220077FF, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.76f, h * 0.52f, w * 0.46f,
                new int[]{0x66FF2EB2, 0x228A2BE2, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Distant moody storm clouds
        Bitmap storm = renderFbmCloudBand(w, h, 0.04f, 0.42f, 0xFF6B4C9A, 0xFF12102C, 0.46f, 811);
        cb.drawBitmap(storm, 0, 0, null);
        storm.recycle();

        // Distant misty skyline silhouette layer (behind clock)
        drawSkylineLayer(cb, w, h, 0.50f, 0.24f, 0xFF1A173B, 0xFF0B0A1E, 0x4400E5FF, 0x44FF3CC7, 18, 2001);

        // LAYER 2 FOREGROUND: Sharp dark Neo-Tokyo megatowers & spires rising cleanly OVER the lower clock!
        if (cf != null) {
            drawSkylineLayer(cf, w, h, 0.56f, 0.30f, 0xFF0C0E1E, 0xFF05060E, 0xCC00F0FF, 0xCCFF3EC8, 15, 2077);
        }

        if (cc != null) {
            Bitmap neonMist = renderFbmCloudBand(cw, h, 0.34f, 0.62f, 0xFF8EF4FF, 0xFF5A1D6E, 0.45f, 2099);
            cc.drawBitmap(neonMist, 0, 0, null);
            neonMist.recycle();
        }
    }

    private static void drawSkylineLayer(Canvas c, int w, int h, float baseFrac, float maxHFrac,
                                         int topCol, int botCol, int neonA, int neonB, int count, int seed) {
        Paint bldg = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint win = new Paint(Paint.ANTI_ALIAS_FLAG);
        int s = seed | 1;
        float slotW = w / (float) count;

        for (int i = 0; i < count; i++) {
            s = nextRand(s);
            float bw = slotW * (0.68f + (((s & 0xFF) / 255f) * 0.52f));
            float bx = i * slotW - bw * 0.12f;
            s = nextRand(s);
            float rndH = ((s & 0xFF) / 255f);
            // Sculpt hero skyscrapers near left, center-left, center-right to frame & occlude the stretched clock!
            float xf = (bx + bw * 0.5f) / w;
            float composition = (xf > 0.30f && xf < 0.72f) ? 1.0f : 0.84f;
            float bh = h * (0.14f + maxHFrac * (0.35f + 0.65f * rndH) * composition);
            float topY = h * baseFrac - bh * 0.52f;

            bldg.setShader(new LinearGradient(bx, topY, bx, h,
                    new int[]{topCol, botCol}, null, Shader.TileMode.CLAMP));
            c.drawRect(bx, topY, bx + bw, h, bldg);
            bldg.setShader(null);

            // Tall needle antenna spire on tall megatowers!
            if (rndH > 0.52f) {
                float sx = bx + bw * 0.5f;
                float spireH = h * (0.04f + 0.055f * rndH);
                win.setColor(0x99A8C5FF);
                win.setStrokeWidth(Math.max(1.5f, w * 0.0018f));
                c.drawLine(sx, topY, sx, topY - spireH, win);
                win.setColor((i % 2 == 0) ? neonB : neonA);
                c.drawCircle(sx, topY - spireH, Math.max(2f, w * 0.0026f), win);
            }

            // Crisp neon rooftop accent bar + vertical holographic strips
            int accent = (i % 2 == 0) ? neonA : neonB;
            win.setColor(accent);
            c.drawRect(bx + 2f, topY, bx + bw - 2f, topY + Math.max(2f, h * 0.0045f), win);

            // Illuminated high-rise window grid
            float wxStep = Math.max(6f, bw / 5f);
            float wyStep = Math.max(8f, h * 0.018f);
            for (float wy = topY + wyStep; wy < h * 0.82f; wy += wyStep) {
                for (float wx = bx + wxStep * 0.5f; wx < bx + bw - wxStep * 0.6f; wx += wxStep) {
                    s = nextRand(s);
                    if ((s & 7) < 3) {
                        int wc = ((s & 15) == 0) ? accent : 0x55E2ECFF;
                        win.setColor(wc);
                        c.drawRect(wx, wy, wx + wxStep * 0.42f, wy + wyStep * 0.35f, win);
                    }
                }
            }
        }
    }

    // ================================================================== 2. BLOOD MOON ECLIPSE
    private static void renderBloodMoonEclipse(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF070206, 0xFF1F0610, 0xFF4C0E18, 0xFF0E0306},
                new float[]{0f, 0.34f, 0.66f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStarfield(cb, w, h, 240, 0.55f, 0.9f, 3001);

        // Colossal Crimson-Gold Total Eclipse Corona behind the stretched clock!
        float ex = w * 0.50f;
        float ey = h * 0.44f;
        float eR = h * 0.23f;
        p.setShader(new RadialGradient(ex, ey, eR * 3.4f,
                new int[]{0xFFFFB270, 0xBBFF3E4D, 0x448A1026, 0x00000000},
                new float[]{0.28f, 0.40f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        cb.drawCircle(ex, ey, eR * 3.4f, p);

        // Dark crimson eclipsed moon disc with blazing diamond-ring corona edge
        p.setShader(new RadialGradient(ex, ey, eR,
                new int[]{0xFF160408, 0xFF0B0204, 0xFF3A0912},
                new float[]{0f, 0.85f, 1f}, Shader.TileMode.CLAMP));
        cb.drawCircle(ex, ey, eR, p);
        p.setShader(null);

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(h * 0.008f);
        rim.setColor(0xEEFFD296);
        cb.drawCircle(ex, ey, eR * 1.01f, rim);

        // Distant smoky volcanic ridges
        drawFractalMountain(cb, w, h, 0.60f, 0.16f, 3.8f, 5, 3101, 0xFF2B0910, 0xFF0D0205, 0x55FF6B5B);

        if (cf != null) {
            // Jagged obsidian volcanic spires rising cleanly across the lower clock & eclipse!
            drawHeroCenterPeaks(cf, w, h, 0.62f, 0.30f, 5, 3187, 0xFF160408, 0xFF050103, 0x99FF8C66);
        }
        if (cc != null) {
            Bitmap ash = renderFbmCloudBand(cw, h, 0.30f, 0.54f, 0xFFFF967A, 0xFF3B0A12, 0.62f, 3229);
            cc.drawBitmap(ash, 0, 0, null);
            ash.recycle();
        }
    }

    // ================================================================== 3. ASTRAL STARGATE PORTAL
    private static void renderAstralPortal(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        cb.drawColor(0xFF030816);
        Bitmap neb = renderCosmicNebula(w, h, 0xFF0B385A, 0xFF1A1242, 4001);
        cb.drawBitmap(neb, 0, 0, null);
        neb.recycle();
        drawStarfield(cb, w, h, 280, 0.62f, 1f, 4019);

        float cx = w * 0.50f;
        float cy = h * 0.52f;
        float ringR = h * 0.34f;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);

        // Ethereal turquoise portal core glow
        p.setShader(new RadialGradient(cx, cy, ringR * 1.5f,
                new int[]{0x557CF7FF, 0x262688FF, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawCircle(cx, cy, ringR * 1.5f, p);
        p.setShader(null);

        // Upper arc of the colossal ancient stone/metal portal ring (behind the clock)
        st.setColor(0xFF182A44);
        st.setStrokeWidth(h * 0.044f);
        cb.drawCircle(cx, cy, ringR, st);
        st.setColor(0xCC66F4FF);
        st.setStrokeWidth(h * 0.008f);
        cb.drawCircle(cx, cy, ringR - h * 0.020f, st);
        st.setColor(0x55FFD88C);
        st.setStrokeWidth(h * 0.004f);
        cb.drawCircle(cx, cy, ringR + h * 0.022f, st);

        // Distant canyon silhouette
        drawFractalMountain(cb, w, h, 0.64f, 0.14f, 3.2f, 4, 4111, 0xFF0E2038, 0xFF040A16, 0x4466E8FF);

        // LAYER 2 FOREGROUND: Glowing lower monolith portal arch + misty cliff ridges occluding lower clock!
        if (cf != null) {
            // Side cliffs + front arc crossing over the bottom third of the stretched clock
            drawHeroCenterPeaks(cf, w, h, 0.68f, 0.25f, 5, 4201, 0xFF091628, 0xFF02060E, 0x7776F2FF);
            // Glowing lower portal energy bridge
            st.setColor(0xDD8CF8FF);
            st.setStrokeWidth(h * 0.010f);
            cf.drawArc(new RectF(cx - ringR, cy - ringR, cx + ringR, cy + ringR), 10f, 160f, false, st);
        }
        if (cc != null) {
            Bitmap mist = renderFbmCloudBand(cw, h, 0.30f, 0.54f, 0xFFA6F8FF, 0xFF143C66, 0.54f, 4333);
            cc.drawBitmap(mist, 0, 0, null);
            mist.recycle();
        }
    }

    // ================================================================== 4. BOREAL AURORA & DOLOMITES
    private static void renderBorealAurora(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF010610, 0xFF041422, 0xFF082636, 0xFF030B14},
                new float[]{0f, 0.36f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStarfield(cb, w, h, 300, 0.58f, 1f, 3109);
        Bitmap aurora = renderVolumetricAurora(w, h, 3203);
        cb.drawBitmap(aurora, 0, 0, null);
        aurora.recycle();

        drawFractalMountain(cb, w, h, 0.62f, 0.19f, 4.6f, 5, 3301, 0xFF0F2D3C, 0xFF05131E, 0x4460FFD0);
        drawRippledLake(cb, w, h, 0.64f, 0xFF062A34, 0xFF020B12, 0x6612F5B4, 3401);

        if (cf != null) {
            drawHeroCenterPeaks(cf, w, h, 0.63f, 0.31f, 5, 3511, 0xFF071B26, 0xFF02080E, 0x7756FFD4);
        }
        if (cc != null) {
            Bitmap mist = renderFbmCloudBand(cw, h, 0.29f, 0.51f, 0xFF9EFFDF, 0xFF0F3E4E, 0.44f, 3607);
            cc.drawBitmap(mist, 0, 0, null);
            mist.recycle();
        }
    }

    // ================================================================== 5. FLOATING SKY ISLANDS
    private static void renderFloatingSkyIslands(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF0D1138, 0xFF2D2364, 0xFF8C4674, 0xFFEB9878, 0xFF221432},
                new float[]{0f, 0.25f, 0.52f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.50f, h * 0.46f, w * 0.56f,
                new int[]{0x75FFD6A8, 0x35E8759C, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);

        drawStarfield(cb, w, h, 140, 0.34f, 0.85f, 5011);

        // Distant floating sky islets
        drawFloatingIsland(cb, w * 0.22f, h * 0.44f, w * 0.11f, h * 0.16f, 0xFF3E295E, 0xFF1A112E, 5101);
        drawFloatingIsland(cb, w * 0.78f, h * 0.40f, w * 0.13f, h * 0.19f, 0xFF3E295E, 0xFF1A112E, 5119);

        // Deep glowing lower sea of clouds
        Bitmap cloudSea = renderFbmCloudBand(w, h, 0.50f, 0.98f, 0xFFFFD8C2, 0xFF2A1842, 0.90f, 5201);
        cb.drawBitmap(cloudSea, 0, 0, null);
        cloudSea.recycle();

        // LAYER 2 FOREGROUND: Hero floating cliff monolith + cascading luminous waterfall + sunset cloud deck OVER clock!
        if (cf != null) {
            drawFloatingIsland(cf, w * 0.50f, h * 0.46f, w * 0.24f, h * 0.28f, 0xFF2A1D42, 0xFF0E091A, 5303);
            // Glowing silvery waterfall pouring off the hero island into the cloud sea
            p.setShader(new LinearGradient(0, h * 0.42f, 0, h * 0.80f,
                    new int[]{0xCCFFE8D6, 0x88A8E4FF, 0x00000000}, null, Shader.TileMode.CLAMP));
            cf.drawRect(w * 0.492f, h * 0.42f, w * 0.508f, h * 0.80f, p);
            p.setShader(null);
        }
        if (cc != null) {
            Bitmap wisps = renderFbmCloudBand(cw, h, 0.27f, 0.50f, 0xFFFFEFE4, 0xFF7B4A84, 0.64f, 5407);
            cc.drawBitmap(wisps, 0, 0, null);
            wisps.recycle();
        }
    }

    private static void drawFloatingIsland(Canvas c, float cx, float cy, float rx, float ry,
                                           int topCol, int botCol, int seed) {
        Path pth = new Path();
        // Flat mossy rocky plateau top + tapered craggy inverted spire underside!
        pth.moveTo(cx - rx, cy - ry * 0.20f);
        for (int i = 0; i <= 16; i++) {
            float t = i / 16f;
            float x = cx - rx + t * rx * 2f;
            float bump = Noise.ridge1D(t * 5f, 3, seed) * ry * 0.24f;
            pth.lineTo(x, cy - ry * 0.20f - bump);
        }
        // Tapered rocky inverted cone down into clouds
        pth.lineTo(cx + rx * 0.72f, cy + ry * 0.25f);
        pth.lineTo(cx + rx * 0.35f, cy + ry * 0.62f);
        pth.lineTo(cx + rx * 0.06f, cy + ry);
        pth.lineTo(cx - rx * 0.22f, cy + ry * 0.56f);
        pth.lineTo(cx - rx * 0.68f, cy + ry * 0.22f);
        pth.close();

        Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
        mp.setShader(new LinearGradient(cx, cy - ry * 0.45f, cx, cy + ry,
                new int[]{topCol, botCol}, null, Shader.TileMode.CLAMP));
        c.drawPath(pth, mp);
    }

    // ================================================================== 6. BIOLUMINESCENT ABYSS
    private static void renderBioluminescentAbyss(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF01060E, 0xFF041628, 0xFF082E42, 0xFF020B14},
                new float[]{0f, 0.38f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStarfield(cb, w, h, 260, 0.54f, 0.92f, 6011);

        // Electric-teal bioluminescent shoreline glow along horizon
        p.setShader(new RadialGradient(w * 0.50f, h * 0.60f, w * 0.54f,
                new int[]{0x7520FFE6, 0x2E00A8FF, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawRippledLake(cb, w, h, 0.58f, 0xFF073E4E, 0xFF020B12, 0xAA38FFE8, 6199);

        if (cf != null) {
            drawHeroCenterPeaks(cf, w, h, 0.62f, 0.29f, 5, 6301, 0xFF061622, 0xFF02070C, 0x773EFFEC);
        }
        if (cc != null) {
            Bitmap fog = renderFbmCloudBand(cw, h, 0.28f, 0.52f, 0xFF9AFFF4, 0xFF0E3C54, 0.54f, 6407);
            cc.drawBitmap(fog, 0, 0, null);
            fog.recycle();
        }
    }

    // ================================================================== 7. APPLE LIQUID OBSIDIAN (App-Reactive!)
    private static void renderLiquidObsidian(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Bitmap silk = renderDomainWarpedObsidian(w, h, 8011);
        cb.drawBitmap(silk, 0, 0, null);
        silk.recycle();

        if (cf != null) {
            Path wave = new Path();
            wave.moveTo(0, h * 0.44f);
            wave.cubicTo(w * 0.24f, h * 0.29f, w * 0.58f, h * 0.50f, w, h * 0.35f);
            wave.lineTo(w, h);
            wave.lineTo(0, h);
            wave.close();

            Paint wp = new Paint(Paint.ANTI_ALIAS_FLAG);
            wp.setShader(new LinearGradient(0, h * 0.28f, 0, h,
                    new int[]{0x44FFFFFF, 0x22384672, 0xCC060810},
                    new float[]{0f, 0.20f, 1f}, Shader.TileMode.CLAMP));
            cf.drawPath(wave, wp);

            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(2f, w * 0.0022f));
            rim.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{0x22FFFFFF, 0xBBFFFFFF, 0x3890B8FF}, null, Shader.TileMode.CLAMP));
            Path crest = new Path();
            crest.moveTo(0, h * 0.44f);
            crest.cubicTo(w * 0.24f, h * 0.29f, w * 0.58f, h * 0.50f, w, h * 0.35f);
            cf.drawPath(crest, rim);
        }
        if (cc != null) {
            Bitmap mist = renderFbmCloudBand(cw, h, 0.28f, 0.48f, 0xFFD8E4FF, 0xFF283254, 0.28f, 8221);
            cc.drawBitmap(mist, 0, 0, null);
            mist.recycle();
        }
    }

    // ================================================================== Shared Procedural Helpers

    private static Bitmap renderFbmCloudBand(int w, int h, float topFrac, float botFrac,
                                             int litRgb, int darkRgb, float density, int seed) {
        int nw = 320;
        int nh = 180;
        int[] px = new int[nw * nh];
        int lr = (litRgb >> 16) & 255, lg = (litRgb >> 8) & 255, lb = litRgb & 255;
        int dr = (darkRgb >> 16) & 255, dg = (darkRgb >> 8) & 255, db = darkRgb & 255;
        int y0 = Math.max(0, (int) (nh * (topFrac - 0.06f)));
        int y1 = Math.min(nh, (int) (nh * (botFrac + 0.08f)));

        for (int y = y0; y < y1; y++) {
            float yf = y / (float) nh;
            float topEnv = Noise.smoothstep(topFrac - 0.05f, topFrac + 0.08f, yf);
            float botEnv = 1f - Noise.smoothstep(botFrac - 0.09f, botFrac + 0.07f, yf);
            float vEnv = topEnv * botEnv;
            if (vEnv <= 0.002f) continue;

            int row = y * nw;
            for (int x = 0; x < nw; x++) {
                float xf = x / (float) nw;
                float hEnv = Noise.smoothstep(0f, 0.07f, xf) * (1f - Noise.smoothstep(0.93f, 1f, xf));
                float nx = xf * 5.2f;
                float ny = yf * 7.5f;
                float wx = Noise.fbm(nx * 0.7f, ny * 0.7f, 2, seed + 17) * 0.85f;
                float n = Noise.fbm(nx + wx, ny, 4, seed);
                float c = Noise.smoothstep(0.36f, 0.78f, n) * vEnv * hEnv;
                if (c <= 0.003f) continue;

                float nUp = Noise.fbm(nx + wx, ny - 0.24f, 3, seed);
                float light = Ui.clamp01(0.45f + (n - nUp) * 2.2f
                        + (1f - (yf - topFrac) / Math.max(0.05f, botFrac - topFrac)) * 0.35f);
                int r = (int) (dr + (lr - dr) * light);
                int g = (int) (dg + (lg - dg) * light);
                int b = (int) (db + (lb - db) * light);
                int a = Math.min(236, (int) (c * density * 255f));
                px[row + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    private static Bitmap renderVolumetricAurora(int w, int h, int seed) {
        int nw = 320;
        int nh = 180;
        int[] px = new int[nw * nh];
        for (int x = 0; x < nw; x++) {
            float xf = x / (float) nw;
            float waveCenter1 = 0.24f + 0.09f * (float) Math.sin(xf * 5.2f + 0.6f)
                    + 0.05f * (Noise.value1D(xf * 7f, seed) - 0.5f);
            float waveCenter2 = 0.34f + 0.08f * (float) Math.cos(xf * 4.1f - 0.8f);
            float rays1 = Noise.fbm(xf * 26f, 1.3f, 3, seed + 41);
            float rays2 = Noise.fbm(xf * 18f, 4.7f, 3, seed + 97);

            for (int y = 0; y < (int) (nh * 0.64f); y++) {
                float yf = y / (float) nh;
                float d1 = waveCenter1 - yf;
                float band1 = d1 > 0f
                        ? (float) Math.exp(-d1 * 11.5f) * Noise.smoothstep(0f, 0.025f, d1)
                        : (float) Math.exp(d1 * 38f) * 0.6f;
                float v1 = band1 * (0.45f + 0.95f * rays1);

                float d2 = waveCenter2 - yf;
                float band2 = d2 > 0f
                        ? (float) Math.exp(-d2 * 13f) * Noise.smoothstep(0f, 0.02f, d2)
                        : (float) Math.exp(d2 * 40f) * 0.5f;
                float v2 = band2 * (0.35f + 0.85f * rays2) * 0.72f;

                float intensity = Ui.clamp01(v1 + v2);
                if (intensity <= 0.01f) continue;

                float alt = Ui.clamp01((waveCenter1 - yf) / 0.22f);
                int r = (int) (18 + 155 * alt * alt);
                int g = (int) (245 * (1f - alt * 0.55f));
                int b = (int) (170 + 85 * alt);
                int a = Math.min(230, (int) (intensity * 215f));
                px[y * nw + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    private static Bitmap renderCosmicNebula(int w, int h, int tintA, int tintB, int seed) {
        int nw = 320;
        int nh = 180;
        int[] px = new int[nw * nh];
        int ar = (tintA >> 16) & 255, ag = (tintA >> 8) & 255, ab = tintA & 255;
        int br = (tintB >> 16) & 255, bg = (tintB >> 8) & 255, bb = tintB & 255;
        for (int y = 0; y < nh; y++) {
            float yf = y / (float) nh;
            int row = y * nw;
            for (int x = 0; x < nw; x++) {
                float xf = x / (float) nw;
                float qx = Noise.fbm(xf * 3.0f, yf * 3.0f, 3, seed);
                float qy = Noise.fbm(xf * 3.0f + 5.2f, yf * 3.0f + 1.3f, 3, seed + 31);
                float n1 = Noise.fbm(xf * 3.4f + qx * 1.4f, yf * 3.4f + qy * 1.4f, 4, seed + 73);
                float n2 = Noise.fbm(xf * 4.8f - qy * 1.1f, yf * 4.8f + qx * 1.1f, 3, seed + 139);
                float m1 = Noise.smoothstep(0.32f, 0.80f, n1);
                float m2 = Noise.smoothstep(0.45f, 0.84f, n2) * m1;

                int r = Math.min(255, (int) (4 + m1 * br * 1.6f + m2 * ar * 2.0f));
                int g = Math.min(255, (int) (5 + m1 * bg * 1.6f + m2 * ag * 2.0f));
                int b = Math.min(255, (int) (10 + m1 * bb * 1.6f + m2 * ab * 2.0f));
                px[row + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    private static Bitmap renderDomainWarpedObsidian(int w, int h, int seed) {
        int nw = 320;
        int nh = 180;
        int[] px = new int[nw * nh];
        for (int y = 0; y < nh; y++) {
            float yf = y / (float) nh;
            int row = y * nw;
            for (int x = 0; x < nw; x++) {
                float xf = x / (float) nw;
                float wx = Noise.fbm(xf * 2.0f, yf * 2.0f, 3, seed);
                float wy = Noise.fbm(xf * 2.0f + 4.1f, yf * 2.0f + 2.7f, 3, seed + 53);
                float f = Noise.fbm(xf * 2.4f + wx * 1.3f, yf * 2.4f + wy * 1.3f, 3, seed + 109);
                float wave = 0.5f + 0.5f * (float) Math.sin(xf * 3.6f + yf * 2.2f + f * 4.4f);
                float sheen = (float) Math.pow(wave, 3.6);

                // Ultra-refined dark matte obsidian with liquid titanium silk fold highlights
                int r = Math.min(255, (int) (8 + 20 * wy + 72 * sheen));
                int g = Math.min(255, (int) (10 + 26 * f + 78 * sheen));
                int b = Math.min(255, (int) (18 + 44 * wx + 96 * sheen));
                px[row + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    private static void drawFractalMountain(Canvas c, int w, int h, float baseFrac, float ampFrac,
                                            float freq, int octaves, int seed,
                                            int topColor, int botColor, int rimColor) {
        Path path = new Path();
        Path crest = new Path();
        path.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 3) {
            float xf = x / (float) w;
            float r = Noise.ridge1D(xf * freq, octaves, seed);
            float macro = 0.72f + 0.28f * (float) Math.sin(xf * Math.PI * 1.35 + seed * 0.1);
            float y = h * (baseFrac - ampFrac * r * macro);
            if (y < minY) minY = y;
            if (x == 0) {
                path.lineTo(0, y);
                crest.moveTo(0, y);
            } else {
                path.lineTo(x, y);
                crest.lineTo(x, y);
            }
        }
        path.lineTo(w, h);
        path.close();

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY, 0, h,
                new int[]{topColor, botColor}, null, Shader.TileMode.CLAMP));
        c.drawPath(path, p);

        if ((rimColor >>> 24) > 0) {
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStyle(Paint.Style.STROKE);
            rp.setStrokeWidth(Math.max(1.5f, w * 0.0018f));
            rp.setColor(rimColor);
            c.drawPath(crest, rp);
        }
    }

    private static void drawHeroCenterPeaks(Canvas c, int w, int h, float baseFrac, float peakHeightFrac,
                                            int octaves, int seed, int topColor, int botColor, int rimColor) {
        Path path = new Path();
        Path crest = new Path();
        path.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 3) {
            float xf = x / (float) w;
            float bell1 = (float) Math.exp(-Math.pow((xf - 0.44f) / 0.18f, 2));
            float bell2 = (float) Math.exp(-Math.pow((xf - 0.63f) / 0.16f, 2)) * 0.88f;
            float flank = (float) Math.exp(-Math.pow((xf - 0.14f) / 0.14f, 2)) * 0.55f;
            float env = Math.min(1f, 0.25f + Math.max(Math.max(bell1, bell2), flank));
            float r = Noise.ridge1D(xf * 4.8f, octaves, seed);
            float y = h * (baseFrac - peakHeightFrac * (0.42f + 0.58f * r) * env);
            if (y < minY) minY = y;
            if (x == 0) {
                path.lineTo(0, y);
                crest.moveTo(0, y);
            } else {
                path.lineTo(x, y);
                crest.lineTo(x, y);
            }
        }
        path.lineTo(w, h);
        path.close();

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY, 0, h,
                new int[]{topColor, botColor}, null, Shader.TileMode.CLAMP));
        c.drawPath(path, p);

        Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
        rp.setStyle(Paint.Style.STROKE);
        rp.setStrokeWidth(Math.max(1.6f, w * 0.0018f));
        rp.setColor(rimColor);
        c.drawPath(crest, rp);
    }

    private static void drawRippledLake(Canvas c, int w, int h, float topFrac,
                                        int topColor, int botColor, int shimmerColor, int seed) {
        float y0 = h * topFrac;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, y0, 0, h,
                new int[]{topColor, botColor}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, y0, w, h, p);
        p.setShader(null);
        int s = seed | 1;
        int alphaBase = (shimmerColor >>> 24);
        int r = (shimmerColor >> 16) & 255;
        int g = (shimmerColor >> 8) & 255;
        int b = shimmerColor & 255;
        for (int i = 0; i < 42; i++) {
            s = nextRand(s);
            float t = i / 42f;
            float ry = y0 + t * (h - y0) * 0.85f;
            float spread = (0.14f + 0.24f * (1f - t)) * w;
            float offset = (((s & 0xFF) / 255f) - 0.5f) * w * 0.16f;
            float rw = spread * (0.28f + 0.72f * (((s >>> 8) & 0xFF) / 255f));
            int a = Math.max(8, (int) (alphaBase * (1f - t * 0.75f)));
            p.setColor(Color.argb(a, r, g, b));
            float thick = Math.max(1.2f, h * (0.0022f + 0.003f * t));
            c.drawRoundRect(w * 0.5f + offset - rw * 0.5f, ry,
                    w * 0.5f + offset + rw * 0.5f, ry + thick, thick, thick, p);
        }
    }

    private static void drawStarfield(Canvas c, int w, int h, int count, float maxYFrac, float alphaScale, int seed) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int s = seed | 1;
        for (int i = 0; i < count; i++) {
            s = nextRand(s);
            float x = ((s >>> 8) & 0xFFFF) / 65535f * w;
            s = nextRand(s);
            float y = ((s >>> 8) & 0xFFFF) / 65535f * (h * maxYFrac);
            s = nextRand(s);
            float rnd = ((s >>> 8) & 0xFF) / 255f;
            float size = 0.6f + rnd * rnd * 1.8f;
            int a = Math.min(255, (int) ((60 + ((s >>> 16) & 0xB8)) * alphaScale));
            int tint = (i % 7 == 0) ? Color.argb(a, 255, 232, 200)
                    : ((i % 5 == 0) ? Color.argb(a, 195, 222, 255) : Color.argb(a, 240, 246, 255));
            p.setColor(tint);
            c.drawCircle(x, y, size, p);
            if (rnd > 0.92f) {
                p.setColor(Color.argb(a / 4, 210, 235, 255));
                c.drawCircle(x, y, size * 3.2f, p);
            }
        }
    }

    private static void finishCinematicBg(Bitmap bmp, int seed) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x28000000, 0x06000000, 0x00000000, 0x22000000, 0x7A000000},
                new float[]{0f, 0.16f, 0.44f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.78f,
                new int[]{0x00000000, 0x00000000, 0x40000000}, new float[]{0f, 0.64f, 1f},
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
