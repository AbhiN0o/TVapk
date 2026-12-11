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
 * Four continuous, high-res 60fps Fictional & Kinetic 3D Screensavers — every single one
 * built with constant layered motion AND unmistakable Hour / Minute / Second readability:
 *
 *   0. SOLAR SYSTEM CHRONOMETER (Upgraded Midnight Planétarium):
 *      - Inner Golden Sunbeam & 12/3/6/9 dial = EXACT HOUR
 *      - Middle Cyan Orbital Arc & Earth+Moon = EXACT MINUTE
 *      - Outer Shooting Star Comet lighting 60 celestial notches = EXACT SECOND
 *      - Plus Saturn with 3D depth-sorted rings, Mars, Jupiter & clean HH:MM:SS HUD!
 *
 *   1. CHRONO CHAIN REACTION (Perpetual Kinetic Marble & Domino Machine):
 *      - Archimedes spiral lift -> 3 glowing chime rails with shockwave bumpers ->
 *        360° gravity loop -> 12 cascading energy dominoes -> spring catapult -> repeat!
 *      - Continuous chain reaction synchronized to every passing second + HH:MM:SS display.
 *
 *   2. GARGANTUA BLACK HOLE VORTEX (Interstellar Sci-Fi):
 *      - Gravitational Einstein lensing halos, Doppler-beamed accretion disk, 160 Keplerian
 *        spiraling plasma particles falling into the Event Horizon, pulsing relativistic jets,
 *        60-second Photon Ring progress sweep & sleek sci-fi HH:MM:SS HUD.
 *
 *   3. ASTRAL ELDRITCH CHRONO-RINGS (Doctor Strange Arcane Mandalas):
 *      - Interlocking 3D counter-rotating golden & cyan sacred-geometry spell circles,
 *        cascading spark arcs on every second, and clear H / M / S arcane rune pointers.
 *
 * Left/Right switches installations live; Up/Down switches lighting moods; OK/Back exits.
 */
final class LivingArtView extends FrameLayout implements Choreographer.FrameCallback {

    static final int MODE_SOLAR_CHRONO = 0;
    static final int MODE_CHAIN_REACTION = 1;
    static final int MODE_BLACK_HOLE = 2;
    static final int MODE_ELDRITCH_RINGS = 3;

    static final String[] MODE_NAMES = {
            "Solar System Chronometer",
            "Chrono Chain Reaction",
            "Gargantua Black Hole",
            "Astral Eldritch Rings"
    };

    static final String[] GALLERY_NAMES = {
            "Cosmic Obsidian",
            "Molten Gold & Ember",
            "Cyber Cyan & Violet"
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
        setBackgroundColor(0xFF020409);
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
        showBanner(MODE_NAMES[mode] + "   \u00B7   \u2190/\u2192 Switch   \u00B7   \u2191/\u2193 Mood");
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

        // Subtle 3D gyroscopic breathing perspective
        float rY = (float) (Math.sin(elapsed * 0.22) * (mode == MODE_CHAIN_REACTION ? 3.2 : 5.5));
        float rX = (float) (Math.cos(elapsed * 0.17) * (mode == MODE_CHAIN_REACTION ? 2.4 : 4.0));
        stage.setRotationY(rY);
        stage.setRotationX(rX);

        stage.tick(elapsed);
        hud.tick();
        Choreographer.getInstance().postFrameCallback(this);
    }

    // ================================================================== Clean HH:MM:SS HUD + Switch Pill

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
            timePaint.setTextSize(Ui.uf(74f));
            timePaint.setColor(0xEEFFFFFF);

            secPaint.setTypeface(Fonts.semibold());
            secPaint.setTextSize(Ui.uf(30f));
            secPaint.setColor(0xB898C8FF);

            datePaint.setTypeface(Fonts.regular());
            datePaint.setTextSize(Ui.uf(19f));
            datePaint.setLetterSpacing(0.14f);
            datePaint.setColor(0x88FFFFFF);

            pillRim.setStyle(Paint.Style.STROKE);
            pillRim.setStrokeWidth(Ui.uf(1.5f));
            pillText.setTypeface(Fonts.semibold());
            pillText.setTextSize(Ui.uf(22f));
            pillText.setTextAlign(Paint.Align.CENTER);
            refreshSec();
        }

        void tick() {
            boolean needInval = refreshSec();
            long rem = toastUntilMs - System.currentTimeMillis();
            if (rem > 0) {
                float target = rem < 500 ? rem / 500f : 1f;
                if (Math.abs(target - toastAlpha) > 0.01f) {
                    toastAlpha = target;
                    needInval = true;
                }
            } else if (toastAlpha > 0f) {
                toastAlpha = 0f;
                needInval = true;
            }
            if (needInval) invalidate();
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
            float padX = Ui.uf(66f);
            float botY = h - Ui.uf(52f);

            // Crisp live HH:MM:SS readout bottom-left so time is ALWAYS unmistakable at a glance!
            float hmW = timePaint.measureText(hmStr);
            canvas.drawText(hmStr, padX, botY - Ui.uf(28f), timePaint);
            canvas.drawText(secStr, padX + hmW + Ui.uf(4f), botY - Ui.uf(32f), secPaint);
            canvas.drawText(dateStr, padX + Ui.uf(4f), botY, datePaint);

            // Quiet signature bottom-right
            String cap = MODE_NAMES[mode].toUpperCase(Locale.getDefault());
            float cw = datePaint.measureText(cap);
            canvas.drawText(cap, w - padX - cw, botY, datePaint);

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

    // ================================================================== Main 3D Stage Renderer

    private final class StageView extends View {

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF rectF = new RectF();
        private final Path path = new Path();
        private final Calendar cal = Calendar.getInstance();

        private double elapsedSec;
        private int lastW, lastH;
        private Bitmap cosmosBgBmp;

        // ---- Gargantua Black Hole Vortex (160 Keplerian plasma particles!) ----
        private static final int BH_PARTICLES = 160;
        private final float[] bhOrbit = new float[BH_PARTICLES];
        private final float[] bhAngle = new float[BH_PARTICLES];
        private final float[] bhSpeed = new float[BH_PARTICLES];
        private final float[] bhSize = new float[BH_PARTICLES];
        private final float[] bhLayer = new float[BH_PARTICLES];

        // ---- Chain Reaction sparks & shockwave rings ----
        private static final int MAX_SHOCKS = 14;
        private final float[] shockX = new float[MAX_SHOCKS];
        private final float[] shockY = new float[MAX_SHOCKS];
        private final float[] shockAge = new float[MAX_SHOCKS];
        private final int[] shockCol = new int[MAX_SHOCKS];
        private int shockNext = 0;
        private int lastDominoHit = -1;
        private double lastChainTime = 0.0;

        StageView(Context c) {
            super(c);
            setCameraDistance(Ui.uf(5400f));
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeCap(Paint.Cap.ROUND);
            initParticles();
        }

        private void initParticles() {
            int s = 8821;
            for (int i = 0; i < BH_PARTICLES; i++) {
                s = nextRand(s);
                float rNorm = ((s >>> 8) & 0xFFFF) / 65535f;
                bhOrbit[i] = 0.22f + rNorm * rNorm * 0.78f;
                s = nextRand(s);
                bhAngle[i] = (((s >>> 8) & 0xFFFF) / 65535f) * 6.28318f;
                // Keplerian law: inner orbits whip around much faster than outer orbits!
                bhSpeed[i] = 0.35f + 1.55f / (0.28f + bhOrbit[i]);
                s = nextRand(s);
                bhSize[i] = 1.2f + (((s >>> 8) & 0xFF) / 255f) * 2.8f;
                bhLayer[i] = (((s >>> 16) & 0xFF) / 255f) - 0.5f;
            }
            for (int i = 0; i < MAX_SHOCKS; i++) shockAge[i] = 99f;
        }

        void tick(double elapsed) {
            this.elapsedSec = elapsed;
            invalidate();
        }

        void onConfigChanged() {
            rebuildCaches();
            invalidate();
        }

        void release() {
            if (cosmosBgBmp != null) { cosmosBgBmp.recycle(); cosmosBgBmp = null; }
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
            cosmosBgBmp = bakeStarryBackdrop(lastW, lastH);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            long nowMs = System.currentTimeMillis();
            cal.setTimeInMillis(nowMs);

            switch (mode) {
                case MODE_SOLAR_CHRONO:
                    drawSolarChronometer(canvas, w, h, nowMs);
                    break;
                case MODE_CHAIN_REACTION:
                    drawChronoChainReaction(canvas, w, h, nowMs);
                    break;
                case MODE_BLACK_HOLE:
                    drawGargantuaVortex(canvas, w, h, nowMs);
                    break;
                default:
                    drawEldritchChronoRings(canvas, w, h, nowMs);
                    break;
            }
        }

        // ==============================================================
        // 0. UPGRADED SOLAR SYSTEM CHRONOMETER (Crystal-Clear H / M / S!)
        // ==============================================================

        private Bitmap bakeStarryBackdrop(int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            int cMid = gallery == 1 ? 0xFF1A0F14 : (gallery == 2 ? 0xFF0A1432 : 0xFF080E22);
            int cOut = gallery == 1 ? 0xFF070305 : (gallery == 2 ? 0xFF020612 : 0xFF02040B);
            mp.setShader(new RadialGradient(w * 0.5f, h * 0.48f, Math.max(w, h) * 0.65f,
                    new int[]{cMid, cOut, 0xFF000000}, new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, mp);
            mp.setShader(null);

            int s = 5519;
            for (int i = 0; i < 360; i++) {
                s = nextRand(s);
                float x = ((s >>> 8) & 0xFFFF) / 65535f * w;
                s = nextRand(s);
                float y = ((s >>> 8) & 0xFFFF) / 65535f * h;
                s = nextRand(s);
                float rnd = ((s >>> 8) & 0xFF) / 255f;
                float r = 0.6f + rnd * rnd * 1.9f;
                int a = 50 + ((s >>> 16) & 0xC8);
                int col = (i % 6 == 0) ? Color.argb(a, 255, 224, 175)
                        : ((i % 4 == 0) ? Color.argb(a, 180, 222, 255) : Color.argb(a, 240, 246, 255));
                mp.setColor(col);
                c.drawCircle(x, y, r, mp);
                if (rnd > 0.93f) {
                    mp.setColor(Color.argb(a / 4, 210, 232, 255));
                    c.drawCircle(x, y, r * 3.4f, mp);
                }
            }
            return bmp;
        }

        private void drawSolarChronometer(Canvas canvas, int w, int h, long nowMs) {
            if (cosmosBgBmp != null) canvas.drawBitmap(cosmosBgBmp, 0, 0, bmpPaint);

            float cx = w * 0.50f;
            float cy = h * 0.48f;
            float maxRx = Math.min(w * 0.43f, h * 0.72f);
            float tilt = 0.52f; // Balanced 3D tilted ecliptic where 12/3/6/9 clock reading is effortless!

            int hr = cal.get(Calendar.HOUR);
            int mn = cal.get(Calendar.MINUTE);
            int sc = cal.get(Calendar.SECOND);
            float exactSec = sc + cal.get(Calendar.MILLISECOND) / 1000f;
            float exactMin = mn + exactSec / 60f;
            float exactHr = hr + exactMin / 60f;

            // Exact clock angles (radians, -PI/2 = 12 o'clock top!)
            double hrAng = Math.toRadians(exactHr * 30.0 - 90.0);
            double minAng = Math.toRadians(exactMin * 6.0 - 90.0);
            double secAng = Math.toRadians(exactSec * 6.0 - 90.0);

            int goldCol = gallery == 2 ? 0xFF9EE8FF : 0xFFFFD88C;
            int minCol = gallery == 1 ? 0xFFFF8858 : 0xFF4FF2FF;
            int secCol = gallery == 2 ? 0xFFD06BFF : 0xFFFFE69A;

            // 6 Orbital tracks:
            //   Track 1 (0.34): HOUR PLANET (Solar Gold Orbit + 12 Hour Beacons!)
            //   Track 3 (0.62): MINUTE PLANET (Earth & Moon + Glowing Minute Arc!)
            //   Track 5 (1.00): SECOND SHOOTING STAR (60 Celestial Notches!)
            float[] orbits = {0.21f, 0.34f, 0.48f, 0.62f, 0.80f, 1.00f};
            for (int i = 0; i < orbits.length; i++) {
                float rx = maxRx * orbits[i];
                float ry = rx * tilt;
                rectF.set(cx - rx, cy - ry, cx + rx, cy + ry);
                boolean isTimeRing = (i == 1 || i == 3 || i == 5);
                st.setColor(Color.argb(isTimeRing ? 92 : 34,
                        Color.red(goldCol), Color.green(goldCol), Color.blue(goldCol)));
                st.setStrokeWidth(Ui.uf(isTimeRing ? 2.0f : 1.1f));
                canvas.drawOval(rectF, st);
            }

            // 60 Celestial Second Ticks around outer ring + 12 Prominent Hour Markers (12, 3, 6, 9)!
            float outRx = maxRx * orbits[5];
            float outRy = outRx * tilt;
            txt.setTypeface(Fonts.semibold());
            txt.setTextSize(Ui.uf(22f));
            txt.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = txt.getFontMetrics();
            float tyOff = -(fm.ascent + fm.descent) * 0.5f;

            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0 - 90.0);
                boolean isHour = (i % 5 == 0);
                boolean passed = (i <= sc);
                float tickInner = isHour ? 0.945f : 0.972f;
                float x0 = cx + (float) Math.cos(a) * outRx * tickInner;
                float y0 = cy + (float) Math.sin(a) * outRy * tickInner;
                float x1 = cx + (float) Math.cos(a) * outRx * 1.005f;
                float y1 = cy + (float) Math.sin(a) * outRy * 1.005f;

                int alpha = isHour ? (passed ? 225 : 115) : (passed ? 130 : 42);
                st.setColor(Color.argb(alpha, Color.red(secCol), Color.green(secCol), Color.blue(secCol)));
                st.setStrokeWidth(Ui.uf(isHour ? 2.8f : 1.3f));
                canvas.drawLine(x0, y0, x1, y1, st);

                // Crisp cardinal hour numerals (12, 3, 6, 9) floating gently outside the celestial ring!
                if (i == 0 || i == 15 || i == 30 || i == 45) {
                    int num = (i == 0) ? 12 : (i / 5);
                    float nx = cx + (float) Math.cos(a) * outRx * 1.075f;
                    float ny = cy + (float) Math.sin(a) * outRy * 1.075f;
                    txt.setColor(Color.argb(185, Color.red(goldCol), Color.green(goldCol), Color.blue(goldCol)));
                    canvas.drawText(String.valueOf(num), nx, ny + tyOff, txt);
                }
            }

            // ---- CLEAR MINUTE PROGRESS ARC along Orbit 3 (Earth's Minute Track) ----
            float minRx = maxRx * orbits[3];
            float minRy = minRx * tilt;
            rectF.set(cx - minRx, cy - minRy, cx + minRx, cy + minRy);
            st.setColor(Color.argb(165, Color.red(minCol), Color.green(minCol), Color.blue(minCol)));
            st.setStrokeWidth(Ui.uf(3.8f));
            canvas.drawArc(rectF, -90f, exactMin * 6f, false, st);

            // ---- CLEAR HOUR GOLDEN SUNBEAM RAY from Sun -> Hour Planet (Orbit 1) ----
            float hrRx = maxRx * orbits[1];
            float hrRy = hrRx * tilt;
            float hx = cx + (float) Math.cos(hrAng) * hrRx;
            float hy = cy + (float) Math.sin(hrAng) * hrRy;
            st.setShader(new LinearGradient(cx, cy, hx, hy,
                    new int[]{0xEEFFE8A6, 0xCCFFB84D}, null, Shader.TileMode.CLAMP));
            st.setStrokeWidth(Ui.uf(5.0f));
            canvas.drawLine(cx, cy, hx, hy, st);
            st.setShader(null);

            // Subtle Minute beam connecting Sun -> Earth (Orbit 3)
            float mx = cx + (float) Math.cos(minAng) * minRx;
            float my = cy + (float) Math.sin(minAng) * minRy;
            st.setShader(new LinearGradient(cx, cy, mx, my,
                    new int[]{0x444FF2FF, 0xCC4FF2FF}, null, Shader.TileMode.CLAMP));
            st.setStrokeWidth(Ui.uf(2.6f));
            canvas.drawLine(cx, cy, mx, my, st);
            st.setShader(null);

            // Build 6 celestial bodies + Sun and Z-sort by Y for true 3D depth occlusion!
            double t = elapsedSec;
            double[] angs = {
                    t * 0.42 + 1.1,    // 0: Mercury (ambient inner)
                    hrAng,             // 1: HOUR PLANET (Molten Gold Beacon!)
                    t * 0.16 + 2.7,    // 2: Mars (ambient red)
                    minAng,            // 3: MINUTE PLANET (Earth + Orbiting Moon!)
                    t * 0.065 + 4.4,   // 4: Saturn (with 3D Depth-Sorted Rings!)
                    secAng             // 5: SECOND SHOOTING STAR (Comet!)
            };
            float[] radii = {9f, 21f, 12f, 19f, 22f, 12f};
            int[] litCols = {0xFFC8E0B8, 0xFFFFE6A0, 0xFFFF8C6E, 0xFF66F2FF, 0xFFFCE2B0, 0xFFFFFFFF};
            int[] darkCols = {0xFF42593E, 0xFFB86416, 0xFF78241C, 0xFF0E4B8A, 0xFF7A5A34, 0xFFFFB240};

            final float[] bx = new float[7];
            final float[] by = new float[7];
            final float[] br = new float[7];
            final int[] order = {0, 1, 2, 3, 4, 5, 6}; // 6 = Sun
            bx[6] = cx; by[6] = cy; br[6] = Ui.uf(42f);

            for (int i = 0; i < 6; i++) {
                float rx = maxRx * orbits[i];
                float ry = rx * tilt;
                bx[i] = cx + (float) Math.cos(angs[i]) * rx;
                by[i] = cy + (float) Math.sin(angs[i]) * ry;
                float depthScale = 0.82f + 0.34f * ((float) Math.sin(angs[i]) * 0.5f + 0.5f);
                br[i] = Ui.uf(radii[i]) * depthScale;
            }

            for (int i = 1; i < 7; i++) {
                int k = order[i];
                int j = i - 1;
                while (j >= 0 && by[order[j]] > by[k]) {
                    order[j + 1] = order[j];
                    j--;
                }
                order[j + 1] = k;
            }

            // Draw Second Shooting Star curved comet tail first!
            for (int i = 34; i >= 1; i--) {
                double a = secAng - i * 0.020;
                float tx = cx + (float) Math.cos(a) * outRx;
                float ty = cy + (float) Math.sin(a) * outRy;
                float f = 1f - (i / 35f);
                p.setColor(Color.argb((int) (f * f * 200f),
                        Color.red(secCol), Color.green(secCol), Color.blue(secCol)));
                canvas.drawCircle(tx, ty, Ui.uf(1.6f + 5.2f * f), p);
            }

            for (int k = 0; k < 7; k++) {
                int id = order[k];
                if (id == 6) {
                    // Radiant Golden Sun
                    p.setShader(new RadialGradient(cx, cy, br[6] * 3.8f,
                            new int[]{0x90FFE6A3, 0x38FFAE42, 0x00000000}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(cx, cy, br[6] * 3.8f, p);
                    p.setShader(new RadialGradient(cx - br[6] * 0.25f, cy - br[6] * 0.25f, br[6] * 1.3f,
                            new int[]{0xFFFFFEF2, 0xFFFFD875, 0xFFC77B1C}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(cx, cy, br[6], p);
                    p.setShader(null);
                } else if (id == 5) {
                    // Blazing Shooting Star Comet Head (Exact Second!)
                    float sx = bx[5], sy = by[5];
                    p.setShader(new RadialGradient(sx, sy, Ui.uf(36f),
                            new int[]{0xFFFFFFFF, Color.argb(145, Color.red(secCol), Color.green(secCol), Color.blue(secCol)), 0x00000000},
                            null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(sx, sy, Ui.uf(36f), p);
                    p.setShader(null);
                    Glyphs.draw(canvas, Glyphs.SPARKLE, sx, sy, Ui.uf(26f), 0xFFFFFFFF, 0);
                } else {
                    float px0 = bx[id], py0 = by[id], pr0 = br[id];
                    if (id == 4) drawSaturnRingHalf(canvas, px0, py0, pr0, true);

                    // Luminous aura on Hour (1) and Minute (3) planets so you spot them instantaneously!
                    if (id == 1 || id == 3) {
                        int aura = (id == 1) ? goldCol : minCol;
                        p.setShader(new RadialGradient(px0, py0, pr0 * 2.4f,
                                new int[]{Color.argb(115, Color.red(aura), Color.green(aura), Color.blue(aura)), 0x00000000},
                                null, Shader.TileMode.CLAMP));
                        canvas.drawCircle(px0, py0, pr0 * 2.4f, p);
                    }

                    float dxS = cx - px0, dyS = cy - py0;
                    float dist = Math.max(1f, (float) Math.hypot(dxS, dyS));
                    float lx = px0 + (dxS / dist) * pr0 * 0.36f;
                    float ly = py0 + (dyS / dist) * pr0 * 0.36f;
                    p.setShader(new RadialGradient(lx, ly, pr0 * 1.45f,
                            new int[]{0xFFFFFFFF, litCols[id], darkCols[id], 0xFF090B12},
                            new float[]{0f, 0.28f, 0.74f, 1f}, Shader.TileMode.CLAMP));
                    canvas.drawCircle(px0, py0, pr0, p);
                    p.setShader(null);

                    if (id == 4) drawSaturnRingHalf(canvas, px0, py0, pr0, false);

                    // Earth's orbiting Moon (id == 3)
                    if (id == 3) {
                        double ma = t * 1.8;
                        float moonX = px0 + (float) Math.cos(ma) * pr0 * 2.0f;
                        float moonY = py0 + (float) Math.sin(ma) * pr0 * 1.0f;
                        p.setColor(0xFFEAF6FF);
                        canvas.drawCircle(moonX, moonY, pr0 * 0.22f, p);
                    }
                }
            }
        }

        private void drawSaturnRingHalf(Canvas c, float x, float y, float r, boolean backHalf) {
            c.save();
            c.translate(x, y);
            c.rotate(-18f);
            rectF.set(-r * 2.25f, -r * 0.62f, r * 2.25f, r * 0.62f);
            st.setColor(0xAEE8CFA0);
            st.setStrokeWidth(r * 0.34f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            rectF.set(-r * 1.85f, -r * 0.50f, r * 1.85f, r * 0.50f);
            st.setColor(0x66FFF4DC);
            st.setStrokeWidth(r * 0.10f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            c.restore();
        }

        // ==============================================================
        // 1. CHRONO CHAIN REACTION (Perpetual Kinetic Marble & Domino Machine!)
        // ==============================================================

        private void drawChronoChainReaction(Canvas canvas, int w, int h, long nowMs) {
            if (cosmosBgBmp != null) canvas.drawBitmap(cosmosBgBmp, 0, 0, bmpPaint);

            float dt = (float) Math.min(0.05, Math.max(0.004, elapsedSec - lastChainTime));
            lastChainTime = elapsedSec;

            int accentA = gallery == 1 ? 0xFFFFB24D : (gallery == 2 ? 0xFF42F5FF : 0xFF64D8FF);
            int accentB = gallery == 1 ? 0xFFFF5E42 : (gallery == 2 ? 0xFFC858FF : 0xFFFFC86B);
            int railCol = gallery == 1 ? 0xFF8C6239 : 0xFF566886;

            // Machine stage boundaries
            float left = w * 0.11f;
            float right = w * 0.89f;
            float top = h * 0.14f;
            float bot = h * 0.79f;
            float spanW = right - left;
            float spanH = bot - top;

            // ---- 1. Architectural Archimedes Spiral Lift Tower on Left ----
            float liftX = left + spanW * 0.04f;
            p.setShader(new LinearGradient(liftX - Ui.uf(24f), top, liftX + Ui.uf(24f), top,
                    new int[]{0x38FFFFFF, 0x10FFFFFF, 0x38FFFFFF}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(liftX - Ui.uf(24f), top, liftX + Ui.uf(24f), bot, Ui.uf(16f), Ui.uf(16f), p);
            p.setShader(null);
            // Continuously rotating helical screw blades inside lift column!
            st.setColor(Color.argb(140, Color.red(accentB), Color.green(accentB), Color.blue(accentB)));
            st.setStrokeWidth(Ui.uf(4f));
            float phaseScrew = (float) ((elapsedSec * 1.4) % 1.0);
            for (int i = -1; i < 11; i++) {
                float y0 = bot - (i + phaseScrew) * (spanH / 10f);
                if (y0 < top || y0 > bot) continue;
                canvas.drawLine(liftX - Ui.uf(18f), y0 + Ui.uf(10f), liftX + Ui.uf(18f), y0 - Ui.uf(10f), st);
            }

            // ---- 2. Three Tiered Glowing Chime Rails + 360° Vertical Loop-the-Loop ----
            // Rail 1: top-left -> upper-right (slope down right)
            float r1x0 = liftX + Ui.uf(24f), r1y0 = top + spanH * 0.08f;
            float r1x1 = left + spanW * 0.78f, r1y1 = top + spanH * 0.25f;
            // Rail 2: upper-right -> mid-left (slope down left, passes right through glowing Loop!)
            float r2x0 = left + spanW * 0.84f, r2y0 = top + spanH * 0.34f;
            float r2x1 = left + spanW * 0.22f, r2y1 = top + spanH * 0.56f;
            // Loop-the-loop centered near right-center of Rail 2!
            float loopCx = left + spanW * 0.56f;
            float loopCy = top + spanH * 0.35f;
            float loopR = spanH * 0.135f;
            // Rail 3: bottom domino deck (left -> right into spring catapult!)
            float r3x0 = left + spanW * 0.16f, r3y0 = bot - Ui.uf(12f);
            float r3x1 = left + spanW * 0.88f, r3y1 = bot - Ui.uf(12f);

            drawTrackRail(canvas, r1x0, r1y0, r1x1, r1y1, railCol, accentA);
            drawTrackRail(canvas, r2x0, r2y0, r2x1, r2y1, railCol, accentA);
            drawTrackRail(canvas, r3x0, r3y0, r3x1, r3y1, railCol, accentB);

            // Glowing 360° gravity loop ring
            st.setColor(Color.argb(120, Color.red(railCol), Color.green(railCol), Color.blue(railCol)));
            st.setStrokeWidth(Ui.uf(8f));
            canvas.drawCircle(loopCx, loopCy, loopR, st);
            st.setColor(Color.argb(180, Color.red(accentA), Color.green(accentA), Color.blue(accentA)));
            st.setStrokeWidth(Ui.uf(2.6f));
            canvas.drawCircle(loopCx, loopCy, loopR, st);

            // Chime bumper pins at the drop transitions!
            float bump1X = r1x1 + Ui.uf(26f), bump1Y = r1y1 + Ui.uf(16f);
            float bump2X = r2x1 - Ui.uf(24f), bump2Y = r2y1 + Ui.uf(24f);
            drawBumper(canvas, bump1X, bump1Y, accentB);
            drawBumper(canvas, bump2X, bump2Y, accentA);

            // ---- 3. 12 Cascading Glowing Neon Dominoes along Bottom Track ----
            // Synchronized cleanly to a 6-second continuous chain-reaction cycle!
            double cycle6 = (nowMs % 6000L) / 6000.0; // 0..1 every 6 seconds!
            int domCount = 12;
            float domStartX = left + spanW * 0.24f;
            float domEndX = left + spanW * 0.78f;
            float domW = Ui.uf(11f);
            float domH = Ui.uf(66f);
            int curHit = -1;

            for (int i = 0; i < domCount; i++) {
                float dx = domStartX + (i / (float) (domCount - 1)) * (domEndX - domStartX);
                // Domino wave sweeps from cycle 0.56 .. 0.82, then smoothly stands back up 0.88 .. 0.98!
                float triggerT = 0.56f + (i / (float) domCount) * 0.24f;
                float tiltDeg = 0f;
                boolean energized = false;
                if (cycle6 >= triggerT && cycle6 < 0.88) {
                    float f = Ui.clamp01((float) ((cycle6 - triggerT) / 0.045));
                    tiltDeg = f * 66f;
                    energized = true;
                    if (f > 0.1f && f < 0.65f) curHit = i;
                } else if (cycle6 >= 0.88) {
                    float resetF = 1f - Ui.clamp01((float) ((cycle6 - 0.88) / 0.10));
                    tiltDeg = resetF * 66f;
                }

                canvas.save();
                canvas.translate(dx, r3y0 - Ui.uf(4f));
                canvas.rotate(tiltDeg);
                int col = energized ? accentB : Color.argb(120, Color.red(accentA), Color.green(accentA), Color.blue(accentA));
                if (energized) {
                    p.setShader(new RadialGradient(0, -domH * 0.5f, Ui.uf(32f),
                            new int[]{Color.argb(115, Color.red(accentB), Color.green(accentB), Color.blue(accentB)), 0x00000000},
                            null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(0, -domH * 0.5f, Ui.uf(32f), p);
                    p.setShader(null);
                }
                p.setColor(col);
                canvas.drawRoundRect(-domW * 0.5f, -domH, domW * 0.5f, 0f, Ui.uf(4f), Ui.uf(4f), p);
                canvas.restore();
            }
            if (curHit >= 0 && curHit != lastDominoHit) {
                lastDominoHit = curHit;
                float hx = domStartX + (curHit / (float) (domCount - 1)) * (domEndX - domStartX);
                spawnShock(hx, r3y0 - domH * 0.5f, accentB);
            } else if (curHit < 0) {
                lastDominoHit = -1;
            }

            // ---- 4. Spring Catapult Arm on Bottom-Right ----
            float catX = left + spanW * 0.84f;
            float catY = r3y0 - Ui.uf(6f);
            float catKick = (cycle6 > 0.80 && cycle6 < 0.90)
                    ? (float) Math.sin(((cycle6 - 0.80) / 0.10) * Math.PI) * -42f : 0f;
            canvas.save();
            canvas.translate(catX, catY);
            canvas.rotate(catKick);
            st.setColor(accentB);
            st.setStrokeWidth(Ui.uf(7f));
            canvas.drawLine(-Ui.uf(38f), 0, Ui.uf(24f), 0, st);
            p.setColor(0xFFFFFFFF);
            canvas.drawCircle(0, 0, Ui.uf(9f), p);
            canvas.restore();

            // ---- 5. Animate 6 Continuous Luminous Marbles Flowing Through the Entire Machine! ----
            // Each marble is staggered by 1.0 second -> constant, hypnotic, multi-stage chain reaction!
            for (int m = 0; m < 6; m++) {
                float u = (float) (((nowMs + m * 1000L) % 6000L) / 6000.0);
                float mx, my;
                if (u < 0.16f) {
                    // Stage A: Rising up Archimedes spiral lift!
                    float f = u / 0.16f;
                    mx = liftX + (float) Math.sin(f * Math.PI * 6f) * Ui.uf(8f);
                    my = bot - f * (bot - r1y0);
                } else if (u < 0.34f) {
                    // Stage B: Rolling down Upper Chime Rail 1!
                    float f = (u - 0.16f) / 0.18f;
                    float acc = f * f * 0.45f + f * 0.55f;
                    mx = r1x0 + (r1x1 - r1x0) * acc;
                    my = r1y0 + (r1y1 - r1y0) * acc - Ui.uf(14f);
                } else if (u < 0.38f) {
                    // Stage C: Bouncing off Bumper 1 onto Rail 2!
                    float f = (u - 0.34f) / 0.04f;
                    if (f < 0.15f && m == 0) spawnShock(bump1X, bump1Y, accentB);
                    mx = r1x1 + (r2x0 - r1x1) * f;
                    my = r1y1 + (r2y0 - r1y1) * f - (float) Math.sin(f * Math.PI) * Ui.uf(34f);
                } else if (u < 0.56f) {
                    // Stage D: Racing down Rail 2 + 360° Gravity Loop-the-Loop!
                    float f = (u - 0.38f) / 0.18f;
                    if (f > 0.32f && f < 0.66f) {
                        float lf = (f - 0.32f) / 0.34f;
                        double la = Math.PI * 0.5 - lf * Math.PI * 2.0;
                        mx = loopCx + (float) Math.cos(la) * (loopR - Ui.uf(12f));
                        my = loopCy + (float) Math.sin(la) * (loopR - Ui.uf(12f));
                    } else {
                        float tf = f < 0.32f ? (f / 0.32f) * 0.48f : (0.52f + ((f - 0.66f) / 0.34f) * 0.48f);
                        mx = r2x0 + (r2x1 - r2x0) * tf;
                        my = r2y0 + (r2y1 - r2y0) * tf - Ui.uf(14f);
                    }
                } else if (u < 0.82f) {
                    // Stage E: Dropping off Bumper 2 & triggering the 12-Domino Chain Reaction!
                    float f = (u - 0.56f) / 0.26f;
                    if (f < 0.05f && m == 0) spawnShock(bump2X, bump2Y, accentA);
                    mx = r3x0 + (catX - r3x0) * f;
                    my = r3y0 - Ui.uf(15f);
                } else {
                    // Stage F: High-arc luminous Catapult Launch back into the Spiral Lift!
                    float f = (u - 0.82f) / 0.18f;
                    mx = catX + (liftX - catX) * f;
                    float arc = (float) Math.sin(f * Math.PI) * spanH * 0.42f;
                    my = catY - arc;
                }
                drawGlowMarble(canvas, mx, my, Ui.uf(13f), (m % 2 == 0) ? accentA : accentB);
            }

            // ---- 6. Expanding Luminous Shockwave Rings on Every Impact ----
            for (int i = 0; i < MAX_SHOCKS; i++) {
                if (shockAge[i] > 1.2f) continue;
                shockAge[i] += dt;
                float f = Ui.clamp01(shockAge[i] / 0.95f);
                float r = Ui.uf(12f + 78f * (1f - (1f - f) * (1f - f)));
                int a = (int) ((1f - f) * (1f - f) * 200f);
                st.setColor((a << 24) | (shockCol[i] & 0x00FFFFFF));
                st.setStrokeWidth(Ui.uf(3.5f * (1f - f * 0.6f)));
                canvas.drawCircle(shockX[i], shockY[i], r, st);
            }

            // ---- 7. Central 60-Second Kinetic Energy Charge Gauge ----
            float secFrac = (nowMs % 60000L) / 60000f;
            float gx = w * 0.50f - Ui.uf(170f);
            float gy = bot + Ui.uf(36f);
            p.setColor(0x28FFFFFF);
            canvas.drawRoundRect(gx, gy, gx + Ui.uf(340f), gy + Ui.uf(6f), Ui.uf(3f), Ui.uf(3f), p);
            p.setShader(new LinearGradient(gx, gy, gx + Ui.uf(340f), gy,
                    new int[]{accentA, accentB}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(gx, gy, gx + Ui.uf(340f) * secFrac, gy + Ui.uf(6f), Ui.uf(3f), Ui.uf(3f), p);
            p.setShader(null);
        }

        private void spawnShock(float x, float y, int col) {
            shockX[shockNext] = x;
            shockY[shockNext] = y;
            shockAge[shockNext] = 0f;
            shockCol[shockNext] = col;
            shockNext = (shockNext + 1) % MAX_SHOCKS;
        }

        private void drawTrackRail(Canvas c, float x0, float y0, float x1, float y1, int body, int glow) {
            st.setColor(Color.argb(55, Color.red(glow), Color.green(glow), Color.blue(glow)));
            st.setStrokeWidth(Ui.uf(14f));
            c.drawLine(x0, y0, x1, y1, st);
            st.setColor(body);
            st.setStrokeWidth(Ui.uf(6f));
            c.drawLine(x0, y0, x1, y1, st);
            st.setColor(Color.argb(190, Color.red(glow), Color.green(glow), Color.blue(glow)));
            st.setStrokeWidth(Ui.uf(2.2f));
            c.drawLine(x0, y0 - Ui.uf(2f), x1, y1 - Ui.uf(2f), st);
        }

        private void drawBumper(Canvas c, float x, float y, int col) {
            p.setShader(new RadialGradient(x, y, Ui.uf(26f),
                    new int[]{Color.argb(120, Color.red(col), Color.green(col), Color.blue(col)), 0x00000000},
                    null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, Ui.uf(26f), p);
            p.setShader(null);
            p.setColor(col);
            c.drawCircle(x, y, Ui.uf(11f), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(x, y, Ui.uf(5f), p);
        }

        private void drawGlowMarble(Canvas c, float x, float y, float r, int col) {
            p.setShader(new RadialGradient(x, y, r * 2.6f,
                    new int[]{Color.argb(135, Color.red(col), Color.green(col), Color.blue(col)), 0x00000000},
                    null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 2.6f, p);
            p.setShader(new RadialGradient(x - r * 0.35f, y - r * 0.35f, r * 1.35f,
                    new int[]{0xFFFFFFFF, col, 0xFF101828}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, p);
            p.setShader(null);
        }

        // ==============================================================
        // 2. GARGANTUA BLACK HOLE VORTEX (Interstellar Sci-Fi Chronometer!)
        // ==============================================================

        private void drawGargantuaVortex(Canvas canvas, int w, int h, long nowMs) {
            if (cosmosBgBmp != null) canvas.drawBitmap(cosmosBgBmp, 0, 0, bmpPaint);

            float cx = w * 0.50f;
            float cy = h * 0.48f;
            float holeR = Math.min(w, h) * 0.21f;
            float diskRx = w * 0.44f;
            float diskRy = h * 0.115f;

            int hotCol = gallery == 2 ? 0xFF7CF7FF : 0xFFFFF4D4;
            int midCol = gallery == 2 ? 0xFF7B4BFF : (gallery == 1 ? 0xFFFF5E2B : 0xFFFF9638);
            int deepCol = gallery == 2 ? 0xFF220E58 : 0xFF7A1C0E;

            float sec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f;
            float secPulse = 0.5f + 0.5f * (float) Math.sin(sec * Math.PI * 2.0);
            float t = (float) elapsedSec;

            // Wide relativistic bloom
            p.setShader(new RadialGradient(cx, cy, w * 0.48f,
                    new int[]{Color.argb(150, Color.red(midCol), Color.green(midCol), Color.blue(midCol)),
                            Color.argb(60, Color.red(deepCol), Color.green(deepCol), Color.blue(deepCol)),
                            0x00000000},
                    new float[]{0.12f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, w * 0.48f, p);
            p.setShader(null);

            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(-8f);

            // Subtle pulsing relativistic polar jets shooting up & down synced to every second!
            float jetH = h * (0.44f + 0.04f * secPulse);
            p.setShader(new LinearGradient(0, -jetH, 0, jetH,
                    new int[]{0x00000000, Color.argb((int) (40 + 45 * secPulse), Color.red(hotCol), Color.green(hotCol), Color.blue(hotCol)),
                            0x00000000},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(-Ui.uf(16f), -jetH, Ui.uf(16f), jetH, p);
            p.setShader(null);

            // Gravitationally lensed Einstein Halo Rings (back side of disk bent above & below!)
            for (int i = 0; i < 8; i++) {
                float f = i / 7f;
                float r = holeR * (1.04f + f * 0.48f + 0.015f * secPulse);
                int col = lerpColor(hotCol, deepCol, f);
                int a = (int) ((1f - f) * (1f - f) * 205f);
                st.setColor((a << 24) | (col & 0x00FFFFFF));
                st.setStrokeWidth(Ui.uf(16f * (1f - f * 0.5f)));
                canvas.drawCircle(0, 0, r, st);
            }

            // Back half of equatorial accretion disk + back-half spiraling plasma particles!
            drawAccretionArcs(canvas, holeR, diskRx, diskRy, hotCol, midCol, deepCol, true);
            drawBlackHoleParticles(canvas, holeR, diskRx, diskRy, hotCol, midCol, t, true);

            // Pitch-black Event Horizon singularity sphere
            p.setShader(new RadialGradient(0, 0, holeR * 1.03f,
                    new int[]{0xFF000000, 0xFF000000, 0xFF08050E, 0x00000000},
                    new float[]{0f, 0.90f, 0.97f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(0, 0, holeR * 1.03f, p);
            p.setShader(null);

            // Blazing Photon Ring + Live 60-Second Relativistic Sweep Arc!
            st.setColor(Color.argb(120, Color.red(hotCol), Color.green(hotCol), Color.blue(hotCol)));
            st.setStrokeWidth(Ui.uf(4.0f));
            canvas.drawCircle(0, 0, holeR * 0.99f, st);

            rectF.set(-holeR * 1.06f, -holeR * 1.06f, holeR * 1.06f, holeR * 1.06f);
            st.setColor(0xFFFFFFFF);
            st.setStrokeWidth(Ui.uf(5.2f));
            canvas.drawArc(rectF, -90f, sec * 6f, false, st);

            // Front half of blazing accretion disk + approaching Doppler-bright plasma particles!
            drawAccretionArcs(canvas, holeR, diskRx, diskRy, hotCol, midCol, deepCol, false);
            drawBlackHoleParticles(canvas, holeR, diskRx, diskRy, hotCol, midCol, t, false);

            canvas.restore();
        }

        private void drawAccretionArcs(Canvas c, float holeR, float diskRx, float diskRy,
                                       int hotCol, int midCol, int deepCol, boolean backHalf) {
            for (int i = 0; i < 14; i++) {
                float f = i / 13f;
                float rx = holeR * 1.14f + (diskRx - holeR * 1.14f) * f;
                float ry = holeR * 0.24f + (diskRy - holeR * 0.24f) * f;
                int col = f < 0.45f ? lerpColor(hotCol, midCol, f / 0.45f)
                        : lerpColor(midCol, deepCol, (f - 0.45f) / 0.55f);
                int a = (int) ((1f - f * 0.76f) * (backHalf ? 150f : 220f));
                st.setColor((a << 24) | (col & 0x00FFFFFF));
                st.setStrokeWidth(Ui.uf(14f * (1f - f * 0.45f)));
                rectF.set(-rx, -ry, rx, ry);
                c.drawArc(rectF, backHalf ? 180f : -6f, backHalf ? 180f : 192f, false, st);
            }
        }

        private void drawBlackHoleParticles(Canvas c, float holeR, float diskRx, float diskRy,
                                            int hotCol, int midCol, float t, boolean backHalf) {
            for (int i = 0; i < BH_PARTICLES; i++) {
                float ang = bhAngle[i] + t * bhSpeed[i];
                float sinA = (float) Math.sin(ang);
                if (backHalf ? (sinA >= 0f) : (sinA < 0f)) continue;

                // Particles gently spiral inward then respawn on outer edge
                float rFrac = bhOrbit[i] - ((t * 0.045f + i * 0.013f) % 0.72f);
                if (rFrac < 0.04f) rFrac += 0.72f;
                float rx = holeR * 1.08f + (diskRx - holeR * 1.08f) * rFrac;
                float ry = holeR * 0.22f + (diskRy - holeR * 0.22f) * rFrac;

                float x = (float) Math.cos(ang) * rx;
                float y = sinA * ry + bhLayer[i] * Ui.uf(14f);

                // Relativistic Doppler beaming: left approaching side blazes hotter!
                float doppler = 0.45f + 0.55f * Math.max(0f, -(float) Math.cos(ang));
                int col = lerpColor(midCol, hotCol, doppler);
                int a = (int) (doppler * (1f - rFrac * 0.45f) * 235f);
                p.setColor((a << 24) | (col & 0x00FFFFFF));
                c.drawCircle(x, y, Ui.uf(bhSize[i]), p);
            }
        }

        // ==============================================================
        // 3. ASTRAL ELDRITCH CHRONO-RINGS (Doctor Strange Arcane Mandalas!)
        // ==============================================================

        private void drawEldritchChronoRings(Canvas canvas, int w, int h, long nowMs) {
            if (cosmosBgBmp != null) canvas.drawBitmap(cosmosBgBmp, 0, 0, bmpPaint);

            float cx = w * 0.50f;
            float cy = h * 0.48f;
            float R = Math.min(w, h) * 0.415f;

            int fireGold = gallery == 2 ? 0xFF42F5FF : 0xFFFFB84C;
            int brightCore = gallery == 2 ? 0xFFE6FCFF : 0xFFFFF2C2;
            int arcaneEdge = gallery == 2 ? 0xFFA855F7 : 0xFFFF5E26;

            int hr = cal.get(Calendar.HOUR);
            int mn = cal.get(Calendar.MINUTE);
            float exactSec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f;
            float exactMin = mn + exactSec / 60f;
            float exactHr = hr + exactMin / 60f;
            float t = (float) elapsedSec;

            // Warm fiery mystic aura behind the mandala
            p.setShader(new RadialGradient(cx, cy, R * 1.35f,
                    new int[]{Color.argb(68, Color.red(fireGold), Color.green(fireGold), Color.blue(fireGold)),
                            Color.argb(28, Color.red(arcaneEdge), Color.green(arcaneEdge), Color.blue(arcaneEdge)),
                            0x00000000}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, R * 1.35f, p);
            p.setShader(null);

            // 1. Outer Counter-Rotating Sacred Geometry Shield (12-point arcane star + inscribed ticks)
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(-t * 9f);
            drawArcanePolygon(canvas, R * 0.94f, 6, 0f, fireGold, 115, 2.4f);
            drawArcanePolygon(canvas, R * 0.94f, 6, 30f, arcaneEdge, 95, 2.0f);
            // Outer runic circle ticks
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0);
                boolean major = (i % 5 == 0);
                st.setColor(Color.argb(major ? 195 : 85, Color.red(brightCore), Color.green(brightCore), Color.blue(brightCore)));
                st.setStrokeWidth(Ui.uf(major ? 2.6f : 1.3f));
                canvas.drawLine((float) Math.cos(a) * R * (major ? 0.94f : 0.97f),
                        (float) Math.sin(a) * R * (major ? 0.94f : 0.97f),
                        (float) Math.cos(a) * R * 1.02f, (float) Math.sin(a) * R * 1.02f, st);
            }
            canvas.restore();

            // 2. Middle Interlocking Rotating Square Mandalas (Octagram)
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(t * 14f);
            drawArcanePolygon(canvas, R * 0.68f, 4, 0f, brightCore, 150, 2.6f);
            drawArcanePolygon(canvas, R * 0.68f, 4, 45f, fireGold, 130, 2.2f);
            canvas.restore();

            // 3. Inner Fast-Spinning Arcane Core Ring
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(-t * 26f);
            drawArcanePolygon(canvas, R * 0.42f, 3, 0f, brightCore, 145, 2.2f);
            drawArcanePolygon(canvas, R * 0.42f, 3, 180f, arcaneEdge, 125, 2.0f);
            canvas.restore();

            // Base concentric spell circles
            st.setColor(Color.argb(145, Color.red(fireGold), Color.green(fireGold), Color.blue(fireGold)));
            st.setStrokeWidth(Ui.uf(3.2f));
            canvas.drawCircle(cx, cy, R * 1.02f, st);
            canvas.drawCircle(cx, cy, R * 0.72f, st);
            canvas.drawCircle(cx, cy, R * 0.44f, st);

            // ---- UNMISTAKABLE H / M / S ARCANE PROGRESS ARCS & GLOWING RUNE POINTERS ----
            // Hour Arc (Inner Ring R*0.44)
            drawSpellArcAndNode(canvas, cx, cy, R * 0.44f, exactHr * 30f, brightCore, 6.0f, 12f);
            // Minute Arc (Middle Ring R*0.72)
            drawSpellArcAndNode(canvas, cx, cy, R * 0.72f, exactMin * 6f, fireGold, 5.0f, 11f);
            // Second Arc (Outer Ring R*1.02 + Flying Eldritch Spark Burst!)
            drawSpellArcAndNode(canvas, cx, cy, R * 1.02f, exactSec * 6f, arcaneEdge, 4.2f, 14f);

            // Cascading Eldritch Sparks trailing behind the Second Node!
            double secRad = Math.toRadians(exactSec * 6.0 - 90.0);
            for (int i = 0; i < 24; i++) {
                double a = secRad - i * 0.045;
                float jitter = (float) Math.sin(t * 9f + i * 2.3f) * Ui.uf(10f);
                float sx = cx + (float) Math.cos(a) * (R * 1.02f + jitter);
                float sy = cy + (float) Math.sin(a) * (R * 1.02f + jitter);
                float f = 1f - (i / 24f);
                p.setColor(Color.argb((int) (f * f * 225f),
                        Color.red(brightCore), Color.green(brightCore), Color.blue(brightCore)));
                canvas.drawCircle(sx, sy, Ui.uf(1.5f + 4.2f * f), p);
            }

            // Crisp luminous time readout at the serene center of the Eldritch shield
            boolean h24 = DateFormat.is24HourFormat(getContext());
            String tStr = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(new Date(nowMs));
            txt.setTypeface(Fonts.displayBold());
            txt.setTextSize(Ui.uf(118f));
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setColor(brightCore);
            Paint.FontMetrics fm = txt.getFontMetrics();
            canvas.drawText(tStr, cx, cy - (fm.ascent + fm.descent) * 0.5f, txt);
        }

        private void drawArcanePolygon(Canvas c, float r, int sides, float startDeg, int col, int alpha, float sw) {
            path.reset();
            for (int i = 0; i < sides; i++) {
                double a = Math.toRadians(startDeg + i * (360.0 / sides));
                float x = (float) Math.cos(a) * r;
                float y = (float) Math.sin(a) * r;
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
            st.setColor((alpha << 24) | (col & 0x00FFFFFF));
            st.setStrokeWidth(Ui.uf(sw));
            c.drawPath(path, st);
        }

        private void drawSpellArcAndNode(Canvas c, float cx, float cy, float r, float sweepDeg,
                                         int col, float strokeW, float nodeR) {
            rectF.set(cx - r, cy - r, cx + r, cy + r);
            st.setColor(col);
            st.setStrokeWidth(Ui.uf(strokeW));
            c.drawArc(rectF, -90f, sweepDeg, false, st);

            double a = Math.toRadians(sweepDeg - 90.0);
            float nx = cx + (float) Math.cos(a) * r;
            float ny = cy + (float) Math.sin(a) * r;
            p.setShader(new RadialGradient(nx, ny, Ui.uf(nodeR * 2.8f),
                    new int[]{0xFFFFFFFF, Color.argb(175, Color.red(col), Color.green(col), Color.blue(col)), 0x00000000},
                    null, Shader.TileMode.CLAMP));
            c.drawCircle(nx, ny, Ui.uf(nodeR * 2.8f), p);
            p.setShader(null);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(nx, ny, Ui.uf(nodeR * 0.55f), p);
        }

        private int nextRand(int s) {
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
