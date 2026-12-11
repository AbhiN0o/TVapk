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
import android.text.format.DateFormat;
import android.view.Choreographer;
import android.view.View;
import android.widget.FrameLayout;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Five Curated, Zero-Lag, Interactive Dark-Luxury Screensavers (Pure 2D + Pre-Baked Bitmaps):
 *   0. QLOCKTWO Word Monolith     — Fixed live word clock + smooth letter fades + 60s perimeter sweep
 *                                   (OK toggles live Big-Matrix Seconds inside the letter grid!)
 *   1. Interactive Solar System   — Big pre-baked textured planets + clear H/M/S chronometer
 *                                   (OK zooms into Giant Planet Close-Up Tour with telemetry!)
 *   2. ClockClock 24 Matrix       — 24 obsidian micro-dials / 48 choreographed hands forming time
 *                                   (OK triggers an instant kinetic choreography wave!)
 *   3. Grand Complication 3D Watch— Detailed skeleton caliber, exposed 1..31 date ring & tourbillon
 *                                   (OK toggles 1.88x Horologist Macro Tourbillon Loupe Zoom!)
 *   4. Chrono Chain Reaction 2.0  — Heavy dark steel/brass kinetic machine with seesaw, chimes,
 *                                   360° loop, 14 dominoes, sparks & catapult (OK fires Turbo Surge!)
 *
 * Controls inside screensaver:
 *   Left / Right : Switch between the 5 screensavers
 *   Up / Down    : Cycle finish / camera view
 *   OK / Enter   : Interact (Zoom / Seconds / Wave / Turbo Surge)
 *   Back         : Return Home
 */
final class LivingArtView extends FrameLayout implements Choreographer.FrameCallback {

    static final int MODE_QLOCKTWO = 0;
    static final int MODE_SOLAR_INTERACTIVE = 1;
    static final int MODE_CLOCKCLOCK = 2;
    static final int MODE_GRAND_WATCH = 3;
    static final int MODE_CHAIN_REACTION = 4;

    static final String[] MODE_NAMES = {
            "QLOCKTWO Word Monolith",
            "Interactive Solar System",
            "ClockClock 24 Matrix",
            "Grand Complication 3D Watch",
            "Chrono Chain Reaction 2.0"
    };

    static final String[] FINISH_NAMES = {
            "Obsidian & Platinum",
            "Warm Bronze & Gold",
            "Titanium & Ice Blue"
    };

    private int mode;
    private int finish;

    private final StageView stage;
    private final MechanicalWatchView watchView;
    private final HudView hud;

    private boolean running;
    private long startNanos;
    private float toastAlpha;
    private String toastLabel = "";
    private long toastUntilMs;

    LivingArtView(Context c, int mode, int finish) {
        super(c);
        this.mode = Math.floorMod(mode, MODE_NAMES.length);
        this.finish = Math.floorMod(finish, FINISH_NAMES.length);
        setBackgroundColor(0xFF04060A);
        setClipChildren(false);

        stage = new StageView(c);
        addView(stage, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        watchView = new MechanicalWatchView(c, this.finish);
        watchView.setVisibility(GONE);
        addView(watchView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        hud = new HudView(c);
        addView(hud, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        applyMode();
    }

    int currentMode() { return mode; }
    int currentFinish() { return finish; }

    void cycleMode(int dir) {
        mode = Math.floorMod(mode + dir, MODE_NAMES.length);
        applyMode();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + okHintForMode());
    }

    void cycleFinish(int dir) {
        finish = Math.floorMod(finish + dir, FINISH_NAMES.length);
        watchView.setFinish(finish);
        stage.onConfigChanged();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + FINISH_NAMES[finish]);
    }

    /** Interactive OK action tailored to whichever of the 5 screensavers is showing! */
    void onInteractOk() {
        if (mode == MODE_QLOCKTWO) {
            boolean bigSec = stage.toggleQlockSeconds();
            showBanner(bigSec ? "QLOCKTWO: Live Big-Seconds Matrix" : "QLOCKTWO: Poetic Word Mode");
        } else if (mode == MODE_SOLAR_INTERACTIVE) {
            String focusName = stage.cycleSolarFocus();
            showBanner("Solar Focus: " + focusName);
        } else if (mode == MODE_CLOCKCLOCK) {
            stage.triggerClockWave();
            showBanner("ClockClock: Kinetic Wave Triggered");
        } else if (mode == MODE_GRAND_WATCH) {
            boolean zoomed = watchView.toggleMacroZoom();
            showBanner(zoomed ? "Macro Loupe: 6 o'clock Flying Tourbillon" : "Full Grand Complication Caliber");
        } else if (mode == MODE_CHAIN_REACTION) {
            stage.triggerChainSurge();
            showBanner("Chain Reaction: Turbo Cascade Launched!");
        }
    }

    private String okHintForMode() {
        switch (mode) {
            case MODE_QLOCKTWO: return "OK: Seconds Grid";
            case MODE_SOLAR_INTERACTIVE: return "OK: Planet Close-Up";
            case MODE_CLOCKCLOCK: return "OK: Trigger Wave";
            case MODE_GRAND_WATCH: return "OK: Tourbillon Zoom";
            default: return "OK: Turbo Surge";
        }
    }

    private void applyMode() {
        if (mode == MODE_GRAND_WATCH) {
            stage.setVisibility(GONE);
            watchView.setVisibility(VISIBLE);
            watchView.setFinish(finish);
            if (running) watchView.start();
        } else {
            watchView.stop();
            watchView.setVisibility(GONE);
            stage.setVisibility(VISIBLE);
            stage.onConfigChanged();
        }
        hud.invalidate();
    }

    private void showBanner(String s) {
        toastLabel = s;
        toastUntilMs = System.currentTimeMillis() + 2800L;
        toastAlpha = 1f;
        hud.invalidate();
    }

    void start() {
        if (running) return;
        running = true;
        startNanos = System.nanoTime();
        applyMode();
        showBanner(MODE_NAMES[mode] + "   \u00B7   \u2190/\u2192 Switch   \u00B7   " + okHintForMode());
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        running = false;
        watchView.stop();
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        stage.release();
        super.onDetachedFromWindow();
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        double elapsed = (frameTimeNanos - startNanos) / 1_000_000_000.0;
        if (mode != MODE_GRAND_WATCH) {
            if (mode == MODE_QLOCKTWO || mode == MODE_CLOCKCLOCK) {
                stage.setRotationY((float) (Math.sin(elapsed * 0.20) * 4.5));
                stage.setRotationX((float) (Math.cos(elapsed * 0.16) * 3.0));
            } else {
                stage.setRotationY(0f);
                stage.setRotationX(0f);
            }
            stage.tick(elapsed);
        }
        hud.tick();
        Choreographer.getInstance().postFrameCallback(this);
    }

    // ================================================================== Quiet Corner HUD & Switch Banner

    private final class HudView extends View {
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint secPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint pillBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillText = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF pillRect = new RectF();

        private long lastSec = -1;
        private String hmStr = "";
        private String secStr = "";
        private String dateStr = "";

        HudView(Context c) {
            super(c);
            timePaint.setTypeface(Fonts.light());
            timePaint.setTextSize(Ui.uf(66f));
            timePaint.setColor(0xE0FFFFFF);

            secPaint.setTypeface(Fonts.semibold());
            secPaint.setTextSize(Ui.uf(26f));
            secPaint.setColor(0x98FFFFFF);

            datePaint.setTypeface(Fonts.regular());
            datePaint.setTextSize(Ui.uf(18f));
            datePaint.setLetterSpacing(0.14f);
            datePaint.setColor(0x78FFFFFF);

            pillRim.setStyle(Paint.Style.STROKE);
            pillRim.setStrokeWidth(Ui.uf(1.2f));
            pillText.setTypeface(Fonts.semibold());
            pillText.setTextSize(Ui.uf(21f));
            pillText.setTextAlign(Paint.Align.CENTER);
            refreshSec();
        }

        void tick() {
            boolean need = refreshSec();
            long rem = toastUntilMs - System.currentTimeMillis();
            if (rem > 0) {
                float target = rem < 500 ? rem / 500f : 1f;
                if (Math.abs(target - toastAlpha) > 0.01f) {
                    toastAlpha = target;
                    need = true;
                }
            } else if (toastAlpha > 0f) {
                toastAlpha = 0f;
                need = true;
            }
            if (need) invalidate();
        }

        private boolean refreshSec() {
            long s = System.currentTimeMillis() / 1000L;
            if (s == lastSec) return false;
            lastSec = s;
            Date now = new Date();
            boolean h24 = DateFormat.is24HourFormat(getContext());
            hmStr = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(now);
            secStr = new SimpleDateFormat(":ss", Locale.getDefault()).format(now);
            dateStr = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now).toUpperCase(Locale.getDefault());
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            float padX = Ui.uf(64f);
            float botY = h - Ui.uf(48f);

            // Show crisp bottom-left HH:MM:SS on all modes (subtle on QLOCKTWO/ChainReaction which also display time)
            int alpha = (mode == MODE_CHAIN_REACTION) ? 140 : 225;
            timePaint.setAlpha(alpha);
            secPaint.setAlpha((int) (alpha * 0.65f));
            float hmW = timePaint.measureText(hmStr);
            canvas.drawText(hmStr, padX, botY - Ui.uf(26f), timePaint);
            canvas.drawText(secStr, padX + hmW + Ui.uf(4f), botY - Ui.uf(30f), secPaint);
            canvas.drawText(dateStr, padX + Ui.uf(2f), botY, datePaint);

            String cap = MODE_NAMES[mode].toUpperCase(Locale.getDefault()) + "   \u00B7   " + okHintForMode().toUpperCase(Locale.getDefault());
            float cw = datePaint.measureText(cap);
            canvas.drawText(cap, w - padX - cw, botY, datePaint);

            if (toastAlpha > 0.01f && !toastLabel.isEmpty()) {
                float tw = pillText.measureText(toastLabel);
                float pw = tw + Ui.uf(58f);
                float ph = Ui.uf(48f);
                float left = (w - pw) * 0.5f;
                float top = Ui.uf(38f);
                pillRect.set(left, top, left + pw, top + ph);
                pillBg.setColor(Color.argb((int) (198 * toastAlpha), 8, 10, 16));
                canvas.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, pillBg);
                pillRim.setColor(Color.argb((int) (72 * toastAlpha), 255, 255, 255));
                canvas.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, pillRim);
                pillText.setColor(Color.argb((int) (245 * toastAlpha), 255, 255, 255));
                Paint.FontMetrics fm = pillText.getFontMetrics();
                canvas.drawText(toastLabel, w * 0.5f, top + ph * 0.5f - (fm.ascent + fm.descent) * 0.5f, pillText);
            }
        }
    }

    // ================================================================== Stage Rendering Engine

    private final class StageView extends View {

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF rectF = new RectF();
        private final Path path = new Path();
        private final Calendar cal = Calendar.getInstance();

        private double elapsedSec;
        private double lastFrameSec;
        private int lastW, lastH;

        // ---- 0. QLOCKTWO ----
        private final String[] QLOCK_ROWS = {
                "ITLISASAMPM",
                "ACQUARTERDC",
                "TWENTYFIVEX",
                "HALFSTENFTO",
                "PASTERUNINE",
                "ONESIXTHREE",
                "FOURFIVETWO",
                "EIGHTELEVEN",
                "SEVENTWELVE",
                "TENSEOCLOCK"
        };
        private Bitmap qlockSlabBmp;
        private final float[][] qlockAlpha = new float[10][11];
        private boolean qlockBigSeconds = false;

        // ---- 1. INTERACTIVE SOLAR SYSTEM (Big Pre-Baked Textured Planets + Close-Up Tour!) ----
        private final String[] SOLAR_FOCUS_NAMES = {
                "Full Solar System", "Earth & Moon", "Saturn & Cassini Rings", "Jupiter & Red Spot", "Mars", "Solar Corona"
        };
        private final String[] SOLAR_SPECS = {
                "HOUR: GOLDEN AXIS   \u00B7   MINUTE: EARTH ORBIT   \u00B7   SECOND: COMET",
                "EARTH  \u00B7  149.6M KM FROM SUN  \u00B7  12,742 KM DIA  \u00B7  29.8 KM/S",
                "SATURN  \u00B7  1.43B KM FROM SUN  \u00B7  116,460 KM DIA  \u00B7  9.7 KM/S",
                "JUPITER  \u00B7  778.5M KM FROM SUN  \u00B7  139,820 KM DIA  \u00B7  13.1 KM/S",
                "MARS  \u00B7  227.9M KM FROM SUN  \u00B7  6,779 KM DIA  \u00B7  24.1 KM/S",
                "SOL  \u00B7  G2V MAIN SEQUENCE  \u00B7  1.39M KM DIA  \u00B7  5,778 K SURFACE"
        };
        private Bitmap solarBgBmp;
        private Bitmap texSun, texVenus, texEarth, texMars, texJupiter, texSaturn;
        private int solarFocusIdx = 0; // 0=Full System, 1=Earth, 2=Saturn, 3=Jupiter, 4=Mars, 5=Sun
        private float solarZoom = 0f;  // Smoothly eases 0 (full system) <-> 1 (giant close-up!)

        // ---- 2. CLOCKCLOCK 24 ----
        private Bitmap clockSlabBmp;
        private final float[] handA = new float[24];
        private final float[] handB = new float[24];
        private boolean handsInit;
        private double manualWaveUntil = -1.0;

        // ---- 4. CHRONO CHAIN REACTION 2.0 (Heavy Dark Industrial Kinetic Machine!) ----
        private Bitmap chainBgBmp;
        private Bitmap driveGearBigBmp, driveGearSmallBmp;
        private static final int MAX_SPARKS = 48;
        private final float[] spX = new float[MAX_SPARKS];
        private final float[] spY = new float[MAX_SPARKS];
        private final float[] spVx = new float[MAX_SPARKS];
        private final float[] spVy = new float[MAX_SPARKS];
        private final float[] spLife = new float[MAX_SPARKS];
        private int spNext = 0;
        private static final int MAX_SHOCKS = 14;
        private final float[] shX = new float[MAX_SHOCKS];
        private final float[] shY = new float[MAX_SHOCKS];
        private final float[] shAge = new float[MAX_SHOCKS];
        private final int[] shCol = new int[MAX_SHOCKS];
        private int shNext = 0;
        private int lastDomHit = -1;
        private int lastChimeHit = -1;
        private final long[] surgeStarts = new long[4];
        private int surgeIdx = 0;

        StageView(Context c) {
            super(c);
            setCameraDistance(Ui.uf(5400f));
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < MAX_SHOCKS; i++) shAge[i] = 99f;
            for (int i = 0; i < MAX_SPARKS; i++) spLife[i] = 0f;
        }

        boolean toggleQlockSeconds() {
            qlockBigSeconds = !qlockBigSeconds;
            invalidate();
            return qlockBigSeconds;
        }

        String cycleSolarFocus() {
            solarFocusIdx = (solarFocusIdx + 1) % SOLAR_FOCUS_NAMES.length;
            return SOLAR_FOCUS_NAMES[solarFocusIdx];
        }

        void triggerClockWave() {
            manualWaveUntil = elapsedSec + 7.5;
        }

        void triggerChainSurge() {
            long now = System.currentTimeMillis();
            for (int i = 0; i < 3; i++) {
                surgeStarts[surgeIdx] = now - i * 420L;
                surgeIdx = (surgeIdx + 1) % surgeStarts.length;
            }
        }

        void tick(double elapsed) {
            this.elapsedSec = elapsed;
            invalidate();
        }

        void onConfigChanged() {
            handsInit = false;
            rebuildCaches();
            invalidate();
        }

        void release() {
            Bitmap[] all = {qlockSlabBmp, solarBgBmp, texSun, texVenus, texEarth, texMars,
                    texJupiter, texSaturn, clockSlabBmp, chainBgBmp, driveGearBigBmp, driveGearSmallBmp};
            for (Bitmap b : all) if (b != null) b.recycle();
            qlockSlabBmp = null; solarBgBmp = null; texSun = null; texVenus = null;
            texEarth = null; texMars = null; texJupiter = null; texSaturn = null;
            clockSlabBmp = null; chainBgBmp = null; driveGearBigBmp = null; driveGearSmallBmp = null;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            lastW = w;
            lastH = h;
            rebuildCaches();
        }

        private void rebuildCaches() {
            release();
            if (lastW <= 0 || lastH <= 0) return;
            if (mode == MODE_QLOCKTWO) {
                qlockSlabBmp = bakeQlockSlab(lastW, lastH);
            } else if (mode == MODE_SOLAR_INTERACTIVE) {
                solarBgBmp = bakeStarfieldBg(lastW, lastH);
                texSun = bakePlanetSun(240);
                texVenus = bakePlanetBanded(140, 0xFFF2D49C, 0xFFC48C46, 0xFF5A3614, false, 101);
                texEarth = bakePlanetEarth(160);
                texMars = bakePlanetBanded(140, 0xFFE68A62, 0xFFA64628, 0xFF3E140B, false, 202);
                texJupiter = bakePlanetBanded(210, 0xFFF2DFC4, 0xFFC28C5C, 0xFF5E3B26, true, 303);
                texSaturn = bakePlanetBanded(180, 0xFFF4E4BE, 0xFFC4A874, 0xFF5E4A2E, false, 404);
            } else if (mode == MODE_CLOCKCLOCK) {
                clockSlabBmp = bakeClockClockSlab(lastW, lastH);
            } else if (mode == MODE_CHAIN_REACTION) {
                chainBgBmp = bakeChainWorkshopBg(lastW, lastH);
                int gBig = Ui.u(150);
                int gSm = Ui.u(96);
                driveGearBigBmp = bakeMachinedGear(gBig, 26, 5, accentPrimary(), 0xFF282E3A);
                driveGearSmallBmp = bakeMachinedGear(gSm, 16, 4, 0xFFD8E0EC, 0xFF343B48);
            }
        }

        private int accentPrimary() {
            if (finish == 1) return 0xFFE8B872;
            if (finish == 2) return 0xFF72C8FF;
            return 0xFFE0E8F4;
        }

        private int accentWarm() {
            if (finish == 1) return 0xFFFF964F;
            if (finish == 2) return 0xFF42E2FF;
            return 0xFFFFD088;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float dt = (float) Math.min(0.05, Math.max(0.004, elapsedSec - lastFrameSec));
            lastFrameSec = elapsedSec;
            long nowMs = System.currentTimeMillis();
            cal.setTimeInMillis(nowMs);

            if (mode == MODE_QLOCKTWO) {
                drawQlocktwo(canvas, w, h, nowMs, dt);
            } else if (mode == MODE_SOLAR_INTERACTIVE) {
                drawInteractiveSolar(canvas, w, h, nowMs, dt);
            } else if (mode == MODE_CLOCKCLOCK) {
                drawClockClock24(canvas, w, h, nowMs);
            } else if (mode == MODE_CHAIN_REACTION) {
                drawChainReaction2(canvas, w, h, nowMs, dt);
            }
        }

        // ==============================================================
        // 0. FIXED & INTERACTIVE QLOCKTWO WORD MONOLITH
        // ==============================================================

        private Bitmap bakeQlockSlab(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            int bg0 = finish == 1 ? 0xFF0A0705 : (finish == 2 ? 0xFF040810 : 0xFF050609);
            c.drawColor(bg0);

            float side = Math.min(w, h) * 0.78f;
            float left = (w - side) * 0.5f;
            float top = (h - side) * 0.47f;
            float cr = Ui.uf(22f);

            // Ambient gallery shadow
            mp.setColor(0xC0000000);
            c.drawRoundRect(left + Ui.uf(6f), top + Ui.uf(24f), left + side + Ui.uf(6f), top + side + Ui.uf(28f), cr, cr, mp);

            // Brushed dark obsidian / bronze / titanium monolith slab
            int sTop = finish == 1 ? 0xFF281C14 : (finish == 2 ? 0xFF141E2E : 0xFF171A22);
            int sBot = finish == 1 ? 0xFF120C08 : (finish == 2 ? 0xFF090E18 : 0xFF0B0D12);
            mp.setShader(new LinearGradient(left, top, left + side, top + side,
                    new int[]{sTop, sBot}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(left, top, left + side, top + side, cr, cr, mp);
            mp.setShader(null);

            sp.setColor(0x36FFFFFF);
            sp.setStrokeWidth(Ui.uf(1.5f));
            c.drawRoundRect(left + 1f, top + 1f, left + side - 1f, top + side - 1f, cr, cr, sp);
            return bmp;
        }

        private void drawQlocktwo(Canvas canvas, int w, int h, long nowMs, float dt) {
            if (qlockSlabBmp != null) canvas.drawBitmap(qlockSlabBmp, 0, 0, bmpPaint);

            float side = Math.min(w, h) * 0.78f;
            float left = (w - side) * 0.5f;
            float top = (h - side) * 0.47f;
            float cr = Ui.uf(22f);

            int hr = cal.get(Calendar.HOUR);
            int mn = cal.get(Calendar.MINUTE);
            int sc = cal.get(Calendar.SECOND);
            float exactSec = sc + cal.get(Calendar.MILLISECOND) / 1000f;
            int glowRgb = finish == 1 ? 0xFFFFE4BC : (finish == 2 ? 0xFFD4ECFF : 0xFFFFFFFF);
            int dimCol = finish == 1 ? 0x26D9B896 : 0x22FFFFFF;

            // Live 60-second luminous perimeter line gliding smoothly around the monolith bezel!
            drawPerimeterSecondSweep(canvas, left + Ui.uf(6f), top + Ui.uf(6f), side - Ui.uf(12f), exactSec / 60f, glowRgb);

            boolean[][] target = qlockBigSeconds ? qlockSecondsMatrix(sc) : qlockWordMatrix(hr, mn);

            float pad = side * 0.135f;
            float stepX = (side - 2f * pad) / 10f;
            float stepY = (side - 2f * pad) / 9f;

            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTextSize(side * 0.047f);
            Paint.FontMetrics fm = txt.getFontMetrics();
            float yOff = -(fm.ascent + fm.descent) * 0.5f;

            // Smooth per-letter fade transitions (zero sudden pop, feels like real warm LED diffusers!)
            float fadeRate = Math.min(1f, dt * 6.5f);
            for (int r = 0; r < 10; r++) {
                String rowStr = QLOCK_ROWS[r];
                float cy = top + pad + r * stepY;
                for (int col = 0; col < 11; col++) {
                    float goal = target[r][col] ? 1f : 0f;
                    qlockAlpha[r][col] += (goal - qlockAlpha[r][col]) * fadeRate;
                    float a = qlockAlpha[r][col];
                    float cx = left + pad + col * stepX;
                    String ch = String.valueOf(rowStr.charAt(col));

                    if (a > 0.04f) {
                        // Subtle breathing backlight halo
                        p.setColor(Color.argb((int) (a * 34f), Color.red(glowRgb), Color.green(glowRgb), Color.blue(glowRgb)));
                        canvas.drawCircle(cx, cy, stepX * 0.42f, p);
                        txt.setTypeface(a > 0.5f ? Fonts.semibold() : Fonts.light());
                        int alphaInt = (int) (34 + a * 221f);
                        txt.setColor((alphaInt << 24) | (glowRgb & 0x00FFFFFF));
                        canvas.drawText(ch, cx, cy + yOff, txt);
                    } else {
                        txt.setTypeface(Fonts.light());
                        txt.setColor(dimCol);
                        canvas.drawText(ch, cx, cy + yOff, txt);
                    }
                }
            }

            // 4 corner minute diamonds (+1..+4 minutes past the 5-minute mark)
            int extraMins = mn % 5;
            float jPad = side * 0.056f;
            float[][] corners = {
                    {left + jPad, top + jPad},
                    {left + side - jPad, top + jPad},
                    {left + side - jPad, top + side - jPad},
                    {left + jPad, top + side - jPad}
            };
            for (int i = 0; i < 4; i++) {
                boolean on = (i < extraMins);
                if (on) {
                    p.setColor(Color.argb(65, Color.red(glowRgb), Color.green(glowRgb), Color.blue(glowRgb)));
                    canvas.drawCircle(corners[i][0], corners[i][1], Ui.uf(11f), p);
                    p.setColor(glowRgb);
                } else {
                    p.setColor(dimCol);
                }
                canvas.drawCircle(corners[i][0], corners[i][1], Ui.uf(4.2f), p);
            }
        }

        private void drawPerimeterSecondSweep(Canvas c, float x, float y, float s, float frac01, int rgb) {
            float totalLen = s * 4f;
            float drawLen = frac01 * totalLen;
            st.setColor(Color.argb(145, Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
            st.setStrokeWidth(Ui.uf(2.6f));
            // Trace clockwise starting from top-center!
            float[] xs = {x + s * 0.5f, x + s, x + s, x, x, x + s * 0.5f};
            float[] ys = {y, y, y + s, y + s, y, y};
            float[] segs = {s * 0.5f, s, s, s, s * 0.5f};
            float rem = drawLen;
            float headX = xs[0], headY = ys[0];
            for (int i = 0; i < 5 && rem > 0f; i++) {
                float take = Math.min(rem, segs[i]);
                float ratio = take / segs[i];
                float ex = xs[i] + (xs[i + 1] - xs[i]) * ratio;
                float ey = ys[i] + (ys[i + 1] - ys[i]) * ratio;
                c.drawLine(xs[i], ys[i], ex, ey, st);
                headX = ex; headY = ey;
                rem -= take;
            }
            // Tiny glowing pulse bead at the live second tip
            p.setColor(Color.argb(110, Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
            c.drawCircle(headX, headY, Ui.uf(8f), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(headX, headY, Ui.uf(3.2f), p);
        }

        /** Authentic QLOCKTWO Big-Seconds 5x7 dot-matrix rendered directly inside the 11x10 letter grid! */
        private boolean[][] qlockSecondsMatrix(int sec) {
            final int[][] font = {
                    {0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110}, // 0
                    {0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110}, // 1
                    {0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111}, // 2
                    {0b01110, 0b10001, 0b00001, 0b00110, 0b00001, 0b10001, 0b01110}, // 3
                    {0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010}, // 4
                    {0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110}, // 5
                    {0b00110, 0b01000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110}, // 6
                    {0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000}, // 7
                    {0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110}, // 8
                    {0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00010, 0b01100}  // 9
            };
            boolean[][] m = new boolean[10][11];
            int d0 = (sec / 10) % 10;
            int d1 = sec % 10;
            for (int r = 0; r < 7; r++) {
                for (int c = 0; c < 5; c++) {
                    if (((font[d0][r] >> (4 - c)) & 1) != 0) m[r + 1][c] = true;
                    if (((font[d1][r] >> (4 - c)) & 1) != 0) m[r + 1][c + 6] = true;
                }
            }
            return m;
        }

        private boolean[][] qlockWordMatrix(int hour12, int minute) {
            boolean[][] m = new boolean[10][11];
            mark(m, 0, 0, 2); // IT
            mark(m, 0, 3, 2); // IS
            int bucket = (minute / 5) * 5;
            int displayHour = hour12 % 12;
            if (bucket >= 35) displayHour = (displayHour + 1) % 12;

            switch (bucket) {
                case 0:  mark(m, 9, 5, 6); break;                          // OCLOCK
                case 5:  mark(m, 2, 6, 4); mark(m, 4, 0, 4); break;        // FIVE PAST
                case 10: mark(m, 3, 5, 3); mark(m, 4, 0, 4); break;        // TEN PAST
                case 15: mark(m, 1, 0, 1); mark(m, 1, 2, 7); mark(m, 4, 0, 4); break; // A QUARTER PAST
                case 20: mark(m, 2, 0, 6); mark(m, 4, 0, 4); break;        // TWENTY PAST
                case 25: mark(m, 2, 0, 10); mark(m, 4, 0, 4); break;       // TWENTYFIVE PAST
                case 30: mark(m, 3, 0, 4); mark(m, 4, 0, 4); break;        // HALF PAST
                case 35: mark(m, 2, 0, 10); mark(m, 3, 9, 2); break;       // TWENTYFIVE TO
                case 40: mark(m, 2, 0, 6); mark(m, 3, 9, 2); break;        // TWENTY TO
                case 45: mark(m, 1, 0, 1); mark(m, 1, 2, 7); mark(m, 3, 9, 2); break; // A QUARTER TO
                case 50: mark(m, 3, 5, 3); mark(m, 3, 9, 2); break;        // TEN TO
                case 55: mark(m, 2, 6, 4); mark(m, 3, 9, 2); break;        // FIVE TO
                default: break;
            }
            switch (displayHour) {
                case 0:  mark(m, 8, 5, 6); break; // TWELVE
                case 1:  mark(m, 5, 0, 3); break; // ONE
                case 2:  mark(m, 6, 8, 3); break; // TWO
                case 3:  mark(m, 5, 6, 5); break; // THREE
                case 4:  mark(m, 6, 0, 4); break; // FOUR
                case 5:  mark(m, 6, 4, 4); break; // FIVE
                case 6:  mark(m, 5, 3, 3); break; // SIX
                case 7:  mark(m, 8, 0, 5); break; // SEVEN
                case 8:  mark(m, 7, 0, 5); break; // EIGHT
                case 9:  mark(m, 4, 7, 4); break; // NINE
                case 10: mark(m, 9, 0, 3); break; // TEN
                case 11: mark(m, 7, 5, 6); break; // ELEVEN
                default: break;
            }
            return m;
        }

        private void mark(boolean[][] m, int row, int col, int len) {
            for (int i = 0; i < len && col + i < 11; i++) m[row][col + i] = true;
        }

        // ==============================================================
        // 1. INTERACTIVE SOLAR SYSTEM (Big Detailed Planets + OK Close-Up Tour!)
        // ==============================================================

        private Bitmap bakeStarfieldBg(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            int cMid = finish == 1 ? 0xFF140D0A : (finish == 2 ? 0xFF061024 : 0xFF070A12);
            mp.setShader(new RadialGradient(w * 0.5f, h * 0.48f, Math.max(w, h) * 0.62f,
                    new int[]{cMid, 0xFF020307, 0xFF000000}, new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, mp);
            mp.setShader(null);
            int s = 5519;
            for (int i = 0; i < 420; i++) {
                s = nextRand(s);
                float x = ((s >>> 8) & 0xFFFF) / 65535f * w;
                s = nextRand(s);
                float y = ((s >>> 8) & 0xFFFF) / 65535f * h;
                s = nextRand(s);
                float rnd = ((s >>> 8) & 0xFF) / 255f;
                int a = 42 + ((s >>> 16) & 0xB8);
                mp.setColor(Color.argb(a, 232, 240, 255));
                c.drawCircle(x, y, 0.5f + rnd * rnd * 1.5f, mp);
            }
            return bmp;
        }

        /** Pre-bakes a lush textured solar sphere with granulated surface & glowing limb. */
        private Bitmap bakePlanetSun(int s) {
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            int[] px = new int[s * s];
            float half = s * 0.5f;
            float r = half * 0.94f;
            for (int y = 0; y < s; y++) {
                float dy = (y - half) / r;
                int row = y * s;
                for (int x = 0; x < s; x++) {
                    float dx = (x - half) / r;
                    float d2 = dx * dx + dy * dy;
                    if (d2 > 1f) continue;
                    float d = (float) Math.sqrt(d2);
                    float edge = Noise.smoothstep(1f, 0.94f, d);
                    float gran = Noise.fbm(dx * 5.2f + 3f, dy * 5.2f + 2f, 3, 701);
                    float limb = 1f - d * d * 0.45f;
                    int rr = Math.min(255, (int) (255 * limb + 30 * gran));
                    int gg = Math.min(255, (int) ((165 + 75 * gran) * limb));
                    int bb = Math.min(255, (int) ((55 + 95 * gran) * limb * limb));
                    px[row + x] = (((int) (edge * 255f)) << 24) | (rr << 16) | (gg << 8) | bb;
                }
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s);
            return bmp;
        }

        /** Pre-bakes a high-detail Earth with deep oceans, emerald continents, polar ice & swirling clouds! */
        private Bitmap bakePlanetEarth(int s) {
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            int[] px = new int[s * s];
            float half = s * 0.5f, r = half * 0.94f;
            for (int y = 0; y < s; y++) {
                float dy = (y - half) / r;
                int row = y * s;
                for (int x = 0; x < s; x++) {
                    float dx = (x - half) / r;
                    float d2 = dx * dx + dy * dy;
                    if (d2 > 1f) continue;
                    float d = (float) Math.sqrt(d2);
                    float z = (float) Math.sqrt(Math.max(0f, 1f - d2));
                    float edge = Noise.smoothstep(1f, 0.94f, d);

                    // 3D directional lighting from top-left + subtle blue atmospheric rim
                    float ndl = Ui.clamp01(-dx * 0.48f - dy * 0.38f + z * 0.78f);
                    float land = Noise.fbm(dx * 2.8f + 1.4f, dy * 2.8f + 0.8f, 4, 811);
                    float clouds = Noise.fbm(dx * 4.2f - 2.1f, dy * 3.4f + 4.5f, 3, 919);

                    int cr, cg, cb;
                    if (Math.abs(dy) > 0.78f + (land - 0.5f) * 0.14f) {
                        cr = 225; cg = 238; cb = 250; // Polar ice
                    } else if (land > 0.53f) {
                        cr = 46; cg = 118; cb = 74;   // Continents
                    } else {
                        cr = 18; cg = 74; cb = 148;   // Deep ocean
                    }
                    float cMask = Noise.smoothstep(0.54f, 0.76f, clouds) * 0.78f;
                    cr = (int) (cr + (242 - cr) * cMask);
                    cg = (int) (cg + (248 - cg) * cMask);
                    cb = (int) (cb + (255 - cb) * cMask);

                    float shade = 0.12f + 0.95f * ndl;
                    float atmo = (float) Math.pow(1f - z, 3.0) * 0.55f * (0.3f + 0.7f * ndl);
                    int rr = Math.min(255, (int) (cr * shade + 70 * atmo));
                    int gg = Math.min(255, (int) (cg * shade + 175 * atmo));
                    int bb = Math.min(255, (int) (cb * shade + 255 * atmo));
                    px[row + x] = (((int) (edge * 255f)) << 24) | (rr << 16) | (gg << 8) | bb;
                }
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s);
            return bmp;
        }

        /** Pre-bakes banded gas giants (Jupiter + Great Red Spot, Saturn) and terrestrial planets (Venus, Mars)! */
        private Bitmap bakePlanetBanded(int s, int hiRgb, int midRgb, int darkRgb, boolean redSpot, int seed) {
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            int[] px = new int[s * s];
            float half = s * 0.5f, r = half * 0.94f;
            int hr = (hiRgb >> 16) & 255, hg = (hiRgb >> 8) & 255, hb = hiRgb & 255;
            int mr = (midRgb >> 16) & 255, mg = (midRgb >> 8) & 255, mb = midRgb & 255;
            int dr = (darkRgb >> 16) & 255, dg = (darkRgb >> 8) & 255, db = darkRgb & 255;

            for (int y = 0; y < s; y++) {
                float dy = (y - half) / r;
                int row = y * s;
                for (int x = 0; x < s; x++) {
                    float dx = (x - half) / r;
                    float d2 = dx * dx + dy * dy;
                    if (d2 > 1f) continue;
                    float d = (float) Math.sqrt(d2);
                    float z = (float) Math.sqrt(Math.max(0f, 1f - d2));
                    float edge = Noise.smoothstep(1f, 0.94f, d);
                    float ndl = Ui.clamp01(-dx * 0.48f - dy * 0.36f + z * 0.78f);

                    float turb = Noise.fbm(dx * 3.0f, dy * 6.5f, 3, seed);
                    float band = 0.5f + 0.5f * (float) Math.sin(dy * 15.0f + turb * 3.2f);
                    float t = Ui.clamp01(band * 0.72f + turb * 0.28f);
                    int cr = t > 0.5f ? (int) (mr + (hr - mr) * (t - 0.5f) * 2f) : (int) (dr + (mr - dr) * t * 2f);
                    int cg = t > 0.5f ? (int) (mg + (hg - mg) * (t - 0.5f) * 2f) : (int) (dg + (mg - dg) * t * 2f);
                    int cb = t > 0.5f ? (int) (mb + (hb - mb) * (t - 0.5f) * 2f) : (int) (db + (mb - db) * t * 2f);

                    if (redSpot) {
                        float rx = (dx - 0.24f) / 0.24f;
                        float ry = (dy - 0.22f) / 0.13f;
                        float spot = Noise.smoothstep(1f, 0.2f, (float) Math.hypot(rx, ry));
                        cr = (int) (cr + (214 - cr) * spot);
                        cg = (int) (cg + (88 - cg) * spot);
                        cb = (int) (cb + (56 - cb) * spot);
                    }

                    float shade = 0.14f + 0.94f * ndl;
                    int rr = Math.min(255, (int) (cr * shade));
                    int gg = Math.min(255, (int) (cg * shade));
                    int bb = Math.min(255, (int) (cb * shade));
                    px[row + x] = (((int) (edge * 255f)) << 24) | (rr << 16) | (gg << 8) | bb;
                }
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s);
            return bmp;
        }

        private void drawInteractiveSolar(Canvas canvas, int w, int h, long nowMs, float dt) {
            if (solarBgBmp != null) canvas.drawBitmap(solarBgBmp, 0, 0, bmpPaint);

            // Smoothly animate between Full System (0) and Giant Close-Up Showcase (1)!
            float goalZoom = solarFocusIdx == 0 ? 0f : 1f;
            solarZoom += (goalZoom - solarZoom) * Math.min(1f, dt * 4.5f);

            int hr = cal.get(Calendar.HOUR);
            int mn = cal.get(Calendar.MINUTE);
            int sc = cal.get(Calendar.SECOND);
            float exactSec = sc + cal.get(Calendar.MILLISECOND) / 1000f;
            float exactMin = mn + exactSec / 60f;
            float exactHr = hr + exactMin / 60f;

            double hrAng = Math.toRadians(exactHr * 30.0 - 90.0);
            double minAng = Math.toRadians(exactMin * 6.0 - 90.0);
            double secAng = Math.toRadians(exactSec * 6.0 - 90.0);

            float cx = w * 0.50f;
            float cy = h * 0.47f;
            float maxRx = Math.min(w * 0.43f, h * 0.72f);
            // Up/Down finish also toggles tilt (finish 2 = Top-Down Astrolabe!)
            float tilt = (finish == 2) ? 0.76f : 0.54f;

            int brass = accentPrimary();
            int minCol = finish == 1 ? 0xFFF2B67A : 0xFF8CD8FF;
            int cometCol = accentWarm();

            // ---- A. Full Interactive Orrery View (fades smoothly back when zoomed into a giant planet) ----
            if (solarZoom < 0.98f) {
                canvas.save();
                float sysScale = 1f + solarZoom * 0.35f;
                canvas.scale(sysScale, sysScale, cx, cy);
                int sysAlpha = (int) ((1f - solarZoom) * 255f);

                float[] orbits = {0.26f, 0.43f, 0.60f, 0.78f, 0.92f, 1.00f};
                for (int i = 0; i < orbits.length; i++) {
                    float rx = maxRx * orbits[i];
                    float ry = rx * tilt;
                    rectF.set(cx - rx, cy - ry, cx + rx, cy + ry);
                    boolean isTime = (i == 0 || i == 1 || i == 5);
                    st.setColor(Color.argb((int) ((isTime ? 76 : 30) * (1f - solarZoom)),
                            Color.red(brass), Color.green(brass), Color.blue(brass)));
                    st.setStrokeWidth(Ui.uf(isTime ? 1.6f : 1.0f));
                    canvas.drawOval(rectF, st);
                }

                // 60 Celestial Notches + XII / III / VI / IX
                float outRx = maxRx * orbits[5];
                float outRy = outRx * tilt;
                txt.setTypeface(Fonts.editorial());
                txt.setTextSize(Ui.uf(21f));
                txt.setTextAlign(Paint.Align.CENTER);
                Paint.FontMetrics fm = txt.getFontMetrics();
                float tyOff = -(fm.ascent + fm.descent) * 0.5f;
                for (int i = 0; i < 60; i++) {
                    double a = Math.toRadians(i * 6.0 - 90.0);
                    boolean isHr = (i % 5 == 0);
                    boolean passed = (i <= sc);
                    float rIn = isHr ? 0.955f : 0.978f;
                    int al = (int) ((isHr ? (passed ? 200 : 88) : (passed ? 105 : 32)) * (1f - solarZoom));
                    st.setColor(Color.argb(al, Color.red(brass), Color.green(brass), Color.blue(brass)));
                    st.setStrokeWidth(Ui.uf(isHr ? 2.1f : 1.0f));
                    canvas.drawLine(cx + (float) Math.cos(a) * outRx * rIn, cy + (float) Math.sin(a) * outRy * rIn,
                            cx + (float) Math.cos(a) * outRx * 1.004f, cy + (float) Math.sin(a) * outRy * 1.004f, st);
                    if (i == 0 || i == 15 || i == 30 || i == 45) {
                        String roman = i == 0 ? "XII" : (i == 15 ? "III" : (i == 30 ? "VI" : "IX"));
                        txt.setColor(Color.argb((int) (175 * (1f - solarZoom)), Color.red(brass), Color.green(brass), Color.blue(brass)));
                        canvas.drawText(roman, cx + (float) Math.cos(a) * outRx * 1.068f,
                                cy + (float) Math.sin(a) * outRy * 1.068f + tyOff, txt);
                    }
                }

                // Minute Progress Arc (Orbit 1 = Earth!)
                float minRx = maxRx * orbits[1], minRy = minRx * tilt;
                rectF.set(cx - minRx, cy - minRy, cx + minRx, cy + minRy);
                st.setColor(Color.argb((int) (160 * (1f - solarZoom)), Color.red(minCol), Color.green(minCol), Color.blue(minCol)));
                st.setStrokeWidth(Ui.uf(2.8f));
                canvas.drawArc(rectF, -90f, exactMin * 6f, false, st);

                // Golden Hour Solar Axis (Sun -> Venus on Orbit 0!)
                float hrRx = maxRx * orbits[0], hrRy = hrRx * tilt;
                float hx = cx + (float) Math.cos(hrAng) * hrRx;
                float hy = cy + (float) Math.sin(hrAng) * hrRy;
                st.setColor(Color.argb((int) (175 * (1f - solarZoom)), Color.red(cometCol), Color.green(cometCol), Color.blue(cometCol)));
                st.setStrokeWidth(Ui.uf(3.4f));
                canvas.drawLine(cx, cy, hx, hy, st);

                // BIG Detailed Textured Planets Z-Sorted by Y!
                double[] angs = {hrAng, minAng, elapsedSec * 0.12 + 2.4, elapsedSec * 0.055 + 4.8, elapsedSec * 0.032 + 1.1, secAng};
                float[] bigRadii = {28f, 34f, 24f, 46f, 40f, 10f}; // MUCH BIGGER, bold planet sizes!
                Bitmap[] texs = {texVenus, texEarth, texMars, texJupiter, texSaturn, null};

                final float[] bx = new float[7], by = new float[7], br = new float[7];
                final int[] order = {0, 1, 2, 3, 4, 5, 6};
                bx[6] = cx; by[6] = cy; br[6] = Ui.uf(58f);
                for (int i = 0; i < 6; i++) {
                    float rx = maxRx * orbits[i], ry = rx * tilt;
                    bx[i] = cx + (float) Math.cos(angs[i]) * rx;
                    by[i] = cy + (float) Math.sin(angs[i]) * ry;
                    float dScale = 0.84f + 0.32f * ((float) Math.sin(angs[i]) * 0.5f + 0.5f);
                    br[i] = Ui.uf(bigRadii[i]) * dScale;
                }
                for (int i = 1; i < 7; i++) {
                    int k = order[i], j = i - 1;
                    while (j >= 0 && by[order[j]] > by[k]) { order[j + 1] = order[j]; j--; }
                    order[j + 1] = k;
                }

                // Second comet stardust tail
                for (int i = 34; i >= 1; i--) {
                    double a = secAng - i * 0.017;
                    float f = 1f - (i / 35f);
                    p.setColor(Color.argb((int) (f * f * 185f * (1f - solarZoom)),
                            Color.red(cometCol), Color.green(cometCol), Color.blue(cometCol)));
                    canvas.drawCircle(cx + (float) Math.cos(a) * outRx, cy + (float) Math.sin(a) * outRy, Ui.uf(1.4f + 4.0f * f), p);
                }

                bmpPaint.setAlpha(sysAlpha);
                for (int k = 0; k < 7; k++) {
                    int id = order[k];
                    if (id == 6) {
                        p.setColor(Color.argb((int) (46 * (1f - solarZoom)), 255, 200, 110));
                        canvas.drawCircle(cx, cy, br[6] * 1.9f, p);
                        drawPlanetBmp(canvas, texSun, cx, cy, br[6]);
                    } else if (id == 5) {
                        p.setColor(Color.argb((int) (130 * (1f - solarZoom)), Color.red(cometCol), Color.green(cometCol), Color.blue(cometCol)));
                        canvas.drawCircle(bx[5], by[5], Ui.uf(16f), p);
                        p.setColor(Color.argb(sysAlpha, 255, 255, 255));
                        canvas.drawCircle(bx[5], by[5], Ui.uf(5.2f), p);
                    } else {
                        if (id == 4) drawSaturnRings(canvas, bx[4], by[4], br[4], true, sysAlpha);
                        drawPlanetBmp(canvas, texs[id], bx[id], by[id], br[id]);
                        if (id == 4) drawSaturnRings(canvas, bx[4], by[4], br[4], false, sysAlpha);
                        if (id == 1) {
                            // Orbiting silver Moon around Earth!
                            double ma = elapsedSec * 1.6;
                            p.setColor(Color.argb(sysAlpha, 224, 234, 248));
                            canvas.drawCircle(bx[1] + (float) Math.cos(ma) * br[1] * 1.65f,
                                    by[1] + (float) Math.sin(ma) * br[1] * 0.85f, br[1] * 0.22f, p);
                        }
                    }
                }
                bmpPaint.setAlpha(255);
                canvas.restore();
            }

            // ---- B. GIANT PLANET CLOSE-UP SHOWCASE (when user presses OK!) ----
            if (solarZoom > 0.02f && solarFocusIdx > 0) {
                int focusAlpha = (int) (solarZoom * 255f);
                Bitmap heroTex = solarFocusIdx == 1 ? texEarth
                        : (solarFocusIdx == 2 ? texSaturn
                        : (solarFocusIdx == 3 ? texJupiter
                        : (solarFocusIdx == 4 ? texMars : texSun)));
                float heroR = Ui.uf(245f) * (0.76f + 0.24f * solarZoom);
                float heroX = w * 0.36f;
                float heroY = h * 0.46f + (float) Math.sin(elapsedSec * 0.6) * Ui.uf(10f);

                bmpPaint.setAlpha(focusAlpha);
                if (solarFocusIdx == 2) drawSaturnRings(canvas, heroX, heroY, heroR * 0.82f, true, focusAlpha);
                if (solarFocusIdx == 5) {
                    p.setColor(Color.argb((int) (48 * solarZoom), 255, 190, 90));
                    canvas.drawCircle(heroX, heroY, heroR * 1.42f, p);
                }
                drawPlanetBmp(canvas, heroTex, heroX, heroY, solarFocusIdx == 2 ? heroR * 0.82f : heroR);
                if (solarFocusIdx == 2) drawSaturnRings(canvas, heroX, heroY, heroR * 0.82f, false, focusAlpha);
                if (solarFocusIdx == 1) {
                    // Orbiting Moon in close-up!
                    double ma = elapsedSec * 0.7;
                    float mx = heroX + (float) Math.cos(ma) * heroR * 1.48f;
                    float my = heroY + (float) Math.sin(ma) * heroR * 0.56f;
                    p.setColor(Color.argb(focusAlpha, 224, 236, 248));
                    canvas.drawCircle(mx, my, Ui.uf(22f), p);
                }
                bmpPaint.setAlpha(255);

                // Clean iOS Dark Glass Telemetry Panel on the right side!
                float cardX = w * 0.58f;
                float cardY = h * 0.35f;
                txt.setTextAlign(Paint.Align.LEFT);
                txt.setTypeface(Fonts.displayBold());
                txt.setTextSize(Ui.uf(64f));
                txt.setColor(Color.argb(focusAlpha, 245, 248, 255));
                canvas.drawText(SOLAR_FOCUS_NAMES[solarFocusIdx], cardX, cardY, txt);

                txt.setTypeface(Fonts.regular());
                txt.setTextSize(Ui.uf(22f));
                txt.setColor(Color.argb((int) (focusAlpha * 0.72f), 196, 214, 238));
                canvas.drawText(SOLAR_SPECS[solarFocusIdx], cardX, cardY + Ui.uf(48f), txt);

                txt.setTypeface(Fonts.semibold());
                txt.setTextSize(Ui.uf(20f));
                txt.setColor(Color.argb((int) (focusAlpha * 0.55f), 255, 255, 255));
                canvas.drawText("PRESS OK FOR NEXT PLANET", cardX, cardY + Ui.uf(108f), txt);
            }
        }

        private void drawPlanetBmp(Canvas c, Bitmap bmp, float cx, float cy, float r) {
            if (bmp == null) return;
            rectF.set(cx - r, cy - r, cx + r, cy + r);
            c.drawBitmap(bmp, null, rectF, bmpPaint);
        }

        private void drawSaturnRings(Canvas c, float x, float y, float r, boolean backHalf, int alpha) {
            c.save();
            c.translate(x, y);
            c.rotate(-18f);
            rectF.set(-r * 2.28f, -r * 0.62f, r * 2.28f, r * 0.62f);
            st.setColor(Color.argb((int) (alpha * 0.56f), 218, 198, 158));
            st.setStrokeWidth(r * 0.22f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            rectF.set(-r * 1.75f, -r * 0.47f, r * 1.75f, r * 0.47f);
            st.setColor(Color.argb((int) (alpha * 0.78f), 244, 224, 184));
            st.setStrokeWidth(r * 0.24f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            c.restore();
        }

        // ==============================================================
        // 2. CLOCKCLOCK 24 KINETIC MATRIX (Dark Obsidian iOS Glass)
        // ==============================================================

        private Bitmap bakeClockClockSlab(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            c.drawColor(finish == 1 ? 0xFF080604 : (finish == 2 ? 0xFF040810 : 0xFF050609));

            float slabW = w * 0.78f;
            float slabH = h * 0.54f;
            float left = (w - slabW) * 0.5f;
            float top = (h - slabH) * 0.46f;
            float rad = Ui.uf(30f);

            mp.setColor(0xA8000000);
            c.drawRoundRect(left + Ui.uf(6f), top + Ui.uf(24f), left + slabW + Ui.uf(6f), top + slabH + Ui.uf(28f), rad, rad, mp);

            int sTop = finish == 1 ? 0xFF281C14 : (finish == 2 ? 0xFF142030 : 0xFF161A24);
            int sBot = finish == 1 ? 0xFF120C08 : (finish == 2 ? 0xFF090F1A : 0xFF0A0C12);
            mp.setShader(new LinearGradient(left, top, left + slabW * 0.4f, top + slabH,
                    new int[]{sTop, sBot}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(left, top, left + slabW, top + slabH, rad, rad, mp);
            mp.setShader(null);

            sp.setColor(0x38FFFFFF);
            sp.setStrokeWidth(Ui.uf(1.6f));
            c.drawRoundRect(left + 1f, top + 1f, left + slabW - 1f, top + slabH - 1f, rad, rad, sp);

            float cell = Math.min((slabW - Ui.uf(120f)) / 8.5f, (slabH - Ui.uf(70f)) / 3.15f);
            float dialR = cell * 0.44f;
            for (int d = 0; d < 24; d++) {
                float[] pos = dialCenter(d, w, slabH, top, cell);
                mp.setColor(0xFF0E1118);
                c.drawCircle(pos[0], pos[1], dialR, mp);
                sp.setColor(0x28FFFFFF);
                sp.setStrokeWidth(Ui.uf(1.3f));
                c.drawCircle(pos[0], pos[1], dialR, sp);
            }
            return bmp;
        }

        private float[] dialCenter(int idx, int w, float slabH, float top, float cell) {
            int digit = idx / 6, local = idx % 6, col = local % 2, row = local / 2;
            float groupGap = cell * 0.22f, colonGap = cell * 0.46f;
            float totalW = 8 * cell + 2 * groupGap + colonGap;
            float startX = (w - totalW) * 0.5f + cell * 0.5f;
            float startY = top + (slabH - 3 * cell) * 0.5f + cell * 0.5f;
            float x = startX + (digit * 2 + col) * cell;
            if (digit >= 1) x += groupGap;
            if (digit >= 2) x += colonGap;
            if (digit >= 3) x += groupGap;
            return new float[]{x, startY + row * cell};
        }

        private void drawClockClock24(Canvas canvas, int w, int h, long nowMs) {
            if (clockSlabBmp != null) canvas.drawBitmap(clockSlabBmp, 0, 0, bmpPaint);

            float slabW = w * 0.78f;
            float slabH = h * 0.54f;
            float top = (h - slabH) * 0.46f;
            float cell = Math.min((slabW - Ui.uf(120f)) / 8.5f, (slabH - Ui.uf(70f)) / 3.15f);
            float dialR = cell * 0.44f;

            boolean h24 = DateFormat.is24HourFormat(getContext());
            int hr = h24 ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR);
            if (!h24 && hr == 0) hr = 12;
            int mn = cal.get(Calendar.MINUTE);
            float exactSec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f;
            int[] digits = {hr / 10, hr % 10, mn / 10, mn % 10};

            boolean forcedWave = elapsedSec < manualWaveUntil;
            int choreo = forcedWave ? 1 : ((exactSec < 32f || exactSec >= 54f) ? 0 : (exactSec < 44f ? 1 : 2));
            float waveX = ((exactSec % 2.0f) / 2.0f) * 9.5f - 0.75f;
            float handLen = dialR * 0.84f;
            float handW = Math.max(Ui.uf(6f), dialR * 0.16f);
            int baseHand = finish == 1 ? 0xFFFFE6C2 : 0xFFF2F5FA;
            int accHand = accentWarm();

            for (int i = 0; i < 24; i++) {
                int digitIdx = i / 6, local = i % 6;
                int globalCol = digitIdx * 2 + (local % 2), row = local / 2;
                float targetA, targetB;
                if (choreo == 0) {
                    float[] pair = clockDigitAngles(digits[digitIdx], local);
                    targetA = pair[0]; targetB = pair[1];
                } else if (choreo == 1) {
                    float wv = (float) (elapsedSec * 52.0 + globalCol * 28.0 + row * 24.0);
                    targetA = wv; targetB = wv + 180f;
                } else {
                    float base = (float) Math.toDegrees(Math.atan2(row - 1.0f, globalCol - 3.5f)) + 90f;
                    float spin = (float) (elapsedSec * 58.0);
                    targetA = base + spin; targetB = base - spin + 180f;
                }
                if (!handsInit) { handA[i] = targetA; handB[i] = targetB; }
                else { handA[i] = moveAng(handA[i], targetA, 0.075f); handB[i] = moveAng(handB[i], targetB, 0.075f); }

                float[] pos = dialCenter(i, w, slabH, top, cell);
                float pulse = Math.max(0f, 1f - Math.abs(globalCol - waveX) * 0.75f);
                boolean isIdle = (choreo == 0 && Math.abs(angDiff(targetA, 225f)) < 2f && Math.abs(angDiff(targetB, 225f)) < 2f);
                int col = isIdle
                        ? Color.argb(56, Color.red(baseHand), Color.green(baseHand), Color.blue(baseHand))
                        : lerpColor(baseHand, accHand, pulse * 0.40f);

                drawClockHand(canvas, pos[0] + Ui.uf(2.5f), pos[1] + Ui.uf(3.5f), handA[i], handLen, handW, 0x4E000000);
                drawClockHand(canvas, pos[0] + Ui.uf(2.5f), pos[1] + Ui.uf(3.5f), handB[i], handLen, handW, 0x4E000000);
                drawClockHand(canvas, pos[0], pos[1], handA[i], handLen, handW, col);
                drawClockHand(canvas, pos[0], pos[1], handB[i], handLen, handW, col);
                p.setColor(col);
                canvas.drawCircle(pos[0], pos[1], handW * 0.50f, p);
            }
            handsInit = true;

            float breath = 0.35f + 0.65f * (float) (0.5 + 0.5 * Math.cos(exactSec * Math.PI * 2.0));
            p.setColor(Color.argb((int) (breath * 210f), Color.red(accHand), Color.green(accHand), Color.blue(accHand)));
            float midY = top + slabH * 0.5f;
            canvas.drawCircle(w * 0.5f, midY - cell * 0.42f, Ui.uf(6.5f), p);
            canvas.drawCircle(w * 0.5f, midY + cell * 0.42f, Ui.uf(6.5f), p);
        }

        private void drawClockHand(Canvas c, float x, float y, float deg, float len, float w, int col) {
            double r = Math.toRadians(deg - 90.0);
            st.setColor(col);
            st.setStrokeWidth(w);
            c.drawLine(x, y, x + (float) Math.cos(r) * len, y + (float) Math.sin(r) * len, st);
        }

        private float[] clockDigitAngles(int d, int cell) {
            final float[] TL = {90, 180}, TR = {180, 270}, BL = {0, 90}, BR = {0, 270};
            final float[] V = {0, 180}, R = {225, 225}, UP = {0, 0}, DN = {180, 180}, RT = {90, 90}, LT = {270, 270};
            switch (d) {
                case 0: return new float[][]{TL, TR, V, V, BL, BR}[cell];
                case 1: return new float[][]{R, DN, R, V, R, UP}[cell];
                case 2: return new float[][]{RT, TR, TL, BR, BL, LT}[cell];
                case 3: return new float[][]{RT, TR, RT, BR, RT, BR}[cell];
                case 4: return new float[][]{DN, DN, BL, V, R, UP}[cell];
                case 5: return new float[][]{TL, LT, BL, TR, RT, BR}[cell];
                case 6: return new float[][]{TL, LT, V, TR, BL, BR}[cell];
                case 7: return new float[][]{RT, TR, R, V, R, UP}[cell];
                case 8: return new float[][]{TL, TR, BL, BR, BL, BR}[cell];
                default: return new float[][]{TL, TR, BL, V, RT, BR}[cell];
            }
        }

        // ==============================================================
        // 4. CHRONO CHAIN REACTION 2.0 (Heavy Dark Industrial Steel & Brass Machine!)
        // ==============================================================

        private Bitmap bakeChainWorkshopBg(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            int bgMid = finish == 1 ? 0xFF17110C : (finish == 2 ? 0xFF0A1220 : 0xFF10131A);
            mp.setShader(new RadialGradient(w * 0.5f, h * 0.45f, Math.max(w, h) * 0.62f,
                    new int[]{bgMid, 0xFF07090E, 0xFF030407}, new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, mp);
            mp.setShader(null);

            // Subtle architectural machined blueprint grid
            sp.setColor(0x0DFFFFFF);
            sp.setStrokeWidth(1f);
            float step = Ui.uf(64f);
            for (float x = step; x < w; x += step) c.drawLine(x, 0, x, h, sp);
            for (float y = step; y < h; y += step) c.drawLine(0, y, w, y, sp);

            // Heavy dark brushed steel machine frame border
            float left = w * 0.08f, right = w * 0.92f, top = h * 0.11f, bot = h * 0.83f;
            sp.setColor(0x28FFFFFF);
            sp.setStrokeWidth(Ui.uf(2.5f));
            c.drawRoundRect(left, top, right, bot, Ui.uf(22f), Ui.uf(22f), sp);
            return bmp;
        }

        private Bitmap bakeMachinedGear(int d, int teeth, int spokes, int hiCol, int darkCol) {
            int s = Math.max(24, d);
            Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float m = s * 0.5f, rOut = m * 0.95f, rRoot = m * 0.81f, rIn = m * 0.65f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setShader(new LinearGradient(0, 0, s, s, new int[]{hiCol, darkCol}, null, Shader.TileMode.CLAMP));
            Path gp = new Path();
            double step = (2.0 * Math.PI) / teeth;
            for (int i = 0; i < teeth; i++) {
                double a = i * step;
                float x0 = m + (float) Math.cos(a) * rRoot, y0 = m + (float) Math.sin(a) * rRoot;
                if (i == 0) gp.moveTo(x0, y0); else gp.lineTo(x0, y0);
                gp.lineTo(m + (float) Math.cos(a + step * 0.25) * rOut, m + (float) Math.sin(a + step * 0.25) * rOut);
                gp.lineTo(m + (float) Math.cos(a + step * 0.55) * rOut, m + (float) Math.sin(a + step * 0.55) * rOut);
                gp.lineTo(m + (float) Math.cos(a + step * 0.78) * rRoot, m + (float) Math.sin(a + step * 0.78) * rRoot);
            }
            gp.close();
            Path hole = new Path();
            hole.addCircle(m, m, rIn, Path.Direction.CCW);
            gp.op(hole, Path.Op.DIFFERENCE);
            c.drawPath(gp, mp);

            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(Math.max(2f, s * 0.06f));
            sp.setColor(hiCol);
            for (int i = 0; i < spokes; i++) {
                double a = (2.0 * Math.PI * i) / spokes;
                c.drawLine(m, m, m + (float) Math.cos(a) * (rIn + 2f), m + (float) Math.sin(a) * (rIn + 2f), sp);
            }
            c.drawCircle(m, m, m * 0.20f, mp);
            return bmp;
        }

        private void drawChainReaction2(Canvas canvas, int w, int h, long nowMs, float dt) {
            if (chainBgBmp != null) canvas.drawBitmap(chainBgBmp, 0, 0, bmpPaint);

            int steel = 0xFF6B768A;
            int brass = accentWarm();
            int glowA = accentPrimary();

            float left = w * 0.11f, right = w * 0.89f, top = h * 0.15f, bot = h * 0.79f;
            float spanW = right - left, spanH = bot - top;
            float liftX = left + spanW * 0.04f;

            // 1. Twin Meshed Master Drive Gears turning the Archimedes Lift Column!
            drawRotBmp(canvas, driveGearBigBmp, liftX + Ui.uf(42f), bot - Ui.uf(54f), (float) (elapsedSec * 28.0));
            drawRotBmp(canvas, driveGearSmallBmp, liftX + Ui.uf(132f), bot - Ui.uf(108f), (float) (-elapsedSec * 28.0 * (26.0 / 16.0)));

            // 2. Integrated Split-Flap Mechanical Time Box at Top-Center!
            drawSplitFlapClockBox(canvas, w * 0.50f, top + Ui.uf(24f), nowMs, brass);

            // 3. Machined Archimedes Lift Column
            p.setColor(0xFF181D28);
            canvas.drawRoundRect(liftX - Ui.uf(24f), top, liftX + Ui.uf(24f), bot, Ui.uf(12f), Ui.uf(12f), p);
            st.setColor(0x44FFFFFF);
            st.setStrokeWidth(Ui.uf(2f));
            canvas.drawRoundRect(liftX - Ui.uf(24f), top, liftX + Ui.uf(24f), bot, Ui.uf(12f), Ui.uf(12f), st);
            st.setColor(brass);
            st.setStrokeWidth(Ui.uf(4.5f));
            float screwPh = (float) ((elapsedSec * 1.6) % 1.0);
            for (int i = -1; i < 11; i++) {
                float y0 = bot - (i + screwPh) * (spanH / 10f);
                if (y0 < top + Ui.uf(8f) || y0 > bot - Ui.uf(8f)) continue;
                canvas.drawLine(liftX - Ui.uf(18f), y0 + Ui.uf(9f), liftX + Ui.uf(18f), y0 - Ui.uf(9f), st);
            }

            // 4. Heavy Brushed-Steel Chime Rails + 360° Gravity Loop + Tilting Counterweight Seesaw!
            float r1x0 = liftX + Ui.uf(24f), r1y0 = top + spanH * 0.14f;
            float r1x1 = left + spanW * 0.78f, r1y1 = top + spanH * 0.28f;
            float r2x0 = left + spanW * 0.85f, r2y0 = top + spanH * 0.37f;
            float r2x1 = left + spanW * 0.20f, r2y1 = top + spanH * 0.58f;
            float loopCx = left + spanW * 0.56f, loopCy = top + spanH * 0.38f, loopR = spanH * 0.135f;
            float r3x0 = left + spanW * 0.17f, r3y0 = bot - Ui.uf(12f);
            float r3x1 = left + spanW * 0.88f, r3y1 = bot - Ui.uf(12f);

            drawMachinedRail(canvas, r1x0, r1y0, r1x1, r1y1, steel, brass);
            drawMachinedRail(canvas, r2x0, r2y0, r2x1, r2y1, steel, glowA);
            drawMachinedRail(canvas, r3x0, r3y0, r3x1, r3y1, steel, brass);

            // 5 Resonance Chime Bars mounted beneath Upper Rail 1 (flash & vibrate as marbles pass!)
            double masterCycle = (nowMs % 6000L) / 6000.0;
            for (int c = 0; c < 5; c++) {
                float f = 0.18f + c * 0.17f;
                float cx = r1x0 + (r1x1 - r1x0) * f;
                float cy = r1y0 + (r1y1 - r1y0) * f + Ui.uf(26f);
                // Detect marble hitting chime c along stage B (0.16..0.34)
                float hitT = 0.16f + f * 0.18f;
                float dist = (float) Math.abs(masterCycle - hitT);
                boolean struck = dist < 0.025f;
                if (struck && lastChimeHit != c) {
                    lastChimeHit = c;
                    spawnShock(cx, cy - Ui.uf(16f), brass);
                    spawnSparks(cx, cy - Ui.uf(16f), 6, brass);
                }
                float vib = struck ? (float) Math.sin(elapsedSec * 90.0) * Ui.uf(4f) : 0f;
                p.setColor(struck ? brass : 0xFF3A4252);
                canvas.drawRoundRect(cx - Ui.uf(6f) + vib, cy, cx + Ui.uf(6f) + vib, cy + Ui.uf(36f + c * 6f), Ui.uf(4f), Ui.uf(4f), p);
            }

            // 360° Machined Gravity Loop
            st.setColor(0xFF2C3442);
            st.setStrokeWidth(Ui.uf(11f));
            canvas.drawCircle(loopCx, loopCy, loopR, st);
            st.setColor(Color.argb(180, Color.red(glowA), Color.green(glowA), Color.blue(glowA)));
            st.setStrokeWidth(Ui.uf(2.4f));
            canvas.drawCircle(loopCx, loopCy, loopR, st);

            // Tilting Counterweight Balance Seesaw at the Rail 1 -> Rail 2 transfer!
            float seeX = r1x1 + Ui.uf(34f), seeY = r1y1 + Ui.uf(24f);
            float seeTilt = (masterCycle > 0.32 && masterCycle < 0.42)
                    ? (float) Math.sin(((masterCycle - 0.32) / 0.10) * Math.PI) * 26f : -12f;
            canvas.save();
            canvas.translate(seeX, seeY);
            canvas.rotate(seeTilt);
            st.setColor(brass);
            st.setStrokeWidth(Ui.uf(8f));
            canvas.drawLine(-Ui.uf(52f), 0, Ui.uf(52f), 0, st);
            p.setColor(0xFFD8E0EC);
            canvas.drawCircle(0, 0, Ui.uf(9f), p);
            canvas.restore();

            // 5. 14 Heavy Brushed-Steel Energy Dominoes cascading with impact sparks!
            int domN = 14;
            float domStart = left + spanW * 0.24f, domEnd = left + spanW * 0.78f;
            float domW = Ui.uf(11f), domH = Ui.uf(68f);
            int curDom = -1;
            for (int i = 0; i < domN; i++) {
                float dx = domStart + (i / (float) (domN - 1)) * (domEnd - domStart);
                float trig = 0.56f + (i / (float) domN) * 0.24f;
                float tiltDeg = 0f;
                boolean hit = false;
                if (masterCycle >= trig && masterCycle < 0.88) {
                    float f = Ui.clamp01((float) ((masterCycle - trig) / 0.04));
                    tiltDeg = f * 68f;
                    hit = true;
                    if (f > 0.1f && f < 0.65f) curDom = i;
                } else if (masterCycle >= 0.88) {
                    tiltDeg = (1f - Ui.clamp01((float) ((masterCycle - 0.88) / 0.10))) * 68f;
                }
                canvas.save();
                canvas.translate(dx, r3y0 - Ui.uf(4f));
                canvas.rotate(tiltDeg);
                p.setColor(hit ? brass : 0xFF454E60);
                canvas.drawRoundRect(-domW * 0.5f, -domH, domW * 0.5f, 0f, Ui.uf(3f), Ui.uf(3f), p);
                p.setColor(hit ? 0xFFFFFFFF : 0x55FFFFFF);
                canvas.drawRect(-domW * 0.2f, -domH + Ui.uf(6f), domW * 0.2f, -domH * 0.5f, p);
                canvas.restore();
            }
            if (curDom >= 0 && curDom != lastDomHit) {
                lastDomHit = curDom;
                float hx = domStart + (curDom / (float) (domN - 1)) * (domEnd - domStart);
                spawnShock(hx, r3y0 - domH * 0.5f, brass);
                spawnSparks(hx, r3y0 - domH * 0.5f, 7, brass);
            } else if (curDom < 0) {
                lastDomHit = -1;
            }

            // 6. Heavy Rotary Spring Trebuchet Launcher at Bottom-Right
            float catX = left + spanW * 0.84f, catY = r3y0 - Ui.uf(6f);
            float catKick = (masterCycle > 0.80 && masterCycle < 0.90)
                    ? (float) Math.sin(((masterCycle - 0.80) / 0.10) * Math.PI) * -46f : 0f;
            canvas.save();
            canvas.translate(catX, catY);
            canvas.rotate(catKick);
            st.setColor(brass);
            st.setStrokeWidth(Ui.uf(8f));
            canvas.drawLine(-Ui.uf(42f), 0, Ui.uf(24f), 0, st);
            p.setColor(0xFFFFFFFF);
            canvas.drawCircle(0, 0, Ui.uf(9f), p);
            canvas.restore();

            // 7. Heavy Chrome & Gold Steel Spheres (6 perpetual + any user OK Turbo Surge spheres!)
            for (int m = 0; m < 6; m++) {
                float u = (float) (((nowMs + m * 1000L) % 6000L) / 6000.0);
                drawMachineSphereAt(canvas, u, liftX, top, bot, r1x0, r1y0, r1x1, r1y1,
                        r2x0, r2y0, r2x1, r2y1, loopCx, loopCy, loopR, r3x0, r3y0, catX, catY, spanH,
                        (m % 2 == 0) ? 0xFFE8F0FC : brass);
            }
            for (long stMs : surgeStarts) {
                if (stMs <= 0L) continue;
                float u = (nowMs - stMs) / 6000f;
                if (u >= 0f && u < 1f) {
                    drawMachineSphereAt(canvas, u, liftX, top, bot, r1x0, r1y0, r1x1, r1y1,
                            r2x0, r2y0, r2x1, r2y1, loopCx, loopCy, loopR, r3x0, r3y0, catX, catY, spanH, 0xFFFFD870);
                }
            }

            // 8. Directional Metallic Spark Showers + Shockwaves
            for (int i = 0; i < MAX_SPARKS; i++) {
                if (spLife[i] <= 0f) continue;
                spLife[i] -= dt * 1.9f;
                if (spLife[i] <= 0f) continue;
                spVy[i] += Ui.uf(540f) * dt;
                float ox = spX[i], oy = spY[i];
                spX[i] += spVx[i] * dt;
                spY[i] += spVy[i] * dt;
                int a = (int) (Ui.clamp01(spLife[i]) * 240f);
                st.setColor((a << 24) | (brass & 0x00FFFFFF));
                st.setStrokeWidth(Ui.uf(2.6f));
                canvas.drawLine(ox, oy, spX[i], spY[i], st);
            }
            for (int i = 0; i < MAX_SHOCKS; i++) {
                if (shAge[i] > 1.0f) continue;
                shAge[i] += dt;
                float f = Ui.clamp01(shAge[i] / 0.85f);
                float r = Ui.uf(10f + 68f * (1f - (1f - f) * (1f - f)));
                int a = (int) ((1f - f) * (1f - f) * 185f);
                st.setColor((a << 24) | (shCol[i] & 0x00FFFFFF));
                st.setStrokeWidth(Ui.uf(3.0f * (1f - f * 0.6f)));
                canvas.drawCircle(shX[i], shY[i], r, st);
            }
        }

        private void drawSplitFlapClockBox(Canvas c, float cx, float cy, long nowMs, int accent) {
            boolean h24 = DateFormat.is24HourFormat(getContext());
            String hm = new SimpleDateFormat(h24 ? "HH : mm" : "h : mm", Locale.getDefault()).format(new Date(nowMs));
            String ss = new SimpleDateFormat("ss", Locale.getDefault()).format(new Date(nowMs));
            float bw = Ui.uf(276f), bh = Ui.uf(74f);
            rectF.set(cx - bw * 0.5f, cy - bh * 0.5f, cx + bw * 0.5f, cy + bh * 0.5f);
            p.setColor(0xEE0B0E14);
            c.drawRoundRect(rectF, Ui.uf(14f), Ui.uf(14f), p);
            st.setColor(0x42FFFFFF);
            st.setStrokeWidth(Ui.uf(1.6f));
            c.drawRoundRect(rectF, Ui.uf(14f), Ui.uf(14f), st);
            // Authentic split-flap horizontal hinge crease across middle!
            st.setColor(0x88000000);
            st.setStrokeWidth(Ui.uf(2f));
            c.drawLine(rectF.left + Ui.uf(6f), cy, rectF.right - Ui.uf(6f), cy, st);

            txt.setTypeface(Fonts.displayBold());
            txt.setTextSize(Ui.uf(42f));
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setColor(0xF0FFFFFF);
            Paint.FontMetrics fm = txt.getFontMetrics();
            float yOff = -(fm.ascent + fm.descent) * 0.5f;
            c.drawText(hm, cx - Ui.uf(28f), cy + yOff, txt);

            txt.setTypeface(Fonts.semibold());
            txt.setTextSize(Ui.uf(24f));
            txt.setColor(accent);
            c.drawText(ss, cx + Ui.uf(92f), cy + yOff + Ui.uf(2f), txt);
        }

        private void drawMachineSphereAt(Canvas c, float u, float liftX, float top, float bot,
                                         float r1x0, float r1y0, float r1x1, float r1y1,
                                         float r2x0, float r2y0, float r2x1, float r2y1,
                                         float loopCx, float loopCy, float loopR,
                                         float r3x0, float r3y0, float catX, float catY, float spanH, int col) {
            float mx, my;
            if (u < 0.16f) {
                float f = u / 0.16f;
                mx = liftX + (float) Math.sin(f * Math.PI * 6f) * Ui.uf(7f);
                my = bot - f * (bot - r1y0);
            } else if (u < 0.34f) {
                float f = (u - 0.16f) / 0.18f;
                float acc = f * f * 0.45f + f * 0.55f;
                mx = r1x0 + (r1x1 - r1x0) * acc;
                my = r1y0 + (r1y1 - r1y0) * acc - Ui.uf(15f);
            } else if (u < 0.39f) {
                float f = (u - 0.34f) / 0.05f;
                mx = r1x1 + (r2x0 - r1x1) * f;
                my = r1y1 + (r2y0 - r1y1) * f - (float) Math.sin(f * Math.PI) * Ui.uf(28f);
            } else if (u < 0.56f) {
                float f = (u - 0.39f) / 0.17f;
                if (f > 0.32f && f < 0.66f) {
                    float lf = (f - 0.32f) / 0.34f;
                    double la = Math.PI * 0.5 - lf * Math.PI * 2.0;
                    mx = loopCx + (float) Math.cos(la) * (loopR - Ui.uf(13f));
                    my = loopCy + (float) Math.sin(la) * (loopR - Ui.uf(13f));
                } else {
                    float tf = f < 0.32f ? (f / 0.32f) * 0.48f : (0.52f + ((f - 0.66f) / 0.34f) * 0.48f);
                    mx = r2x0 + (r2x1 - r2x0) * tf;
                    my = r2y0 + (r2y1 - r2y0) * tf - Ui.uf(15f);
                }
            } else if (u < 0.82f) {
                float f = (u - 0.56f) / 0.26f;
                mx = r3x0 + (catX - r3x0) * f;
                my = r3y0 - Ui.uf(15f);
            } else {
                float f = (u - 0.82f) / 0.18f;
                mx = catX + (liftX - catX) * f;
                my = catY - (float) Math.sin(f * Math.PI) * spanH * 0.44f;
            }
            float r = Ui.uf(13.5f);
            p.setColor(0x66000000);
            c.drawCircle(mx + Ui.uf(3f), my + Ui.uf(4f), r, p);
            p.setColor(col);
            c.drawCircle(mx, my, r, p);
            p.setColor(0xDDFFFFFF);
            c.drawCircle(mx - r * 0.32f, my - r * 0.32f, r * 0.36f, p);
        }

        private void drawMachinedRail(Canvas c, float x0, float y0, float x1, float y1, int body, int rim) {
            st.setColor(0x66000000);
            st.setStrokeWidth(Ui.uf(11f));
            c.drawLine(x0, y0 + Ui.uf(4f), x1, y1 + Ui.uf(4f), st);
            st.setColor(body);
            st.setStrokeWidth(Ui.uf(7f));
            c.drawLine(x0, y0, x1, y1, st);
            st.setColor(Color.argb(175, Color.red(rim), Color.green(rim), Color.blue(rim)));
            st.setStrokeWidth(Ui.uf(2.0f));
            c.drawLine(x0, y0 - Ui.uf(2.5f), x1, y1 - Ui.uf(2.5f), st);
        }

        private void drawRotBmp(Canvas c, Bitmap b, float x, float y, float deg) {
            if (b == null) return;
            c.save(); c.translate(x, y); c.rotate(deg);
            c.drawBitmap(b, -b.getWidth() * 0.5f, -b.getHeight() * 0.5f, bmpPaint);
            c.restore();
        }

        private void spawnShock(float x, float y, int col) {
            shX[shNext] = x; shY[shNext] = y; shAge[shNext] = 0f; shCol[shNext] = col;
            shNext = (shNext + 1) % MAX_SHOCKS;
        }

        private void spawnSparks(float x, float y, int count, int col) {
            int s = (int) (System.nanoTime() & 0x7FFFFFFF);
            for (int i = 0; i < count; i++) {
                s = nextRand(s);
                float ang = (float) (-Math.PI + (((s & 0xFF) / 255f) * Math.PI));
                float spd = Ui.uf(120f + (((s >>> 8) & 0xFF) / 255f) * 240f);
                spX[spNext] = x; spY[spNext] = y;
                spVx[spNext] = (float) Math.cos(ang) * spd;
                spVy[spNext] = (float) Math.sin(ang) * spd - Ui.uf(60f);
                spLife[spNext] = 0.7f + (((s >>> 16) & 0xFF) / 255f) * 0.4f;
                spNext = (spNext + 1) % MAX_SPARKS;
            }
        }

        private float angDiff(float a, float b) {
            float d = (b - a) % 360f;
            if (d > 180f) d -= 360f;
            if (d < -180f) d += 360f;
            return d;
        }

        private float moveAng(float cur, float target, float f) {
            return cur + angDiff(cur, target) * f;
        }

        private int nextRand(int s) {
            s ^= s << 13; s ^= s >>> 17; s ^= s << 5;
            return s;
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
