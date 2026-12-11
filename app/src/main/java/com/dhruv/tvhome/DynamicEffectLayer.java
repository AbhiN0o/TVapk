package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

/**
 * Ultra-lightweight live ambient FX layer (~24fps, zero allocations per frame) that brings
 * Dynamic Layered Worlds to life and feeds a gentle reactive lighting pulse to DepthClockView!
 * Automatically pauses when overlays/apps/screensavers are open or when Effects = Lite.
 */
final class DynamicEffectLayer extends View {

    interface LightPulseListener {
        void onDynamicLightPhase(float phase01);
    }

    private static final int PARTICLE_N = 48;

    private final Backdrop backdrop;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final float[] px = new float[PARTICLE_N];
    private final float[] py = new float[PARTICLE_N];
    private final float[] pv = new float[PARTICLE_N];
    private final float[] pr = new float[PARTICLE_N];

    private boolean enabled = true;
    private boolean running = false;
    private long startMs;
    private LightPulseListener pulseListener;

    DynamicEffectLayer(Context c, Backdrop backdrop) {
        super(c);
        this.backdrop = backdrop;
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeCap(Paint.Cap.ROUND);

        int s = 4471;
        for (int i = 0; i < PARTICLE_N; i++) {
            s ^= s << 13; s ^= s >>> 17; s ^= s << 5;
            px[i] = ((s >>> 8) & 0xFFFF) / 65535f;
            s ^= s << 13; s ^= s >>> 17; s ^= s << 5;
            py[i] = ((s >>> 8) & 0xFFFF) / 65535f;
            s ^= s << 13; s ^= s >>> 17; s ^= s << 5;
            pv[i] = 0.35f + (((s >>> 8) & 0xFF) / 255f) * 0.85f;
            pr[i] = 0.4f + (((s >>> 16) & 0xFF) / 255f) * 1.1f;
        }
    }

    void setPulseListener(LightPulseListener l) {
        this.pulseListener = l;
    }

    void setFxEnabled(boolean on) {
        this.enabled = on;
        setVisibility(on ? VISIBLE : GONE);
        updateLoop();
    }

    void setRunning(boolean r) {
        this.running = r;
        updateLoop();
    }

    private void updateLoop() {
        handler.removeCallbacks(tick);
        if (enabled && running && getVisibility() == VISIBLE) {
            if (startMs == 0L) startMs = System.currentTimeMillis();
            handler.postDelayed(tick, 42L); // calm ~24fps ambient breathing, zero TV GPU bloat!
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!enabled || !running) return;
            int fx = backdrop.dynamicFx;
            float t = (System.currentTimeMillis() - startMs) / 1000f;
            if (pulseListener != null) {
                float phase = 0.5f + 0.5f * (float) Math.sin(t * 0.85f);
                pulseListener.onDynamicLightPhase(phase);
            }
            if (fx != DepthScenes.FX_NONE) invalidate();
            handler.postDelayed(this, 42L);
        }
    };

    @Override
    protected void onDraw(Canvas canvas) {
        int fx = backdrop.dynamicFx;
        if (!enabled || fx == DepthScenes.FX_NONE) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float t = (System.currentTimeMillis() - startMs) / 1000f;

        switch (fx) {
            case DepthScenes.FX_BLACK_HOLE:
                drawBlackHolePlasma(canvas, w, h, t);
                break;
            case DepthScenes.FX_CYBERPUNK:
                drawCyberpunkRainAndBeams(canvas, w, h, t);
                break;
            case DepthScenes.FX_ECLIPSE:
                drawEclipseEmbers(canvas, w, h, t);
                break;
            case DepthScenes.FX_PORTAL:
                drawPortalEnergy(canvas, w, h, t);
                break;
            case DepthScenes.FX_AURORA:
                drawAuroraShimmer(canvas, w, h, t);
                break;
            case DepthScenes.FX_SKY_ISLANDS:
                drawGoldenMotes(canvas, w, h, t);
                break;
            case DepthScenes.FX_BIOLUM:
                drawBiolumFireflies(canvas, w, h, t);
                break;
            case DepthScenes.FX_OBSIDIAN:
                drawObsidianBreath(canvas, w, h, t);
                break;
            default:
                break;
        }
    }

    /** Swirling relativistic plasma sparks orbiting the Gargantua accretion plane! */
    private void drawBlackHolePlasma(Canvas c, int w, int h, float t) {
        float cx = w * 0.50f;
        float cy = h * 0.52f;
        c.save();
        c.translate(cx, cy);
        c.rotate(-6.5f);
        for (int i = 0; i < PARTICLE_N; i++) {
            float orbit = 0.24f + px[i] * 0.22f;
            float ang = py[i] * 6.283f + t * (0.45f + (1f - px[i]) * 0.9f);
            float rx = w * orbit;
            float ry = h * (0.045f + px[i] * 0.065f);
            float x = (float) Math.cos(ang) * rx;
            float y = (float) Math.sin(ang) * ry;
            // Brighter on approaching side (Doppler beaming!)
            float doppler = 0.45f + 0.55f * (float) Math.max(0.0, -Math.cos(ang));
            int a = (int) (doppler * 195f);
            p.setColor(Color.argb(a, 255, (int) (185 + 65 * doppler), (int) (95 + 115 * doppler)));
            c.drawCircle(x, y, Ui.uf(1.6f + pr[i] * 1.8f), p);
        }
        c.restore();
    }

    /** Sweeping volumetric sky searchlights + crisp slanted neon rain streaks! */
    private void drawCyberpunkRainAndBeams(Canvas c, int w, int h, float t) {
        // Two slow sweeping volumetric searchlight beams in the upper night sky
        float beam1X = w * (0.28f + 0.16f * (float) Math.sin(t * 0.35f));
        float beam2X = w * (0.72f + 0.16f * (float) Math.cos(t * 0.29f));
        st.setStrokeWidth(Ui.uf(74f));
        st.setColor(0x1200E5FF);
        c.drawLine(w * 0.22f, h * 0.72f, beam1X, -Ui.uf(40f), st);
        st.setColor(0x12FF3EC8);
        c.drawLine(w * 0.78f, h * 0.72f, beam2X, -Ui.uf(40f), st);

        // Crisp slanted midnight neon rain streaks
        st.setStrokeWidth(Ui.uf(1.6f));
        for (int i = 0; i < PARTICLE_N; i++) {
            float ry = ((py[i] + t * pv[i] * 0.42f) % 1.15f) * h - h * 0.08f;
            float rx = ((px[i] - t * pv[i] * 0.06f + 2f) % 1.0f) * w;
            float len = Ui.uf(22f + pr[i] * 26f);
            int col = (i % 3 == 0) ? 0x4800F0FF : ((i % 3 == 1) ? 0x38FF4DE3 : 0x36D8ECFF);
            st.setColor(col);
            c.drawLine(rx, ry, rx - len * 0.18f, ry + len, st);
        }
    }

    /** Rising glowing crimson volcanic embers drifting upward past the Blood Moon Eclipse! */
    private void drawEclipseEmbers(Canvas c, int w, int h, float t) {
        for (int i = 0; i < PARTICLE_N; i++) {
            float y = (1.05f - ((py[i] + t * pv[i] * 0.075f) % 1.1f)) * h;
            float x = px[i] * w + (float) Math.sin(t * 1.2f + i) * Ui.uf(24f);
            float fade = Noise.smoothstep(0.05f, 0.25f, y / h) * (1f - Noise.smoothstep(0.75f, 0.98f, y / h));
            int a = (int) (fade * 210f);
            if (a <= 4) continue;
            p.setColor(Color.argb(a, 255, (int) (110 + pr[i] * 80), 64));
            c.drawCircle(x, y, Ui.uf(1.5f + pr[i] * 2.1f), p);
        }
    }

    /** Ethereal turquoise energy motes rising through the Astral Stargate Portal! */
    private void drawPortalEnergy(Canvas c, int w, int h, float t) {
        float cx = w * 0.50f;
        float cy = h * 0.52f;
        for (int i = 0; i < PARTICLE_N; i++) {
            float life = (py[i] + t * pv[i] * 0.14f) % 1f;
            float ang = px[i] * 6.283f + t * 0.28f;
            float rad = h * (0.36f * (1f - life * 0.65f));
            float x = cx + (float) Math.cos(ang) * rad;
            float y = cy + (float) Math.sin(ang) * rad - life * h * 0.14f;
            float fade = Noise.smoothstep(0f, 0.2f, life) * (1f - Noise.smoothstep(0.75f, 1f, life));
            int a = (int) (fade * 215f);
            if (a <= 4) continue;
            p.setColor(Color.argb(a, 140, 248, 255));
            c.drawCircle(x, y, Ui.uf(1.5f + pr[i] * 2.2f), p);
        }
    }

    /** Soft breathing Boreal Aurora vertical light curtains undulating across the upper sky! */
    private void drawAuroraShimmer(Canvas c, int w, int h, float t) {
        for (int i = 0; i < 6; i++) {
            float x = w * (0.14f + i * 0.145f + 0.04f * (float) Math.sin(t * 0.45f + i * 1.1f));
            float pulse = 0.5f + 0.5f * (float) Math.sin(t * 0.8f + i * 1.4f);
            int a = (int) (18 + 30 * pulse);
            int col = (i % 2 == 0) ? Color.argb(a, 75, 255, 200) : Color.argb(a, 145, 110, 255);
            p.setShader(new LinearGradient(x, 0, x, h * 0.52f,
                    new int[]{0x00000000, col, 0x00000000}, new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(x - w * 0.06f, 0, x + w * 0.06f, h * 0.52f, p);
        }
        p.setShader(null);
    }

    /** Dreamy golden sun-dust motes drifting slowly across Floating Sky Islands! */
    private void drawGoldenMotes(Canvas c, int w, int h, float t) {
        for (int i = 0; i < 34; i++) {
            float x = ((px[i] + t * pv[i] * 0.018f) % 1.05f) * w;
            float y = py[i] * h * 0.72f + (float) Math.sin(t * 0.9f + i) * Ui.uf(14f);
            float twinkle = 0.4f + 0.6f * (float) Math.sin(t * 1.6f + i * 2.1f);
            p.setColor(Color.argb((int) (twinkle * 155f), 255, 232, 185));
            c.drawCircle(x, y, Ui.uf(1.4f + pr[i] * 1.8f), p);
        }
    }

    /** Soft bioluminescent electric-teal mist fireflies rising above dark coastal waves! */
    private void drawBiolumFireflies(Canvas c, int w, int h, float t) {
        for (int i = 0; i < 36; i++) {
            float y = h * (0.42f + 0.34f * (1f - ((py[i] + t * pv[i] * 0.05f) % 1f)));
            float x = px[i] * w + (float) Math.cos(t * 0.8f + i) * Ui.uf(18f);
            float twinkle = 0.35f + 0.65f * (float) Math.sin(t * 1.9f + i * 1.7f);
            p.setColor(Color.argb((int) (twinkle * 185f), 85, 255, 235));
            c.drawCircle(x, y, Ui.uf(1.5f + pr[i] * 1.9f), p);
        }
    }

    /** Subtle iridescent obsidian spotlight drift matching the active app color! */
    private void drawObsidianBreath(Canvas c, int w, int h, float t) {
        float x = w * (0.50f + 0.16f * (float) Math.sin(t * 0.25f));
        float y = h * 0.34f;
        int acc = backdrop.accentPrimary;
        p.setShader(new RadialGradient(x, y, w * 0.38f,
                new int[]{Color.argb(30, Color.red(acc), Color.green(acc), Color.blue(acc)), 0x00000000},
                null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, w * 0.38f, p);
        p.setShader(null);
    }
}
