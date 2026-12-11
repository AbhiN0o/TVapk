package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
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
 * Four Mature, Cinema-Grade 3D Screensavers (Zero Cartoons):
 *
 *   0. GARGANTUA SINGULARITY — Real per-pixel OpenGL ES 2.0 raymarched black hole with
 *      curved spacetime lensing, Keplerian turbulent plasma disk, Doppler beaming & warped stars.
 *   1. ORBITAL HORIZON (ISS) — Real per-pixel OpenGL ES 2.0 ray-sphere Earth from orbit with
 *      golden night-side city lights, volumetric cloud strata & Rayleigh-blue atmospheric rim.
 *   2. LIQUID OBSIDIAN & MERCURY — Real per-pixel OpenGL ES 2.0 studio-lit liquid chrome ocean
 *      with sharp softbox Fresnel reflections & floating giant architectural time typography.
 *   3. CELESTIAL ORRERY — Luxury astronomy solar system with crescent-lit planets, Saturn's
 *      Cassini-division rings, drifting asteroid belt, and unmistakable H / M / S reading.
 *
 * Left/Right switches installations live; Up/Down switches lighting moods; OK/Back returns Home.
 */
final class LivingArtView extends FrameLayout implements Choreographer.FrameCallback {

    static final int MODE_GARGANTUA_GL = 0;
    static final int MODE_ORBITAL_EARTH_GL = 1;
    static final int MODE_LIQUID_CHROME_GL = 2;
    static final int MODE_CELESTIAL_ORRERY = 3;

    static final String[] MODE_NAMES = {
            "Gargantua Singularity",
            "Orbital Horizon (ISS)",
            "Liquid Obsidian & Mercury",
            "Celestial Orrery"
    };

    static final String[] GALLERY_NAMES = {
            "Studio Neutral",
            "Warm Amber & Bronze",
            "Deep Sapphire"
    };

    private int mode;
    private int gallery;

    private final ShaderView shaderView;
    private final OrreryView orreryView;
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
        setBackgroundColor(0xFF000000);
        setClipChildren(false);

        // Fullscreen hardware GPU GLSL renderer (renders 1152x648 -> hardware upscaled to 1080p/4K at 60fps!)
        shaderView = new ShaderView(c, 1152, 648, 60);
        addView(shaderView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Luxury Celestial Orrery view (active only in MODE_CELESTIAL_ORRERY)
        orreryView = new OrreryView(c);
        addView(orreryView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Restraint-driven architectural HH:MM:SS overlay & transient switcher pill
        hud = new HudView(c);
        addView(hud, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        applyMode();
    }

    int currentMode() { return mode; }
    int currentGallery() { return gallery; }

    void cycleMode(int dir) {
        mode = Math.floorMod(mode + dir, MODE_NAMES.length);
        applyMode();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + GALLERY_NAMES[gallery]);
    }

    void cycleGallery(int dir) {
        gallery = Math.floorMod(gallery + dir, GALLERY_NAMES.length);
        applyMode();
        showBanner(MODE_NAMES[mode] + "   \u00B7   " + GALLERY_NAMES[gallery]);
    }

    private void applyMode() {
        boolean isShader = (mode != MODE_CELESTIAL_ORRERY);
        shaderView.setMood(gallery);
        if (isShader) {
            orreryView.setVisibility(GONE);
            shaderView.setVisibility(VISIBLE);
            if (mode == MODE_GARGANTUA_GL) {
                shaderView.setFragmentShader(ShaderArt.buildBlackHoleShader(true));
            } else if (mode == MODE_ORBITAL_EARTH_GL) {
                shaderView.setFragmentShader(ShaderArt.FRAG_SAVER_ORBITAL_EARTH);
            } else {
                shaderView.setFragmentShader(ShaderArt.FRAG_SAVER_LIQUID_CHROME);
            }
            if (running) shaderView.startRendering();
        } else {
            shaderView.stopRendering();
            shaderView.setVisibility(GONE);
            orreryView.setVisibility(VISIBLE);
            orreryView.setGallery(gallery);
        }
        hud.invalidate();
    }

    private void showBanner(String s) {
        toastLabel = s;
        toastUntilMs = System.currentTimeMillis() + 2600L;
        toastAlpha = 1f;
        hud.invalidate();
    }

    void start() {
        if (running) return;
        running = true;
        startNanos = System.nanoTime();
        applyMode();
        showBanner(MODE_NAMES[mode] + "   \u00B7   \u2190/\u2192 Switch   \u00B7   \u2191/\u2193 Mood");
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        running = false;
        shaderView.stopRendering();
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        orreryView.release();
        super.onDetachedFromWindow();
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        double elapsed = (frameTimeNanos - startNanos) / 1_000_000_000.0;
        if (mode == MODE_CELESTIAL_ORRERY) {
            orreryView.setRotationY((float) (Math.sin(elapsed * 0.18) * 4.5));
            orreryView.setRotationX((float) (Math.cos(elapsed * 0.14) * 3.2));
            orreryView.tick(elapsed);
        }
        hud.tick();
        Choreographer.getInstance().postFrameCallback(this);
    }

    // ================================================================== Architectural Chronometer HUD

    private final class HudView extends View {
        private final Paint centerTimePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint centerRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint secPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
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
            centerTimePaint.setTypeface(Fonts.displayBold());
            centerTimePaint.setTextSize(Ui.uf(248f));
            centerTimePaint.setTextAlign(Paint.Align.CENTER);
            centerTimePaint.setShadowLayer(Ui.uf(28f), 0f, Ui.uf(6f), 0x60000000);

            centerRimPaint.setTypeface(Fonts.displayBold());
            centerRimPaint.setTextSize(Ui.uf(248f));
            centerRimPaint.setTextAlign(Paint.Align.CENTER);
            centerRimPaint.setStyle(Paint.Style.STROKE);
            centerRimPaint.setStrokeWidth(Ui.uf(2.0f));
            centerRimPaint.setColor(0x52FFFFFF);

            timePaint.setTypeface(Fonts.light());
            timePaint.setTextSize(Ui.uf(74f));
            timePaint.setColor(0xEBFFFFFF);
            timePaint.setShadowLayer(Ui.uf(16f), 0f, Ui.uf(2f), 0x88000000);

            secPaint.setTypeface(Fonts.semibold());
            secPaint.setTextSize(Ui.uf(28f));
            secPaint.setColor(0x9CFFFFFF);
            secPaint.setShadowLayer(Ui.uf(10f), 0f, Ui.uf(2f), 0x88000000);

            datePaint.setTypeface(Fonts.regular());
            datePaint.setTextSize(Ui.uf(18f));
            datePaint.setLetterSpacing(0.16f);
            datePaint.setColor(0x88FFFFFF);
            datePaint.setShadowLayer(Ui.uf(10f), 0f, Ui.uf(1f), 0x88000000);

            pillRim.setStyle(Paint.Style.STROKE);
            pillRim.setStrokeWidth(Ui.uf(1.2f));
            pillText.setTypeface(Fonts.semibold());
            pillText.setTextSize(Ui.uf(21f));
            pillText.setTextAlign(Paint.Align.CENTER);
            refreshSec();
        }

        void tick() {
            boolean need = refreshSec();
            // Smooth 60-second hairline progress bar updates smoothly on shader modes
            if (mode == MODE_GARGANTUA_GL || mode == MODE_ORBITAL_EARTH_GL || mode == MODE_LIQUID_CHROME_GL) {
                need = true;
            }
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
            float padX = Ui.uf(68f);
            float botY = h - Ui.uf(54f);
            float secFrac = (System.currentTimeMillis() % 60000L) / 60000f;

            if (mode == MODE_LIQUID_CHROME_GL) {
                // Museum Keynote Centerpiece: giant translucent architectural time floating over Liquid Mercury!
                Paint.FontMetrics fm = centerTimePaint.getFontMetrics();
                float baseY = h * 0.50f - (fm.ascent + fm.descent) * 0.5f;
                centerTimePaint.setShader(new LinearGradient(0, baseY + fm.ascent, 0, baseY,
                        new int[]{0xD8FFFFFF, 0x8CE8F0FA, 0x48C2D2E8}, null, Shader.TileMode.CLAMP));
                canvas.drawText(hmStr, w * 0.5f, baseY, centerTimePaint);
                canvas.drawText(hmStr, w * 0.5f, baseY, centerRimPaint);

                // Quiet uppercase date + hairline 60s progress line underneath
                datePaint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(dateStr + "   " + secStr.substring(1) + "S", w * 0.5f, baseY + Ui.uf(64f), datePaint);
                datePaint.setTextAlign(Paint.Align.LEFT);

                float barW = Ui.uf(240f);
                float bx = (w - barW) * 0.5f;
                float by = baseY + Ui.uf(86f);
                barPaint.setColor(0x26FFFFFF);
                canvas.drawRoundRect(bx, by, bx + barW, by + Ui.uf(3f), Ui.uf(2f), Ui.uf(2f), barPaint);
                barPaint.setColor(0xB8FFFFFF);
                canvas.drawRoundRect(bx, by, bx + barW * secFrac, by + Ui.uf(3f), Ui.uf(2f), Ui.uf(2f), barPaint);
            } else {
                // Restrained bottom-left architectural HH:MM:SS readout (leaves Black Hole / Earth / Orrery unobstructed!)
                float hmW = timePaint.measureText(hmStr);
                canvas.drawText(hmStr, padX, botY - Ui.uf(30f), timePaint);
                canvas.drawText(secStr, padX + hmW + Ui.uf(4f), botY - Ui.uf(34f), secPaint);
                canvas.drawText(dateStr, padX + Ui.uf(3f), botY, datePaint);

                // Whisper-thin 60-second sweep bar cleanly aligned below date
                float barW = Math.max(hmW + Ui.uf(42f), Ui.uf(190f));
                float by = botY + Ui.uf(14f);
                barPaint.setColor(0x22FFFFFF);
                canvas.drawRoundRect(padX, by, padX + barW, by + Ui.uf(2.2f), Ui.uf(1.5f), Ui.uf(1.5f), barPaint);
                barPaint.setColor(0xA8FFFFFF);
                canvas.drawRoundRect(padX, by, padX + barW * secFrac, by + Ui.uf(2.2f), Ui.uf(1.5f), Ui.uf(1.5f), barPaint);
            }

            // Quiet installation signature bottom-right
            String cap = MODE_NAMES[mode].toUpperCase(Locale.getDefault());
            float cw = datePaint.measureText(cap);
            canvas.drawText(cap, w - padX - cw, botY, datePaint);

            // Transient switch pill top-center
            if (toastAlpha > 0.01f && !toastLabel.isEmpty()) {
                float tw = pillText.measureText(toastLabel);
                float pw = tw + Ui.uf(60f);
                float ph = Ui.uf(48f);
                float left = (w - pw) * 0.5f;
                float top = Ui.uf(40f);
                pillRect.set(left, top, left + pw, top + ph);
                pillBg.setColor(Color.argb((int) (188 * toastAlpha), 10, 12, 18));
                canvas.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, pillBg);
                pillRim.setColor(Color.argb((int) (68 * toastAlpha), 255, 255, 255));
                canvas.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, pillRim);
                pillText.setColor(Color.argb((int) (242 * toastAlpha), 255, 255, 255));
                Paint.FontMetrics fm = pillText.getFontMetrics();
                canvas.drawText(toastLabel, w * 0.5f, top + ph * 0.5f - (fm.ascent + fm.descent) * 0.5f, pillText);
            }
        }
    }

    // ================================================================== Luxury Astronomy Celestial Orrery

    private final class OrreryView extends View {

        private static final int BELT_COUNT = 110;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF rectF = new RectF();
        private final Calendar cal = Calendar.getInstance();

        private final float[] beltAng = new float[BELT_COUNT];
        private final float[] beltRad = new float[BELT_COUNT];
        private final float[] beltSize = new float[BELT_COUNT];

        private Bitmap starBg;
        private int lastW, lastH;
        private int curGallery;
        private double elapsed;

        OrreryView(Context c) {
            super(c);
            setCameraDistance(Ui.uf(5600f));
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeCap(Paint.Cap.ROUND);
            int s = 3319;
            for (int i = 0; i < BELT_COUNT; i++) {
                s = nextRand(s);
                beltAng[i] = (((s >>> 8) & 0xFFFF) / 65535f) * 6.28318f;
                s = nextRand(s);
                beltRad[i] = 0.69f + (((s >>> 8) & 0xFF) / 255f) * 0.06f;
                beltSize[i] = 0.8f + (((s >>> 16) & 0xFF) / 255f) * 1.4f;
            }
        }

        void setGallery(int g) {
            if (curGallery == g && starBg != null) return;
            curGallery = g;
            rebuildBg();
            invalidate();
        }

        void tick(double elapsedSec) {
            this.elapsed = elapsedSec;
            invalidate();
        }

        void release() {
            if (starBg != null) { starBg.recycle(); starBg = null; }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            lastW = w;
            lastH = h;
            rebuildBg();
        }

        private void rebuildBg() {
            release();
            if (lastW <= 0 || lastH <= 0) return;
            Bitmap bmp = Bitmap.createBitmap(lastW, lastH, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            int cMid = curGallery == 1 ? 0xFF140D0B : (curGallery == 2 ? 0xFF071124 : 0xFF070A12);
            mp.setShader(new RadialGradient(lastW * 0.5f, lastH * 0.48f, Math.max(lastW, lastH) * 0.62f,
                    new int[]{cMid, 0xFF020307, 0xFF000000}, new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, lastW, lastH, mp);
            mp.setShader(null);

            int s = 5519;
            for (int i = 0; i < 420; i++) {
                s = nextRand(s);
                float x = ((s >>> 8) & 0xFFFF) / 65535f * lastW;
                s = nextRand(s);
                float y = ((s >>> 8) & 0xFFFF) / 65535f * lastH;
                s = nextRand(s);
                float rnd = ((s >>> 8) & 0xFF) / 255f;
                float r = 0.5f + rnd * rnd * 1.5f;
                int a = 42 + ((s >>> 16) & 0xB8);
                int col = (i % 7 == 0) ? Color.argb(a, 255, 228, 190)
                        : ((i % 5 == 0) ? Color.argb(a, 196, 220, 255) : Color.argb(a, 240, 244, 250));
                mp.setColor(col);
                c.drawCircle(x, y, r, mp);
            }
            starBg = bmp;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (starBg != null) canvas.drawBitmap(starBg, 0, 0, bmpPaint);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            long nowMs = System.currentTimeMillis();
            cal.setTimeInMillis(nowMs);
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
            float tilt = 0.52f;

            int brass = curGallery == 2 ? 0xFFAAC6EC : 0xFFD9BE8C;
            int minSilver = curGallery == 1 ? 0xFFF0B482 : 0xFFA2D8F2;
            int cometCol = curGallery == 2 ? 0xFFC2E8FF : 0xFFFFE8B8;

            // 6 Delicate hairline engraved orbital rings
            float[] orbits = {0.20f, 0.34f, 0.48f, 0.61f, 0.82f, 1.00f};
            for (int i = 0; i < orbits.length; i++) {
                float rx = maxRx * orbits[i];
                float ry = rx * tilt;
                rectF.set(cx - rx, cy - ry, cx + rx, cy + ry);
                boolean isTime = (i == 1 || i == 3 || i == 5);
                st.setColor(Color.argb(isTime ? 72 : 28, Color.red(brass), Color.green(brass), Color.blue(brass)));
                st.setStrokeWidth(Ui.uf(isTime ? 1.5f : 0.9f));
                canvas.drawOval(rectF, st);
            }

            // Drifting Asteroid Belt dust particles between Earth & Saturn!
            for (int i = 0; i < BELT_COUNT; i++) {
                double a = beltAng[i] + elapsed * 0.015;
                float rx = maxRx * beltRad[i];
                float ry = rx * tilt;
                float ax = cx + (float) Math.cos(a) * rx;
                float ay = cy + (float) Math.sin(a) * ry;
                p.setColor(Color.argb(56, Color.red(brass), Color.green(brass), Color.blue(brass)));
                canvas.drawCircle(ax, ay, Ui.uf(beltSize[i]), p);
            }

            // 60 Razor-fine celestial ticks + architectural Roman numerals XII · III · VI · IX
            float outRx = maxRx * orbits[5];
            float outRy = outRx * tilt;
            txt.setTypeface(Fonts.editorial());
            txt.setTextSize(Ui.uf(20f));
            txt.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = txt.getFontMetrics();
            float tyOff = -(fm.ascent + fm.descent) * 0.5f;

            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0 - 90.0);
                boolean isHr = (i % 5 == 0);
                boolean passed = (i <= sc);
                float rIn = isHr ? 0.955f : 0.978f;
                st.setColor(Color.argb(isHr ? (passed ? 200 : 88) : (passed ? 100 : 32),
                        Color.red(brass), Color.green(brass), Color.blue(brass)));
                st.setStrokeWidth(Ui.uf(isHr ? 2.0f : 1.0f));
                canvas.drawLine(
                        cx + (float) Math.cos(a) * outRx * rIn, cy + (float) Math.sin(a) * outRy * rIn,
                        cx + (float) Math.cos(a) * outRx * 1.004f, cy + (float) Math.sin(a) * outRy * 1.004f, st);

                if (i == 0 || i == 15 || i == 30 || i == 45) {
                    String roman = i == 0 ? "XII" : (i == 15 ? "III" : (i == 30 ? "VI" : "IX"));
                    float nx = cx + (float) Math.cos(a) * outRx * 1.072f;
                    float ny = cy + (float) Math.sin(a) * outRy * 1.072f;
                    txt.setColor(Color.argb(165, Color.red(brass), Color.green(brass), Color.blue(brass)));
                    canvas.drawText(roman, nx, ny + tyOff, txt);
                }
            }

            // Minute hairline progress arc along Earth's orbit
            float minRx = maxRx * orbits[3];
            float minRy = minRx * tilt;
            rectF.set(cx - minRx, cy - minRy, cx + minRx, cy + minRy);
            st.setColor(Color.argb(145, Color.red(minSilver), Color.green(minSilver), Color.blue(minSilver)));
            st.setStrokeWidth(Ui.uf(2.6f));
            canvas.drawArc(rectF, -90f, exactMin * 6f, false, st);

            // Delicate Hour golden solar axis from Sun -> Hour Planet (Orbit 1)
            float hrRx = maxRx * orbits[1];
            float hrRy = hrRx * tilt;
            float hx = cx + (float) Math.cos(hrAng) * hrRx;
            float hy = cy + (float) Math.sin(hrAng) * hrRy;
            st.setShader(new LinearGradient(cx, cy, hx, hy,
                    new int[]{0xCCFFE5A8, 0x88D9A452}, null, Shader.TileMode.CLAMP));
            st.setStrokeWidth(Ui.uf(3.2f));
            canvas.drawLine(cx, cy, hx, hy, st);
            st.setShader(null);

            // Hairline Minute axis from Sun -> Earth (Orbit 3)
            float mx = cx + (float) Math.cos(minAng) * minRx;
            float my = cy + (float) Math.sin(minAng) * minRy;
            st.setShader(new LinearGradient(cx, cy, mx, my,
                    new int[]{0x22A2D8F2, 0x88A2D8F2}, null, Shader.TileMode.CLAMP));
            st.setStrokeWidth(Ui.uf(1.6f));
            canvas.drawLine(cx, cy, mx, my, st);
            st.setShader(null);

            // Celestial bodies Z-sorted by Y for authentic 3D depth occlusion!
            double[] angs = {
                    elapsed * 0.28 + 1.1, // 0: Mercury
                    hrAng,                // 1: HOUR PLANET (Gilded Venus/Gold)
                    elapsed * 0.11 + 2.7, // 2: Mars
                    minAng,               // 3: MINUTE PLANET (Earth + Moon)
                    elapsed * 0.04 + 4.4, // 4: Saturn (Cassini Rings)
                    secAng                // 5: SECOND COMET
            };
            float[] radii = {7.5f, 18f, 10.5f, 17f, 21f, 9f};
            int[] litCols = {0xFFC8C2B8, 0xFFF7DEA8, 0xFFD97E62, 0xFF7EC8E8, 0xFFEAD4A8, 0xFFFFFFFF};
            int[] darkCols = {0xFF33302C, 0xFF6B481C, 0xFF471E16, 0xFF103258, 0xFF56442A, 0xFFC49A52};

            final float[] bx = new float[7];
            final float[] by = new float[7];
            final float[] br = new float[7];
            final int[] order = {0, 1, 2, 3, 4, 5, 6};
            bx[6] = cx; by[6] = cy; br[6] = Ui.uf(36f);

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

            // Delicate stardust comet tail behind the Second marker
            for (int i = 36; i >= 1; i--) {
                double a = secAng - i * 0.017;
                float tx = cx + (float) Math.cos(a) * outRx;
                float ty = cy + (float) Math.sin(a) * outRy;
                float f = 1f - (i / 37f);
                p.setColor(Color.argb((int) (f * f * 175f),
                        Color.red(cometCol), Color.green(cometCol), Color.blue(cometCol)));
                canvas.drawCircle(tx, ty, Ui.uf(1.2f + 3.8f * f), p);
            }

            for (int k = 0; k < 7; k++) {
                int id = order[k];
                if (id == 6) {
                    p.setShader(new RadialGradient(cx, cy, br[6] * 3.9f,
                            new int[]{0x75FFE6A6, 0x26D9842E, 0x00000000}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(cx, cy, br[6] * 3.9f, p);
                    p.setShader(new RadialGradient(cx - br[6] * 0.22f, cy - br[6] * 0.22f, br[6] * 1.3f,
                            new int[]{0xFFFFFEF4, 0xFFF5CC72, 0xFF9E5A16}, null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(cx, cy, br[6], p);
                    p.setShader(null);
                } else if (id == 5) {
                    float sx = bx[5], sy = by[5];
                    p.setShader(new RadialGradient(sx, sy, Ui.uf(26f),
                            new int[]{0xFFFFFFFF, Color.argb(120, Color.red(cometCol), Color.green(cometCol), Color.blue(cometCol)), 0x00000000},
                            null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(sx, sy, Ui.uf(26f), p);
                    p.setShader(null);
                    p.setColor(0xFFFFFFFF);
                    canvas.drawCircle(sx, sy, Ui.uf(4.5f), p);
                } else {
                    float px0 = bx[id], py0 = by[id], pr0 = br[id];
                    if (id == 4) drawCassiniSaturnRings(canvas, px0, py0, pr0, true);

                    // Realistic directional Sun crescent shading (dark side faces away from Sun!)
                    float dxS = cx - px0, dyS = cy - py0;
                    float dist = Math.max(1f, (float) Math.hypot(dxS, dyS));
                    float lx = px0 + (dxS / dist) * pr0 * 0.45f;
                    float ly = py0 + (dyS / dist) * pr0 * 0.45f;

                    p.setShader(new RadialGradient(lx, ly, pr0 * 1.48f,
                            new int[]{0xFFFDFEFF, litCols[id], darkCols[id], 0xFF04060A},
                            new float[]{0f, 0.26f, 0.68f, 1f}, Shader.TileMode.CLAMP));
                    canvas.drawCircle(px0, py0, pr0, p);
                    p.setShader(null);

                    // Subtle atmospheric blue rim on Earth (id == 3)
                    if (id == 3) {
                        st.setColor(0x558CE0FF);
                        st.setStrokeWidth(Ui.uf(1.5f));
                        canvas.drawCircle(px0, py0, pr0 * 1.02f, st);
                        double ma = elapsed * 1.5;
                        float moonX = px0 + (float) Math.cos(ma) * pr0 * 2.1f;
                        float moonY = py0 + (float) Math.sin(ma) * pr0 * 1.0f;
                        p.setColor(0xFFDCE6F2);
                        canvas.drawCircle(moonX, moonY, pr0 * 0.20f, p);
                    }
                    if (id == 4) drawCassiniSaturnRings(canvas, px0, py0, pr0, false);
                }
            }
        }

        private void drawCassiniSaturnRings(Canvas c, float x, float y, float r, boolean backHalf) {
            c.save();
            c.translate(x, y);
            c.rotate(-19f);
            // Outer A-ring
            rectF.set(-r * 2.35f, -r * 0.64f, r * 2.35f, r * 0.64f);
            st.setColor(0x88D9C398);
            st.setStrokeWidth(r * 0.22f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            // Inner brighter B-ring separated by the dark Cassini Division!
            rectF.set(-r * 1.78f, -r * 0.48f, r * 1.78f, r * 0.48f);
            st.setColor(0xB8F2DFB6);
            st.setStrokeWidth(r * 0.24f);
            c.drawArc(rectF, backHalf ? 180f : 0f, 180f, false, st);
            c.restore();
        }

        private int nextRand(int s) {
            s ^= s << 13;
            s ^= s >>> 17;
            s ^= s << 5;
            return s;
        }
    }
}
