package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Layer 1: Reactive iOS 26 Stretched Liquid Glass Clock.
 *
 * Reacts directly to the active Dynamic Layered World (Black Hole molten gold, Cyberpunk
 * neon cyan/magenta, Blood Moon crimson, Portal turquoise, Aurora emerald) OR to your
 * focused app's accent color on Liquid Obsidian — with a subtle breathing light caustic
 * gliding across the glass rim!
 */
final class DepthClockView extends View {

    private final Backdrop backdrop;

    private final Paint measurePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint refractPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint glassFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint greetPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private final Path rawPath = new Path();
    private final Path stretchedPath = new Path();
    private final RectF pathBounds = new RectF();
    private final Matrix stretchMatrix = new Matrix();
    private final Matrix shaderMatrix = new Matrix();

    private Bitmap shaderBmp;
    private BitmapShader shader;

    private String timeText = "12:00";
    private String dateText = "";
    private String greetingText = "";
    private String weatherText = "";

    private int clockStyle = Prefs.CLOCK_LIQUID_GLASS;
    private int clockStretch = Prefs.STRETCH_IOS26;
    private int clockLayout = Prefs.LAYOUT_CENTER_DEPTH;
    private boolean reactiveOn = true;
    private boolean shelfShown;
    private boolean pathDirty = true;
    private boolean shaderDirty = true;
    private int lastW, lastH;

    private int focusAccent = 0xFFE8F4FF;
    private float lightPhase = 0.5f;
    private float navPulse = 0f;
    private final Spring navPulseSpring;

    DepthClockView(Context c, Backdrop backdrop) {
        super(c);
        this.backdrop = backdrop;

        shadowPaint.setStyle(Paint.Style.FILL);
        shadowPaint.setColor(0x46000000);
        glassFillPaint.setStyle(Paint.Style.FILL);
        innerGlowPaint.setStyle(Paint.Style.FILL);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeJoin(Paint.Join.ROUND);

        subPaint.setColor(0xE8FFFFFF);
        subPaint.setTypeface(Fonts.semibold());
        subPaint.setLetterSpacing(0.08f);
        subPaint.setShadowLayer(Ui.uf(14f), 0f, Ui.uf(2f), 0x88000000);

        greetPaint.setColor(0xC8FFFFFF);
        greetPaint.setTypeface(Fonts.light());
        greetPaint.setLetterSpacing(0.08f);
        greetPaint.setShadowLayer(Ui.uf(14f), 0f, Ui.uf(2f), 0x88000000);

        navPulseSpring = new Spring(180f, 0.85f, 0.008f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                navPulse = Ui.clamp01(v);
                invalidate();
            }
        });

        applyStyle();
        refreshTime();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        backdrop.attach(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        backdrop.detach(this);
        super.onDetachedFromWindow();
    }

    void releaseShaders() {
        shaderBmp = null;
        shader = null;
    }

    void setStyle(int style, int stretch, int layout, boolean reactive) {
        this.clockStyle = style;
        this.clockStretch = stretch;
        this.clockLayout = layout;
        this.reactiveOn = reactive;
        applyStyle();
        pathDirty = true;
        shaderDirty = true;
        invalidate();
    }

    void onWallpaperUpdated() {
        shaderDirty = true;
        invalidate();
    }

    /** Called when user navigates across dock apps — subtly tints & pulses the reactive glass clock! */
    void setFocusAccent(int accentColor, boolean pulse) {
        if (accentColor != focusAccent) {
            focusAccent = accentColor;
            if (reactiveOn && backdrop.reactsToFocusApp) {
                backdrop.accentPrimary = blend(0xFFFFFFFF, accentColor, 0.45f);
                backdrop.accentSecondary = accentColor;
                shaderDirty = true;
            }
        }
        if (pulse && reactiveOn) {
            navPulseSpring.set(1f);
            navPulseSpring.animateTo(0f);
        } else if (shaderDirty) {
            invalidate();
        }
    }

    /** Gentle ~24fps phase from DynamicEffectLayer to subtly breathe the specular rim light. */
    void setLightPhase(float phase01) {
        if (!reactiveOn) return;
        if (Math.abs(phase01 - lightPhase) > 0.03f) {
            lightPhase = phase01;
            invalidate();
        }
    }

    void setShelfShown(boolean shown) {
        if (this.shelfShown == shown) return;
        this.shelfShown = shown;
        pathDirty = true;
        invalidate();
    }

    void setGreeting(String text) {
        this.greetingText = text == null ? "" : text;
        invalidate();
    }

    void setWeather(String text) {
        this.weatherText = text == null ? "" : text;
        invalidate();
    }

    void refreshTime() {
        Date now = new Date();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        String nextTime = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(now);
        String nextDate = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now);
        if (!nextTime.equals(timeText)) {
            timeText = nextTime;
            pathDirty = true;
        }
        dateText = nextDate;
        invalidate();
    }

    private void applyStyle() {
        Typeface tf;
        switch (clockStyle) {
            case Prefs.CLOCK_ULTRA_THIN:
                tf = Fonts.light();
                break;
            case Prefs.CLOCK_EDITORIAL:
                tf = Fonts.editorial();
                break;
            case Prefs.CLOCK_CRISP:
                tf = Fonts.semibold();
                break;
            default:
                tf = Fonts.displayBold();
                break;
        }
        measurePaint.setTypeface(tf);
        measurePaint.setTextSize(Ui.uf(240f));
        measurePaint.setLetterSpacing(clockStretch == Prefs.STRETCH_CLASSIC ? -0.02f : -0.045f);

        greetPaint.setTextSize(Ui.uf(23f));
        subPaint.setTextSize(Ui.uf(25f));
        rimPaint.setStrokeWidth(Ui.uf(clockStyle == Prefs.CLOCK_ULTRA_THIN ? 1.8f : 2.8f));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        lastW = w;
        lastH = h;
        pathDirty = true;
    }

    private void rebuildPath(int w, int h) {
        pathDirty = false;
        rawPath.reset();
        stretchedPath.reset();
        measurePaint.getTextPath(timeText, 0, timeText.length(), 0f, 0f, rawPath);
        rawPath.computeBounds(pathBounds, true);
        if (pathBounds.width() <= 1f || pathBounds.height() <= 1f) return;

        boolean center = clockLayout == Prefs.LAYOUT_CENTER_DEPTH;
        float targetH;
        float aspectStretch;
        if (!center) {
            targetH = h * (clockStretch == Prefs.STRETCH_CLASSIC ? 0.21f : 0.30f);
            aspectStretch = clockStretch == Prefs.STRETCH_CLASSIC ? 1.0f : 1.48f;
        } else if (clockStretch == Prefs.STRETCH_ULTRA_TALL) {
            targetH = h * (shelfShown ? 0.34f : 0.51f);
            aspectStretch = 1.92f;
        } else if (clockStretch == Prefs.STRETCH_IOS26) {
            targetH = h * (shelfShown ? 0.31f : 0.45f);
            aspectStretch = 1.62f;
        } else {
            targetH = h * (shelfShown ? 0.24f : 0.29f);
            aspectStretch = 1.05f;
        }

        float scaleY = targetH / pathBounds.height();
        float scaleX = scaleY / aspectStretch;
        float maxW = w * (center ? 0.78f : 0.44f);
        if (pathBounds.width() * scaleX > maxW) scaleX = maxW / pathBounds.width();

        float finalW = pathBounds.width() * scaleX;
        float left = center ? (w - finalW) * 0.5f : Ui.uf(86f);
        float top = center ? (h * (shelfShown ? 0.115f : 0.140f)) : Ui.uf(108f);

        stretchMatrix.reset();
        stretchMatrix.postTranslate(-pathBounds.left, -pathBounds.top);
        stretchMatrix.postScale(scaleX, scaleY);
        stretchMatrix.postTranslate(left, top);
        rawPath.transform(stretchMatrix, stretchedPath);
        stretchedPath.computeBounds(pathBounds, true);
        shaderDirty = true;
    }

    private void rebuildGlassShaders() {
        shaderDirty = false;
        float finalH = Math.max(1f, pathBounds.height());

        int p1 = reactiveOn ? backdrop.accentPrimary : 0xFFEAF4FF;
        int p2 = reactiveOn ? backdrop.accentSecondary : 0xFF9AC8FF;

        if (clockStyle == Prefs.CLOCK_CRISP) {
            int cTop = withAlpha(blend(0xFFFFFFFF, p1, 0.22f), 240);
            int cBot = withAlpha(blend(0xFFE8F2FF, p2, 0.35f), 192);
            glassFillPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.bottom,
                    new int[]{cTop, cBot}, null, Shader.TileMode.CLAMP));
            innerGlowPaint.setShader(null);
            rimPaint.setShader(new LinearGradient(pathBounds.left, pathBounds.top, pathBounds.right, pathBounds.bottom,
                    new int[]{withAlpha(p1, 140), withAlpha(p2, 55)}, null, Shader.TileMode.CLAMP));
        } else {
            // Reactive Liquid Glass fill: crystal pearl top -> refracted scene tint mid -> glowing horizon under-bounce!
            int g0 = withAlpha(blend(0xFFFFFFFF, p1, 0.24f), 148);
            int g1 = withAlpha(blend(0xFFEEF6FF, p1, 0.45f), 84);
            int g2 = withAlpha(blend(0xFFCAE2FF, p2, 0.60f), 46);
            int g3 = withAlpha(p2, 112); // Luminous under-bounce glow coming up from Black Hole / Neon City / Aurora!
            glassFillPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.bottom,
                    new int[]{g0, g1, g2, g3}, new float[]{0f, 0.38f, 0.72f, 1f}, Shader.TileMode.CLAMP));

            innerGlowPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.top + finalH * 0.34f,
                    new int[]{withAlpha(blend(0xFFFFFFFF, p1, 0.3f), 96), 0x00FFFFFF}, null, Shader.TileMode.CLAMP));

            rimPaint.setShader(new LinearGradient(pathBounds.left, pathBounds.top, pathBounds.right * 0.7f, pathBounds.bottom,
                    new int[]{withAlpha(blend(0xFFFFFFFF, p1, 0.35f), 235),
                            withAlpha(p1, 115),
                            withAlpha(p2, 195),
                            withAlpha(p1, 110)},
                    new float[]{0f, 0.36f, 0.74f, 1f}, Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (pathDirty || w != lastW || h != lastH) {
            lastW = w;
            lastH = h;
            rebuildPath(w, h);
        }
        if (shaderDirty) rebuildGlassShaders();

        String subLine = dateText.toUpperCase(Locale.getDefault());
        if (!weatherText.isEmpty()) subLine = subLine + "   \u00B7   " + weatherText;

        boolean center = clockLayout == Prefs.LAYOUT_CENTER_DEPTH;
        if (center) {
            float cx = w * 0.50f;
            float subY = Math.max(Ui.uf(80f), pathBounds.top - Ui.uf(24f));
            if (!greetingText.isEmpty()) {
                float gw = greetPaint.measureText(greetingText);
                canvas.drawText(greetingText, cx - gw * 0.5f, subY - Ui.uf(32f), greetPaint);
            }
            float sw = subPaint.measureText(subLine);
            canvas.drawText(subLine, cx - sw * 0.5f, subY, subPaint);
        } else {
            float x = Ui.uf(86f);
            if (!greetingText.isEmpty()) canvas.drawText(greetingText, x, pathBounds.top - Ui.uf(16f), greetPaint);
            canvas.drawText(subLine, x + Ui.uf(4f), pathBounds.bottom + Ui.uf(42f), subPaint);
        }

        // 1. Soft Ambient Depth Shadow
        canvas.save();
        canvas.translate(0f, Ui.uf(10f));
        canvas.drawPath(stretchedPath, shadowPaint);
        canvas.restore();

        // 2. Optical Wallpaper Refraction clipped inside stretched glass digits
        if (backdrop.blur != null && clockStyle != Prefs.CLOCK_CRISP) {
            if (backdrop.blur != shaderBmp) {
                shaderBmp = backdrop.blur;
                shader = new BitmapShader(shaderBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                refractPaint.setShader(shader);
            }
            float sx = (w / (float) shaderBmp.getWidth()) * 1.07f;
            float sy = (h / (float) shaderBmp.getHeight()) * 1.07f;
            shaderMatrix.setScale(sx, sy);
            shaderMatrix.postTranslate(-w * 0.035f, -h * 0.035f);
            shader.setLocalMatrix(shaderMatrix);
            refractPaint.setAlpha(190);
            canvas.drawPath(stretchedPath, refractPaint);
        }

        // 3. Reactive Translucent Liquid Glass Fill + Upper Sheen
        canvas.drawPath(stretchedPath, glassFillPaint);
        if (clockStyle != Prefs.CLOCK_CRISP) canvas.drawPath(stretchedPath, innerGlowPaint);

        // 4. Reactive Specular Glass Rim — breathes softly with Dynamic Wallpaper light & Dock Navigation!
        int rimAlpha = reactiveOn
                ? Math.min(255, (int) (185 + 48 * lightPhase + 60 * navPulse))
                : 215;
        rimPaint.setAlpha(rimAlpha);
        canvas.drawPath(stretchedPath, rimPaint);
    }

    private static int withAlpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0x00FFFFFF);
    }

    private static int blend(int a, int b, float t) {
        float k = Ui.clamp01(t);
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * k);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * k);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k);
        return Color.rgb(r, g, bl);
    }
}
