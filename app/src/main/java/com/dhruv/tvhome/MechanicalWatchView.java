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
 * Grand Complication 3D Openworked Skeleton Watch Caliber:
 *  - Exposed rotating skeletonized 1..31 Date Wheel visible around the dial perimeter
 *    with a beveled sapphire magnifier frame at 3 o'clock (AP / Richard Mille style!)
 *  - Côtes de Genève + Perlage circular graining mainplate, blued heat-treated screws,
 *    gold chaton rubies, sculpted chamfered bridges, coiled mainspring barrel + ratchet click
 *  - 8 meshed machined spoked gears + 9 o'clock Epicyclic Planetary Carousel
 *  - Astronomical Moonphase at 12 o'clock
 *  - Live 60s Flying Tourbillon at 6 o'clock (4Hz balance wheel, breathing cobalt Breguet
 *    hairspring, 8Hz stepped Swiss escape wheel & rocking crimson ruby pallet fork)
 *  - Interactive OK button: Smooth spring Macro Loupe Zoom (1.85x) straight into the
 *    Tourbillon & gear train so you can inspect every moving watch part in real detail!
 */
final class MechanicalWatchView extends FrameLayout implements Choreographer.FrameCallback {

    static final String[] FINISH_NAMES = {
            "Obsidian & Rose Gold",
            "Brushed Titanium & Ice",
            "Smoked Bronze & Emerald"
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
            this.bgOuter = bgOuter; this.bgGlow = bgGlow;
            this.caseHi = caseHi; this.caseMid = caseMid; this.caseDark = caseDark;
            this.plateTop = plateTop; this.plateBot = plateBot; this.stripeColor = stripeColor;
            this.bridgeHi = bridgeHi; this.bridgeDark = bridgeDark;
            this.gearGoldHi = gearGoldHi; this.gearGoldDark = gearGoldDark;
            this.gearSteelHi = gearSteelHi; this.gearSteelDark = gearSteelDark;
            this.handLit = handLit; this.handShade = handShade; this.lumeColor = lumeColor;
            this.secondColor = secondColor; this.hairspringColor = hairspringColor; this.rubyColor = rubyColor;
            this.glareTint = glareTint;
        }
    }

    private static final Palette[] PALETTES = {
            new Palette(
                    0xFF030407, 0xFF14111C,
                    0xFF4C505E, 0xFF22252E, 0xFF0B0D12,
                    0xFF181B22, 0xFF0A0C10, 0x16FFFFFF,
                    0xFFF0C2A0, 0xFF966242,
                    0xFFF4CA9E, 0xFF9C6940,
                    0xFFD4DAE8, 0xFF687082,
                    0xFFFFDFC4, 0xFFAE7654, 0xFFE8FFF8,
                    0xFFFF8860, 0xFF4296FF, 0xFFE0115F,
                    0x20A8C8FF
            ),
            new Palette(
                    0xFF03060C, 0xFF0C1A2E,
                    0xFFB4C0D0, 0xFF647285, 0xFF262D38,
                    0xFF141E2C, 0xFF080D16, 0x1890C8FF,
                    0xFFD8E4F2, 0xFF6D7F96,
                    0xFFE8D096, 0xFF8C723E,
                    0xFFE4ECF7, 0xFF788699,
                    0xFFF0F6FF, 0xFF8296B2, 0xFF88F2FF,
                    0xFF42B8FF, 0xFF52BCFF, 0xFFD91E63,
                    0x2478D6FF
            ),
            new Palette(
                    0xFF040806, 0xFF0D2018,
                    0xFFE4CD96, 0xFF947A42, 0xFF342812,
                    0xFF0E2019, 0xFF060E0B, 0x1668E8B8,
                    0xFFF2DC9E, 0xFF9A7C3E,
                    0xFFFBE2A6, 0xFF9E7E38,
                    0xFFD8E2DC, 0xFF687870,
                    0xFFFFEFC2, 0xFFAC8C46, 0xFF8CFFC8,
                    0xFF56FFB4, 0xFF46C6FF, 0xFFE6195C,
                    0x2092FFD0
            )
    };

    private int finishIdx;
    private Palette pal;
    private final DialView dialView;
    private final Spring zoomSpring;

    private boolean running;
    private boolean macroZoomed;
    private float zoomVal;
    private long startNanos;
    private float tiltXDeg;
    private float tiltYDeg;

    MechanicalWatchView(Context c, int finishIdx) {
        super(c);
        this.finishIdx = Math.floorMod(finishIdx, PALETTES.length);
        this.pal = PALETTES[this.finishIdx];
        setBackgroundColor(pal.bgOuter);
        setClipChildren(false);

        dialView = new DialView(c);
        int dialBox = Ui.u(960);
        addView(dialView, new LayoutParams(dialBox, dialBox, Gravity.CENTER));

        zoomSpring = new Spring(160f, 0.86f, 0.002f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                zoomVal = v;
                float sc = 1f + 0.88f * v; // Smoothly zooms 1.0x -> 1.88x straight into the 6 o'clock Tourbillon!
                dialView.setScaleX(sc);
                dialView.setScaleY(sc);
            }
        });
        zoomSpring.set(0f);
    }

    void setFinish(int idx) {
        int next = Math.floorMod(idx, PALETTES.length);
        if (next == finishIdx) return;
        finishIdx = next;
        pal = PALETTES[finishIdx];
        setBackgroundColor(pal.bgOuter);
        dialView.rebake();
    }

    /** Toggle 1.88x Horologist Macro Zoom into the 6 o'clock Flying Tourbillon & Gear Train! */
    boolean toggleMacroZoom() {
        macroZoomed = !macroZoomed;
        zoomSpring.animateTo(macroZoomed ? 1f : 0f);
        return macroZoomed;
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

        float tiltScale = 1f - 0.55f * zoomVal;
        tiltYDeg = (float) (Math.sin(elapsedSec * 0.24) * 6.5 * tiltScale);
        tiltXDeg = (float) (Math.cos(elapsedSec * 0.19) * 4.5 * tiltScale);
        dialView.setRotationY(tiltYDeg);
        dialView.setRotationX(tiltXDeg);

        // When zoomed into the 6 o'clock Tourbillon, shift dial smoothly upward so Tourbillon centers on screen!
        float driftX = (float) (Math.sin(elapsedSec * 0.032) * Ui.uf(48f)) * (1f - zoomVal);
        float driftY = (float) (Math.sin(elapsedSec * 0.064) * Ui.uf(16f)) * (1f - zoomVal);
        float macroOffsetY = -Ui.uf(245f) * zoomVal;
        dialView.setTranslationX(driftX);
        dialView.setTranslationY(driftY + macroOffsetY);

        dialView.tick(elapsedSec);
        Choreographer.getInstance().postFrameCallback(this);
    }

    private final class DialView extends View {

        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Path workPath = new Path();
        private final RectF workRect = new RectF();

        private int size;
        private float cx, cy, R;

        private Bitmap caseAndMainplateBmp;
        private Bitmap skeletonDateRingBmp;
        private Bitmap bezelOverlayBmp;
        private Bitmap gearMainspringBmp;
        private Bitmap gearRatchetBmp;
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

        void rebake() {
            if (size > 0) {
                bakeStaticLayers();
                invalidate();
            }
        }

        void releaseBitmaps() {
            Bitmap[] all = {caseAndMainplateBmp, skeletonDateRingBmp, bezelOverlayBmp,
                    gearMainspringBmp, gearRatchetBmp, gearCenterBmp, gearThirdBmp,
                    gearFourthBmp, gearPlanetBmp, gearEscapeBmp, moonDiscBmp};
            for (Bitmap b : all) {
                if (b != null) b.recycle();
            }
            caseAndMainplateBmp = null; skeletonDateRingBmp = null; bezelOverlayBmp = null;
            gearMainspringBmp = null; gearRatchetBmp = null; gearCenterBmp = null;
            gearThirdBmp = null; gearFourthBmp = null; gearPlanetBmp = null;
            gearEscapeBmp = null; moonDiscBmp = null;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            int s = Math.min(w, h);
            if (s <= 0 || s == size) return;
            size = s;
            cx = w * 0.5f;
            cy = h * 0.5f;
            R = s * 0.42f;
            bakeStaticLayers();
        }

        private void bakeStaticLayers() {
            releaseBitmaps();
            if (size <= 0) return;

            caseAndMainplateBmp = buildCaseAndMainplate(size, R);
            skeletonDateRingBmp = buildExposedDateRing(Math.round(R * 1.66f));
            bezelOverlayBmp = buildBezelAndIndices(size, R);

            gearMainspringBmp = buildMainspringBarrel(Math.round(R * 0.46f));
            gearRatchetBmp = buildGear(Math.round(R * 0.24f), 28, 6, pal.gearSteelHi, pal.gearSteelDark, pal.rubyColor);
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
            double totalBeats = (nowMs % 60000L) * 0.008; // 8 beats/sec = 28,800 vph
            double beatFloor = Math.floor(totalBeats);
            double beatFrac = totalBeats - beatFloor;
            double steppedBeat = beatFloor + Noise.smoothstep(0f, 0.38f, (float) beatFrac);
            double mechSecDeg = (steppedBeat / 480.0) * 360.0;

            double continuousSecDeg = exactSec * 6.0;
            double minuteDeg = (minute + exactSec / 60.0) * 6.0;
            double hourDeg = (hour + minute / 60.0 + exactSec / 3600.0) * 30.0;

            float ox = cx - size * 0.5f;
            float oy = cy - size * 0.5f;

            // 1. Sculpted Case, Lugs, Fluted Crown & Perlage / Côtes de Genève Mainplate
            canvas.drawBitmap(caseAndMainplateBmp, ox, oy, bmpPaint);

            // 2. Exposed Skeletonized 1..31 Date Ring rotating so today's date aligns at 3 o'clock!
            float dateRingDeg = -((dayOfMonth - 1) * (360f / 31f));
            drawRotatedBmp(canvas, skeletonDateRingBmp, cx, cy, dateRingDeg);

            // 3. Astronomical Moonphase at 12 o'clock
            drawMoonphase(canvas, cx, cy - R * 0.29f, nowMs);

            // 4. Meshed Interlocking 8-Gear Skeleton Train
            drawRotatedBmp(canvas, gearMainspringBmp, cx - R * 0.30f, cy - R * 0.24f, (float) (animSec * 4.5));
            drawRotatedBmp(canvas, gearRatchetBmp, cx - R * 0.14f, cy - R * 0.42f, (float) (-animSec * 8.5));

            float centerAngle = (float) (animSec * 9.0);
            drawRotatedBmp(canvas, gearCenterBmp, cx, cy, centerAngle);

            float thirdAngle = -centerAngle * (40f / 24f) + 7.5f;
            drawRotatedBmp(canvas, gearThirdBmp, cx + R * 0.32f, cy - R * 0.19f, thirdAngle);

            float fourthAngle = -thirdAngle * (24f / 18f) + 10f;
            drawRotatedBmp(canvas, gearFourthBmp, cx + R * 0.31f, cy + R * 0.08f, fourthAngle);

            drawPlanetaryCluster(canvas, cx - R * 0.35f, cy + R * 0.04f, R * 0.165f, (float) animSec);

            // 5. Magnified Beveled Date Frame at 3 o'clock highlighting today on the exposed ring!
            drawDateAperture(canvas, cx + R * 0.68f, cy, dayOfMonth);

            // 6. Live 60-Second Flying Tourbillon at 6 o'clock
            drawFlyingTourbillon(canvas, cx, cy + R * 0.34f, R * 0.238f,
                    (float) continuousSecDeg, totalBeats, steppedBeat);

            // 7. Brushed Bezel, 8 Hex Screws, Chapter Ring & Luminous Indices
            canvas.drawBitmap(bezelOverlayBmp, ox, oy, bmpPaint);

            // 8. 3D Faceted Dauphine Hands + Cast Shadows + 8Hz Chronometer Hand
            drawDauphineHand(canvas, hourDeg, R * 0.49f, R * 0.045f, R * 0.09f);
            drawDauphineHand(canvas, minuteDeg, R * 0.71f, R * 0.035f, R * 0.11f);
            drawChronometerSecondHand(canvas, mechSecDeg, R * 0.79f, R * 0.21f);

            // Central capped jewel pinion
            p.setShader(null);
            p.setColor(pal.handLit);
            canvas.drawCircle(cx, cy, R * 0.035f, p);
            p.setColor(pal.rubyColor);
            canvas.drawCircle(cx, cy, R * 0.014f, p);
            p.setColor(0xAAFFFFFF);
            canvas.drawCircle(cx - R * 0.005f, cy - R * 0.005f, R * 0.004f, p);

            // 9. Dynamic Curved Sapphire AR Glare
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

        private void drawPlanetaryCluster(Canvas canvas, float px, float py, float pr, float tSec) {
            p.setShader(null);
            p.setColor(0xAA05070B);
            canvas.drawCircle(px, py, pr * 1.06f, p);
            stroke.setColor(pal.bridgeDark);
            stroke.setStrokeWidth(R * 0.011f);
            canvas.drawCircle(px, py, pr * 1.02f, stroke);

            float carrierDeg = tSec * 18f;
            float planetSpin = -tSec * 54f;
            float orbitR = pr * 0.54f;

            canvas.save();
            canvas.translate(px, py);
            canvas.rotate(carrierDeg);
            for (int i = 0; i < 3; i++) {
                double ang = Math.toRadians(i * 120.0);
                drawRotatedBmp(canvas, gearPlanetBmp, (float) Math.cos(ang) * orbitR, (float) Math.sin(ang) * orbitR, planetSpin);
            }
            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.012f);
            for (int i = 0; i < 3; i++) {
                double ang = Math.toRadians(i * 120.0);
                canvas.drawLine(0, 0, (float) Math.cos(ang) * orbitR, (float) Math.sin(ang) * orbitR, stroke);
            }
            p.setColor(pal.rubyColor);
            canvas.drawCircle(0, 0, R * 0.017f, p);
            canvas.restore();
        }

        private void drawMoonphase(Canvas canvas, float mx, float my, long nowMs) {
            if (moonDiscBmp == null) return;
            float rad = R * 0.15f;
            double daysSince = (nowMs - 947182440000.0) / 86400000.0;
            double phase = (daysSince % 29.53058867) / 29.53058867;
            if (phase < 0) phase += 1.0;
            float discDeg = (float) (phase * 180.0);

            canvas.save();
            workPath.reset();
            workPath.addCircle(mx, my, rad, Path.Direction.CW);
            canvas.clipPath(workPath);
            drawRotatedBmp(canvas, moonDiscBmp, mx, my + rad * 0.45f, discDeg - 90f);
            p.setShader(null);
            p.setColor(pal.plateTop);
            canvas.drawCircle(mx - rad * 0.48f, my + rad * 0.62f, rad * 0.56f, p);
            canvas.drawCircle(mx + rad * 0.48f, my + rad * 0.62f, rad * 0.56f, p);
            canvas.drawRect(mx - rad, my + rad * 0.55f, mx + rad, my + rad * 1.1f, p);
            canvas.restore();

            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.009f);
            canvas.drawCircle(mx, my, rad, stroke);
        }

        private void drawDateAperture(Canvas canvas, float dx, float dy, int day) {
            float bw = R * 0.125f;
            float bh = R * 0.105f;
            workRect.set(dx - bw * 0.5f, dy - bh * 0.5f, dx + bw * 0.5f, dy + bh * 0.5f);
            p.setShader(null);
            p.setColor(0xEE080B10);
            canvas.drawRoundRect(workRect, R * 0.020f, R * 0.020f, p);
            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.009f);
            canvas.drawRoundRect(workRect, R * 0.020f, R * 0.020f, stroke);

            textPaint.setTypeface(Fonts.semibold());
            textPaint.setTextSize(R * 0.068f);
            textPaint.setColor(0xFFFFFFFF);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(String.valueOf(day), dx, dy - (fm.ascent + fm.descent) * 0.5f, textPaint);
        }

        private void drawFlyingTourbillon(Canvas canvas, float tx, float ty, float tr,
                                          float cageDeg, double totalBeats, double steppedBeat) {
            p.setShader(null);
            p.setColor(0xFF06080E);
            canvas.drawCircle(tx, ty, tr * 1.05f, p);

            stroke.setStrokeWidth(R * 0.004f);
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0 - 90.0);
                boolean major = (i % 5 == 0);
                float rIn = tr * (major ? 0.90f : 0.94f);
                float rOut = tr * 1.01f;
                stroke.setColor(major ? pal.bridgeHi : 0x58FFFFFF);
                canvas.drawLine(tx + (float) Math.cos(a) * rIn, ty + (float) Math.sin(a) * rIn,
                        tx + (float) Math.cos(a) * rOut, ty + (float) Math.sin(a) * rOut, stroke);
            }

            // Stepped 8Hz Escape Wheel
            float escDeg = (float) (steppedBeat * (360.0 / 15.0) * 0.5);
            drawRotatedBmp(canvas, gearEscapeBmp, tx + tr * 0.30f, ty - tr * 0.22f, escDeg);

            // Rocking crimson ruby pallet fork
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

            // Entire 60s Flying Tourbillon Cage
            canvas.save();
            canvas.translate(tx, ty);
            canvas.rotate(cageDeg);

            double oscPhase = Math.sin(totalBeats * Math.PI);
            float balDeg = (float) (oscPhase * 135.0);
            float balR = tr * 0.72f;

            canvas.save();
            canvas.rotate(balDeg);
            stroke.setColor(pal.gearGoldHi);
            stroke.setStrokeWidth(R * 0.016f);
            canvas.drawCircle(0, 0, balR, stroke);
            stroke.setStrokeWidth(R * 0.011f);
            canvas.drawLine(-balR, 0, balR, 0, stroke);
            p.setColor(pal.bridgeHi);
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(i * 45.0);
                canvas.drawCircle((float) Math.cos(a) * (balR + R * 0.011f),
                        (float) Math.sin(a) * (balR + R * 0.011f), R * 0.009f, p);
            }
            canvas.restore();

            // Breathing Cobalt-Blue Breguet Hairspring
            float breath = 1f + (float) (oscPhase * 0.14);
            workPath.reset();
            int steps = 42;
            for (int i = 0; i <= steps; i++) {
                float frac = i / (float) steps;
                double ang = frac * Math.PI * 6.5;
                float rr = (tr * 0.09f + frac * tr * 0.34f) * breath;
                float sx = (float) Math.cos(ang) * rr;
                float sy = (float) Math.sin(ang) * rr;
                if (i == 0) workPath.moveTo(sx, sy);
                else workPath.lineTo(sx, sy);
            }
            stroke.setColor(pal.hairspringColor);
            stroke.setStrokeWidth(R * 0.0065f);
            canvas.drawPath(workPath, stroke);

            // 3-Arm Sculpted Skeleton Carriage
            stroke.setColor(pal.gearSteelHi);
            stroke.setStrokeWidth(R * 0.014f);
            canvas.drawCircle(0, 0, tr * 0.84f, stroke);
            for (int i = 0; i < 3; i++) {
                double a = Math.toRadians(i * 120.0 - 90.0);
                stroke.setColor(i == 0 ? pal.secondColor : pal.bridgeHi);
                stroke.setStrokeWidth(R * 0.014f);
                canvas.drawLine(0, 0, (float) Math.cos(a) * tr * 0.84f, (float) Math.sin(a) * tr * 0.84f, stroke);
                if (i == 0) {
                    p.setColor(pal.secondColor);
                    canvas.drawCircle((float) Math.cos(a) * tr * 0.93f,
                            (float) Math.sin(a) * tr * 0.93f, R * 0.014f, p);
                }
            }

            p.setColor(pal.gearGoldHi);
            canvas.drawCircle(0, 0, R * 0.030f, p);
            p.setColor(pal.rubyColor);
            canvas.drawCircle(0, 0, R * 0.017f, p);
            p.setColor(0x99FFFFFF);
            canvas.drawCircle(-R * 0.005f, -R * 0.005f, R * 0.005f, p);
            canvas.restore();

            stroke.setColor(pal.bridgeHi);
            stroke.setStrokeWidth(R * 0.014f);
            canvas.drawCircle(tx, ty, tr * 1.04f, stroke);
        }

        private void drawDauphineHand(Canvas canvas, double deg, float len, float halfW, float tail) {
            canvas.save();
            canvas.translate(cx + R * 0.015f, cy + R * 0.020f);
            canvas.rotate((float) deg);
            workPath.reset();
            workPath.moveTo(0, -len);
            workPath.lineTo(halfW, 0);
            workPath.lineTo(0, tail);
            workPath.lineTo(-halfW, 0);
            workPath.close();
            canvas.drawPath(workPath, shadowPaint);
            canvas.restore();

            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate((float) deg);
            workPath.reset();
            workPath.moveTo(0, -len);
            workPath.lineTo(0, tail);
            workPath.lineTo(-halfW, 0);
            workPath.close();
            p.setShader(null);
            p.setColor(pal.handLit);
            canvas.drawPath(workPath, p);

            workPath.reset();
            workPath.moveTo(0, -len);
            workPath.lineTo(halfW, 0);
            workPath.lineTo(0, tail);
            workPath.close();
            p.setColor(pal.handShade);
            canvas.drawPath(workPath, p);

            p.setColor(pal.lumeColor);
            workRect.set(-halfW * 0.24f, -len * 0.84f, halfW * 0.24f, -len * 0.22f);
            canvas.drawRoundRect(workRect, halfW * 0.2f, halfW * 0.2f, p);
            canvas.restore();
        }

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
            stroke.setStrokeWidth(R * 0.009f);
            canvas.drawCircle(0, tail * 0.88f, R * 0.025f, stroke);
            p.setShader(null);
            p.setColor(pal.lumeColor);
            canvas.drawCircle(0, -len * 0.84f, R * 0.013f, p);
            canvas.restore();
        }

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
                    new int[]{0x00FFFFFF, pal.glareTint, 0x16FFFFFF, 0x00FFFFFF},
                    new float[]{0.08f, 0.30f, 0.44f, 0.62f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, R * 0.94f, p);
            p.setShader(null);
            canvas.restore();
        }

        // ---- Static Bakers ----

        private Bitmap buildExposedDateRing(int d) {
            int s = Math.max(64, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f;
            float ringR = m * 0.82f;

            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setColor(0x26FFFFFF);
            sp.setStrokeWidth(m * 0.14f);
            c.drawCircle(m, m, ringR, sp);

            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            tp.setTypeface(Fonts.semibold());
            tp.setTextSize(m * 0.072f);
            tp.setColor(0x66D8E4F5);
            tp.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = tp.getFontMetrics();
            float yOff = -(fm.ascent + fm.descent) * 0.5f;

            for (int day = 1; day <= 31; day++) {
                float deg = (day - 1) * (360f / 31f);
                c.save();
                c.translate(m, m);
                c.rotate(deg);
                c.drawText(String.valueOf(day), ringR, yOff, tp);
                c.restore();
            }
            return bmp;
        }

        private Bitmap buildCaseAndMainplate(int s, float rad) {
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float mid = s * 0.5f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            mp.setShader(new RadialGradient(mid, mid + rad * 0.04f, rad * 1.24f,
                    new int[]{0xCC000000, 0x66000000, 0x00000000},
                    new float[]{0.76f, 0.90f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(mid, mid + rad * 0.04f, rad * 1.24f, mp);
            mp.setShader(null);

            mp.setShader(new LinearGradient(mid - rad * 0.6f, mid - rad * 1.18f, mid + rad * 0.6f, mid + rad * 1.18f,
                    new int[]{pal.caseHi, pal.caseMid, pal.caseDark}, null, Shader.TileMode.CLAMP));
            float lugW = rad * 0.16f, lugSpread = rad * 0.44f, lugTop = rad * 1.15f;
            drawLug(c, mp, mid - lugSpread, mid, -lugTop, lugW, rad * 0.85f);
            drawLug(c, mp, mid + lugSpread, mid, -lugTop, lugW, rad * 0.85f);
            drawLug(c, mp, mid - lugSpread, mid, lugTop, lugW, rad * 0.85f);
            drawLug(c, mp, mid + lugSpread, mid, lugTop, lugW, rad * 0.85f);

            RectF crown = new RectF(mid + rad * 1.06f, mid - rad * 0.125f, mid + rad * 1.19f, mid + rad * 0.125f);
            mp.setShader(new LinearGradient(0, crown.top, 0, crown.bottom,
                    new int[]{pal.caseDark, pal.caseHi, pal.caseMid, pal.caseDark}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(crown, rad * 0.03f, rad * 0.03f, mp);
            sp.setColor(0x66000000);
            sp.setStrokeWidth(rad * 0.010f);
            for (int i = -3; i <= 3; i++) {
                float ry = mid + i * rad * 0.032f;
                c.drawLine(crown.left + rad * 0.02f, ry, crown.right - rad * 0.015f, ry, sp);
            }
            for (int sign : new int[]{-1, 1}) {
                c.save(); c.translate(mid, mid); c.rotate(sign * 29f);
                c.drawRoundRect(new RectF(rad * 1.04f, -rad * 0.065f, rad * 1.15f, rad * 0.065f), rad * 0.02f, rad * 0.02f, mp);
                c.restore();
            }

            mp.setShader(new SweepGradient(mid, mid,
                    new int[]{pal.caseDark, pal.caseHi, pal.caseMid, pal.caseDark, pal.caseHi, pal.caseDark}, null));
            c.drawCircle(mid, mid, rad * 1.11f, mp);

            mp.setShader(new RadialGradient(mid, mid, rad * 0.94f,
                    new int[]{pal.plateTop, pal.plateBot, 0xFF04060A},
                    new float[]{0f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(mid, mid, rad * 0.94f, mp);
            mp.setShader(null);

            // Côtes de Genève + subtle Perlage circular engine-turning on mainplate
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

            // Subtle perlage micro-circles along outer mainplate
            sp.setColor(0x14FFFFFF);
            sp.setStrokeWidth(rad * 0.004f);
            for (int i = 0; i < 24; i++) {
                double a = Math.toRadians(i * 15.0);
                c.drawCircle(mid + (float) Math.cos(a) * rad * 0.78f,
                        mid + (float) Math.sin(a) * rad * 0.78f, rad * 0.055f, sp);
            }

            // Sculpted chamfered skeleton bridges + blued screws
            sp.setShader(new LinearGradient(mid - rad, mid - rad, mid + rad, mid + rad,
                    new int[]{pal.bridgeHi, pal.bridgeDark}, null, Shader.TileMode.CLAMP));
            sp.setStrokeWidth(rad * 0.036f);
            c.drawLine(mid - rad * 0.72f, mid - rad * 0.35f, mid, mid, sp);
            c.drawLine(mid + rad * 0.72f, mid - rad * 0.35f, mid, mid, sp);
            sp.setStrokeWidth(rad * 0.026f);
            c.drawLine(mid - rad * 0.65f, mid + rad * 0.32f, mid - rad * 0.25f, mid + rad * 0.34f, sp);
            c.drawLine(mid + rad * 0.65f, mid + rad * 0.32f, mid + rad * 0.25f, mid + rad * 0.34f, sp);
            sp.setShader(null);

            float[][] screws = {{-0.62f, -0.30f}, {0.62f, -0.30f}, {-0.58f, 0.32f}, {0.58f, 0.32f}};
            for (float[] sc : screws) {
                float sx = mid + sc[0] * rad, sy = mid + sc[1] * rad;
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

            sp.setShader(new SweepGradient(mid, mid,
                    new int[]{pal.caseMid, pal.caseHi, pal.caseDark, pal.caseHi, pal.caseMid, pal.caseDark, pal.caseMid}, null));
            sp.setStrokeWidth(rad * 0.14f);
            c.drawCircle(mid, mid, rad * 1.01f, sp);
            sp.setShader(null);

            sp.setColor(0x88FFFFFF);
            sp.setStrokeWidth(rad * 0.006f);
            c.drawCircle(mid, mid, rad * 1.08f, sp);
            sp.setColor(pal.bridgeHi);
            sp.setStrokeWidth(rad * 0.009f);
            c.drawCircle(mid, mid, rad * 0.94f, sp);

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

            sp.setColor(0xA6080B12);
            sp.setStrokeWidth(rad * 0.088f);
            c.drawCircle(mid, mid, rad * 0.895f, sp);

            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0 - 90.0);
                boolean hrTick = (i % 5 == 0);
                float r0 = rad * (hrTick ? 0.86f : 0.882f);
                float r1 = rad * 0.922f;
                sp.setColor(hrTick ? pal.bridgeHi : 0x70FFFFFF);
                sp.setStrokeWidth(rad * (hrTick ? 0.009f : 0.0045f));
                c.drawLine(mid + (float) Math.cos(a) * r0, mid + (float) Math.sin(a) * r0,
                        mid + (float) Math.cos(a) * r1, mid + (float) Math.sin(a) * r1, sp);
            }

            for (int h = 0; h < 12; h++) {
                if (h == 6 || h == 3) continue; // open 6 for Tourbillon & 3 for Date magnifier!
                c.save();
                c.translate(mid, mid);
                c.rotate(h * 30f);
                if (h == 0) {
                    drawBaton(c, -rad * 0.026f, -rad * 0.838f, rad * 0.022f, rad * 0.112f);
                    drawBaton(c, rad * 0.026f, -rad * 0.838f, rad * 0.022f, rad * 0.112f);
                } else {
                    float len = (h == 9) ? rad * 0.075f : rad * 0.108f;
                    drawBaton(c, 0f, -rad * 0.838f, rad * 0.025f, len);
                }
                c.restore();
            }
            return bmp;
        }

        private void drawBaton(Canvas c, float cx, float topY, float w, float h) {
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setColor(0x88000000);
            c.drawRoundRect(cx - w * 0.5f + 2f, topY + 3f, cx + w * 0.5f + 2f, topY + h + 3f, w * 0.3f, w * 0.3f, mp);
            mp.setShader(new LinearGradient(cx - w * 0.5f, topY, cx + w * 0.5f, topY,
                    new int[]{pal.handLit, pal.handShade}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(cx - w * 0.5f, topY, cx + w * 0.5f, topY + h, w * 0.25f, w * 0.25f, mp);
            mp.setShader(null);
            mp.setColor(pal.lumeColor);
            float pad = w * 0.24f;
            c.drawRoundRect(cx - w * 0.5f + pad, topY + pad, cx + w * 0.5f - pad, topY + h - pad, w * 0.15f, w * 0.15f, mp);
        }

        private Bitmap buildGear(int d, int teeth, int spokes, int hiColor, int darkColor, int rubyColor) {
            int s = Math.max(24, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f;
            float rOuter = m * 0.96f, rRoot = m * 0.82f, rInner = m * 0.67f, rHub = m * 0.24f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, 0, s, s, new int[]{hiColor, darkColor, hiColor}, null, Shader.TileMode.CLAMP));

            Path gear = new Path();
            double step = (2.0 * Math.PI) / teeth;
            for (int i = 0; i < teeth; i++) {
                double a0 = i * step;
                float x0 = m + (float) Math.cos(a0) * rRoot, y0 = m + (float) Math.sin(a0) * rRoot;
                if (i == 0) gear.moveTo(x0, y0); else gear.lineTo(x0, y0);
                gear.lineTo(m + (float) Math.cos(a0 + step * 0.18) * rRoot, m + (float) Math.sin(a0 + step * 0.18) * rRoot);
                gear.lineTo(m + (float) Math.cos(a0 + step * 0.34) * rOuter, m + (float) Math.sin(a0 + step * 0.34) * rOuter);
                gear.lineTo(m + (float) Math.cos(a0 + step * 0.56) * rOuter, m + (float) Math.sin(a0 + step * 0.56) * rOuter);
                gear.lineTo(m + (float) Math.cos(a0 + step * 0.72) * rRoot, m + (float) Math.sin(a0 + step * 0.72) * rRoot);
            }
            gear.close();
            Path hole = new Path();
            hole.addCircle(m, m, rInner, Path.Direction.CCW);
            gear.op(hole, Path.Op.DIFFERENCE);
            c.drawPath(gear, mp);

            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(Math.max(2f, s * 0.055f));
            sp.setShader(new LinearGradient(0, 0, s, s, new int[]{hiColor, darkColor}, null, Shader.TileMode.CLAMP));
            for (int i = 0; i < spokes; i++) {
                double a = (2.0 * Math.PI * i) / spokes;
                c.drawLine(m, m, m + (float) Math.cos(a) * (rInner + 2f), m + (float) Math.sin(a) * (rInner + 2f), sp);
            }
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

        private Bitmap buildMainspringBarrel(int d) {
            Bitmap bmp = buildGear(d, 36, 4, pal.gearSteelHi, pal.gearSteelDark, pal.rubyColor);
            Canvas c = new Canvas(bmp);
            float m = d * 0.5f;
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setColor(0xAA4E607A);
            sp.setStrokeWidth(Math.max(1.8f, d * 0.022f));
            Path spiral = new Path();
            for (int i = 0; i <= 54; i++) {
                float f = i / 54f;
                double a = f * Math.PI * 10.0;
                float rr = m * (0.18f + f * 0.44f);
                float sx = m + (float) Math.cos(a) * rr, sy = m + (float) Math.sin(a) * rr;
                if (i == 0) spiral.moveTo(sx, sy); else spiral.lineTo(sx, sy);
            }
            c.drawPath(spiral, sp);
            return bmp;
        }

        private Bitmap buildEscapeWheel(int d, int teeth, int hiColor, int darkColor) {
            int s = Math.max(20, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f, rOut = m * 0.96f, rIn = m * 0.62f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, 0, s, s, new int[]{hiColor, darkColor}, null, Shader.TileMode.CLAMP));
            Path pth = new Path();
            double step = (2.0 * Math.PI) / teeth;
            for (int i = 0; i < teeth; i++) {
                double a = i * step;
                float x0 = m + (float) Math.cos(a) * rIn, y0 = m + (float) Math.sin(a) * rIn;
                if (i == 0) pth.moveTo(x0, y0); else pth.lineTo(x0, y0);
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

        private Bitmap buildMoonphaseDisc(int d) {
            int s = Math.max(24, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new RadialGradient(m, m, m, new int[]{0xFF102454, 0xFF06102B}, null, Shader.TileMode.CLAMP));
            c.drawCircle(m, m, m * 0.98f, mp);
            mp.setShader(null);
            mp.setColor(0xCCFFE49E);
            int seed = 9187;
            for (int i = 0; i < 28; i++) {
                seed ^= seed << 13; seed ^= seed >>> 17; seed ^= seed << 5;
                double ang = ((seed & 0xFFFF) / 65535.0) * Math.PI * 2.0;
                float rr = m * (0.18f + (((seed >>> 16) & 0xFF) / 255f) * 0.72f);
                c.drawCircle(m + (float) Math.cos(ang) * rr, m + (float) Math.sin(ang) * rr, Math.max(1f, s * 0.012f), mp);
            }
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
