package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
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
 * Layer 1: iOS 26-inspired Stretched Tall Liquid Glass Clock.
 *
 * Spans generously across the upper wallpaper canvas behind Layer 2 (peaks & drifting clouds).
 * Uses real multi-pass Liquid Glass rendering:
 *   1. Soft ambient drop shadow
 *   2. Optically zoomed (1.07x) blurred-wallpaper BitmapShader clipped inside the numeral Path
 *      so wallpaper colors refract through the glass digits!
 *   3. Silky translucent frosted-glass vertical gradient fill
 *   4. Inner top-edge catchlight sheen
 *   5. Razor-crisp diagonal specular glass rim stroke
 *
 * Only rebuilds the text Path when the minute/size/style changes -> zero per-frame allocation!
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
    private boolean shelfShown;
    private boolean pathDirty = true;
    private int lastW, lastH;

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
        subPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        subPaint.setShadowLayer(Ui.uf(14f), 0f, Ui.uf(2f), 0x88000000);

        greetPaint.setColor(0xD4FFFFFF);
        greetPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        greetPaint.setShadowLayer(Ui.uf(14f), 0f, Ui.uf(2f), 0x88000000);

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

    void setStyle(int style, int stretch, int layout) {
        this.clockStyle = style;
        this.clockStretch = stretch;
        this.clockLayout = layout;
        applyStyle();
        pathDirty = true;
        invalidate();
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
                tf = Typeface.create("sans-serif-thin", Typeface.NORMAL);
                break;
            case Prefs.CLOCK_EDITORIAL:
                tf = Typeface.create("serif", Typeface.BOLD);
                break;
            case Prefs.CLOCK_CRISP:
                tf = Typeface.create("sans-serif-light", Typeface.NORMAL);
                break;
            default: // CLOCK_LIQUID_GLASS
                tf = Typeface.create("sans-serif", Typeface.BOLD);
                break;
        }
        measurePaint.setTypeface(tf);
        measurePaint.setTextSize(Ui.uf(240f));
        measurePaint.setLetterSpacing(clockStretch == Prefs.STRETCH_CLASSIC ? -0.02f : -0.045f);

        greetPaint.setTextSize(Ui.uf(28f));
        subPaint.setTextSize(Ui.uf(30f));
        rimPaint.setStrokeWidth(Ui.uf(clockStyle == Prefs.CLOCK_ULTRA_THIN ? 2.0f : 3.0f));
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
        float aspectStretch; // > 1.0 = iOS 26 tall elongated numerals!
        if (!center) {
            targetH = h * (clockStretch == Prefs.STRETCH_CLASSIC ? 0.21f : 0.30f);
            aspectStretch = clockStretch == Prefs.STRETCH_CLASSIC ? 1.0f : 1.48f;
        } else if (clockStretch == Prefs.STRETCH_ULTRA_TALL) {
            // Dramatic iOS 26 full-sky stretched Liquid Glass clock!
            targetH = h * (shelfShown ? 0.34f : 0.49f);
            aspectStretch = 1.92f;
        } else if (clockStretch == Prefs.STRETCH_IOS26) {
            // Signature iOS 26 tall elongated Liquid Glass proportions!
            targetH = h * (shelfShown ? 0.31f : 0.43f);
            aspectStretch = 1.62f;
        } else {
            targetH = h * (shelfShown ? 0.24f : 0.29f);
            aspectStretch = 1.05f;
        }

        float scaleY = targetH / pathBounds.height();
        float scaleX = scaleY / aspectStretch;
        // Never exceed 78% of screen width
        float maxW = w * (center ? 0.78f : 0.44f);
        if (pathBounds.width() * scaleX > maxW) {
            scaleX = maxW / pathBounds.width();
        }

        float finalW = pathBounds.width() * scaleX;
        float finalH = pathBounds.height() * scaleY;

        float left = center ? (w - finalW) * 0.5f : Ui.uf(86f);
        float top = center
                ? (h * (shelfShown ? 0.115f : 0.135f))
                : Ui.uf(108f);

        stretchMatrix.reset();
        stretchMatrix.postTranslate(-pathBounds.left, -pathBounds.top);
        stretchMatrix.postScale(scaleX, scaleY);
        stretchMatrix.postTranslate(left, top);
        rawPath.transform(stretchMatrix, stretchedPath);
        stretchedPath.computeBounds(pathBounds, true);

        // Rebuild Liquid Glass fill & specular rim shaders aligned to the new bounds
        if (clockStyle == Prefs.CLOCK_CRISP) {
            glassFillPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.bottom,
                    new int[]{0xE8FFFFFF, 0xB8E8F2FF}, null, Shader.TileMode.CLAMP));
            innerGlowPaint.setShader(null);
            rimPaint.setShader(new LinearGradient(pathBounds.left, pathBounds.top, pathBounds.right, pathBounds.bottom,
                    new int[]{0x80FFFFFF, 0x20FFFFFF}, null, Shader.TileMode.CLAMP));
        } else {
            // Signature translucent Apple Liquid Glass material!
            glassFillPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.bottom,
                    new int[]{0x94FFFFFF, 0x52EEF6FF, 0x2ACAE2FF, 0x48FFFFFF},
                    new float[]{0f, 0.42f, 0.78f, 1f}, Shader.TileMode.CLAMP));
            // Top-edge luminous liquid sheen inside the upper third of the numerals
            innerGlowPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.top + finalH * 0.34f,
                    new int[]{0x64FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            // Razor-crisp diagonal specular rim light around the glass numerals
            rimPaint.setShader(new LinearGradient(pathBounds.left, pathBounds.top, pathBounds.right * 0.7f, pathBounds.bottom,
                    new int[]{0xE8FFFFFF, 0x56FFFFFF, 0x9AD8ECFF, 0x44FFFFFF},
                    new float[]{0f, 0.38f, 0.72f, 1f}, Shader.TileMode.CLAMP));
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

        // ---- 1. Greeting + Date + Weather line cleanly above the stretched clock ----
        String subLine = dateText;
        if (!weatherText.isEmpty()) subLine = dateText + "   \u00B7   " + weatherText;

        boolean center = clockLayout == Prefs.LAYOUT_CENTER_DEPTH;
        if (center) {
            float cx = w * 0.50f;
            float subY = Math.max(Ui.uf(84f), pathBounds.top - Ui.uf(24f));
            if (!greetingText.isEmpty()) {
                float gw = greetPaint.measureText(greetingText);
                canvas.drawText(greetingText, cx - gw * 0.5f, subY - Ui.uf(36f), greetPaint);
            }
            float sw = subPaint.measureText(subLine);
            canvas.drawText(subLine, cx - sw * 0.5f, subY, subPaint);
        } else {
            float x = Ui.uf(86f);
            if (!greetingText.isEmpty()) {
                canvas.drawText(greetingText, x, pathBounds.top - Ui.uf(16f), greetPaint);
            }
            canvas.drawText(subLine, x + Ui.uf(4f), pathBounds.bottom + Ui.uf(44f), subPaint);
        }

        // ---- 2. Soft Ambient Depth Shadow behind Glass Numerals ----
        canvas.save();
        canvas.translate(0f, Ui.uf(10f));
        canvas.drawPath(stretchedPath, shadowPaint);
        canvas.restore();

        // ---- 3. Real Optical Wallpaper Refraction inside the Glass Numerals! ----
        if (backdrop.blur != null && clockStyle != Prefs.CLOCK_CRISP) {
            if (backdrop.blur != shaderBmp) {
                shaderBmp = backdrop.blur;
                shader = new BitmapShader(shaderBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                refractPaint.setShader(shader);
            }
            // Subtle 1.07x optical lens zoom makes the background bend subtly through the glass!
            float sx = (w / (float) shaderBmp.getWidth()) * 1.07f;
            float sy = (h / (float) shaderBmp.getHeight()) * 1.07f;
            shaderMatrix.setScale(sx, sy);
            shaderMatrix.postTranslate(-w * 0.035f, -h * 0.035f);
            shader.setLocalMatrix(shaderMatrix);
            refractPaint.setAlpha(185);
            canvas.drawPath(stretchedPath, refractPaint);
        }

        // ---- 4. Translucent Frosted Liquid Glass Fill + Upper Specular Catchlight ----
        canvas.drawPath(stretchedPath, glassFillPaint);
        if (clockStyle != Prefs.CLOCK_CRISP) {
            canvas.drawPath(stretchedPath, innerGlowPaint);
        }

        // ---- 5. Crisp Specular Glass Rim Edge ----
        canvas.drawPath(stretchedPath, rimPaint);
    }
}
