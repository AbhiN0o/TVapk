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
 * Layer 1: iOS 26 Stretched Liquid Glass Clock rendered in bundled Noto Display & Serif Display
 * typography with optical 1.07x wallpaper refraction clipped inside the glass numerals.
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
        shadowPaint.setColor(0x42000000);
        glassFillPaint.setStyle(Paint.Style.FILL);
        innerGlowPaint.setStyle(Paint.Style.FILL);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeJoin(Paint.Join.ROUND);

        subPaint.setColor(0xE8FFFFFF);
        subPaint.setTypeface(Fonts.semibold());
        subPaint.setLetterSpacing(0.06f);
        subPaint.setShadowLayer(Ui.uf(14f), 0f, Ui.uf(2f), 0x88000000);

        greetPaint.setColor(0xCCFFFFFF);
        greetPaint.setTypeface(Fonts.light());
        greetPaint.setLetterSpacing(0.08f);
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

        greetPaint.setTextSize(Ui.uf(24f));
        subPaint.setTextSize(Ui.uf(26f));
        rimPaint.setStrokeWidth(Ui.uf(clockStyle == Prefs.CLOCK_ULTRA_THIN ? 1.8f : 2.6f));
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
            targetH = h * (shelfShown ? 0.34f : 0.49f);
            aspectStretch = 1.92f;
        } else if (clockStretch == Prefs.STRETCH_IOS26) {
            targetH = h * (shelfShown ? 0.31f : 0.43f);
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
        float finalH = pathBounds.height() * scaleY;

        float left = center ? (w - finalW) * 0.5f : Ui.uf(86f);
        float top = center ? (h * (shelfShown ? 0.115f : 0.138f)) : Ui.uf(108f);

        stretchMatrix.reset();
        stretchMatrix.postTranslate(-pathBounds.left, -pathBounds.top);
        stretchMatrix.postScale(scaleX, scaleY);
        stretchMatrix.postTranslate(left, top);
        rawPath.transform(stretchMatrix, stretchedPath);
        stretchedPath.computeBounds(pathBounds, true);

        if (clockStyle == Prefs.CLOCK_CRISP) {
            glassFillPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.bottom,
                    new int[]{0xECFFFFFF, 0xBBE8F2FF}, null, Shader.TileMode.CLAMP));
            innerGlowPaint.setShader(null);
            rimPaint.setShader(new LinearGradient(pathBounds.left, pathBounds.top, pathBounds.right, pathBounds.bottom,
                    new int[]{0x75FFFFFF, 0x1EFFFFFF}, null, Shader.TileMode.CLAMP));
        } else {
            glassFillPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.bottom,
                    new int[]{0x90FFFFFF, 0x4EEEF6FF, 0x26CAE2FF, 0x44FFFFFF},
                    new float[]{0f, 0.42f, 0.78f, 1f}, Shader.TileMode.CLAMP));
            innerGlowPaint.setShader(new LinearGradient(0, pathBounds.top, 0, pathBounds.top + finalH * 0.34f,
                    new int[]{0x5CFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            rimPaint.setShader(new LinearGradient(pathBounds.left, pathBounds.top, pathBounds.right * 0.7f, pathBounds.bottom,
                    new int[]{0xE2FFFFFF, 0x4EFFFFFF, 0x92D8ECFF, 0x3EFFFFFF},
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

        String subLine = dateText.toUpperCase(Locale.getDefault());
        if (!weatherText.isEmpty()) subLine = subLine + "   \u00B7   " + weatherText;

        boolean center = clockLayout == Prefs.LAYOUT_CENTER_DEPTH;
        if (center) {
            float cx = w * 0.50f;
            float subY = Math.max(Ui.uf(82f), pathBounds.top - Ui.uf(24f));
            if (!greetingText.isEmpty()) {
                float gw = greetPaint.measureText(greetingText);
                canvas.drawText(greetingText, cx - gw * 0.5f, subY - Ui.uf(34f), greetPaint);
            }
            float sw = subPaint.measureText(subLine);
            canvas.drawText(subLine, cx - sw * 0.5f, subY, subPaint);
        } else {
            float x = Ui.uf(86f);
            if (!greetingText.isEmpty()) {
                canvas.drawText(greetingText, x, pathBounds.top - Ui.uf(16f), greetPaint);
            }
            canvas.drawText(subLine, x + Ui.uf(4f), pathBounds.bottom + Ui.uf(42f), subPaint);
        }

        canvas.save();
        canvas.translate(0f, Ui.uf(10f));
        canvas.drawPath(stretchedPath, shadowPaint);
        canvas.restore();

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
            refractPaint.setAlpha(185);
            canvas.drawPath(stretchedPath, refractPaint);
        }

        canvas.drawPath(stretchedPath, glassFillPaint);
        if (clockStyle != Prefs.CLOCK_CRISP) canvas.drawPath(stretchedPath, innerGlowPaint);
        canvas.drawPath(stretchedPath, rimPaint);
    }
}
