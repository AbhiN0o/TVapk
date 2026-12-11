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
 * 8 Cinema-Grade Layered Depth Art Wallpapers painted with real 5-octave Fractal
 * Brownian Motion (fBm), ridged multifractal alpine terrain, atmospheric Rayleigh
 * haze, vertical-ray aurora curtains, rippled water reflections, and backlit
 * volumetric fBm cloud banks.
 *
 * Every layer is baked ONCE on a background thread (low-res noise smoothly upscaled
 * + crisp 1280x720 peaks, stars, and fine grain) so runtime frame cost is near zero.
 */
final class DepthScenes {

    static final String[] NAMES = {
            "Dolomites Mist (Live Sky)",
            "Velvet Cloud Sea",
            "Icelandic Aurora & Fjord",
            "Kyoto Fuji Twilight",
            "Sahara Golden Dusk",
            "Deep Space Nebula",
            "Pacific Moonlight",
            "Liquid Silk Studio"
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
                renderDolomitesLive(cb, cf, cc, w, h, cw, now, lat, lon, weatherCloudPct);
                break;
            case 1:
                renderVelvetCloudSea(cb, cf, cc, w, h, cw);
                break;
            case 2:
                renderIcelandicAurora(cb, cf, cc, w, h, cw);
                break;
            case 3:
                renderKyotoFuji(cb, cf, cc, w, h, cw);
                break;
            case 4:
                renderSaharaDusk(cb, cf, cc, w, h, cw);
                break;
            case 5:
                renderDeepSpaceNebula(cb, cf, cc, w, h, cw);
                break;
            case 6:
                renderPacificMoonlight(cb, cf, cc, w, h, cw);
                break;
            default:
                renderLiquidSilk(cb, cf, cc, w, h, cw);
                break;
        }

        finishCinematicBg(bg, 0x9E3779B1 ^ (id * 104729));
        return new Bundle(bg, fg, clouds);
    }

    /** Soft volumetric fBm atmospheric mist layer for real UHD / custom photos. */
    static Bitmap generatePhotoMist(int w, int h) {
        int cw = Math.round(w * 1.24f);
        return renderFbmCloudBand(cw, h, 0.25f, 0.50f,
                0xFFEAF2FF, 0xFF7B94BA, 0.42f, 4123);
    }

    // ================================================================== Scene 0: Dolomites Mist (Live Sky)
    private static void renderDolomitesLive(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw,
                                            Calendar now, double lat, double lon, int weatherCloudPct) {
        Daylight.SkyState s = Daylight.compute(now, lat, lon);
        Daylight.drawSky(cb, w, h, s);

        if (s.night > 0.12f) {
            drawStarfield(cb, w, h, 260, 0.52f, s.night, 7711);
        }

        // High wispy cirrus clouds in the upper sky (behind clock)
        int cirrusLit = Daylight.lerp(0xFFFFF4E8, 0xFF6B85B0, s.night);
        int cirrusDark = Daylight.lerp(0xFF8AA8CE, 0xFF1A2844, s.night);
        Bitmap highCirrus = renderFbmCloudBand(w, h, 0.04f, 0.34f, cirrusLit, cirrusDark, 0.36f, 107);
        cb.drawBitmap(highCirrus, 0, 0, null);
        highCirrus.recycle();

        // 3 receding atmospheric alpine ridges (aerial perspective haze gets stronger with distance)
        int r1Top = Daylight.lerp(0xFF5A7EA6, 0xFF162442, s.night);
        int r1Bot = Daylight.lerp(0xFF395880, 0xFF0B142A, s.night);
        drawFractalMountain(cb, w, h, 0.54f, 0.15f, 3.1f, 5, 1101, r1Top, r1Bot, 0x00000000, 0f);
        drawValleyMist(cb, w, h, 0.48f, 0.66f, Daylight.lerp(0x48DCEBFF, 0x26284070, s.night));

        int r2Top = Daylight.lerp(0xFF345278, 0xFF0E1A33, s.night);
        int r2Bot = Daylight.lerp(0xFF1B2F4D, 0xFF060C1A, s.night);
        drawFractalMountain(cb, w, h, 0.61f, 0.17f, 4.2f, 5, 1207, r2Top, r2Bot, 0x33FFFFFF, 0.15f);
        drawValleyMist(cb, w, h, 0.54f, 0.74f, Daylight.lerp(0x52E6F0FF, 0x2E1F335A, s.night));

        // Foreground hero Dolomite ridge (goes in Layer 2 OVER the lower clock!)
        if (cf != null) {
            int fgTop = Daylight.lerp(0xFF1D3252, 0xFF081022, s.night);
            int fgBot = Daylight.lerp(0xFF091120, 0xFF03050B, s.night);
            int rim = Daylight.lerp(0x99FFF2DF, 0x558EB8FF, s.night);
            drawHeroCenterPeaks(cf, w, h, 0.58f, 0.29f, 5, 1309, fgTop, fgBot, rim);
        }

        if (cc != null) {
            int cTop = Daylight.lerp(0xFFFFF8F0, 0xFF8AA8D8, s.night);
            int cBase = Daylight.lerp(0xFF7B9AC2, 0xFF1E3056, s.night);
            float density = weatherCloudPct >= 0 ? (0.50f + 0.36f * (weatherCloudPct / 100f)) : 0.72f;
            Bitmap cl = renderFbmCloudBand(cw, h, 0.27f, 0.52f, cTop, cBase, density, 1409);
            cc.drawBitmap(cl, 0, 0, null);
            cl.recycle();
        }
    }

    // ================================================================== Scene 1: Velvet Cloud Sea
    private static void renderVelvetCloudSea(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF070A22, 0xFF1A1C4E, 0xFF5C2F64, 0xFFBF646A, 0xFF1B122E},
                new float[]{0f, 0.28f, 0.56f, 0.76f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Warm sunset afterglow behind cloud sea
        p.setShader(new RadialGradient(w * 0.50f, h * 0.48f, w * 0.58f,
                new int[]{0x88FFB98A, 0x42D86A8C, 0x00000000}, new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStarfield(cb, w, h, 160, 0.34f, 0.9f, 2027);

        // Deep glowing lower sea of backlit cumulus clouds
        Bitmap backSea = renderFbmCloudBand(w, h, 0.42f, 0.98f, 0xFFFFCFB8, 0xFF281942, 0.92f, 2099);
        cb.drawBitmap(backSea, 0, 0, null);
        backSea.recycle();

        if (cf != null) {
            // Luminous midground velvet cloud ridge rising smoothly across the lower clock
            Bitmap midCloud = renderFbmCloudBand(w, h, 0.31f, 0.62f, 0xFFFFE5D4, 0xFF44275E, 0.80f, 2113);
            cf.drawBitmap(midCloud, 0, 0, null);
            midCloud.recycle();
        }
        if (cc != null) {
            // High silky drifting backlit cloud wisps veiling the translucent clock digits
            Bitmap wisps = renderFbmCloudBand(cw, h, 0.24f, 0.48f, 0xFFFFF2E8, 0xFF7B4E8A, 0.64f, 2207);
            cc.drawBitmap(wisps, 0, 0, null);
            wisps.recycle();
        }
    }

    // ================================================================== Scene 2: Icelandic Aurora & Fjord
    private static void renderIcelandicAurora(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF010610, 0xFF041422, 0xFF082534, 0xFF030B14},
                new float[]{0f, 0.36f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStarfield(cb, w, h, 300, 0.58f, 1f, 3109);

        // Volumetric vertical-ray fBm Aurora Curtains!
        Bitmap aurora = renderVolumetricAurora(w, h, 3203);
        cb.drawBitmap(aurora, 0, 0, null);
        aurora.recycle();

        // Distant jagged snowy fjord mountains (above waterline y=0.64)
        drawFractalMountain(cb, w, h, 0.62f, 0.19f, 4.6f, 5, 3301, 0xFF0F2D3C, 0xFF05131E, 0x4460FFD0, 0.25f);

        // Rippled fjord mirror lake below y=0.64 reflecting the aurora!
        drawRippledLake(cb, w, h, 0.64f, 0xFF062A34, 0xFF020B12, 0x6612F5B4, 3401);

        if (cf != null) {
            // Dramatic dark basalt fjord peaks framing and partially occluding the lower clock
            drawHeroCenterPeaks(cf, w, h, 0.64f, 0.30f, 5, 3511, 0xFF071B26, 0xFF02080E, 0x664FFFD0);
        }
        if (cc != null) {
            Bitmap mist = renderFbmCloudBand(cw, h, 0.28f, 0.50f, 0xFF9EFFDF, 0xFF0F3E4E, 0.44f, 3607);
            cc.drawBitmap(mist, 0, 0, null);
            mist.recycle();
        }
    }

    // ================================================================== Scene 3: Kyoto Fuji Twilight
    private static void renderKyotoFuji(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF0B102E, 0xFF282058, 0xFF8B3F6E, 0xFFE68A7C, 0xFF1A1026},
                new float[]{0f, 0.26f, 0.52f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStarfield(cb, w, h, 140, 0.35f, 0.8f, 4011);

        // Soft glowing twilight sun halo behind Fuji's flank
        p.setShader(new RadialGradient(w * 0.50f, h * 0.50f, w * 0.48f,
                new int[]{0x75FFCFB0, 0x35F27DA2, 0x00000000}, new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Distant misty mountain shoulders
        drawFractalMountain(cb, w, h, 0.62f, 0.10f, 3.0f, 4, 4111, 0xFF3D2856, 0xFF19112A, 0x00000000, 0f);
        // Lake Kawaguchiko dark reflection at bottom
        drawRippledLake(cb, w, h, 0.68f, 0xFF3E2244, 0xFF0E0919, 0x55FFB8A8, 4199);

        if (cf != null) {
            // Sculpted, snow-streaked Mt. Fuji rising majestically over the lower clock center!
            Path fuji = new Path();
            fuji.moveTo(0, h);
            fuji.lineTo(0, h * 0.68f);
            for (int x = 0; x <= w; x += 4) {
                float nx = (x / (float) w - 0.5f) * 2f; // -1..1
                float absX = Math.abs(nx);
                // Authentic concave exponential Fuji slope + flattened summit crater
                float profile = absX < 0.065f ? 1f : (float) Math.exp(-Math.pow((absX - 0.065f) * 2.55f, 1.38));
                float microRidge = (Noise.ridge1D(x * 0.015f, 4, 4211) - 0.5f) * 0.016f * (1f - profile * 0.6f);
                float y = h * (0.68f - 0.375f * profile + microRidge);
                fuji.lineTo(x, y);
            }
            fuji.lineTo(w, h);
            fuji.close();

            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, h * 0.30f, 0, h * 0.85f,
                    new int[]{0xFF3B2A5A, 0xFF1C1432, 0xFF0A0716}, null, Shader.TileMode.CLAMP));
            cf.drawPath(fuji, mp);

            // Realistic jagged snow-cap gullies on Fuji's upper cone
            Path snow = new Path();
            snow.moveTo(w * 0.467f, h * 0.305f);
            snow.lineTo(w * 0.533f, h * 0.305f);
            for (float frac = 0.533f; frac >= 0.467f; frac -= 0.004f) {
                float gully = Noise.ridge1D(frac * 55f, 3, 4333);
                float edge = Math.abs(frac - 0.5f) / 0.065f;
                float sy = h * (0.385f + 0.055f * gully + 0.03f * edge);
                snow.lineTo(w * (0.5f + (frac - 0.5f) * 2.5f), sy);
            }
            snow.close();
            mp.setShader(new LinearGradient(0, h * 0.30f, 0, h * 0.45f,
                    new int[]{0xEEFFF4FA, 0xAAF7C5DC, 0x22D696B8}, null, Shader.TileMode.CLAMP));
            cf.drawPath(snow, mp);
        }

        if (cc != null) {
            Bitmap mist = renderFbmCloudBand(cw, h, 0.29f, 0.52f, 0xFFFFDFEC, 0xFF6B3A66, 0.58f, 4441);
            cc.drawBitmap(mist, 0, 0, null);
            mist.recycle();
        }
    }

    // ================================================================== Scene 4: Sahara Golden Dusk
    private static void renderSaharaDusk(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF140D28, 0xFF49224C, 0xFFC75E42, 0xFFF5A962, 0xFF2B1218},
                new float[]{0f, 0.26f, 0.50f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Glowing hazy desert sun disc
        p.setShader(new RadialGradient(w * 0.50f, h * 0.46f, w * 0.40f,
                new int[]{0xDDFFF1BE, 0x66FF954E, 0x00FF5733}, new float[]{0f, 0.32f, 1f},
                Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);
        p.setShader(null);
        p.setColor(0xEEFFF5D1);
        cb.drawCircle(w * 0.50f, h * 0.44f, w * 0.048f, p);

        // Far sweeping desert dunes
        drawDuneLayer(cb, w, h, 0.56f, 0.08f, 0.15f, 0xFF8C3B48, 0xFF441B2B);
        drawDuneLayer(cb, w, h, 0.64f, 0.10f, 1.40f, 0xFF5E2236, 0xFF280E1B);

        if (cf != null) {
            // Sweeping sculpted S-curve hero dunes overlapping lower clock!
            drawDuneLayer(cf, w, h, 0.43f, 0.13f, 2.3f, 0xFF46192C, 0xFF15070E);
            drawDuneLayer(cf, w, h, 0.58f, 0.12f, 4.1f, 0xFF290E1B, 0xFF0C0409);
        }
        if (cc != null) {
            Bitmap dust = renderFbmCloudBand(cw, h, 0.27f, 0.49f, 0xFFFFD8A8, 0xFF8C3B48, 0.56f, 5129);
            cc.drawBitmap(dust, 0, 0, null);
            dust.recycle();
        }
    }

    // ================================================================== Scene 5: Deep Space Nebula
    private static void renderDeepSpaceNebula(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        cb.drawColor(0xFF02030A);

        // Real 5-octave fBm volumetric cosmic dust nebula (cobalt + magenta + warm gold core)
        Bitmap neb = renderCosmicNebula(w, h, 6007);
        cb.drawBitmap(neb, 0, 0, null);
        neb.recycle();

        drawStarfield(cb, w, h, 360, 0.72f, 1f, 6101);

        // Atmospheric Rayleigh-scattering curved planetary horizon
        float cx = w * 0.50f;
        float cy = h * 2.26f;
        float rOuter = h * 1.94f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(cx, cy, rOuter,
                new int[]{0xFF02040B, 0xFF040D22, 0xFF1668FF, 0xDD8CEEFF, 0x00000000},
                new float[]{0.86f, 0.92f, 0.955f, 0.976f, 1.0f}, Shader.TileMode.CLAMP));
        cb.drawCircle(cx, cy, rOuter, p);

        if (cf != null) {
            Paint planet = new Paint(Paint.ANTI_ALIAS_FLAG);
            planet.setShader(new RadialGradient(cx, cy, h * 1.87f,
                    new int[]{0xFF010308, 0xFF040C1E, 0xAA3294FF},
                    new float[]{0.86f, 0.975f, 1.0f}, Shader.TileMode.CLAMP));
            cf.drawCircle(cx, cy, h * 1.865f, planet);
        }
        if (cc != null) {
            Bitmap haze = renderFbmCloudBand(cw, h, 0.28f, 0.46f, 0xFFA2ECFF, 0xFF1F4B99, 0.40f, 6229);
            cc.drawBitmap(haze, 0, 0, null);
            haze.recycle();
        }
    }

    // ================================================================== Scene 6: Pacific Moonlight
    private static void renderPacificMoonlight(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF020A18, 0xFF07213E, 0xFF114668, 0xFF03101D},
                new float[]{0f, 0.38f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        drawStarfield(cb, w, h, 200, 0.50f, 0.85f, 7051);

        // Moon glow & crisp crescent/full moon disc
        p.setShader(new RadialGradient(w * 0.50f, h * 0.20f, w * 0.36f,
                new int[]{0x66D6F2FF, 0x2246B2E0, 0x00000000}, null, Shader.TileMode.CLAMP));
        cb.drawRect(0, 0, w, h, p);

        // Sparkling moonlit ocean water plane
        drawRippledLake(cb, w, h, 0.58f, 0xFF0E4566, 0xFF020B16, 0x88CCF6FF, 7187);

        if (cf != null) {
            // Dramatic coastal headlands rising on left & right into clock band
            drawCoastalHeadlands(cf, w, h, 7211);
        }
        if (cc != null) {
            Bitmap fog = renderFbmCloudBand(cw, h, 0.27f, 0.50f, 0xFFC8F3FF, 0xFF1B4F72, 0.60f, 7309);
            cc.drawBitmap(fog, 0, 0, null);
            fog.recycle();
        }
    }

    // ================================================================== Scene 7: Liquid Silk Studio
    private static void renderLiquidSilk(Canvas cb, Canvas cf, Canvas cc, int w, int h, int cw) {
        // Multi-frequency domain-warped fBm velvet silk gradient (Apple Sequoia / tvOS 26 studio style!)
        Bitmap silk = renderDomainWarpedSilk(w, h, 8011);
        cb.drawBitmap(silk, 0, 0, null);
        silk.recycle();

        if (cf != null) {
            // Sculpted translucent liquid-glass ribbon wave cutting gracefully across lower clock
            Path wave = new Path();
            wave.moveTo(0, h * 0.44f);
            wave.cubicTo(w * 0.24f, h * 0.28f, w * 0.58f, h * 0.50f, w, h * 0.34f);
            wave.lineTo(w, h);
            wave.lineTo(0, h);
            wave.close();

            Paint wp = new Paint(Paint.ANTI_ALIAS_FLAG);
            wp.setShader(new LinearGradient(0, h * 0.28f, 0, h,
                    new int[]{0x58FFFFFF, 0x286382FF, 0x880B1024},
                    new float[]{0f, 0.22f, 1f}, Shader.TileMode.CLAMP));
            cf.drawPath(wave, wp);

            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(2f, w * 0.0024f));
            rim.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{0x28FFFFFF, 0xCCFFFFFF, 0x4480D8FF}, null, Shader.TileMode.CLAMP));
            Path crest = new Path();
            crest.moveTo(0, h * 0.44f);
            crest.cubicTo(w * 0.24f, h * 0.28f, w * 0.58f, h * 0.50f, w, h * 0.34f);
            cf.drawPath(crest, rim);
        }
        if (cc != null) {
            Bitmap mist = renderFbmCloudBand(cw, h, 0.27f, 0.48f, 0xFFEAF2FF, 0xFF4C5CE6, 0.34f, 8221);
            cc.drawBitmap(mist, 0, 0, null);
            mist.recycle();
        }
    }

    // ================================================================== Cinema-Grade Procedural Renderers

    /**
     * Renders true 3D-lit volumetric billowing clouds using 4-octave fBm + directional
     * top-lighting (bright silver-lined crests, deeper atmospheric bases) with guaranteed
     * smooth fade to 0 alpha at ALL edges (zero horizontal seams!).
     */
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
            // Smooth vertical bell envelope that strictly hits 0 before band top/bottom
            float topEnv = Noise.smoothstep(topFrac - 0.05f, topFrac + 0.08f, yf);
            float botEnv = 1f - Noise.smoothstep(botFrac - 0.09f, botFrac + 0.07f, yf);
            float vEnv = topEnv * botEnv;
            if (vEnv <= 0.002f) continue;

            int row = y * nw;
            for (int x = 0; x < nw; x++) {
                float xf = x / (float) nw;
                // Horizontal edge feather so drifting clouds never clip
                float hEnv = Noise.smoothstep(0f, 0.07f, xf) * (1f - Noise.smoothstep(0.93f, 1f, xf));

                float nx = xf * 5.2f;
                float ny = yf * 7.5f;
                // Mild domain warp for organic billowing curls
                float wx = Noise.fbm(nx * 0.7f, ny * 0.7f, 2, seed + 17) * 0.85f;
                float n = Noise.fbm(nx + wx, ny, 4, seed);

                // Shape density curve
                float c = Noise.smoothstep(0.36f, 0.78f, n) * vEnv * hEnv;
                if (c <= 0.003f) continue;

                // Directional top-light shading: sample slightly higher to compute backlit crest!
                float nUp = Noise.fbm(nx + wx, ny - 0.24f, 3, seed);
                float light = Ui.clamp01(0.45f + (n - nUp) * 2.2f + (1f - (yf - topFrac) / Math.max(0.05f, botFrac - topFrac)) * 0.35f);

                int r = (int) (dr + (lr - dr) * light);
                int g = (int) (dg + (lg - dg) * light);
                int b = (int) (db + (lb - db) * light);
                int a = Math.min(238, (int) (c * density * 255f));
                px[row + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    /** True vertical-ray fBm Aurora Borealis curtains with green -> cyan -> violet altitude gradient. */
    private static Bitmap renderVolumetricAurora(int w, int h, int seed) {
        int nw = 320;
        int nh = 180;
        int[] px = new int[nw * nh];
        for (int x = 0; x < nw; x++) {
            float xf = x / (float) nw;
            float waveCenter1 = 0.24f + 0.09f * (float) Math.sin(xf * 5.2f + 0.6f)
                    + 0.05f * (Noise.value1D(xf * 7f, seed) - 0.5f);
            float waveCenter2 = 0.34f + 0.08f * (float) Math.cos(xf * 4.1f - 0.8f);
            // High-frequency vertical light-ray striations!
            float rays1 = Noise.fbm(xf * 26f, 1.3f, 3, seed + 41);
            float rays2 = Noise.fbm(xf * 18f, 4.7f, 3, seed + 97);

            for (int y = 0; y < (int) (nh * 0.64f); y++) {
                float yf = y / (float) nh;
                // Curtain 1 (sharp glowing bottom, tall fading upper rays)
                float d1 = waveCenter1 - yf;
                float band1 = d1 > 0f
                        ? (float) Math.exp(-d1 * 11.5f) * Noise.smoothstep(0f, 0.025f, d1)
                        : (float) Math.exp(d1 * 38f) * 0.6f;
                float v1 = band1 * (0.45f + 0.95f * rays1);

                // Curtain 2
                float d2 = waveCenter2 - yf;
                float band2 = d2 > 0f
                        ? (float) Math.exp(-d2 * 13f) * Noise.smoothstep(0f, 0.02f, d2)
                        : (float) Math.exp(d2 * 40f) * 0.5f;
                float v2 = band2 * (0.35f + 0.85f * rays2) * 0.72f;

                float intensity = Ui.clamp01(v1 + v2);
                if (intensity <= 0.01f) continue;

                // Altitude color shift: vivid emerald at curtain base -> turquoise -> violet top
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

    /** Real 5-octave fBm Deep Space Cosmic Nebula. */
    private static Bitmap renderCosmicNebula(int w, int h, int seed) {
        int nw = 320;
        int nh = 180;
        int[] px = new int[nw * nh];
        for (int y = 0; y < nh; y++) {
            float yf = y / (float) nh;
            int row = y * nw;
            for (int x = 0; x < nw; x++) {
                float xf = x / (float) nw;
                float qx = Noise.fbm(xf * 3.0f, yf * 3.0f, 3, seed);
                float qy = Noise.fbm(xf * 3.0f + 5.2f, yf * 3.0f + 1.3f, 3, seed + 31);
                float n1 = Noise.fbm(xf * 3.5f + qx * 1.4f, yf * 3.5f + qy * 1.4f, 4, seed + 73);
                float n2 = Noise.fbm(xf * 5.0f - qy * 1.1f, yf * 5.0f + qx * 1.1f, 3, seed + 139);

                float mask = Noise.smoothstep(0.32f, 0.80f, n1) * (1f - Noise.smoothstep(0.55f, 0.92f, yf));
                float core = Noise.smoothstep(0.48f, 0.85f, n2) * mask;

                int r = Math.min(255, (int) (14 + mask * 85 + core * 145));
                int g = Math.min(255, (int) (18 + mask * 68 + core * 62));
                int b = Math.min(255, (int) (42 + mask * 175 + core * 95));
                px[row + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    /** Apple macOS Sequoia / tvOS 26 style domain-warped velvety liquid silk backdrop. */
    private static Bitmap renderDomainWarpedSilk(int w, int h, int seed) {
        int nw = 320;
        int nh = 180;
        int[] px = new int[nw * nh];
        for (int y = 0; y < nh; y++) {
            float yf = y / (float) nh;
            int row = y * nw;
            for (int x = 0; x < nw; x++) {
                float xf = x / (float) nw;
                float wx = Noise.fbm(xf * 2.2f, yf * 2.2f, 3, seed);
                float wy = Noise.fbm(xf * 2.2f + 4.1f, yf * 2.2f + 2.7f, 3, seed + 53);
                float f = Noise.fbm(xf * 2.6f + wx * 1.3f, yf * 2.6f + wy * 1.3f, 3, seed + 109);

                // Smooth silk ribbon folds
                float wave = 0.5f + 0.5f * (float) Math.sin((xf * 3.8f + yf * 2.4f + f * 4.5f));
                float sheen = (float) Math.pow(wave, 3.0);

                // Deep sapphire -> indigo -> violet -> cyan silk palette
                int r = Math.min(255, (int) (12 + 48 * wy + 92 * sheen));
                int g = Math.min(255, (int) (18 + 75 * f + 72 * sheen * (1f - xf * 0.4f)));
                int b = Math.min(255, (int) (48 + 135 * (0.4f + 0.6f * wx) + 65 * sheen));
                px[row + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap small = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        small.setPixels(px, 0, nw, 0, 0, nw, nh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        small.recycle();
        return out;
    }

    /** 5-octave ridged multifractal natural mountain range (step=3px, razor-sharp silhouette). */
    private static void drawFractalMountain(Canvas c, int w, int h, float baseFrac, float ampFrac,
                                            float freq, int octaves, int seed,
                                            int topColor, int botColor, int rimColor, float snowBias) {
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

    /** Hero center-weighted fractal alpine spires designed to gracefully occlude the lower clock! */
    private static void drawHeroCenterPeaks(Canvas c, int w, int h, float baseFrac, float peakHeightFrac,
                                            int octaves, int seed, int topColor, int botColor, int rimColor) {
        Path path = new Path();
        Path crest = new Path();
        path.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 3) {
            float xf = x / (float) w;
            // Dramatic double-peak alpine composition framing the center clock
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

    private static void drawCoastalHeadlands(Canvas c, int w, int h, int seed) {
        Path path = new Path();
        path.moveTo(0, h);
        for (int x = 0; x <= w; x += 3) {
            float xf = x / (float) w;
            float leftCliff = (float) Math.exp(-Math.pow((xf - 0.12f) / 0.18f, 2));
            float rightCliff = (float) Math.exp(-Math.pow((xf - 0.88f) / 0.19f, 2));
            float env = Math.max(leftCliff, rightCliff);
            float r = Noise.ridge1D(xf * 6.0f, 4, seed);
            float y = h * (0.60f - 0.27f * env * (0.55f + 0.45f * r));
            path.lineTo(x, y);
        }
        path.lineTo(w, h);
        path.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, h * 0.32f, 0, h,
                new int[]{0xFF0A263C, 0xFF020C16}, null, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
    }

    private static void drawDuneLayer(Canvas c, int w, int h, float baseFrac, float ampFrac,
                                      float phase, int litColor, int darkColor) {
        Path pth = new Path();
        pth.moveTo(0, h);
        float minY = h;
        for (int x = 0; x <= w; x += 4) {
            float xf = x / (float) w;
            float y = h * (baseFrac
                    - ampFrac * (0.55f * (float) Math.sin(xf * 4.4f + phase)
                    + 0.32f * (float) Math.cos(xf * 8.2f - phase * 0.7f)));
            if (y < minY) minY = y;
            pth.lineTo(x, y);
        }
        pth.lineTo(w, h);
        pth.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, minY, w * 0.25f, h,
                new int[]{litColor, darkColor}, null, Shader.TileMode.CLAMP));
        c.drawPath(pth, p);
    }

    private static void drawValleyMist(Canvas c, int w, int h, float yTop, float yBot, int color) {
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, h * yTop, 0, h * yBot,
                new int[]{0x00000000, color, 0x00000000}, new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, h * yTop, w, h * yBot, p);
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
            // Subtle natural star temperatures (blue-white, pure white, warm pale gold)
            int tint = (i % 7 == 0) ? Color.argb(a, 255, 232, 200)
                    : ((i % 5 == 0) ? Color.argb(a, 195, 222, 255) : Color.argb(a, 240, 246, 255));
            p.setColor(tint);
            c.drawCircle(x, y, size, p);
            // Soft bloom halo on brightest 8% stars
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
        // Ultra-smooth multi-stop scrim with ZERO abrupt transitions
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x30000000, 0x0A000000, 0x00000000, 0x20000000, 0x76000000},
                new float[]{0f, 0.18f, 0.44f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.78f,
                new int[]{0x00000000, 0x00000000, 0x42000000}, new float[]{0f, 0.64f, 1f},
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
