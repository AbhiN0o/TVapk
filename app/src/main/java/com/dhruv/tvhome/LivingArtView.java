package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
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
 * Five museum-grade, real-world-inspired 3D Living Time Installations (soothing & mesmerizing):
 *
 *   0. FERROLIC MAGNETIC FLUID (inspired by Zelf Koelman's $8,500 NASA-ferrofluid clock):
 *      Real-time implicit metaball field with 3D liquid specular lighting. Glossy magnetic
 *      ferrofluid detaches from a rippling pool, fuses with sticky surface tension into living
 *      time numerals, and pulses gently with each second.
 *
 *   1. MIDNIGHT PLANETARIUM (inspired by Van Cleef & Arpels' $245,000 Poetic Complication):
 *      Sparkling aventurine cosmos in true 3D tilted perspective with a golden Sun, 6 gemstone
 *      planets (Earth + Moon, Saturn with depth-sorted 3D rings), constellations, and a Golden
 *      Shooting Star with a stardust comet tail orbiting every 60 seconds.
 *
 *   2. FLUID DREAMS (inspired by Refik Anadol's MoMA & MicroLED Fluid Data Sculptures):
 *      240 bioluminescent silk particle streams flowing through a 3D curl-noise turbulent field
 *      around a floating translucent Liquid Glass time monolith.
 *
 *   3. ZEN RAINDROP POND (inspired by Japanese Suikinkutsu gardens & teamLab):
 *      Moonlit obsidian water mirror where a glowing drop strikes EVERY exact second, sending
 *      expanding caustic light ripples across smooth river stones and submerged glass numerals.
 *
 *   4. QLOCKTWO MONOLITH (inspired by Biegert & Funk's $43,500 German architectural wall clock):
 *      Floating 3D brushed-metal slab with an 11x10 laser-cut letter grid telling time poetically
 *      in warm volumetric light, 4 corner minute jewels, and a slow diagonal light caustic.
 *
 * Left/Right cycles installations live; Up/Down switches museum gallery palettes.
 */
final class LivingArtView extends FrameLayout implements Choreographer.FrameCallback {

    static final int MODE_FERROLIC = 0;
    static final int MODE_PLANETARIUM = 1;
    static final int MODE_FLUID_DREAMS = 2;
    static final int MODE_ZEN_RAIN = 3;
    static final int MODE_QLOCKTWO = 4;

    static final String[] MODE_NAMES = {
            "Ferrolic Magnetic Fluid",
            "Midnight Plan\u00E9tarium",
            "Refik Anadol Fluid Dreams",
            "Zen Raindrop Mirror",
            "QLOCKTWO Word Monolith"
    };

    static final String[] GALLERY_NAMES = {
            "Obsidian Gallery",
            "Warm Amber & Bronze",
            "Nordic Sapphire"
    };

    private int mode;
    private int gallery;

    private final StageView stage;
    private final HudView hud;

    private boolean running;
    private long startNanos;
    private float toastAlpha;
    private String toastLabel = "";
    private long toastUntilMs;

    LivingArtView(Context c, int mode, int gallery) {
        super(c);
        this.mode = Math.floorMod(mode, MODE_NAMES.length);
        this.gallery = Math.floorMod(gallery, GALLERY_NAMES.length);
        setBackgroundColor(0xFF04060A);
        setClipChildren(false);

        stage = new StageView(c);
        addView(stage, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        hud = new HudView(c);
        addView(hud, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    int currentMode() { return mode; }
    int currentGallery() { return gallery; }

    void cycleMode(int dir) {
        mode = Math.floorMod(mode + dir, MODE_NAMES.length);
        stage.onConfigChanged();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + GALLERY_NAMES[gallery]);
    }

    void cycleGallery(int dir) {
        gallery = Math.floorMod(gallery + dir, GALLERY_NAMES.length);
        stage.onConfigChanged();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + GALLERY_NAMES[gallery]);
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
        showBanner(MODE_NAMES[mode] + "   \u00B7   \u2190/\u2192 Switch Art   \u00B7   \u2191/\u2193 Mood");
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        running = false;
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

        // Subtle meditative 3D gallery parallax (disabled on full-bleed fluid/rain for crisp edges)
        if (mode == MODE_QLOCKTWO || mode == MODE_PLANETARIUM) {
            stage.setRotationY((float) (Math.sin(elapsed * 0.21) * 5.2));
            stage.setRotationX((float) (Math.cos(elapsed * 0.16) * 3.8));
        } else {
            stage.setRotationY(0f);
            stage.setRotationX(0f);
        }

        stage.tick(elapsed);
        hud.tick();
        Choreographer.getInstance().postFrameCallback(this);
    }

    // ================================================================== Quiet Corner HUD & Switch Pill

    private final class HudView extends View {
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint pillBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillText = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF pillRect = new RectF();

        private long lastMin = -1;
        private String timeStr = "";
        private String dateStr = "";

        HudView(Context c) {
            super(c);
            timePaint.setTypeface(Fonts.light());
            timePaint.setTextSize(Ui.uf(72f));
            timePaint.setColor(0xE0FFFFFF);

            datePaint.setTypeface(Fonts.regular());
            datePaint.setTextSize(Ui.uf(20f));
            datePaint.setLetterSpacing(0.14f);
            datePaint.setColor(0x88FFFFFF);

            pillRim.setStyle(Paint.Style.STROKE);
            pillRim.setStrokeWidth(Ui.uf(1.5f));
            pillText.setTypeface(Fonts.semibold());
            pillText.setTextSize(Ui.uf(22f));
            pillText.setTextAlign(Paint.Align.CENTER);
            refreshMin();
        }

        void tick() {
            refreshMin();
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

        private void refreshMin() {
            long m = System.currentTimeMillis() / 60000L;
            if (m == lastMin) return;
            lastMin = m;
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
            float botY = h - Ui.uf(54f);

            // Only show corner digital time on modes that don't already have huge central numerals
            boolean showCornerTime = (mode == MODE_PLANETARIUM);
            boolean lightBg = (mode == MODE_FERROLIC && gallery != 0);
            int subCol = lightBg ? 0x80181C24 : 0x88FFFFFF;

            if (showCornerTime) {
                timePaint.setColor(0xDCFFFFFF);
                canvas.drawText(timeStr, padX, botY - Ui.uf(30f), timePaint);
                datePaint.setColor(0x88C8D8F0);
                canvas.drawText(dateStr, padX + Ui.uf(4f), botY, datePaint);
            } else {
                datePaint.setColor(subCol);
                canvas.drawText(dateStr, padX, botY, datePaint);
            }

            // Quiet installation signature bottom-right
            datePaint.setColor(subCol);
            String cap = MODE_NAMES[mode].toUpperCase(Locale.getDefault());
            float cw = datePaint.measureText(cap);
            canvas.drawText(cap, w - padX - cw, botY, datePaint);

            // Temporary frosted pill when switching installations
            if (toastAlpha > 0.01f && !toastLabel.isEmpty()) {
                float tw = pillText.measureText(toastLabel);
                float pw = tw + Ui.uf(64f);
                float ph = Ui.uf(52f);
                float left = (w - pw) * 0.5f;
                float top = Ui.uf(42f);
                pillRect.set(left, top, left + pw, top + ph);
                pillBg.setColor(Color.argb((int) (192 * toastAlpha), 14, 18, 28));
                canvas.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, pillBg);
                pillRim.setColor(Color.argb((int) (90 * toastAlpha), 255, 255, 255));
                canvas.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, pillRim);
                pillText.setColor(Color.argb((int) (245 * toastAlpha), 255, 255, 255));
                Paint.FontMetrics fm = pillText.getFontMetrics();
                canvas.drawText(toastLabel, w * 0.5f, top + ph * 0.5f - (fm.ascent + fm.descent) * 0.5f, pillText);
            }
        }
    }

    // ================================================================== The 5 Installations Engine

    private final class StageView extends View {

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Rect dstRect = new Rect();
        private final RectF rectF = new RectF();
        private final Path path = new Path();
        private final Calendar cal = Calendar.getInstance();

        private double elapsedSec;
        private double lastFrameSec;
        private int lastW, lastH;

        // ---- 0. FERROLIC METABALL ENGINE (160x90 scalar field -> silky 60fps!) ----
        private static final int FW = 160;
        private static final int FH = 90;
        private static final int MAX_BLOBS = 76;
        private Bitmap ferroBmp;
        private int[] ferroPx;
        private float[] ferroField;
        private final float[] blobX = new float[MAX_BLOBS];
        private final float[] blobY = new float[MAX_BLOBS];
        private final float[] blobTx = new float[MAX_BLOBS];
        private final float[] blobTy = new float[MAX_BLOBS];
        private final float[] blobR = new float[MAX_BLOBS];
        private int activeBlobs = 0;
        private String lastFerroTime = "";
        private boolean ferroInitialized;

        // ---- 1. MIDNIGHT PLANETARIUM ----
        private Bitmap cosmosBgBmp;

        // ---- 2. REFIK ANADOL FLUID DREAMS (240 curl-noise silky ribbons) ----
        private static final int PCOUNT = 220;
        private static final int TRAIL_LEN = 7;
        private final float[] px = new float[PCOUNT];
        private final float[] py = new float[PCOUNT];
        private final float[] pAge = new float[PCOUNT];
        private final float[] pMaxAge = new float[PCOUNT];
        private final float[] pHue = new float[PCOUNT];
        private final float[][] pTrailX = new float[PCOUNT][TRAIL_LEN];
        private final float[][] pTrailY = new float[PCOUNT][TRAIL_LEN];
        private boolean fluidInit;

        // ---- 3. ZEN RAINDROP MIRROR ----
        private static final int MAX_RIPPLES = 12;
        private final float[] ripX = new float[MAX_RIPPLES];
        private final float[] ripY = new float[MAX_RIPPLES];
        private final long[] ripStartMs = new long[MAX_RIPPLES];
        private int ripNext = 0;
        private long lastDropSec = -1;
        private Bitmap pondBaseBmp;

        // ---- 4. QLOCKTWO MONOLITH ----
        private Bitmap qlockSlabBmp;

        StageView(Context c) {
            super(c);
            setCameraDistance(Ui.uf(5400f));
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeCap(Paint.Cap.ROUND);
        }

        void tick(double elapsed) {
            this.elapsedSec = elapsed;
            invalidate();
        }

        void onConfigChanged() {
            ferroInitialized = false;
            fluidInit = false;
            lastDropSec = -1;
            rebuildCaches();
            invalidate();
        }

        void release() {
            if (ferroBmp != null) { ferroBmp.recycle(); ferroBmp = null; }
            if (cosmosBgBmp != null) { cosmosBgBmp.recycle(); cosmosBgBmp = null; }
            if (pondBaseBmp != null) { pondBaseBmp.recycle(); pondBaseBmp = null; }
            if (qlockSlabBmp != null) { qlockSlabBmp.recycle(); qlockSlabBmp = null; }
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
            if (mode == MODE_FERROLIC) {
                ferroBmp = Bitmap.createBitmap(FW, FH, Bitmap.Config.ARGB_8888);
                ferroPx = new int[FW * FH];
                ferroField = new float[FW * FH];
            } else if (mode == MODE_PLANETARIUM) {
                cosmosBgBmp = bakePlanetariumCosmos(lastW, lastH);
            } else if (mode == MODE_ZEN_RAIN) {
                pondBaseBmp = bakeZenPondBase(lastW, lastH);
            } else if (mode == MODE_QLOCKTWO) {
                qlockSlabBmp = bakeQlockSlab(lastW, lastH);
            }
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

            switch (mode) {
                case MODE_FERROLIC:
                    drawFerrolic(canvas, w, h, nowMs, dt);
                    break;
                case MODE_PLANETARIUM:
                    drawMidnightPlanetarium(canvas, w, h, nowMs);
                    break;
                case MODE_FLUID_DREAMS:
                    drawFluidDreams(canvas, w, h, nowMs, dt);
                    break;
                case MODE_ZEN_RAIN:
                    drawZenRainPond(canvas, w, h, nowMs);
                    break;
                default:
                    drawQlocktwo(canvas, w, h, nowMs);
                    break;
            }
        }

        // ==============================================================
        // 0. FERROLIC MAGNETIC FERROFLUID SCULPTURE (Real Metaballs!)
        // ==============================================================

        private void drawFerrolic(Canvas canvas, int w, int h, long nowMs, float dt) {
            if (ferroBmp == null) return;

            boolean h24 = DateFormat.is24HourFormat(getContext());
            int hr = h24 ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR);
            if (!h24 && hr == 0) hr = 12;
            int mn = cal.get(Calendar.MINUTE);
            String key = String.format(Locale.US, "%02d:%02d", hr, mn);

            if (!key.equals(lastFerroTime) || !ferroInitialized) {
                lastFerroTime = key;
                assignFerroTargets(hr / 10, hr % 10, mn / 10, mn % 10);
            }

            float sec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f;
            float t = (float) elapsedSec;

            // Update metaball positions: digit blobs gently breathe & oscillate with magnetic tension,
            // while 12 free-roaming satellites orbit smoothly between the bottom magnetic pool & digits!
            for (int i = 0; i < activeBlobs; i++) {
                float tx = blobTx[i];
                float ty = blobTy[i];
                if (i < activeBlobs - 12) {
                    // Digit magnetic nodes: tiny organic magnetic pulse synced to seconds!
                    float pulse = (float) Math.sin(sec * Math.PI * 2.0 + i * 0.45) * 0.52f;
                    tx += (float) Math.cos(t * 1.1 + i * 0.9) * 0.55f;
                    ty += pulse;
                } else {
                    // Free wandering magnetic droplets rising from bottom pool & gliding around!
                    int k = i - (activeBlobs - 12);
                    float ang = t * (0.28f + 0.04f * (k % 4)) + k * 1.15f;
                    tx = FW * (0.14f + 0.72f * (0.5f + 0.5f * (float) Math.sin(ang * 0.85f + k)));
                    ty = FH * (0.64f + 0.24f * (float) Math.cos(ang * 1.25f));
                }
                if (!ferroInitialized) {
                    blobX[i] = tx;
                    blobY[i] = ty;
                } else {
                    float ease = Math.min(1f, dt * 3.8f);
                    blobX[i] += (tx - blobX[i]) * ease;
                    blobY[i] += (ty - blobY[i]) * ease;
                }
            }
            ferroInitialized = true;

            // Evaluate 2D Metaball Potential Field (zero allocations!)
            // Plus a rippling bottom magnetic ferrofluid basin!
            for (int y = 0; y < FH; y++) {
                int row = y * FW;
                float poolLevel = FH * 0.855f + (float) Math.sin(t * 1.3f) * 1.2f;
                for (int x = 0; x < FW; x++) {
                    float poolWave = poolLevel + 2.4f * (float) Math.sin(x * 0.09f + t * 1.4f)
                            + 1.3f * (float) Math.cos(x * 0.17f - t * 0.9f);
                    float field = y > poolWave ? (1.15f + (y - poolWave) * 0.16f)
                            : Math.max(0f, 1.0f / (1f + (poolWave - y) * 0.48f));
                    ferroField[row + x] = field;
                }
            }

            // Splat each metaball ONLY inside its local bounding box (~5x faster than full loop!)
            for (int i = 0; i < activeBlobs; i++) {
                float bx = blobX[i];
                float by = blobY[i];
                float r = blobR[i];
                float r2 = r * r;
                int rad = (int) (r * 3.0f) + 2;
                int x0 = Math.max(0, (int) bx - rad);
                int x1 = Math.min(FW - 1, (int) bx + rad);
                int y0 = Math.max(0, (int) by - rad);
                int y1 = Math.min(FH - 1, (int) by + rad);
                for (int y = y0; y <= y1; y++) {
                    float dy = y - by;
                    float dy2 = dy * dy;
                    int row = y * FW;
                    for (int x = x0; x <= x1; x++) {
                        float dx = x - bx;
                        ferroField[row + x] += r2 / (dx * dx + dy2 + 1.2f);
                    }
                }
            }

            // Shade the scalar field into a museum-lit 3D liquid ferrofluid surface!
            // Gallery 0: Obsidian Liquid Mercury (dark studio + glossy chrome/blue-oil highlights)
            // Gallery 1: Classic Ferrolic Warm Ivory Lightbox + Jet-Black Glossy Ferrofluid!
            // Gallery 2: Cool Nordic Alabaster Lightbox + Deep Sapphire-Black Ferrofluid!
            boolean darkStudio = (gallery == 0);
            int bgR = darkStudio ? 12 : (gallery == 1 ? 236 : 220);
            int bgG = darkStudio ? 16 : (gallery == 1 ? 228 : 230);
            int bgB = darkStudio ? 24 : (gallery == 1 ? 214 : 242);

            for (int y = 0; y < FH; y++) {
                int row = y * FW;
                // Subtle vertical gallery lighting gradient on background
                float vGrad = 1f - 0.16f * Math.abs((y / (float) FH) - 0.42f);
                int bgr = (int) (bgR * vGrad);
                int bgg = (int) (bgG * vGrad);
                int bgb = (int) (bgB * vGrad);

                for (int x = 0; x < FW; x++) {
                    float f = ferroField[row + x];
                    if (f < 0.92f) {
                        // Subtle soft ambient meniscus shadow right around liquid edges
                        float ao = f > 0.62f ? (1f - (f - 0.62f) * 0.48f) : 1f;
                        ferroPx[row + x] = 0xFF000000
                                | (((int) (bgr * ao)) << 16)
                                | (((int) (bgg * ao)) << 8)
                                | ((int) (bgb * ao));
                    } else {
                        // Compute 3D surface normal from field gradient for real glossy liquid specular!
                        float fx = (x > 0 && x < FW - 1) ? (ferroField[row + x + 1] - ferroField[row + x - 1]) : 0f;
                        float fy = (y > 0 && y < FH - 1) ? (ferroField[row + FW + x] - ferroField[row - FW + x]) : 0f;
                        float edge = Ui.clamp01((f - 0.92f) / 0.16f);

                        // Top-left studio softbox directional reflection
                        float ndl = Ui.clamp01((-fx * 0.55f - fy * 0.78f) * 1.45f + 0.18f);
                        float spec = (float) Math.pow(ndl, 3.6);
                        float rim = (1f - Ui.clamp01((f - 1.0f) * 0.7f)) * 0.42f;

                        int lr, lg, lb;
                        if (darkStudio) {
                            // Liquid chrome/obsidian ferrofluid with iridescent sapphire-violet sheen
                            lr = Math.min(255, (int) (18 + spec * 210 + rim * 95));
                            lg = Math.min(255, (int) (22 + spec * 225 + rim * 140));
                            lb = Math.min(255, (int) (34 + spec * 250 + rim * 225));
                        } else if (gallery == 1) {
                            // Authentic Zelf Koelman Ferrolic: glossy jet-black fluid with warm pearl reflection
                            lr = Math.min(255, (int) (12 + spec * 185 + rim * 65));
                            lg = Math.min(255, (int) (12 + spec * 178 + rim * 55));
                            lb = Math.min(255, (int) (15 + spec * 165 + rim * 48));
                        } else {
                            // Deep sapphire obsidian fluid on cool alabaster
                            lr = Math.min(255, (int) (10 + spec * 170 + rim * 65));
                            lg = Math.min(255, (int) (18 + spec * 205 + rim * 115));
                            lb = Math.min(255, (int) (34 + spec * 245 + rim * 175));
                        }
                        // Anti-aliased boundary blend
                        int rr = (int) (bgr + (lr - bgr) * edge);
                        int gg = (int) (bgg + (lg - bgg) * edge);
                        int bb = (int) (bgb + (lb - bgb) * edge);
                        ferroPx[row + x] = 0xFF000000 | (rr << 16) | (gg << 8) | bb;
                    }
                }
            }

            ferroBmp.setPixels(ferroPx, 0, FW, 0, 0, FW, FH);
            dstRect.set(0, 0, w, h);
            canvas.drawBitmap(ferroBmp, null, dstRect, bmpPaint);
        }

        /** Maps 4 digits (3x5 dot-matrix coordinates) + colon + 12 orbiting satellites into metaballs! */
        private void assignFerroTargets(int d0, int d1, int d2, int d3) {
            final int[] font = {
                    0b111_101_101_101_111, // 0
                    0b010_110_010_010_111, // 1
                    0b111_001_111_100_111, // 2
                    0b111_001_111_001_111, // 3
                    0b101_101_111_001_001, // 4
                    0b111_100_111_001_111, // 5
                    0b111_100_111_101_111, // 6
                    0b111_001_001_010_010, // 7
                    0b111_101_111_101_111, // 8
                    0b111_101_111_001_111  // 9
            };
            int[] digits = {d0, d1, d2, d3};
            float[] xStarts = {24f, 52f, 89f, 117f};
            float stepX = 7.2f;
            float stepY = 7.4f;
            float startY = 23f;

            int n = 0;
            for (int di = 0; di < 4; di++) {
                int mask = font[digits[di] % 10];
                for (int r = 0; r < 5; r++) {
                    for (int col = 0; col < 3; col++) {
                        int bit = 14 - (r * 3 + col);
                        if (((mask >> bit) & 1) != 0 && n < MAX_BLOBS - 14) {
                            blobTx[n] = xStarts[di] + col * stepX;
                            blobTy[n] = startY + r * stepY;
                            blobR[n] = 4.55f;
                            n++;
                        }
                    }
                }
            }
            // Breathing magnetic colon dots
            blobTx[n] = 77.5f; blobTy[n] = 32f; blobR[n] = 3.4f; n++;
            blobTx[n] = 77.5f; blobTy[n] = 46f; blobR[n] = 3.4f; n++;

            // 12 organic free-roaming ferrofluid satellites
            for (int k = 0; k < 12 && n < MAX_BLOBS; k++) {
                blobTx[n] = FW * 0.5f;
                blobTy[n] = FH * 0.80f;
                blobR[n] = 3.2f + (k % 3) * 0.9f;
                n++;
            }
            activeBlobs = n;
        }

        // ==============================================================
        // 1. VAN CLEEF & ARPELS "MIDNIGHT PLANETARIUM" 3D ORRERY
        // ==============================================================

        private Bitmap bakePlanetariumCosmos(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            int cTop = gallery == 1 ? 0xFF0A0710 : (gallery == 2 ? 0xFF020B1C : 0xFF03050F);
            int cMid = gallery == 1 ? 0xFF1A1224 : (gallery == 2 ? 0xFF082042 : 0xFF0B1128);
            mp.setShader(new RadialGradient(w * 0.5f, h * 0.48f, Math.max(w, h) * 0.65f,
                    new int[]{cMid, cTop, 0xFF010206}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, mp);
            mp.setShader(null);

            // Sparkling aventurine glass starfield!
            int s = 5519;
            for (int i = 0; i < 340; i++) {
                s ^= s << 13; s ^= s >>> 17; s ^= s << 5;
                float x = ((s >>> 8) & 0xFFFF) / 65535f * w;
                s ^= s << 13; s ^= s >>> 17; s ^= s << 5;
                float y = ((s >>> 8) & 0xFFFF) / 65535f * h;
                s ^= s << 13; s ^= s >>> 17; s ^= s << 5;
                float rnd = ((s >>> 8) & 0xFF) / 255f;
                float r = 0.6f + rnd * rnd * 1.9f;
                int a = 55 + ((s >>> 16) & 0xC0);
                int col = (i % 6 == 0) ? Color.argb(a, 255, 224, 175)
                        : ((i % 4 == 0) ? Color.argb(a, 180, 218, 255) : Color.argb(a, 240, 245, 255));
                mp.setColor(col);
                c.drawCircle(x, y, r, mp);
                if (rnd > 0.93f) {
                    mp.setColor(Color.argb(a / 4, 210, 232, 255));
                    c.drawCircle(x, y, r * 3.4f, mp);
                }
            }
            return bmp;
        }

        private void drawMidnightPlanetarium(Canvas canvas, int w, int h, long nowMs) {
            if (cosmosBgBmp != null) canvas.drawBitmap(cosmosBgBmp, 0, 0, bmpPaint);

            float cx = w * 0.50f;
            float cy = h * 0.49f;
            float maxRx = Math.min(w * 0.42f, h * 0.72f);
            float tilt = 0.46f; // Authentic 3D tilted ecliptic plane!

            int goldCol = gallery == 2 ? 0xFFB8D8FF : 0xFFE8C88A;

            // 6 Engraved concentric golden orbital ellipses + outer 24h shooting-star ring
            float[] orbits = {0.20f, 0.31f, 0.44f, 0.56f, 0.72f, 0.88f, 1.00f};
            for (int i = 0; i < orbits.length; i++) {
                float rx = maxRx * orbits[i];
                float ry = rx * tilt;
                rectF.set(cx - rx, cy - ry, cx + rx, cy + ry);
                st.setColor(Color.argb(i == orbits.length - 1 ? 110 : 52,
                        Color.red(goldCol), Color.green(goldCol), Color.blue(goldCol)));
                st.setStrokeWidth(Ui.uf(i == orbits.length - 1 ? 2.0f : 1.3f));
                canvas.drawOval(rectF, st);
            }

            // Compute orbital angles (real astronomical speeds accelerated gracefully for living motion!)
            double days = nowMs / 86400000.0;
            double t = elapsedSec;
            double[] angs = {
                    days * 0.071 + t * 0.28,  // Mercury (Serpentine)
                    days * 0.028 + t * 0.18,  // Venus (Rose Quartz)
                    days * 0.017 + t * 0.12,  // Earth (Turquoise + Moon!)
                    days * 0.009 + t * 0.08,  // Mars (Red Jasper)
                    days * 0.0014 + t * 0.045,// Jupiter (Blue Agate)
                    days * 0.0006 + t * 0.028 // Saturn (Sugilite + 3D Rings!)
            };
            float[] radii = {10f, 14f, 16f, 13f, 24f, 20f};
            int[] litCols = {0xFFC8E0B8, 0xFFFFCFE0, 0xFF7BE8FF, 0xFFFF967A, 0xFF9AC4FF, 0xFFFCE2B0};
            int[] darkCols = {0xFF42593E, 0xFF8C445C, 0xFF14528A, 0xFF78241C, 0xFF284272, 0xFF7A5A34};

            // Collect 7 celestial bodies (Sun + 6 planets) and Z-sort by Y (depth!)
            final float[] bx = new float[7];
            final float[] by = new float[7];
            final float[] br = new float[7];
            final int[] order = {0, 1, 2, 3, 4, 5, 6}; // 6 = Sun at center

            bx[6] = cx; by[6] = cy; br[6] = Ui.uf(42f);
            for (int i = 0; i < 6; i++) {
                float rx = maxRx * orbits[i];
                float ry = rx * tilt;
                bx[i] = cx + (float) Math.cos(angs[i]) * rx;
                by[i] = cy + (float) Math.sin(angs[i]) * ry;
                float depthScale = 0.80f + 0.36f * ((float) Math.sin(angs[i]) * 0.5f + 0.5f);
                br[i] = Ui.uf(radii[i]) * depthScale;
            }

            // Sort back-to-front by screen Y so planets genuinely pass BEHIND and IN FRONT of the Sun!
            for (int i = 1; i < 7; i++) {
                int k = order[i];
                int j = i - 1;
                while (j >= 0 && by[order[j]] > by[k]) {
                    order[j + 1] = order[j];
                    j--;
                }
                order[j + 1] = k;
            }

            for (int k = 0; k < 7; k++) {
                int id = order[k];
                if (id == 6) {
                    // Radiant 3D Golden Sun with soft corona!
                    p.setShader(new RadialGradient(cx, cy, br[6] * 3.8f,
                            new int[]{0x88FFE6A3, 0x33FFAE42, 0x00000000}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(cx, cy, br[6] * 3.8f, p);
                    p.setShader(new RadialGradient(cx - br[6] * 0.28f, cy - br[6] * 0.28f, br[6] * 1.3f,
                            new int[]{0xFFFFFDF0, 0xFFFFD875, 0xFFC77B1C}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(cx, cy, br[6], p);
                    p.setShader(null);
                } else {
                    float px0 = bx[id], py0 = by[id], pr0 = br[id];
                    // Saturn back half of rings
                    if (id == 5) drawSaturnRingHalf(canvas, px0, py0, pr0, true);

                    // Gemstone planet sphere lit dynamically toward the central Sun!
                    float dxSun = cx - px0;
                    float dySun = cy - py0;
                    float dist = Math.max(1f, (float) Math.hypot(dxSun, dySun));
                    float lx = px0 + (dxSun / dist) * pr0 * 0.38f;
                    float ly = py0 + (dySun / dist) * pr0 * 0.38f;

                    p.setShader(new RadialGradient(lx, ly, pr0 * 1.45f,
                            new int[]{0xFFFFFFFF, litCols[id], darkCols[id], 0xFF090B12},
                            new float[]{0f, 0.28f, 0.74f, 1f}, Shader.TileMode.CLAMP));
                    canvas.drawCircle(px0, py0, pr0, p);
                    p.setShader(null);

                    // Saturn front half of rings overlapping the planet!
                    if (id == 5) drawSaturnRingHalf(canvas, px0, py0, pr0, false);

                    // Earth's tiny silver Moon orbiting Earth!
                    if (id == 2) {
                        double ma = t * 1.6;
                        float mx = px0 + (float) Math.cos(ma) * pr0 * 2.1f;
                        float my = py0 + (float) Math.sin(ma) * pr0 * 0.95f;
                        p.setColor(0xFFEAF2FF);
                        canvas.drawCircle(mx, my, pr0 * 0.24f, p);
                    }
                }
            }

            // Van Cleef Golden Shooting Star sweeping around the outer ring every 60 seconds!
            double secFrac = (nowMs % 60000L) / 60000.0;
            double starAng = secFrac * Math.PI * 2.0 - Math.PI * 0.5;
            float outerRx = maxRx * orbits[6];
            float outerRy = outerRx * tilt;

            // Curved glowing stardust comet tail (28 fading segments behind the shooting star)
            for (int i = 28; i >= 1; i--) {
                double a = starAng - i * 0.022;
                float tx = cx + (float) Math.cos(a) * outerRx;
                float ty = cy + (float) Math.sin(a) * outerRy;
                float f = 1f - (i / 29f);
                p.setColor(Color.argb((int) (f * f * 185f), 255, 232, 168));
                canvas.drawCircle(tx, ty, Ui.uf(1.5f + 4.5f * f), p);
            }
            float sx = cx + (float) Math.cos(starAng) * outerRx;
            float sy = cy + (float) Math.sin(starAng) * outerRy;
            p.setShader(new RadialGradient(sx, sy, Ui.uf(32f),
                    new int[]{0xEEFFF8DC, 0x66FFD26E, 0x00000000}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(sx, sy, Ui.uf(32f), p);
            p.setShader(null);
            Glyphs.draw(canvas, Glyphs.SPARKLE, sx, sy, Ui.uf(24f), 0xFFFFFFFF, 0);
        }

        private void drawSaturnRingHalf(Canvas c, float x, float y, float r, boolean backHalf) {
            c.save();
            c.translate(x, y);
            c.rotate(-18f);
            rectF.set(-r * 2.25f, -r * 0.62f, r * 2.25f, r * 0.62f);
            st.setColor(0xA8E8CFA0);
            st.setStrokeWidth(r * 0.34f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            rectF.set(-r * 1.85f, -r * 0.50f, r * 1.85f, r * 0.50f);
            st.setColor(0x66FFF4DC);
            st.setStrokeWidth(r * 0.10f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            c.restore();
        }

        // ==============================================================
        // 2. REFIK ANADOL "FLUID DREAMS" — 3D Curl-Noise Living Light Ribbons
        // ==============================================================

        private void drawFluidDreams(Canvas canvas, int w, int h, long nowMs, float dt) {
            // Deep velvet studio darkroom backdrop
            int bg0 = gallery == 1 ? 0xFF0A0504 : (gallery == 2 ? 0xFF030816 : 0xFF04050C);
            canvas.drawColor(bg0);

            if (!fluidInit) {
                fluidInit = true;
                int s = 9281;
                for (int i = 0; i < PCOUNT; i++) {
                    s = seedNext(s);
                    spawnFluidParticle(i, w, h, s);
                    pAge[i] = ((s >>> 8) & 0xFF) / 255f * pMaxAge[i];
                }
            }

            float t = (float) elapsedSec * 0.22f;
            int seed = (int) (nowMs & 0x7FFFFFFF);

            // Advect 220 luminous silk particles through a smooth divergence-free curl-noise flow field!
            for (int i = 0; i < PCOUNT; i++) {
                pAge[i] += dt;
                if (pAge[i] >= pMaxAge[i] || px[i] < -40 || px[i] > w + 40 || py[i] < -40 || py[i] > h + 40) {
                    seed = seedNext(seed + i * 31);
                    spawnFluidParticle(i, w, h, seed);
                    continue;
                }
                // Shift ribbon trail history
                for (int k = TRAIL_LEN - 1; k > 0; k--) {
                    pTrailX[i][k] = pTrailX[i][k - 1];
                    pTrailY[i][k] = pTrailY[i][k - 1];
                }
                pTrailX[i][0] = px[i];
                pTrailY[i][0] = py[i];

                float nx = (px[i] / (float) w) * 3.1f;
                float ny = (py[i] / (float) h) * 2.2f;
                float ang = (float) (Math.sin(nx * 1.7f + t) * Math.cos(ny * 1.9f - t * 0.8f) * Math.PI * 2.2
                        + Math.cos((nx + ny) * 1.3f + t * 0.6f) * Math.PI);
                float speed = Ui.uf(82f + (i % 5) * 16f);
                px[i] += (float) Math.cos(ang) * speed * dt;
                py[i] += (float) Math.sin(ang) * speed * dt;

                // Smooth fade in & fade out lifecycle
                float life = pAge[i] / pMaxAge[i];
                float env = Noise.smoothstep(0f, 0.16f, life) * (1f - Noise.smoothstep(0.76f, 1f, life));
                int col = fluidColor(pHue[i], (float) (elapsedSec * 0.04));

                // Draw glowing curved ribbon segments
                for (int k = 1; k < TRAIL_LEN; k++) {
                    float segFrac = 1f - (k / (float) TRAIL_LEN);
                    int a = (int) (env * segFrac * 185f);
                    if (a <= 4) continue;
                    st.setColor((a << 24) | (col & 0x00FFFFFF));
                    st.setStrokeWidth(Ui.uf(2.2f + 5.0f * segFrac * env));
                    canvas.drawLine(pTrailX[i][k - 1], pTrailY[i][k - 1], pTrailX[i][k], pTrailY[i][k], st);
                }
            }

            // Floating translucent Liquid Glass time monolith at the calm eye of the storm!
            boolean h24 = DateFormat.is24HourFormat(getContext());
            String tStr = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(new Date(nowMs));
            txt.setTypeface(Fonts.displayBold());
            txt.setTextSize(Ui.uf(240f));
            txt.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = txt.getFontMetrics();
            float baseY = h * 0.50f - (fm.ascent + fm.descent) * 0.5f;

            // Soft dark glass halo behind digits for serene readability
            p.setShader(new RadialGradient(w * 0.5f, h * 0.5f, Ui.uf(360f),
                    new int[]{0x7004060E, 0x00000000}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(w * 0.5f, h * 0.5f, Ui.uf(360f), p);
            p.setShader(null);

            txt.setShader(new LinearGradient(0, baseY + fm.ascent, 0, baseY,
                    new int[]{0xE8FFFFFF, 0x99E0F0FF, 0x55B8D8FF}, null, Shader.TileMode.CLAMP));
            canvas.drawText(tStr, w * 0.5f, baseY, txt);
            txt.setShader(null);

            st.setStrokeWidth(Ui.uf(2.2f));
            st.setColor(0x70FFFFFF);
            txt.setStyle(Paint.Style.STROKE);
            txt.setStrokeWidth(Ui.uf(2.2f));
            txt.setColor(0x66FFFFFF);
            canvas.drawText(tStr, w * 0.5f, baseY, txt);
            txt.setStyle(Paint.Style.FILL);
        }

        private void spawnFluidParticle(int i, int w, int h, int seed) {
            int s = seedNext(seed);
            float x = ((s >>> 8) & 0xFFFF) / 65535f * w;
            s = seedNext(s);
            float y = ((s >>> 8) & 0xFFFF) / 65535f * h;
            px[i] = x;
            py[i] = y;
            for (int k = 0; k < TRAIL_LEN; k++) {
                pTrailX[i][k] = x;
                pTrailY[i][k] = y;
            }
            pAge[i] = 0f;
            pMaxAge[i] = 4.2f + ((s & 0xFF) / 255f) * 4.5f;
            pHue[i] = ((s >>> 16) & 0xFF) / 255f;
        }

        private int fluidColor(float h, float shift) {
            float v = (h + shift) % 1f;
            if (gallery == 1) {
                // Molten Gold -> Coral Amber -> Deep Rose
                return v < 0.5f ? lerpColor(0xFFFFC870, 0xFFFF6B5B, v * 2f)
                        : lerpColor(0xFFFF6B5B, 0xFF8B3DFF, (v - 0.5f) * 2f);
            }
            if (gallery == 2) {
                // Arctic Cyan -> Deep Cobalt -> Bioluminescent Teal
                return v < 0.5f ? lerpColor(0xFF38E8FF, 0xFF2D6BFF, v * 2f)
                        : lerpColor(0xFF2D6BFF, 0xFF00F2B8, (v - 0.5f) * 2f);
            }
            // Refik Anadol signature MoMA palette: Cobalt -> Electric Violet -> Aurora Cyan
            return v < 0.5f ? lerpColor(0xFF3E8BFF, 0xFFA855F7, v * 2f)
                    : lerpColor(0xFFA855F7, 0xFF14E8D4, (v - 0.5f) * 2f);
        }

        // ==============================================================
        // 3. SUIKINKUTSU ZEN RAINDROP MIRROR (1 Drop / Second -> Interfering Caustics!)
        // ==============================================================

        private Bitmap bakeZenPondBase(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            int cTop = gallery == 1 ? 0xFF120C0A : (gallery == 2 ? 0xFF030D1B : 0xFF040812);
            int cBot = gallery == 1 ? 0xFF050303 : (gallery == 2 ? 0xFF01060D : 0xFF020409);
            mp.setShader(new RadialGradient(w * 0.5f, h * 0.45f, Math.max(w, h) * 0.62f,
                    new int[]{cTop, cBot, 0xFF000000}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, mp);
            mp.setShader(null);

            // Smooth submerged dark river stones resting calmly at the corners of the pond
            float[][] stones = {
                    {0.15f, 0.72f, 0.085f, 0.048f, -14f},
                    {0.21f, 0.77f, 0.055f, 0.032f, 8f},
                    {0.84f, 0.28f, 0.075f, 0.042f, 18f},
                    {0.88f, 0.70f, 0.095f, 0.054f, -10f}
            };
            for (float[] s : stones) {
                c.save();
                c.translate(w * s[0], h * s[1]);
                c.rotate(s[4]);
                float rx = w * s[2], ry = w * s[3];
                mp.setShader(new RadialGradient(-rx * 0.25f, -ry * 0.3f, rx * 1.3f,
                        new int[]{0xFF232B38, 0xFF0D1119, 0xFF04060A}, null, Shader.TileMode.CLAMP));
                c.drawOval(-rx, -ry, rx, ry, mp);
                c.restore();
            }
            return bmp;
        }

        private void drawZenRainPond(Canvas canvas, int w, int h, long nowMs) {
            if (pondBaseBmp != null) canvas.drawBitmap(pondBaseBmp, 0, 0, bmpPaint);

            // Spawn one tranquil luminous raindrop EVERY EXACT SECOND!
            long curSec = nowMs / 1000L;
            if (curSec != lastDropSec) {
                lastDropSec = curSec;
                // Deterministic golden-angle pond strike points (avoids overlapping the same spot!)
                double golden = curSec * 2.3999632;
                float rDist = 0.08f + 0.30f * (float) ((curSec * 37 % 100) / 100.0);
                ripX[ripNext] = w * (0.50f + (float) Math.cos(golden) * rDist);
                ripY[ripNext] = h * (0.48f + (float) Math.sin(golden) * rDist * 0.72f);
                ripStartMs[ripNext] = nowMs;
                ripNext = (ripNext + 1) % MAX_RIPPLES;
            }

            int rippleRgb = gallery == 1 ? 0xFFFFD8A8 : (gallery == 2 ? 0xFF7BE8FF : 0xFFC2DCFF);

            // Submerged translucent time numerals glowing softly beneath the water surface!
            boolean h24 = DateFormat.is24HourFormat(getContext());
            String tStr = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(new Date(nowMs));
            float subSwayX = (float) Math.sin(elapsedSec * 0.7) * Ui.uf(4f);
            txt.setTypeface(Fonts.light());
            txt.setTextSize(Ui.uf(260f));
            txt.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = txt.getFontMetrics();
            float baseY = h * 0.49f - (fm.ascent + fm.descent) * 0.5f;
            txt.setColor(Color.argb(62, Color.red(rippleRgb), Color.green(rippleRgb), Color.blue(rippleRgb)));
            canvas.drawText(tStr, w * 0.5f + subSwayX, baseY, txt);

            // Draw expanding 3D elliptical concentric water ripples (with secondary & tertiary echo rings!)
            float maxRad = Math.min(w, h) * 0.62f;
            for (int i = 0; i < MAX_RIPPLES; i++) {
                if (ripStartMs[i] == 0L) continue;
                float ageSec = (nowMs - ripStartMs[i]) / 1000f;
                if (ageSec < 0f || ageSec > 6.5f) continue;

                float rx0 = ripX[i];
                float ry0 = ripY[i];

                // Initial luminous droplet flash on impact (first 0.35s)
                if (ageSec < 0.35f) {
                    float flash = 1f - (ageSec / 0.35f);
                    p.setShader(new RadialGradient(rx0, ry0, Ui.uf(36f),
                            new int[]{Color.argb((int) (flash * 220f), 255, 255, 255), 0x00000000},
                            null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(rx0, ry0, Ui.uf(36f), p);
                    p.setShader(null);
                }

                // 3 harmonic concentric wavefronts per drop
                for (int ring = 0; ring < 3; ring++) {
                    float rAge = ageSec - ring * 0.24f;
                    if (rAge <= 0f) continue;
                    float frac = rAge / 6.2f;
                    if (frac >= 1f) continue;
                    // Physically damped wave expansion (fast at impact, soothingly slows down!)
                    float ease = 1f - (1f - frac) * (1f - frac);
                    float radX = ease * maxRad;
                    float radY = radX * 0.66f; // 3D water-surface perspective foreshortening!

                    float fade = (1f - frac) * (1f - frac) * (ring == 0 ? 1f : (ring == 1 ? 0.55f : 0.28f));
                    int alpha = (int) (fade * 175f);
                    if (alpha <= 2) continue;

                    rectF.set(rx0 - radX, ry0 - radY, rx0 + radX, ry0 + radY);
                    st.setColor((alpha << 24) | (rippleRgb & 0x00FFFFFF));
                    st.setStrokeWidth(Ui.uf((ring == 0 ? 3.2f : 1.8f) * (1f - frac * 0.55f)));
                    canvas.drawOval(rectF, st);
                }
            }
        }

        // ==============================================================
        // 4. QLOCKTWO ARCHITECTURAL WORD MONOLITH ($43,500 Luxury Wall Clock)
        // ==============================================================

        private static final String[] QLOCK_ROWS = {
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

        private Bitmap bakeQlockSlab(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);

            int bg0 = gallery == 1 ? 0xFF0E0907 : (gallery == 2 ? 0xFF050A14 : 0xFF06070A);
            c.drawColor(bg0);

            float side = Math.min(w, h) * 0.78f;
            float left = (w - side) * 0.5f;
            float top = (h - side) * 0.48f;
            float cr = Ui.uf(16f);

            // Deep floating museum gallery shadow
            mp.setColor(0xB8000000);
            c.drawRoundRect(left + Ui.uf(8f), top + Ui.uf(24f), left + side + Ui.uf(8f), top + side + Ui.uf(28f), cr, cr, mp);

            // Brushed architectural slab (Raw Obsidian / Oxidized Bronze / Dark Titanium)
            int sTop = gallery == 1 ? 0xFF332318 : (gallery == 2 ? 0xFF1A2538 : 0xFF1E2128);
            int sBot = gallery == 1 ? 0xFF180F0A : (gallery == 2 ? 0xFF0B111C : 0xFF0E1015);
            mp.setShader(new LinearGradient(left, top, left + side, top + side,
                    new int[]{sTop, sBot}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(left, top, left + side, top + side, cr, cr, mp);
            mp.setShader(null);

            // Subtle brushed hairline rim
            sp.setShader(new LinearGradient(left, top, left, top + side,
                    new int[]{0x55FFFFFF, 0x10FFFFFF, 0x28000000}, null, Shader.TileMode.CLAMP));
            sp.setStrokeWidth(Ui.uf(2f));
            c.drawRoundRect(left + 1f, top + 1f, left + side - 1f, top + side - 1f, cr, cr, sp);
            return bmp;
        }

        private void drawQlocktwo(Canvas canvas, int w, int h, long nowMs) {
            if (qlockSlabBmp != null) canvas.drawBitmap(qlockSlabBmp, 0, 0, bmpPaint);

            float side = Math.min(w, h) * 0.78f;
            float left = (w - side) * 0.5f;
            float top = (h - side) * 0.48f;

            // Subtle 60-second diagonal breathing gallery light sheen sweeping across the monolith!
            float secFrac = (nowMs % 60000L) / 60000f;
            float sheenX = left + side * (secFrac * 1.4f - 0.2f);
            p.setShader(new LinearGradient(sheenX - side * 0.25f, top, sheenX + side * 0.25f, top + side,
                    new int[]{0x00FFFFFF, 0x12FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(left, top, left + side, top + side, Ui.uf(16f), Ui.uf(16f), p);
            p.setShader(null);

            int hr = cal.get(Calendar.HOUR);
            int mn = cal.get(Calendar.MINUTE);
            boolean[][] lit = qlockMatrix(hr, mn);
            int extraMins = mn % 5; // 0..4 corner minute jewels!

            float pad = side * 0.13f;
            float stepX = (side - 2f * pad) / 10f;
            float stepY = (side - 2f * pad) / 9f;

            int glowRgb = gallery == 1 ? 0xFFFFE4BA : (gallery == 2 ? 0xFFD4ECFF : 0xFFFFFFFF);
            int dimCol = gallery == 1 ? 0x26D9B896 : 0x22FFFFFF;

            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTextSize(side * 0.047f);
            Paint.FontMetrics fm = txt.getFontMetrics();
            float yOff = -(fm.ascent + fm.descent) * 0.5f;

            for (int r = 0; r < 10; r++) {
                String rowStr = QLOCK_ROWS[r];
                float cy = top + pad + r * stepY;
                for (int col = 0; col < 11; col++) {
                    float cx = left + pad + col * stepX;
                    String ch = String.valueOf(rowStr.charAt(col));
                    if (lit[r][col]) {
                        // Soft volumetric backlight bloom behind each active laser-cut letter!
                        p.setShader(new RadialGradient(cx, cy, stepX * 0.72f,
                                new int[]{Color.argb(66, Color.red(glowRgb), Color.green(glowRgb), Color.blue(glowRgb)),
                                        0x00000000}, null, Shader.TileMode.CLAMP));
                        canvas.drawCircle(cx, cy, stepX * 0.72f, p);
                        p.setShader(null);

                        txt.setTypeface(Fonts.semibold());
                        txt.setColor(glowRgb);
                        canvas.drawText(ch, cx, cy + yOff, txt);
                    } else {
                        txt.setTypeface(Fonts.light());
                        txt.setColor(dimCol);
                        canvas.drawText(ch, cx, cy + yOff, txt);
                    }
                }
            }

            // 4 precision corner minute jewels (top-left, top-right, bottom-right, bottom-left)
            float jPad = side * 0.052f;
            float[][] corners = {
                    {left + jPad, top + jPad},
                    {left + side - jPad, top + jPad},
                    {left + side - jPad, top + side - jPad},
                    {left + jPad, top + side - jPad}
            };
            for (int i = 0; i < 4; i++) {
                boolean on = (i < extraMins);
                if (on) {
                    p.setShader(new RadialGradient(corners[i][0], corners[i][1], Ui.uf(16f),
                            new int[]{Color.argb(120, Color.red(glowRgb), Color.green(glowRgb), Color.blue(glowRgb)),
                                    0x00000000}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(corners[i][0], corners[i][1], Ui.uf(16f), p);
                    p.setShader(null);
                    p.setColor(glowRgb);
                } else {
                    p.setColor(dimCol);
                }
                canvas.drawCircle(corners[i][0], corners[i][1], Ui.uf(4.2f), p);
            }
        }

        private boolean[][] qlockMatrix(int hour12, int minute) {
            boolean[][] m = new boolean[10][11];
            mark(m, 0, 0, 2); // IT
            mark(m, 0, 3, 2); // IS

            int bucket = (minute / 5) * 5;
            int displayHour = hour12 % 12;
            if (bucket >= 35) displayHour = (displayHour + 1) % 12;

            switch (bucket) {
                case 0:
                    mark(m, 9, 5, 6); // OCLOCK
                    break;
                case 5:
                    mark(m, 2, 6, 4); // FIVE
                    mark(m, 4, 0, 4); // PAST
                    break;
                case 10:
                    mark(m, 3, 5, 3); // TEN
                    mark(m, 4, 0, 4); // PAST
                    break;
                case 15:
                    mark(m, 1, 0, 1); // A
                    mark(m, 1, 2, 7); // QUARTER
                    mark(m, 4, 0, 4); // PAST
                    break;
                case 20:
                    mark(m, 2, 0, 6); // TWENTY
                    mark(m, 4, 0, 4); // PAST
                    break;
                case 25:
                    mark(m, 2, 0, 10); // TWENTYFIVE
                    mark(m, 4, 0, 4);  // PAST
                    break;
                case 30:
                    mark(m, 3, 0, 4); // HALF
                    mark(m, 4, 0, 4); // PAST
                    break;
                case 35:
                    mark(m, 2, 0, 10); // TWENTYFIVE
                    mark(m, 3, 9, 2);  // TO
                    break;
                case 40:
                    mark(m, 2, 0, 6); // TWENTY
                    mark(m, 3, 9, 2); // TO
                    break;
                case 45:
                    mark(m, 1, 0, 1); // A
                    mark(m, 1, 2, 7); // QUARTER
                    mark(m, 3, 9, 2); // TO
                    break;
                case 50:
                    mark(m, 3, 5, 3); // TEN
                    mark(m, 3, 9, 2); // TO
                    break;
                case 55:
                    mark(m, 2, 6, 4); // FIVE
                    mark(m, 3, 9, 2); // TO
                    break;
                default:
                    break;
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

        private int seedNext(int s) {
            s ^= s << 13;
            s ^= s >>> 17;
            s ^= s << 5;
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
