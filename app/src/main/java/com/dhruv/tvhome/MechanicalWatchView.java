package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Haute Horlogerie 3D Openworked Flying Tourbillon Skeleton Watch Screensaver.
 *
 * Pre-bakes the intricate brushed case, Côtes de Genève skeleton mainplate, fluted crown,
 * applied luminous indices, and 6 machined gears ONCE into offscreen bitmaps so the live
 * 60fps animation only rotates textures + lightweight vector complications:
 *  - Live 60s Flying Tourbillon cage at 6 o'clock with 4Hz (28,800 vph) oscillating golden
 *    balance wheel, breathing cobalt-blue Breguet hairspring, and 8Hz stepped escape wheel!
 *  - Physically meshed interlocking gear train + 9 o'clock epicyclic planetary gear carousel!
 *  - Real astronomical Moonphase disc at 12 o'clock + beveled mechanical Date window at 3!
 *  - Diamond-cut two-tone 3D Dauphine hands casting real shadows onto the gears below +
 *    8Hz micro-stepped sweeping central chronometer hand!
 *  - Continuous subtle 3D gyroscopic perspective tilt + curved sapphire AR glare + OLED drift!
 */
final class MechanicalWatchView extends FrameLayout implements Choreographer.FrameCallback {

    static final String[] FINISH_NAMES = {
            "Obsidian & Rose Gold",
            "Titanium & Ice Blue",
            "Royal Emerald & Champagne"
    };

    private static final class Palette {
        final int bgOuter, bgGlow;
        final int caseHi, caseMid, caseDark;
        final int plateTop, plateBot, stripeColor;
        final int bridgeHi, bridgeDark;
        final int gearGoldHi, gearGoldDark;
        final int gearSteelHi, gearSteelDark;
        final int handLit, handShade, lumeColor;
        final int secondColor, hairspringColor, rubyColor;
        final int glareTint;

        Palette(int bgOuter, int bgGlow,
                int caseHi, int caseMid, int caseDark,
                int plateTop, int plateBot, int stripeColor,
                int bridgeHi, int bridgeDark,
                int gearGoldHi, int gearGoldDark,
                int gearSteelHi, int gearSteelDark,
                int handLit, int handShade, int lumeColor,
                int secondColor, int hairspringColor, int rubyColor,
                int glareTint) {
            this.bgOuter = bgOuter;
            this.bgGlow = bgGlow;
            this.caseHi = caseHi;
            this.caseMid = caseMid;
            this.caseDark = caseDark;
            this.plateTop = plateTop;
            this.plateBot = plateBot;
            this.stripeColor = stripeColor;
            this.bridgeHi = bridgeHi;
            this.bridgeDark = bridgeDark;
            this.gearGoldHi = gearGoldHi;
            this.gearGoldDark = gearGoldDark;
            this.gearSteelHi = gearSteelHi;
            this.gearSteelDark = gearSteelDark;
            this.handLit = handLit;
            this.handShade = handShade;
            this.lumeColor = lumeColor;
            this.secondColor = secondColor;
            this.hairspringColor = hairspringColor;
            this.rubyColor = rubyColor;
            this.glareTint = glareTint;
        }
    }

    private static final Palette[] PALETTES = {
            // 0: Obsidian & 18k Rose Gold
            new Palette(
                    0xFF040508, 0xFF1A1424,
                    0xFF4A4E5C, 0xFF22252E, 0xFF0E1016,
                    0xFF1A1D24, 0xFF0B0D12, 0x18FFFFFF,
                    0xFFF0C2A2, 0xFF9C6644,
                    0xFFF4C99E, 0xFF9E6B42,
                    0xFFD4DAE8, 0xFF6B7385,
                    0xFFFFDFC4, 0xFFB07856, 0xFFE8FFF8,
                    0xFFFF8C66, 0xFF3E92FF, 0xFFE0115F,
                    0x24A8C8FF
            ),
            // 1: Brushed Titanium & Ice Blue
            new Palette(
                    0xFF030710, 0xFF0E2038,
                    0xFFB8C4D4, 0xFF6A778A, 0xFF2B323D,
                    0xFF162030, 0xFF0A101A, 0x1A90C8FF,
                    0xFFD8E4F2, 0xFF6F8098,
                    0xFFE8D096, 0xFF8F7440,
                    0xFFE4ECF7, 0xFF7B889B,
                    0xFFF0F6FF, 0xFF8498B4, 0xFF78F2FF,
                    0xFF38B6FF, 0xFF4DB8FF, 0xFFD91E63,
                    0x2A78D6FF
            ),
            // 2: Royal Emerald & Champagne Gold
            new Palette(
                    0xFF030A08, 0xFF0B241C,
                    0xFFE8D19A, 0xFF9A7F46, 0xFF3A2E14,
                    0xFF0E261E, 0xFF06120E, 0x1A68E8B8,
                    0xFFF5DFA4, 0xFF9E8040,
                    0xFFFCE4A8, 0xFFA2823A,
                    0xFFD8E2DC, 0xFF6A7A72,
                    0xFFFFF0C4, 0xFFB09048, 0xFF8CFFC8,
                    0xFF4FFFB0, 0xFF40C4FF, 0xFFE6195C,
                    0x2492FFD0
            )
    };

    private final Palette pal;
    private final DialView dialView;
    private final AmbientInfoView infoView;

    private boolean running;
    private long startNanos;
    private float tiltXDeg;
    private float tiltYDeg;

    MechanicalWatchView(Context c, int finishIdx) {
        super(c);
        this.pal = PALETTES[Math.floorMod(finishIdx, PALETTES.length)];
        setBackgroundColor(pal.bgOuter);
        setClipChildren(false);

        infoView = new AmbientInfoView(c);
        addView(infoView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        dialView = new DialView(c);
        int dialBox = Ui.u(960);
        addView(dialView, new LayoutParams(dialBox, dialBox, Gravity.CENTER));
    }

    void start() {
        if (running) return;
        running = true;
        startNanos = System.nanoTime();
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        dialView.releaseBitmaps();
        super.onDetachedFromWindow();
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        double elapsedSec = (frameTimeNanos - startNanos) / 1_000_000_000.0;

        // Subtle, hypnotic 3D gyroscopic breathing tilt (looks like tilting a watch under gallery light!)
        tiltYDeg = (float) (Math.sin(elapsedSec * 0.24) * 7.5);
        tiltXDeg = (float) (Math.cos(elapsedSec * 0.19) * 5.0);
        dialView.setRotationY(tiltYDeg);
        dialView.setRotationX(tiltXDeg);

        // Burn-in safe slow figure-8 drift over several minutes
        float driftX = (float) (Math.sin(elapsedSec * 0.035) * Ui.uf(64f));
        float driftY = (float) (Math.sin(elapsedSec * 0.070) * Ui.uf(22f));
        dialView.setTranslationX(driftX);
        dialView.setTranslationY(driftY);

        dialView.tick(elapsedSec);
        infoView.maybeRefreshMinute();
        Choreographer.getInstance().postFrameCallback(this);
    }

    // ================================================================== Background Spotlight + Crisp Corner Time

    private final class AmbientInfoView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint calPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private long lastMin = -1;
        private String timeStr = "";
        private String dateStr = "";

        AmbientInfoView(Context c) {
            super(c);
            timePaint.setColor(0xD0FFFFFF);
            timePaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
            timePaint.setTextSize(Ui.uf(82f));

            datePaint.setColor(0x88FFFFFF);
            datePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            datePaint.setTextSize(Ui.uf(24f));

            calPaint.setColor(0x66D8DCE8);
            calPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            calPaint.setLetterSpacing(0.18f);
            calPaint.setTextSize(Ui.uf(17f));
            maybeRefreshMinute();
        }

        void maybeRefreshMinute() {
            long m = System.currentTimeMillis() / 60000L;
            if (m == lastMin) return;
            lastMin = m;
            Date now = new Date();
            boolean h24 = DateFormat.is24HourFormat(getContext());
            timeStr = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm a", Locale.getDefault()).format(now);
            dateStr = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now).toUpperCase(Locale.getDefault());
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            bgPaint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, Math.max(w, h) * 0.56f,
                    new int[]{pal.bgGlow, pal.bgOuter, 0xFF000000},
                    new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            canvas.drawRect(0, 0, w, h, bgPaint);

            // Subtle luxury horology readout at bottom-left
            float padX = Ui.uf(72f);
            float baseY = h - Ui.uf(66f);
            canvas.drawText(timeStr, padX, baseY - Ui.uf(36f), timePaint);
            canvas.drawText(dateStr, padX + Ui.uf(4f), baseY, datePaint);

            // Caliber signature at bottom-right
            String cal = "CAL. DHR-28800  \u00B7  FLYING TOURBILLON";
            float cw = calPaint.measureText(cal);
            canvas.drawText(cal, w - padX - cw, baseY, calPaint);
        }
    }

    // ================================================================== The 3D Mechanical Watch Movement

    private final class DialView extends View {

        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path workPath = new Path();
        private final RectF workRect = new RectF();

        private int size;
        private float cx, cy, R;

        private Bitmap caseAndMainplateBmp;
        private Bitmap bezelOverlayBmp;
        private Bitmap gearMainspringBmp;
        private Bitmap gearCenterBmp;
        private Bitmap gearThirdBmp;
        private Bitmap gearFourthBmp;
        private Bitmap gearPlanetBmp;
        private Bitmap gearEscapeBmp;
        private Bitmap moonDiscBmp;

        private double animSec;
        private final Calendar cal = Calendar.getInstance();

        DialView(Context c) {
            super(c);
            setCameraDistance(Ui.uf(4800f));
            stroke.setStyle(Paint.Style.STROKE);
            shadowPaint.setColor(0x88000000);
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        void tick(double elapsedSec) {
            this.animSec = elapsedSec;
            invalidate();
        }

        void releaseBitmaps() {
            Bitmap[] all = {caseAndMainplateBmp, bezelOverlayBmp, gearMainspringBmp, gearCenterBmp,
                    gearThirdBmp, gearFourthBmp, gearPlanetBmp, gearEscapeBmp, moonDiscBmp};
            for (Bitmap b : all) {
                if (b != null) b.recycle();
            }
            caseAndMainplateBmp = null;
            bezelOverlayBmp = null;
            gearMainspringBmp = null;
            gearCenterBmp = null;
            gearThirdBmp = null;
            gearFourthBmp = null;
            gearPlanetBmp = null;
            gearEscapeBmp = null;
            moonDiscBmp = null;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            int s = Math.min(w, h);
            if (s <= 0 || s == size) return;
            size = s;
            cx = w * 0.5f;
            cy = h * 0.5f;
            R = s * 0.415f;
            bakeStaticLayers();
        }

        private void bakeStaticLayers() {
            releaseBitmaps();
            if (size <= 0) return;

            caseAndMainplateBmp = buildCaseAndMainplate(size, R);
            bezelOverlayBmp = buildBezelAndIndices(size, R);

            // Machine crisp interlocking gears ONCE!
            gearMainspringBmp = buildMainspringBarrel(Math.round(R * 0.46f));
            gearCenterBmp = buildGear(Math.round(R * 0.52f), 40, 5, pal.gearGoldHi, pal.gearGoldDark, pal.rubyColor);
            gearThirdBmp = buildGear(Math.round(R * 0.30f), 24, 4, pal.gearSteelHi, pal.gearSteelDark, pal.rubyColor);
            gearFourthBmp = buildGear(Math.round(R * 0.23f), 18, 4, pal.gearGoldHi, pal.gearGoldDark, pal.rubyColor);
            gearPlanetBmp = buildGear(Math.round(R * 0.14f), 12, 3, pal.gearGoldHi, pal.gearGoldDark, pal.rubyColor);
            gearEscapeBmp = buildEscapeWheel(Math.round(R * 0.165f), 15, pal.gearGoldHi, pal.gearGoldDark);
            moonDiscBmp = buildMoonphaseDisc(Math.round(R * 0.34f));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (caseAndMainplateBmp == null) return;

            long nowMs = System.currentTimeMillis();
            cal.setTimeInMillis(nowMs);
            int hour = cal.get(Calendar.HOUR);
            int minute = cal.get(Calendar.MINUTE);
            int sec = cal.get(Calendar.SECOND);
            int ms = cal.get(Calendar.MILLISECOND);
            int dayOfMonth = cal.get(Calendar.DAY_OF_MONTH);

            double exactSec = sec + ms / 1000.0;
            // Authentic 4Hz (8 beats/sec = 28,800 vph!) mechanical beat impulse curve!
            double totalBeats = (nowMs % 60000L) * 0.008; // 8 beats per second
            double beatFloor = Math.floor(totalBeats);
            double beatFrac = totalBeats - beatFloor;
            // Crisp mechanical impulse over first 38% of each 1/8th-second beat, then micro-lock!
            double steppedBeat = beatFloor + Noise.smoothstep(0f, 0.38f, (float) beatFrac);
            double mechSecDeg = (steppedBeat / 480.0) * 360.0; // 480 beats = 60s = 360°

            double continuousSecDeg = exactSec * 6.0;
            double minuteDeg = (minute + exactSec / 60.0) * 6.0;
            double hourDeg = (hour + minute / 60.0 + exactSec / 3600.0) * 30.0;

            float ox = cx - size * 0.5f;
            float oy = cy - size * 0.5f;

            // ---- LAYER 1: Sculpted Case, Lugs, Fluted Crown & Côtes de Genève Mainplate ----
            canvas.drawBitmap(caseAndMainplateBmp, ox, oy, bmpPaint);

            // ---- LAYER 2: Real Astronomical Moonphase Complication at 12 o'clock ----
            drawMoonphase(canvas, cx, cy - R * 0.29f, nowMs);

            // ---- LAYER 3: Meshed Interlocking 3D Gear Train ----
            // 3a. Mainspring barrel at 10:30 (slow majestic wind)
            drawRotatedBmp(canvas, gearMainspringBmp, cx - R * 0.30f, cy - R * 0.25f, (float) (animSec * 4.5));

            // 3b. Center great wheel
            float centerAngle = (float) (animSec * 9.0);
            drawRotatedBmp(canvas, gearCenterBmp, cx, cy, centerAngle);

            // 3c. Third wheel at 2 o'clock (exact opposite meshed ratio 40/24 = -1.667x!)
            float thirdAngle = -centerAngle * (40f / 24f) + 7.5f;
            drawRotatedBmp(canvas, gearThirdBmp, cx + R * 0.33f, cy - R * 0.19f, thirdAngle);

            // 3d. Fourth wheel at 4 o'clock (meshed to third wheel: +24/18 = +1.333x!)
            float fourthAngle = -thirdAngle * (24f / 18f) + 10f;
            drawRotatedBmp(canvas, gearFourthBmp, cx + R * 0.32f, cy + R * 0.08f, fourthAngle);

            // 3e. Hypnotic Epicyclic Planetary Gear Carousel at 9 o'clock!
            drawPlanetaryCluster(canvas, cx - R * 0.35f, cy + R * 0.04f, R * 0.17f, (float) animSec);

            // ---- LAYER 4: Mechanical Date Aperture at 3 o'clock ----
            drawDateAperture(canvas, cx + R * 0.45f, cy, dayOfMonth);

            // ---- LAYER 5: CROWN JEWEL — Live 60-Second Flying Tourbillon at 6 o'clock! ----
            drawFlyingTourbillon(canvas, cx, cy + R * 0.34f, R * 0.235f,
                    (float) continuousSecDeg, totalBeats, steppedBeat);

            // ---- LAYER 6: Brushed Bezel, 8 Hex Screws, Chapter Ring & Luminous Indices ----
            canvas.drawBitmap(bezelOverlayBmp, ox, oy, bmpPaint);

            // ---- LAYER 7: 3D Faceted Dauphine Hands + Cast Shadows + 8Hz Chronometer Hand ----
            drawDauphineHand(canvas, hourDeg, R * 0.50f, R * 0.046f, R * 0.09f);
            drawDauphineHand(canvas, minuteDeg, R * 0.72f, R * 0.036f, R * 0.11f);
            drawChronometerSecondHand(canvas, mechSecDeg, R * 0.80f, R * 0.21f);

            // Central capped jewel pinion
            p.setShader(new RadialGradient(cx - R * 0.01f, cy - R * 0.01f, R * 0.045f,
                    new int[]{0xFFFFFFFF, pal.handLit, pal.caseDark}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, R * 0.036f, p);
            p.setShader(null);
            p.setColor(pal.rubyColor);
            canvas.drawCircle(cx, cy, R * 0.013f, p);

            // ---- LAYER 8: Dynamic Anti-Reflective Curved Sapphire Crystal Glare ----
            drawSapphireGlare(canvas);
        }

        private void drawRotatedBmp(Canvas canvas, Bitmap bmp, float x, float y, float deg) {
            if (bmp == null) return;
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(deg);
            canvas.drawBitmap(bmp, -bmp.getWidth() * 0.5f, -bmp.getHeight() * 0.5f, bmpPaint);
            canvas.restore();
        }

        /** Epicyclic 3-planet gear carousel rotating smoothly inside a skeletonized ring at 9 o'clock. */
        private void drawPlanetaryCluster(Canvas canvas, float px, float py, float pr, float tSec) {
            // Outer recessed golden ring
            p.setShader(null);
            p.setColor(0xAA05070B);
            canvas.drawCircle(px, py, pr * 1.06f, p);
            stroke.setColor(pal.bridgeDark);
            stroke.setStrokeWidth(R * 0.012f);
            canvas.drawCircle(px, py, pr * 1.02f, stroke);

            // Carrier orbits at 18 deg/sec; each planet spins at -54 deg/sec!
            float carrierDeg = tSec * 18f;
            float planetSpin = -tSec * 54f;
            float orbitR = pr * 0.54f;

            // Triangular carrier bridge
            canvas.save();
            canvas.translate(px, py);
            canvas.rotate(carrierDeg);
            for (int i = 0; i < 3; i++) {
                double ang = Math.toRadians(i * 120.0);
                float gx = (float) (Math.cos(ang) * orbitR);
                float gy = (float) (Math.sin(ang) * orbitR);
                drawRotatedBmp(canvas, gearPlanetBmp, gx, gy, planetSpin);
            }
            // Sleek 3-arm carrier skeleton bridge on top
            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.013f);
            for (int i = 0; i < 3; i++) {
                double ang = Math.toRadians(i * 120.0);
                canvas.drawLine(0, 0, (float) (Math.cos(ang) * orbitR), (float) (Math.sin(ang) * orbitR), stroke);
            }
            p.setColor(pal.rubyColor);
            canvas.drawCircle(0, 0, R * 0.018f, p);
            canvas.restore();
        }

        /** Astronomical Moonphase subdial at 12 o'clock using real lunar synodic calculation. */
        private void drawMoonphase(Canvas canvas, float mx, float my, long nowMs) {
            if (moonDiscBmp == null) return;
            float rad = R * 0.155f;
            // Reference New Moon: Jan 6, 2000 18:14 UTC = 947182440000 ms
            double daysSince = (nowMs - 947182440000.0) / 86400000.0;
            double phase = (daysSince % 29.53058867) / 29.53058867; // 0=new, 0.5=full
            if (phase < 0) phase += 1.0;
            float discDeg = (float) (phase * 180.0); // 2 moons on 360° disc -> 180° per cycle!

            canvas.save();
            // Clip to classic upper-hemisphere moonphase aperture
            workPath.reset();
            workPath.addCircle(mx, my, rad, Path.Direction.CW);
            canvas.clipPath(workPath);

            // Draw rotating starry moon disc centered slightly lower so moon arches through top window
            drawRotatedBmp(canvas, moonDiscBmp, mx, my + rad * 0.45f, discDeg - 90f);

            // Classic twin-cloud lower horological mask covering bottom half
            p.setShader(null);
            p.setColor(pal.plateTop);
            canvas.drawCircle(mx - rad * 0.48f, my + rad * 0.62f, rad * 0.56f, p);
            canvas.drawCircle(mx + rad * 0.48f, my + rad * 0.62f, rad * 0.56f, p);
            canvas.drawRect(mx - rad, my + rad * 0.55f, mx + rad, my + rad * 1.1f, p);
            canvas.restore();

            // Chamfered golden bezel frame around moonphase aperture
            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.010f);
            canvas.drawCircle(mx, my, rad, stroke);
        }

        /** Mechanical beveled date aperture at 3 o'clock showing yesterday / TODAY / tomorrow. */
        private void drawDateAperture(Canvas canvas, float dx, float dy, int day) {
            float bw = R * 0.145f;
            float bh = R * 0.115f;
            workRect.set(dx - bw * 0.5f, dy - bh * 0.5f, dx + bw * 0.5f, dy + bh * 0.5f);

            p.setShader(null);
            p.setColor(0xEE080B10);
            canvas.drawRoundRect(workRect, R * 0.022f, R * 0.022f, p);

            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.009f);
            canvas.drawRoundRect(workRect, R * 0.022f, R * 0.022f, stroke);

            textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            textPaint.setTextSize(R * 0.072f);
            textPaint.setColor(0xFFFFFFFF);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float ty = dy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(String.valueOf(day), dx, ty, textPaint);
        }

        /**
         * Live 60-Second Flying Tourbillon at 6 o'clock:
         *  - Recessed well + 60-second sub-scale
         *  - Stepped 8Hz 15-tooth escape wheel + rocking crimson ruby pallet fork
         *  - 4Hz (28,800 vph) oscillating golden balance wheel with 8 micro inertia screws
         *  - Breathing cobalt-blue Breguet spiral hairspring expanding & contracting in sync!
         *  - 3-arm skeleton flying tourbillon carriage rotating 360° every 60 seconds!
         */
        private void drawFlyingTourbillon(Canvas canvas, float tx, float ty, float tr,
                                          float cageDeg, double totalBeats, double steppedBeat) {
            // 1. Deep recessed circular well with radial depth shadow
            p.setShader(new RadialGradient(tx, ty, tr * 1.08f,
                    new int[]{0xFF04060A, 0xFF090D16, 0xFF151C28},
                    new float[]{0f, 0.78f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(tx, ty, tr * 1.05f, p);
            p.setShader(null);

            // 60 tiny second-ticks around the tourbillon ring
            stroke.setStrokeWidth(R * 0.004f);
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0 - 90.0);
                boolean major = (i % 5 == 0);
                float rIn = tr * (major ? 0.90f : 0.94f);
                float rOut = tr * 1.01f;
                stroke.setColor(major ? pal.bridgeHi : 0x66FFFFFF);
                canvas.drawLine(
                        tx + (float) Math.cos(a) * rIn, ty + (float) Math.sin(a) * rIn,
                        tx + (float) Math.cos(a) * rOut, ty + (float) Math.sin(a) * rOut, stroke);
            }

            // 2. Stepped 8Hz Escape Wheel (offset inside the tourbillon well)
            float escDeg = (float) (steppedBeat * (360.0 / 15.0) * 0.5);
            drawRotatedBmp(canvas, gearEscapeBmp, tx + tr * 0.30f, ty - tr * 0.22f, escDeg);

            // Rocking crimson ruby pallet fork snapping back & forth with each beat!
            float forkRock = (float) (Math.sin(totalBeats * Math.PI) * 14.0);
            canvas.save();
            canvas.translate(tx + tr * 0.14f, ty - tr * 0.08f);
            canvas.rotate(forkRock);
            stroke.setColor(pal.gearSteelHi);
            stroke.setStrokeWidth(R * 0.008f);
            canvas.drawLine(-tr * 0.14f, tr * 0.05f, tr * 0.14f, -tr * 0.07f, stroke);
            p.setColor(pal.rubyColor);
            canvas.drawCircle(tr * 0.14f, -tr * 0.07f, R * 0.011f, p);
            canvas.restore();

            // 3. Entire Flying Tourbillon Assembly rotates 360° every 60 seconds!
            canvas.save();
            canvas.translate(tx, ty);
            canvas.rotate(cageDeg);

            // 3a. 4Hz Oscillating Golden Balance Wheel (oscillates ±135° at 4 cycles/sec!)
            double oscPhase = Math.sin(totalBeats * Math.PI); // 4Hz full sine cycle = 8 beats/sec
            float balDeg = (float) (oscPhase * 135.0);
            float balR = tr * 0.72f;

            canvas.save();
            canvas.rotate(balDeg);
            // Balance rim
            stroke.setColor(pal.gearGoldHi);
            stroke.setStrokeWidth(R * 0.016f);
            canvas.drawCircle(0, 0, balR, stroke);
            // Balance crossbar
            stroke.setStrokeWidth(R * 0.011f);
            canvas.drawLine(-balR, 0, balR, 0, stroke);
            // 8 golden micro-timing weights around balance wheel rim
            p.setColor(pal.bridgeHi);
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(i * 45.0);
                canvas.drawCircle((float) Math.cos(a) * (balR + R * 0.011f),
                        (float) Math.sin(a) * (balR + R * 0.011f), R * 0.009f, p);
            }
            canvas.restore();

            // 3b. Breathing Cobalt-Blue Breguet Hairspring Coil!
            float breath = 1f + (float) (oscPhase * 0.14);
            workPath.reset();
            int steps = 42;
            for (int i = 0; i <= steps; i++) {
                float frac = i / (float) steps;
                double ang = frac * Math.PI * 6.5; // 3.25 spiral turns
                float rr = (tr * 0.09f + frac * tr * 0.34f) * breath;
                float sx = (float) (Math.cos(ang) * rr);
                float sy = (float) (Math.sin(ang) * rr);
                if (i == 0) workPath.moveTo(sx, sy);
                else workPath.lineTo(sx, sy);
            }
            stroke.setColor(pal.hairspringColor);
            stroke.setStrokeWidth(R * 0.0065f);
            canvas.drawPath(workPath, stroke);

            // 3c. Upper 3-Arm Sculpted Skeleton Tourbillon Carriage (with blued seconds pointer!)
            stroke.setColor(pal.gearSteelHi);
            stroke.setStrokeWidth(R * 0.014f);
            canvas.drawCircle(0, 0, tr * 0.84f, stroke);
            for (int i = 0; i < 3; i++) {
                double a = Math.toRadians(i * 120.0 - 90.0);
                float ex = (float) Math.cos(a) * tr * 0.84f;
                float ey = (float) Math.sin(a) * tr * 0.84f;
                stroke.setColor(i == 0 ? pal.secondColor : pal.bridgeHi);
                stroke.setStrokeWidth(R * 0.014f);
                canvas.drawLine(0, 0, ex, ey, stroke);
                if (i == 0) {
                    // Pointer arrow tip on arm 0 acts as live tourbillon seconds needle!
                    p.setColor(pal.secondColor);
                    canvas.drawCircle((float) Math.cos(a) * tr * 0.93f,
                            (float) Math.sin(a) * tr * 0.93f, R * 0.014f, p);
                }
            }

            // Center Tourbillon Cap Jewel (gold chaton + glowing crimson ruby)
            p.setColor(pal.gearGoldHi);
            canvas.drawCircle(0, 0, R * 0.030f, p);
            p.setColor(pal.rubyColor);
            canvas.drawCircle(0, 0, R * 0.017f, p);
            p.setColor(0x99FFFFFF);
            canvas.drawCircle(-R * 0.005f, -R * 0.005f, R * 0.005f, p);
            canvas.restore();

            // Outer gilded Tourbillon frame bezel + horizontal arched tourbillon bridge screws
            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.014f);
            canvas.drawCircle(tx, ty, tr * 1.04f, stroke);
        }

        /** Diamond-cut 3D two-tone skeleton Dauphine hand with real cast drop shadow & Super-LumiNova! */
        private void drawDauphineHand(Canvas canvas, double deg, float len, float halfW, float tail) {
            // Soft cast drop-shadow onto the movement gears below
            canvas.save();
            canvas.translate(cx + R * 0.016f, cy + R * 0.022f);
            canvas.rotate((float) deg);
            workPath.reset();
            workPath.moveTo(0, -len);
            workPath.lineTo(halfW, 0);
            workPath.lineTo(0, tail);
            workPath.lineTo(-halfW, 0);
            workPath.close();
            canvas.drawPath(workPath, shadowPaint);
            canvas.restore();

            // Actual 3D faceted hand
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate((float) deg);

            // Left lit facet
            workPath.reset();
            workPath.moveTo(0, -len);
            workPath.lineTo(0, tail);
            workPath.lineTo(-halfW, 0);
            workPath.close();
            p.setShader(null);
            p.setColor(pal.handLit);
            canvas.drawPath(workPath, p);

            // Right shaded facet (creates crisp 3D pyramidal crease down the center!)
            workPath.reset();
            workPath.moveTo(0, -len);
            workPath.lineTo(halfW, 0);
            workPath.lineTo(0, tail);
            workPath.close();
            p.setColor(pal.handShade);
            canvas.drawPath(workPath, p);

            // Luminous Super-LumiNova inlay strip along the upper blade
            p.setColor(pal.lumeColor);
            workRect.set(-halfW * 0.24f, -len * 0.84f, halfW * 0.24f, -len * 0.22f);
            canvas.drawRoundRect(workRect, halfW * 0.2f, halfW * 0.2f, p);
            canvas.restore();
        }

        /** High-beat 8Hz sweeping central chronometer seconds needle with openworked counterweight. */
        private void drawChronometerSecondHand(Canvas canvas, double deg, float len, float tail) {
            canvas.save();
            canvas.translate(cx + R * 0.012f, cy + R * 0.016f);
            canvas.rotate((float) deg);
            stroke.setColor(0x66000000);
            stroke.setStrokeWidth(R * 0.008f);
            canvas.drawLine(0, tail, 0, -len, stroke);
            canvas.restore();

            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate((float) deg);
            stroke.setColor(pal.secondColor);
            stroke.setStrokeWidth(R * 0.0075f);
            canvas.drawLine(0, tail * 0.72f, 0, -len, stroke);

            // Openworked circular counterweight ring
            stroke.setStrokeWidth(R * 0.009f);
            canvas.drawCircle(0, tail * 0.88f, R * 0.026f, stroke);

            // Glowing luminous tip
            p.setShader(null);
            p.setColor(pal.lumeColor);
            canvas.drawCircle(0, -len * 0.84f, R * 0.013f, p);
            canvas.restore();
        }

        /** Curved anti-reflective sapphire crystal highlight shifting dynamically with 3D tilt! */
        private void drawSapphireGlare(Canvas canvas) {
            float shiftX = -tiltYDeg * R * 0.022f;
            float shiftY = tiltXDeg * R * 0.022f;

            canvas.save();
            workPath.reset();
            workPath.addCircle(cx, cy, R * 0.94f, Path.Direction.CW);
            canvas.clipPath(workPath);

            p.setShader(new LinearGradient(
                    cx - R + shiftX, cy - R + shiftY,
                    cx + R * 0.45f + shiftX, cy + R * 0.45f + shiftY,
                    new int[]{0x00FFFFFF, pal.glareTint, 0x1AFFFFFF, 0x00FFFFFF},
                    new float[]{0.08f, 0.30f, 0.44f, 0.62f},
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, R * 0.94f, p);
            p.setShader(null);
            canvas.restore();
        }

        // ================================================================== Static Horological Layer Bakers

        private Bitmap buildCaseAndMainplate(int s, float rad) {
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float mid = s * 0.5f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            // 1. Deep ambient drop shadow behind the watch case
            mp.setShader(new RadialGradient(mid, mid + rad * 0.04f, rad * 1.24f,
                    new int[]{0xCC000000, 0x66000000, 0x00000000},
                    new float[]{0.76f, 0.90f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(mid, mid + rad * 0.04f, rad * 1.24f, mp);
            mp.setShader(null);

            // 2. Sculpted 3D Lugs (top & bottom pairs)
            mp.setShader(new LinearGradient(mid - rad * 0.6f, mid - rad * 1.18f, mid + rad * 0.6f, mid + rad * 1.18f,
                    new int[]{pal.caseHi, pal.caseMid, pal.caseDark}, null, Shader.TileMode.CLAMP));
            float lugW = rad * 0.16f;
            float lugSpread = rad * 0.44f;
            float lugTop = rad * 1.15f;
            drawLug(c, mp, mid - lugSpread, mid, -lugTop, lugW, rad * 0.85f);
            drawLug(c, mp, mid + lugSpread, mid, -lugTop, lugW, rad * 0.85f);
            drawLug(c, mp, mid - lugSpread, mid, lugTop, lugW, rad * 0.85f);
            drawLug(c, mp, mid + lugSpread, mid, lugTop, lugW, rad * 0.85f);

            // 3. Fluted Winding Crown at 3 o'clock + Chronograph Pushers at 2 & 4 o'clock
            RectF crown = new RectF(mid + rad * 1.06f, mid - rad * 0.125f, mid + rad * 1.19f, mid + rad * 0.125f);
            mp.setShader(new LinearGradient(0, crown.top, 0, crown.bottom,
                    new int[]{pal.caseDark, pal.caseHi, pal.caseMid, pal.caseDark}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(crown, rad * 0.03f, rad * 0.03f, mp);
            // Knurled ridges on crown
            sp.setColor(0x66000000);
            sp.setStrokeWidth(rad * 0.010f);
            for (int i = -3; i <= 3; i++) {
                float ry = mid + i * rad * 0.032f;
                c.drawLine(crown.left + rad * 0.02f, ry, crown.right - rad * 0.015f, ry, sp);
            }
            // Chronograph pushers at +/- 28 degrees
            for (int sign : new int[]{-1, 1}) {
                c.save();
                c.translate(mid, mid);
                c.rotate(sign * 29f);
                RectF push = new RectF(rad * 1.04f, -rad * 0.065f, rad * 1.15f, rad * 0.065f);
                c.drawRoundRect(push, rad * 0.02f, rad * 0.02f, mp);
                c.restore();
            }

            // 4. Outer metallic case body
            mp.setShader(new SweepGradient(mid, mid,
                    new int[]{pal.caseDark, pal.caseHi, pal.caseMid, pal.caseDark, pal.caseHi, pal.caseDark},
                    null));
            c.drawCircle(mid, mid, rad * 1.11f, mp);

            // 5. Recessed skeleton dial cavity
            mp.setShader(new RadialGradient(mid, mid, rad * 0.94f,
                    new int[]{pal.plateTop, pal.plateBot, 0xFF04060A},
                    new float[]{0f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(mid, mid, rad * 0.94f, mp);
            mp.setShader(null);

            // 6. Authentic Côtes de Genève (Geneva Stripes) across the openworked mainplate!
            c.save();
            Path clip = new Path();
            clip.addCircle(mid, mid, rad * 0.92f, Path.Direction.CW);
            c.clipPath(clip);
            int stripes = 14;
            float sw = (rad * 2f) / stripes;
            for (int i = 0; i < stripes; i++) {
                float x0 = mid - rad + i * sw;
                mp.setShader(new LinearGradient(x0, 0, x0 + sw, 0,
                        new int[]{0x00000000, pal.stripeColor, 0x00000000}, null, Shader.TileMode.CLAMP));
                c.drawRect(x0, mid - rad, x0 + sw, mid + rad, mp);
            }
            mp.setShader(null);

            // 7. Architectural Skeletonized Bridges (arched sculpted metallic struts)
            sp.setShader(new LinearGradient(mid - rad, mid - rad, mid + rad, mid + rad,
                    new int[]{pal.bridgeHi, pal.bridgeDark}, null, Shader.TileMode.CLAMP));
            sp.setStrokeWidth(rad * 0.038f);
            // Upper V-bridge framing moonphase & mainspring
            c.drawLine(mid - rad * 0.72f, mid - rad * 0.35f, mid, mid, sp);
            c.drawLine(mid + rad * 0.72f, mid - rad * 0.35f, mid, mid, sp);
            // Lower sculpted arch framing the 6 o'clock tourbillon
            sp.setStrokeWidth(rad * 0.028f);
            c.drawLine(mid - rad * 0.65f, mid + rad * 0.32f, mid - rad * 0.25f, mid + rad * 0.34f, sp);
            c.drawLine(mid + rad * 0.65f, mid + rad * 0.32f, mid + rad * 0.25f, mid + rad * 0.34f, sp);

            // Tiny blued/gold bridge fixing screws
            sp.setShader(null);
            float[][] screws = {
                    {-0.62f, -0.30f}, {0.62f, -0.30f}, {-0.58f, 0.32f}, {0.58f, 0.32f}
            };
            for (float[] sc : screws) {
                float sx = mid + sc[0] * rad;
                float sy = mid + sc[1] * rad;
                mp.setColor(pal.hairspringColor);
                c.drawCircle(sx, sy, rad * 0.017f, mp);
                sp.setColor(0xAA000000);
                sp.setStrokeWidth(rad * 0.005f);
                c.drawLine(sx - rad * 0.012f, sy - rad * 0.005f, sx + rad * 0.012f, sy + rad * 0.005f, sp);
            }
            c.restore();

            return bmp;
        }

        private void drawLug(Canvas c, Paint p, float x, float cy, float yEnd, float w, float innerR) {
            Path lug = new Path();
            float sign = yEnd < 0 ? -1f : 1f;
            float yStart = cy + sign * innerR * 0.85f;
            lug.moveTo(x - w * 0.65f, yStart);
            lug.lineTo(x + w * 0.65f, yStart);
            lug.lineTo(x + w * 0.42f, cy + yEnd);
            lug.lineTo(x - w * 0.42f, cy + yEnd);
            lug.close();
            c.drawPath(lug, p);
        }

        private Bitmap buildBezelAndIndices(int s, float rad) {
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float mid = s * 0.5f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            // Brushed Metallic Bezel Ring (sits above gears & edges)
            sp.setShader(new SweepGradient(mid, mid,
                    new int[]{pal.caseMid, pal.caseHi, pal.caseDark, pal.caseHi, pal.caseMid, pal.caseDark, pal.caseMid},
                    null));
            sp.setStrokeWidth(rad * 0.14f);
            c.drawCircle(mid, mid, rad * 1.01f, sp);
            sp.setShader(null);

            // Crisp chamfered inner & outer bezel edges
            sp.setColor(0x99FFFFFF);
            sp.setStrokeWidth(rad * 0.007f);
            c.drawCircle(mid, mid, rad * 1.08f, sp);
            sp.setColor(pal.bridgeHi);
            sp.setStrokeWidth(rad * 0.010f);
            c.drawCircle(mid, mid, rad * 0.94f, sp);

            // 8 Royal-Oak / Hublot style recessed bezel screws aligned around bezel!
            for (int i = 0; i < 8; i++) {
                double ang = Math.toRadians(i * 45.0 + 22.5);
                float sx = mid + (float) Math.cos(ang) * rad * 1.015f;
                float sy = mid + (float) Math.sin(ang) * rad * 1.015f;
                mp.setColor(0xCC06080D);
                c.drawCircle(sx, sy, rad * 0.025f, mp);
                mp.setColor(pal.gearSteelHi);
                c.drawCircle(sx, sy, rad * 0.019f, mp);
                sp.setColor(0xCC11141C);
                sp.setStrokeWidth(rad * 0.006f);
                float dx = (float) Math.cos(ang + Math.PI * 0.5) * rad * 0.015f;
                float dy = (float) Math.sin(ang + Math.PI * 0.5) * rad * 0.015f;
                c.drawLine(sx - dx, sy - dy, sx + dx, sy + dy, sp);
            }

            // Outer translucent minute chapter ring
            sp.setColor(0xBB080B12);
            sp.setStrokeWidth(rad * 0.095f);
            c.drawCircle(mid, mid, rad * 0.89f, sp);

            // 60 crisp minute track ticks
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0 - 90.0);
                boolean hourTick = (i % 5 == 0);
                float r0 = rad * (hourTick ? 0.855f : 0.878f);
                float r1 = rad * 0.922f;
                sp.setColor(hourTick ? pal.bridgeHi : 0x80FFFFFF);
                sp.setStrokeWidth(rad * (hourTick ? 0.009f : 0.0045f));
                c.drawLine(mid + (float) Math.cos(a) * r0, mid + (float) Math.sin(a) * r0,
                        mid + (float) Math.cos(a) * r1, mid + (float) Math.sin(a) * r1, sp);
            }

            // 12 Applied 3D Beveled Luminous Hour Batons (double baton at 12!)
            for (int h = 0; h < 12; h++) {
                if (h == 6) continue; // keep 6 o'clock wide open for Flying Tourbillon!
                c.save();
                c.translate(mid, mid);
                c.rotate(h * 30f);
                if (h == 0) {
                    drawBaton(c, -rad * 0.026f, -rad * 0.835f, rad * 0.022f, rad * 0.115f);
                    drawBaton(c, rad * 0.026f, -rad * 0.835f, rad * 0.022f, rad * 0.115f);
                } else {
                    float len = (h == 3 || h == 9) ? rad * 0.075f : rad * 0.110f;
                    drawBaton(c, 0f, -rad * 0.835f, rad * 0.026f, len);
                }
                c.restore();
            }

            return bmp;
        }

        private void drawBaton(Canvas c, float cx, float topY, float w, float h) {
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            // Shadow
            mp.setColor(0x88000000);
            c.drawRoundRect(cx - w * 0.5f + 2f, topY + 3f, cx + w * 0.5f + 2f, topY + h + 3f, w * 0.3f, w * 0.3f, mp);
            // Metallic beveled housing
            mp.setShader(new LinearGradient(cx - w * 0.5f, topY, cx + w * 0.5f, topY,
                    new int[]{pal.handLit, pal.handShade}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(cx - w * 0.5f, topY, cx + w * 0.5f, topY + h, w * 0.25f, w * 0.25f, mp);
            // Luminous Super-LumiNova center bar
            mp.setShader(null);
            mp.setColor(pal.lumeColor);
            float pad = w * 0.24f;
            c.drawRoundRect(cx - w * 0.5f + pad, topY + pad, cx + w * 0.5f - pad, topY + h - pad, w * 0.15f, w * 0.15f, mp);
        }

        /** Machines a realistic 3D spoked horological gear with involute teeth & ruby jewel bearing. */
        private Bitmap buildGear(int d, int teeth, int spokes, int hiColor, int darkColor, int rubyColor) {
            int s = Math.max(24, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f;
            float rOuter = m * 0.96f;
            float rRoot = m * 0.82f;
            float rInner = m * 0.67f;
            float rHub = m * 0.24f;

            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, 0, s, s, new int[]{hiColor, darkColor, hiColor}, null, Shader.TileMode.CLAMP));

            // Involute-like trapezoidal gear tooth profile
            Path gear = new Path();
            double step = (2.0 * Math.PI) / teeth;
            for (int i = 0; i < teeth; i++) {
                double a0 = i * step;
                double a1 = a0 + step * 0.18;
                double a2 = a0 + step * 0.34;
                double a3 = a0 + step * 0.56;
                double a4 = a0 + step * 0.72;
                float x0 = m + (float) Math.cos(a0) * rRoot;
                float y0 = m + (float) Math.sin(a0) * rRoot;
                if (i == 0) gear.moveTo(x0, y0);
                else gear.lineTo(x0, y0);
                gear.lineTo(m + (float) Math.cos(a1) * rRoot, m + (float) Math.sin(a1) * rRoot);
                gear.lineTo(m + (float) Math.cos(a2) * rOuter, m + (float) Math.sin(a2) * rOuter);
                gear.lineTo(m + (float) Math.cos(a3) * rOuter, m + (float) Math.sin(a3) * rOuter);
                gear.lineTo(m + (float) Math.cos(a4) * rRoot, m + (float) Math.sin(a4) * rRoot);
            }
            gear.close();

            // Punch out hollow center so spokes are genuinely openworked!
            Path hole = new Path();
            hole.addCircle(m, m, rInner, Path.Direction.CCW);
            gear.op(hole, Path.Op.DIFFERENCE);
            c.drawPath(gear, mp);

            // Spokes
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(Math.max(2f, s * 0.055f));
            sp.setShader(new LinearGradient(0, 0, s, s, new int[]{hiColor, darkColor}, null, Shader.TileMode.CLAMP));
            for (int i = 0; i < spokes; i++) {
                double a = (2.0 * Math.PI * i) / spokes;
                c.drawLine(m, m, m + (float) Math.cos(a) * (rInner + 2f), m + (float) Math.sin(a) * (rInner + 2f), sp);
            }

            // Hub + beveled rim highlight + ruby jewel bearing
            c.drawCircle(m, m, rHub, mp);
            sp.setShader(null);
            sp.setColor(0x66FFFFFF);
            sp.setStrokeWidth(Math.max(1f, s * 0.015f));
            c.drawCircle(m, m, (rRoot + rInner) * 0.5f, sp);

            mp.setShader(null);
            mp.setColor(rubyColor);
            c.drawCircle(m, m, rHub * 0.56f, mp);
            mp.setColor(0x99FFFFFF);
            c.drawCircle(m - rHub * 0.16f, m - rHub * 0.16f, rHub * 0.16f, mp);
            return bmp;
        }

        /** Skeletonized Mainspring Barrel showing the tightly coiled steel power spring inside! */
        private Bitmap buildMainspringBarrel(int d) {
            Bitmap bmp = buildGear(d, 36, 4, pal.gearSteelHi, pal.gearSteelDark, pal.rubyColor);
            Canvas c = new Canvas(bmp);
            float m = d * 0.5f;
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setColor(0xAA4E607A);
            sp.setStrokeWidth(Math.max(1.8f, d * 0.022f));
            Path spiral = new Path();
            int steps = 54;
            for (int i = 0; i <= steps; i++) {
                float f = i / (float) steps;
                double a = f * Math.PI * 10.0;
                float rr = m * (0.18f + f * 0.44f);
                float sx = m + (float) Math.cos(a) * rr;
                float sy = m + (float) Math.sin(a) * rr;
                if (i == 0) spiral.moveTo(sx, sy);
                else spiral.lineTo(sx, sy);
            }
            c.drawPath(spiral, sp);
            return bmp;
        }

        /** Pointed 15-tooth Swiss club-tooth Escape Wheel for the 8Hz Tourbillon! */
        private Bitmap buildEscapeWheel(int d, int teeth, int hiColor, int darkColor) {
            int s = Math.max(20, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f;
            float rOut = m * 0.96f;
            float rIn = m * 0.62f;

            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, 0, s, s, new int[]{hiColor, darkColor}, null, Shader.TileMode.CLAMP));

            Path pth = new Path();
            double step = (2.0 * Math.PI) / teeth;
            for (int i = 0; i < teeth; i++) {
                double a = i * step;
                float x0 = m + (float) Math.cos(a) * rIn;
                float y0 = m + (float) Math.sin(a) * rIn;
                if (i == 0) pth.moveTo(x0, y0);
                else pth.lineTo(x0, y0);
                // Swept raked Swiss escape tooth
                pth.lineTo(m + (float) Math.cos(a + step * 0.42) * rOut, m + (float) Math.sin(a + step * 0.42) * rOut);
                pth.lineTo(m + (float) Math.cos(a + step * 0.56) * rOut, m + (float) Math.sin(a + step * 0.56) * rOut);
                pth.lineTo(m + (float) Math.cos(a + step * 0.38) * rIn, m + (float) Math.sin(a + step * 0.38) * rIn);
            }
            pth.close();
            c.drawPath(pth, mp);

            mp.setShader(null);
            mp.setColor(pal.rubyColor);
            c.drawCircle(m, m, m * 0.22f, mp);
            return bmp;
        }

        /** Starry aventurine midnight-blue astronomical Moonphase disc with twin golden moons. */
        private Bitmap buildMoonphaseDisc(int d) {
            int s = Math.max(24, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new RadialGradient(m, m, m,
                    new int[]{0xFF102454, 0xFF06102B}, null, Shader.TileMode.CLAMP));
            c.drawCircle(m, m, m * 0.98f, mp);
            mp.setShader(null);

            // Tiny gold aventurine stars
            mp.setColor(0xCCFFE49E);
            int seed = 9187;
            for (int i = 0; i < 28; i++) {
                seed ^= seed << 13;
                seed ^= seed >>> 17;
                seed ^= seed << 5;
                double ang = ((seed & 0xFFFF) / 65535.0) * Math.PI * 2.0;
                float rr = m * (0.18f + (((seed >>> 16) & 0xFF) / 255f) * 0.72f);
                c.drawCircle(m + (float) Math.cos(ang) * rr, m + (float) Math.sin(ang) * rr, Math.max(1f, s * 0.012f), mp);
            }

            // Twin luminous golden moons opposite each other (180° apart)
            for (int sign : new int[]{-1, 1}) {
                float my = m + sign * m * 0.46f;
                mp.setShader(new RadialGradient(m - m * 0.06f, my - m * 0.06f, m * 0.24f,
                        new int[]{0xFFFFF7D4, 0xFFE8C06A, 0xFF9C762C}, null, Shader.TileMode.CLAMP));
                c.drawCircle(m, my, m * 0.22f, mp);
            }
            return bmp;
        }
    }
}
