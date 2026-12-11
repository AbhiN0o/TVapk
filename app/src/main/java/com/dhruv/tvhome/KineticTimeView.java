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
 * Three real-world-inspired 3D Kinetic Time Sculptures (soothing, meditative, NOT a wristwatch):
 *
 *   0. ClockClock Kinetic Matrix (inspired by Humans since 1982 at Changi Airport):
 *      24 brushed architectural dials (48 synchronized hands) flowing through calming kinetic
 *      waves, spirals, and ripples—gracefully converging into giant sculptural digits to show
 *      the exact time, breathing softly with each passing second.
 *
 *   1. Harmonic Pendulum Wave (inspired by Ernst Mach & David C. Roy's kinetic sculptures):
 *      15 luminous suspended spheres swinging in 3D perspective at tuned harmonic frequencies
 *      locked to the 60-second cycle, morphing continuously between sine waves, double DNA
 *      helices, braided ripples, and unison.
 *
 *   2. Sisyphus Zen Sand Garden (inspired by Bruce Shapiro's Sisyphus Kinetic Sand Table):
 *      A backlit 3D circular Zen sand table where a mirror-polished chrome sphere silently
 *      glides each second, carving shadowed sacred-geometry mandala grooves in warm sand.
 *
 * Left/Right inside the screensaver cycles sculptures live; Up/Down cycles gallery finishes.
 */
final class KineticTimeView extends FrameLayout implements Choreographer.FrameCallback {

    static final int MODE_CLOCKCLOCK = 0;
    static final int MODE_PENDULUM = 1;
    static final int MODE_SISYPHUS = 2;

    static final String[] MODE_NAMES = {
            "ClockClock Kinetic Matrix",
            "Harmonic Pendulum Wave",
            "Sisyphus Zen Sand Table"
    };

    static final String[] FINISH_NAMES = {
            "Obsidian Gallery",
            "Warm Bronze & Amber",
            "Alabaster Moonstone"
    };

    private static final class GalleryTheme {
        final int bgOuter, bgSpot;
        final int slabHi, slabMid, slabDark;
        final int dialBg, dialRim, handColor, accentColor;
        final int sandLight, sandShadow, orbLit, orbDark;
        final int textPrimary, textSecondary;

        GalleryTheme(int bgOuter, int bgSpot,
                     int slabHi, int slabMid, int slabDark,
                     int dialBg, int dialRim, int handColor, int accentColor,
                     int sandLight, int sandShadow, int orbLit, int orbDark,
                     int textPrimary, int textSecondary) {
            this.bgOuter = bgOuter;
            this.bgSpot = bgSpot;
            this.slabHi = slabHi;
            this.slabMid = slabMid;
            this.slabDark = slabDark;
            this.dialBg = dialBg;
            this.dialRim = dialRim;
            this.handColor = handColor;
            this.accentColor = accentColor;
            this.sandLight = sandLight;
            this.sandShadow = sandShadow;
            this.orbLit = orbLit;
            this.orbDark = orbDark;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
        }
    }

    private static final GalleryTheme[] THEMES = {
            // 0: Obsidian Gallery (deep architectural matte charcoal + platinum/ice glow)
            new GalleryTheme(
                    0xFF05070B, 0xFF141B29,
                    0xFF282E3B, 0xFF171B24, 0xFF0B0D12,
                    0xFF12161E, 0x38FFFFFF, 0xFFF2F5FA, 0xFF7CC4FF,
                    0xFF2B313E, 0xFF10131A, 0xFFFFFFFF, 0xFF6B7B96,
                    0xE6FFFFFF, 0x8C9FB4D0
            ),
            // 1: Warm Bronze & Amber (candlelit museum walnut + champagne brass + warm sand)
            new GalleryTheme(
                    0xFF090605, 0xFF261A12,
                    0xFF3A2A1E, 0xFF221710, 0xFF120B07,
                    0xFF1D140E, 0x44FFD4A3, 0xFFFFE6C2, 0xFFFFB26B,
                    0xFF564331, 0xFF231810, 0xFFFFF4E0, 0xFF9C7648,
                    0xF0FFF2E0, 0x99D9B892
            ),
            // 2: Alabaster Moonstone (serene Nordic mist + brushed silver + soft teal)
            new GalleryTheme(
                    0xFF0B1016, 0xFF1E2B38,
                    0xFFCFD8E2, 0xFF9EAAB8, 0xFF667382,
                    0xFFBDC7D4, 0x55FFFFFF, 0xFF161C26, 0xFF3B82F6,
                    0xFF455362, 0xFF1E2730, 0xFFFFFFFF, 0xFF7E92A8,
                    0xE8FFFFFF, 0x96B8C8DC
            )
    };

    private int mode;
    private int finish;
    private GalleryTheme theme;

    private final StageView stage;
    private final HudView hud;

    private boolean running;
    private long startNanos;
    private float toastAlpha;
    private String toastLabel = "";
    private long toastUntilMs;

    KineticTimeView(Context c, int mode, int finish) {
        super(c);
        this.mode = Math.floorMod(mode, MODE_NAMES.length);
        this.finish = Math.floorMod(finish, THEMES.length);
        this.theme = THEMES[this.finish];
        setBackgroundColor(theme.bgOuter);
        setClipChildren(false);

        stage = new StageView(c);
        addView(stage, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        hud = new HudView(c);
        addView(hud, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    int currentMode() {
        return mode;
    }

    int currentFinish() {
        return finish;
    }

    void cycleMode(int dir) {
        mode = Math.floorMod(mode + dir, MODE_NAMES.length);
        stage.onModeOrThemeChanged();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + FINISH_NAMES[finish]);
    }

    void cycleFinish(int dir) {
        finish = Math.floorMod(finish + dir, THEMES.length);
        theme = THEMES[finish];
        setBackgroundColor(theme.bgOuter);
        stage.onModeOrThemeChanged();
        hud.onThemeChanged();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + FINISH_NAMES[finish]);
    }

    private void showBanner(String label) {
        toastLabel = label;
        toastUntilMs = System.currentTimeMillis() + 2600L;
        toastAlpha = 1f;
        hud.invalidate();
    }

    void start() {
        if (running) return;
        running = true;
        startNanos = System.nanoTime();
        showBanner(MODE_NAMES[mode] + "   \u00B7   Left/Right: Switch   \u00B7   Up/Down: Finish");
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        stage.releaseBitmaps();
        super.onDetachedFromWindow();
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        double elapsed = (frameTimeNanos - startNanos) / 1_000_000_000.0;

        // Gentle burn-in safe figure-8 drift & meditative 3D breathing perspective
        float rotY = (float) (Math.sin(elapsed * 0.22) * (mode == MODE_SISYPHUS ? 4.5 : 6.0));
        float rotX = (float) (Math.cos(elapsed * 0.17) * (mode == MODE_SISYPHUS ? 4.0 : 3.5));
        stage.setRotationY(rotY);
        stage.setRotationX(rotX);

        float driftX = (float) (Math.sin(elapsed * 0.032) * Ui.uf(42f));
        float driftY = (float) (Math.sin(elapsed * 0.064) * Ui.uf(16f));
        stage.setTranslationX(driftX);
        stage.setTranslationY(driftY);

        stage.tick(elapsed);
        hud.tick();
        Choreographer.getInstance().postFrameCallback(this);
    }

    // ================================================================== Calm Corner Readout & Hint Banner

    private final class HudView extends View {
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF pillRect = new RectF();

        private long lastMinute = -1;
        private String timeStr = "";
        private String dateStr = "";

        HudView(Context c) {
            super(c);
            timePaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
            timePaint.setTextSize(Ui.uf(76f));
            datePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            datePaint.setTextSize(Ui.uf(22f));
            datePaint.setLetterSpacing(0.14f);
            pillText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            pillText.setTextSize(Ui.uf(23f));
            pillText.setTextAlign(Paint.Align.CENTER);
            onThemeChanged();
            refreshMinute();
        }

        void onThemeChanged() {
            timePaint.setColor(theme.textPrimary);
            datePaint.setColor(theme.textSecondary);
            invalidate();
        }

        void tick() {
            refreshMinute();
            long rem = toastUntilMs - System.currentTimeMillis();
            if (rem > 0) {
                float target = rem < 500 ? rem / 500f : 1f;
                if (Math.abs(target - toastAlpha) > 0.01f) {
                    toastAlpha = target;
                    invalidate();
                }
            } else if (toastAlpha > 0f) {
                toastAlpha = 0f;
                invalidate();
            }
        }

        private void refreshMinute() {
            long m = System.currentTimeMillis() / 60000L;
            if (m == lastMinute) return;
            lastMinute = m;
            Date now = new Date();
            boolean h24 = DateFormat.is24HourFormat(getContext());
            timeStr = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(now);
            dateStr = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now).toUpperCase(Locale.getDefault());
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            float padX = Ui.uf(68f);
            float botY = h - Ui.uf(56f);

            // Subtle corner clock (kept extra subtle on ClockClock since the sculpture IS the time!)
            int alphaMult = (mode == MODE_CLOCKCLOCK) ? 145 : 225;
            timePaint.setAlpha(alphaMult);
            datePaint.setAlpha((int) (alphaMult * 0.72f));
            canvas.drawText(timeStr, padX, botY - Ui.uf(32f), timePaint);
            canvas.drawText(dateStr, padX + Ui.uf(4f), botY, datePaint);

            // Sculpture title on bottom-right
            datePaint.setAlpha(120);
            String caption = MODE_NAMES[mode].toUpperCase(Locale.getDefault());
            float cw = datePaint.measureText(caption);
            canvas.drawText(caption, w - padX - cw, botY, datePaint);

            // Temporary switch banner at top center
            if (toastAlpha > 0.01f && !toastLabel.isEmpty()) {
                float tw = pillText.measureText(toastLabel);
                float pw = tw + Ui.uf(64f);
                float ph = Ui.uf(54f);
                float left = (w - pw) * 0.5f;
                float top = Ui.uf(44f);
                pillRect.set(left, top, left + pw, top + ph);
                pillBg.setColor(Color.argb((int) (180 * toastAlpha), 14, 18, 28));
                canvas.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, pillBg);
                pillText.setColor(Color.argb((int) (245 * toastAlpha), 255, 255, 255));
                Paint.FontMetrics fm = pillText.getFontMetrics();
                canvas.drawText(toastLabel, w * 0.5f, top + ph * 0.5f - (fm.ascent + fm.descent) * 0.5f, pillText);
            }
        }
    }

    // ================================================================== Main 3D Kinetic Sculpture Renderer

    private final class StageView extends View {

        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rect = new RectF();
        private final Calendar cal = Calendar.getInstance();

        // Pre-baked heavy textures for 60fps zero-jank rendering!
        private Bitmap clockSlabBmp;
        private Bitmap sandTableBaseBmp;

        // ClockClock 24: 24 dials (4 digits x 6 dials), each with 2 hands (48 smoothly interpolated angles!)
        private final float[] handA = new float[24];
        private final float[] handB = new float[24];
        private boolean handsInitialized;

        // Sisyphus sand trail cache
        private static final int TRAIL_POINTS = 520;
        private final float[] trailX = new float[TRAIL_POINTS];
        private final float[] trailY = new float[TRAIL_POINTS];

        private double elapsedSec;
        private int lastW, lastH;

        StageView(Context c) {
            super(c);
            setCameraDistance(Ui.uf(5400f));
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
        }

        void tick(double elapsed) {
            this.elapsedSec = elapsed;
            invalidate();
        }

        void onModeOrThemeChanged() {
            handsInitialized = false;
            rebuildCaches();
            invalidate();
        }

        void releaseBitmaps() {
            if (clockSlabBmp != null) { clockSlabBmp.recycle(); clockSlabBmp = null; }
            if (sandTableBaseBmp != null) { sandTableBaseBmp.recycle(); sandTableBaseBmp = null; }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            lastW = w;
            lastH = h;
            rebuildCaches();
        }

        private void rebuildCaches() {
            releaseBitmaps();
            if (lastW <= 0 || lastH <= 0) return;
            bgPaint.setShader(new RadialGradient(lastW * 0.5f, lastH * 0.44f, Math.max(lastW, lastH) * 0.62f,
                    new int[]{theme.bgSpot, theme.bgOuter, 0xFF000000},
                    new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));

            if (mode == MODE_CLOCKCLOCK) {
                clockSlabBmp = bakeClockClockSlab(lastW, lastH);
            } else if (mode == MODE_SISYPHUS) {
                sandTableBaseBmp = bakeSisyphusBase(lastW, lastH);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.drawRect(0, 0, w, h, bgPaint);

            long nowMs = System.currentTimeMillis();
            cal.setTimeInMillis(nowMs);

            if (mode == MODE_CLOCKCLOCK) {
                drawClockClockMatrix(canvas, w, h, nowMs);
            } else if (mode == MODE_PENDULUM) {
                drawHarmonicPendulumWave(canvas, w, h, nowMs);
            } else {
                drawSisyphusSandGarden(canvas, w, h, nowMs);
            }
        }

        // ==============================================================
        // SCULPTURE 0: ClockClock 24 Kinetic Matrix (48 Choreographed Hands)
        // ==============================================================

        private Bitmap bakeClockClockSlab(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            float slabW = w * 0.78f;
            float slabH = h * 0.54f;
            float left = (w - slabW) * 0.5f;
            float top = (h - slabH) * 0.47f;
            float rad = Ui.uf(30f);

            // Deep 3D architectural gallery drop shadow
            mp.setColor(0x99000000);
            c.drawRoundRect(left + Ui.uf(6f), top + Ui.uf(24f), left + slabW + Ui.uf(6f), top + slabH + Ui.uf(28f), rad, rad, mp);

            // Sculpted brushed monolithic slab
            mp.setShader(new LinearGradient(left, top, left + slabW * 0.4f, top + slabH,
                    new int[]{theme.slabHi, theme.slabMid, theme.slabDark}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(left, top, left + slabW, top + slabH, rad, rad, mp);
            mp.setShader(null);

            // Crisp top-lit chamfer edge
            sp.setShader(new LinearGradient(left, top, left, top + slabH,
                    new int[]{0x66FFFFFF, 0x10FFFFFF, 0x30000000}, null, Shader.TileMode.CLAMP));
            sp.setStrokeWidth(Ui.uf(2.5f));
            c.drawRoundRect(left + 1f, top + 1f, left + slabW - 1f, top + slabH - 1f, rad, rad, sp);
            sp.setShader(null);

            // 24 recessed concave micro-dial cups (4 digits x [2 cols x 3 rows])
            float cell = Math.min((slabW - Ui.uf(120f)) / 8.5f, (slabH - Ui.uf(70f)) / 3.15f);
            float dialR = cell * 0.44f;
            for (int d = 0; d < 24; d++) {
                float[] pos = dialCenter(d, w, h, slabW, slabH, top, cell);
                float dx = pos[0], dy = pos[1];
                // Subtle recessed cup shadow
                mp.setShader(new RadialGradient(dx - dialR * 0.12f, dy - dialR * 0.12f, dialR * 1.05f,
                        new int[]{theme.dialBg, theme.slabDark}, null, Shader.TileMode.CLAMP));
                c.drawCircle(dx, dy, dialR, mp);
                mp.setShader(null);
                sp.setColor(theme.dialRim);
                sp.setStrokeWidth(Ui.uf(1.5f));
                c.drawCircle(dx, dy, dialR, sp);
            }
            return bmp;
        }

        private float[] dialCenter(int idx, int w, int h, float slabW, float slabH, float top, float cell) {
            int digit = idx / 6;       // 0..3 (H1, H2, M1, M2)
            int local = idx % 6;       // 0..5 (2 cols x 3 rows)
            int col = local % 2;
            int row = local / 2;
            float groupGap = cell * 0.22f;
            float colonGap = cell * 0.46f;
            float totalW = 8 * cell + 2 * groupGap + colonGap;
            float startX = (w - totalW) * 0.5f + cell * 0.5f;
            float startY = top + (slabH - 3 * cell) * 0.5f + cell * 0.5f;

            float x = startX + (digit * 2 + col) * cell;
            if (digit >= 1) x += groupGap;
            if (digit >= 2) x += colonGap;
            if (digit >= 3) x += groupGap;
            float y = startY + row * cell;
            return new float[]{x, y};
        }

        private void drawClockClockMatrix(Canvas canvas, int w, int h, long nowMs) {
            if (clockSlabBmp != null) canvas.drawBitmap(clockSlabBmp, 0, 0, bmpPaint);

            float slabW = w * 0.78f;
            float slabH = h * 0.54f;
            float top = (h - slabH) * 0.47f;
            float cell = Math.min((slabW - Ui.uf(120f)) / 8.5f, (slabH - Ui.uf(70f)) / 3.15f);
            float dialR = cell * 0.44f;

            int hr = DateFormat.is24HourFormat(getContext()) ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR);
            if (!DateFormat.is24HourFormat(getContext()) && hr == 0) hr = 12;
            int mn = cal.get(Calendar.MINUTE);
            int sec = cal.get(Calendar.SECOND);
            float exactSec = sec + cal.get(Calendar.MILLISECOND) / 1000f;

            int[] digits = {hr / 10, hr % 10, mn / 10, mn % 10};

            // 60-second soothing choreography:
            //   0..28s : Hold sculptural TIME digits with gentle 1-second light pulse wave!
            //  28..42s : Flowing synchronized diagonal kinetic wave across all 24 dials
            //  42..54s : Converging spiral vortex dance
            //  54..60s : Smoothly lock into the upcoming/current time digits!
            int choreo = (exactSec < 28f || exactSec >= 54f) ? 0 : (exactSec < 42f ? 1 : 2);

            // Second-pulse wave sweeps gently left->right across the 8 columns every 2 seconds!
            float waveX = ((exactSec % 2.0f) / 2.0f) * 9.5f - 0.75f;

            float handLen = dialR * 0.84f;
            float handW = Math.max(Ui.uf(6f), dialR * 0.16f);

            for (int i = 0; i < 24; i++) {
                int digitIdx = i / 6;
                int local = i % 6;
                int globalCol = digitIdx * 2 + (local % 2);
                int row = local / 2;

                float targetA, targetB;
                if (choreo == 0) {
                    float[] pair = digitAngles(digits[digitIdx], local);
                    targetA = pair[0];
                    targetB = pair[1];
                } else if (choreo == 1) {
                    // Calm ocean wave sweeping diagonally across the wall
                    float wave = (float) (elapsedSec * 48.0 + globalCol * 28.0 + row * 22.0);
                    targetA = wave;
                    targetB = wave + 180f;
                } else {
                    // Meditative spiral bloom centered on the sculpture
                    float cx = globalCol - 3.5f;
                    float cy = row - 1.0f;
                    float base = (float) Math.toDegrees(Math.atan2(cy, cx)) + 90f;
                    float spin = (float) (elapsedSec * 55.0);
                    targetA = base + spin;
                    targetB = base - spin + 180f;
                }

                if (!handsInitialized) {
                    handA[i] = targetA;
                    handB[i] = targetB;
                } else {
                    handA[i] = moveAngleSmooth(handA[i], targetA, 0.065f);
                    handB[i] = moveAngleSmooth(handB[i], targetB, 0.065f);
                }

                float[] pos = dialCenter(i, w, h, slabW, slabH, top, cell);
                float dx = pos[0], dy = pos[1];

                // Soft glowing second-ripple highlight passing across the dials
                float distToWave = Math.abs(globalCol - waveX);
                float pulse = Math.max(0f, 1f - distToWave * 0.75f);
                boolean isIdleCell = (choreo == 0 && Math.abs(angleDiff(targetA, 225f)) < 2f && Math.abs(angleDiff(targetB, 225f)) < 2f);
                int handCol = isIdleCell
                        ? Color.argb(65, Color.red(theme.handColor), Color.green(theme.handColor), Color.blue(theme.handColor))
                        : lerpColor(theme.handColor, theme.accentColor, pulse * 0.42f);

                // Subtle 3D cast shadows of both hands
                drawSingleHand(canvas, dx + Ui.uf(3f), dy + Ui.uf(4f), handA[i], handLen, handW, 0x52000000);
                drawSingleHand(canvas, dx + Ui.uf(3f), dy + Ui.uf(4f), handB[i], handLen, handW, 0x52000000);

                // Actual beveled sculpted hands
                drawSingleHand(canvas, dx, dy, handA[i], handLen, handW, handCol);
                drawSingleHand(canvas, dx, dy, handB[i], handLen, handW, handCol);

                // Center metallic hub pin
                p.setShader(null);
                p.setColor(handCol);
                canvas.drawCircle(dx, dy, handW * 0.52f, p);
            }
            handsInitialized = true;

            // Soft breathing colon glow dots between HH and MM synced to every second!
            float breath = 0.35f + 0.65f * (float) (0.5 + 0.5 * Math.cos(exactSec * Math.PI * 2.0));
            p.setColor(Color.argb((int) (breath * 200f),
                    Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor)));
            float midY = top + slabH * 0.5f;
            canvas.drawCircle(w * 0.5f, midY - cell * 0.42f, Ui.uf(7f), p);
            canvas.drawCircle(w * 0.5f, midY + cell * 0.42f, Ui.uf(7f), p);
        }

        private void drawSingleHand(Canvas c, float x, float y, float deg, float len, float w, int color) {
            double r = Math.toRadians(deg - 90.0);
            stroke.setColor(color);
            stroke.setStrokeWidth(w);
            c.drawLine(x, y, x + (float) Math.cos(r) * len, y + (float) Math.sin(r) * len, stroke);
        }

        /**
         * Authentic ClockClock 24 2x3 hand-angle map for digits 0-9!
         * Angles in degrees clockwise from 12 o'clock (0=up, 90=right, 180=down, 270=left).
         * 225,225 = diagonal "rest" angle for unused cells.
         */
        private float[] digitAngles(int digit, int cell) {
            // Corners & segments:
            // TL={90,180}  TR={180,270}  BL={0,90}  BR={0,270}  V={0,180}  H={90,270}  REST={225,225}
            final float[] TL = {90, 180}, TR = {180, 270}, BL = {0, 90}, BR = {0, 270};
            final float[] V = {0, 180}, H = {90, 270}, R = {225, 225};
            final float[] UP = {0, 0}, DN = {180, 180}, RT = {90, 90}, LT = {270, 270};
            switch (digit) {
                case 0:
                    return new float[][]{TL, TR, V, V, BL, BR}[cell];
                case 1:
                    return new float[][]{R, DN, R, V, R, UP}[cell];
                case 2:
                    return new float[][]{RT, TR, TL, BR, BL, LT}[cell];
                case 3:
                    return new float[][]{RT, TR, RT, BR, RT, BR}[cell];
                case 4:
                    return new float[][]{DN, DN, BL, V, R, UP}[cell];
                case 5:
                    return new float[][]{TL, LT, BL, TR, RT, BR}[cell];
                case 6:
                    return new float[][]{TL, LT, V, TR, BL, BR}[cell];
                case 7:
                    return new float[][]{RT, TR, R, V, R, UP}[cell];
                case 8:
                    return new float[][]{TL, TR, BL, BR, BL, BR}[cell];
                default: // 9
                    return new float[][]{TL, TR, BL, V, RT, BR}[cell];
            }
        }

        // ==============================================================
        // SCULPTURE 1: 3D Harmonic Pendulum Wave (15 Suspended Luminous Spheres)
        // ==============================================================

        private void drawHarmonicPendulumWave(Canvas canvas, int w, int h, long nowMs) {
            int count = 15;
            double cycleSec = (nowMs % 60000L) / 1000.0; // exact 60-second harmonic cycle!

            // 3D perspective architectural ceiling beam & shadow floor
            float beamY = h * 0.16f;
            float beamLeft = w * 0.14f;
            float beamRight = w * 0.86f;
            float floorY = h * 0.78f;

            // Sleek suspended architectural crossbar
            p.setShader(new LinearGradient(beamLeft, beamY, beamRight, beamY,
                    new int[]{theme.slabDark, theme.slabHi, theme.slabDark}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(beamLeft, beamY - Ui.uf(7f), beamRight, beamY + Ui.uf(7f), Ui.uf(6f), Ui.uf(6f), p);
            p.setShader(null);

            // Soft stage reflection pool on floor
            p.setShader(new RadialGradient(w * 0.5f, floorY, w * 0.42f,
                    new int[]{Color.argb(46, Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor)),
                            0x00000000}, null, Shader.TileMode.CLAMP));
            canvas.save();
            canvas.translate(w * 0.5f, floorY);
            canvas.scale(1f, 0.24f);
            canvas.drawCircle(0, 0, w * 0.42f, p);
            canvas.restore();
            p.setShader(null);

            // Compute 3D state of all 15 spheres, then sort back-to-front by Z for true 3D occlusion!
            final float[] sx = new float[count];
            final float[] sy = new float[count];
            final float[] sz = new float[count];
            final float[] ax = new float[count];
            final int[] order = new int[count];

            float maxSwingAngle = 0.62f; // radians (~35 degrees)
            for (int i = 0; i < count; i++) {
                float frac = i / (float) (count - 1);
                ax[i] = beamLeft + Ui.uf(44f) + frac * (beamRight - beamLeft - Ui.uf(88f));

                // Ernst Mach exact harmonic tuning: pendulum i completes (24 + i) cycles per 60 seconds!
                double freq = (24.0 + i) / 60.0;
                double theta = maxSwingAngle * Math.sin(2.0 * Math.PI * freq * cycleSec);

                // Gradually varying cable length for authentic physical perspective
                float ropeLen = h * (0.43f + 0.06f * (1f - frac));
                float zDepth = (float) Math.sin(theta);         // -1 (far) .. +1 (near)
                float dropY = (float) Math.cos(theta) * ropeLen;

                // Subtle horizontal sway + 3D perspective projection
                float persp = 1f + zDepth * 0.24f;
                sx[i] = w * 0.5f + (ax[i] - w * 0.5f) * persp;
                sy[i] = beamY + dropY * (0.94f + 0.08f * zDepth);
                sz[i] = zDepth;
                order[i] = i;
            }

            // Simple insertion sort by sz ascending (farthest drawn first)
            for (int i = 1; i < count; i++) {
                int key = order[i];
                int j = i - 1;
                while (j >= 0 && sz[order[j]] > sz[key]) {
                    order[j + 1] = order[j];
                    j--;
                }
                order[j + 1] = key;
            }

            // Subtle glowing harmonic ribbon connecting the spheres in index order!
            Path ribbon = new Path();
            for (int i = 0; i < count; i++) {
                if (i == 0) ribbon.moveTo(sx[i], sy[i]);
                else ribbon.lineTo(sx[i], sy[i]);
            }
            stroke.setColor(Color.argb(60, Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor)));
            stroke.setStrokeWidth(Ui.uf(3f));
            canvas.drawPath(ribbon, stroke);

            // Draw shadows, fine suspension cables, and glossy 3D metallic/glass spheres!
            for (int k = 0; k < count; k++) {
                int i = order[k];
                float z = sz[i]; // -1..+1
                float depth01 = (z + 1f) * 0.5f;
                float radius = Ui.uf(24f + 14f * depth01);

                // Floor shadow ellipse
                float shY = floorY + z * Ui.uf(34f);
                p.setColor(Color.argb((int) (50 + 55 * depth01), 0, 0, 0));
                rect.set(sx[i] - radius * 1.15f, shY - radius * 0.24f, sx[i] + radius * 1.15f, shY + radius * 0.24f);
                canvas.drawOval(rect, p);

                // Fine taut metallic cable
                stroke.setColor(Color.argb((int) (55 + 75 * depth01), 220, 232, 248));
                stroke.setStrokeWidth(Ui.uf(1.6f));
                canvas.drawLine(ax[i], beamY, sx[i], sy[i] - radius * 0.85f, stroke);

                // Soft aura glow behind nearest spheres
                if (depth01 > 0.55f) {
                    p.setShader(new RadialGradient(sx[i], sy[i], radius * 2.1f,
                            new int[]{Color.argb((int) ((depth01 - 0.55f) * 140f),
                                    Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor)),
                                    0x00000000}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(sx[i], sy[i], radius * 2.1f, p);
                }

                // 3D specular shaded sphere
                int midCol = lerpColor(theme.orbDark, theme.accentColor, 0.22f + 0.35f * depth01);
                p.setShader(new RadialGradient(sx[i] - radius * 0.34f, sy[i] - radius * 0.36f, radius * 1.35f,
                        new int[]{theme.orbLit, midCol, theme.slabDark},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawCircle(sx[i], sy[i], radius, p);
                p.setShader(null);
            }

            // Minimalist 60-second harmonic progress bar along bottom center
            float barW = w * 0.26f;
            float barX = (w - barW) * 0.5f;
            float barY = h - Ui.uf(66f);
            p.setColor(0x28FFFFFF);
            canvas.drawRoundRect(barX, barY, barX + barW, barY + Ui.uf(4f), Ui.uf(2f), Ui.uf(2f), p);
            p.setColor(theme.accentColor);
            canvas.drawRoundRect(barX, barY, barX + barW * (float) (cycleSec / 60.0), barY + Ui.uf(4f), Ui.uf(2f), Ui.uf(2f), p);
        }

        // ==============================================================
        // SCULPTURE 2: 3D Sisyphus Zen Sand Table & Rolling Chrome Sphere
        // ==============================================================

        private Bitmap bakeSisyphusBase(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float cx = w * 0.5f;
            float cy = h * 0.48f;
            float tableR = Math.min(w, h) * 0.415f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            // Deep ambient shadow under table
            mp.setShader(new RadialGradient(cx, cy + Ui.uf(22f), tableR * 1.18f,
                    new int[]{0xCC000000, 0x55000000, 0x00000000}, new float[]{0.76f, 0.90f, 1f},
                    Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy + Ui.uf(22f), tableR * 1.18f, mp);

            // Outer sculpted architectural rim (walnut / bronze / obsidian)
            mp.setShader(new LinearGradient(cx - tableR, cy - tableR, cx + tableR, cy + tableR,
                    new int[]{theme.slabHi, theme.slabMid, theme.slabDark}, null, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, tableR * 1.07f, mp);

            // Illuminated concave Zen sand bed
            mp.setShader(new RadialGradient(cx - tableR * 0.22f, cy - tableR * 0.24f, tableR * 1.25f,
                    new int[]{theme.sandLight, theme.sandShadow, 0xFF0A0C10},
                    new float[]{0f, 0.68f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, tableR * 0.97f, mp);
            mp.setShader(null);

            // Subtle warm/cool hidden LED under-rim lighting ring around the sand edge!
            sp.setColor(Color.argb(120, Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor)));
            sp.setStrokeWidth(Ui.uf(4f));
            c.drawCircle(cx, cy, tableR * 0.968f, sp);

            // 12 minimalist hour index ticks etched into the outer bronze bezel
            for (int i = 0; i < 12; i++) {
                double a = Math.toRadians(i * 30.0 - 90.0);
                float r0 = tableR * 1.00f;
                float r1 = tableR * 1.045f;
                sp.setColor(i % 3 == 0 ? 0xBBFFFFFF : 0x55FFFFFF);
                sp.setStrokeWidth(Ui.uf(i % 3 == 0 ? 3.2f : 1.8f));
                c.drawLine(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0,
                        cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1, sp);
            }
            return bmp;
        }

        private void drawSisyphusSandGarden(Canvas canvas, int w, int h, long nowMs) {
            if (sandTableBaseBmp != null) canvas.drawBitmap(sandTableBaseBmp, 0, 0, bmpPaint);

            float cx = w * 0.5f;
            float cy = h * 0.48f;
            float sandR = Math.min(w, h) * 0.415f * 0.93f;

            // Continuous meditative parametric curve driven by real time!
            double tNow = (nowMs % 3600000L) / 1000.0; // continuous seconds within the hour
            double spanSec = 110.0; // visible carved sand history trails smoothly over ~2 minutes!

            for (int i = 0; i < TRAIL_POINTS; i++) {
                float frac = i / (float) (TRAIL_POINTS - 1);
                double t = tNow - (1.0 - frac) * spanSec;
                // Hypnotic rose-lotus Sisyphus mandala path (slow radial breathing + golden-ratio drift)
                double theta = t * 0.26;
                double rNorm = 0.16 + 0.78 * (0.5 + 0.5 * Math.sin(theta * 0.381966 + 0.5 * Math.sin(theta * 0.11)));
                trailX[i] = cx + (float) (Math.cos(theta) * rNorm * sandR);
                trailY[i] = cy + (float) (Math.sin(theta) * rNorm * sandR);
            }

            // Draw carved Zen sand grooves in two passes:
            // Pass 1: directional warm highlight ridge (offset slightly bottom-right)
            // Pass 2: deep carved trough shadow (centered)
            stroke.setStrokeWidth(Ui.uf(13f));
            for (int i = 1; i < TRAIL_POINTS; i++) {
                float age = i / (float) TRAIL_POINTS; // 0=faint old groove, 1=fresh sharp groove right behind sphere
                int hiA = (int) (age * age * 68f);
                if (hiA > 2) {
                    stroke.setColor(Color.argb(hiA, 255, 245, 228));
                    canvas.drawLine(trailX[i - 1] + Ui.uf(2.5f), trailY[i - 1] + Ui.uf(2.5f),
                            trailX[i] + Ui.uf(2.5f), trailY[i] + Ui.uf(2.5f), stroke);
                }
            }
            stroke.setStrokeWidth(Ui.uf(9f));
            for (int i = 1; i < TRAIL_POINTS; i++) {
                float age = i / (float) TRAIL_POINTS;
                int shA = (int) (age * age * 140f);
                if (shA > 2) {
                    stroke.setColor(Color.argb(shA, 6, 8, 12));
                    canvas.drawLine(trailX[i - 1], trailY[i - 1], trailX[i], trailY[i], stroke);
                }
            }

            // Mirror-polished rolling steel sphere at the leading head of the carved groove!
            float bx = trailX[TRAIL_POINTS - 1];
            float by = trailY[TRAIL_POINTS - 1];
            float ballR = Ui.uf(22f);

            // Soft cast shadow in the sand
            p.setShader(null);
            p.setColor(0x99000000);
            canvas.drawCircle(bx + Ui.uf(6f), by + Ui.uf(8f), ballR * 1.05f, p);

            // Mirror-chrome sphere with environment specular catchlight
            p.setShader(new RadialGradient(bx - ballR * 0.35f, by - ballR * 0.35f, ballR * 1.35f,
                    new int[]{0xFFFFFFFF, theme.orbLit, theme.orbDark, 0xFF141820},
                    new float[]{0f, 0.25f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(bx, by, ballR, p);
            p.setShader(null);

            // Subtle glowing Hour & Minute light orbs orbiting smoothly on the outer bronze rim!
            int hour = cal.get(Calendar.HOUR);
            int minute = cal.get(Calendar.MINUTE);
            float sec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f;
            double hrAng = Math.toRadians((hour + minute / 60.0) * 30.0 - 90.0);
            double minAng = Math.toRadians((minute + sec / 60.0) * 6.0 - 90.0);
            float rimR = Math.min(w, h) * 0.415f * 1.022f;

            drawRimBeacon(canvas, cx + (float) Math.cos(hrAng) * rimR, cy + (float) Math.sin(hrAng) * rimR, Ui.uf(10f), theme.accentColor);
            drawRimBeacon(canvas, cx + (float) Math.cos(minAng) * rimR, cy + (float) Math.sin(minAng) * rimR, Ui.uf(6.5f), 0xFFFFFFFF);
        }

        private void drawRimBeacon(Canvas c, float x, float y, float r, int color) {
            p.setShader(new RadialGradient(x, y, r * 2.8f,
                    new int[]{Color.argb(180, Color.red(color), Color.green(color), Color.blue(color)), 0x00000000},
                    null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 2.8f, p);
            p.setShader(null);
            p.setColor(color);
            c.drawCircle(x, y, r, p);
        }

        private float angleDiff(float a, float b) {
            float d = (b - a) % 360f;
            if (d > 180f) d -= 360f;
            if (d < -180f) d += 360f;
            return d;
        }

        private float moveAngleSmooth(float current, float target, float factor) {
            return current + angleDiff(current, target) * factor;
        }

        private int lerpColor(int a, int b, float t) {
            float k = Ui.clamp01(t);
            int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * k);
            int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * k);
            int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k);
            return Color.rgb(r, g, bl);
        }
    }
}
