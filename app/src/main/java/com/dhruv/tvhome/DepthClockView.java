package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Layer 1: Giant translucent Apple-style depth clock sitting ABOVE WallpaperLayer
 * and BELOW DepthForegroundView (real mountain cutouts & drifting volumetric clouds).
 */
final class DepthClockView extends View {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint greetPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private String timeText = "12:00";
    private String dateText = "";
    private String greetingText = "";
    private String weatherText = "";

    private int clockStyle = Prefs.CLOCK_GLASS_BOLD;
    private int clockLayout = Prefs.LAYOUT_CENTER_DEPTH;
    private boolean shelfShown;
    private float lastClockTop = -1f;
    private float lastClockBot = -1f;

    DepthClockView(Context c) {
        super(c);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(Ui.uf(2.2f));
        rimPaint.setColor(0x58FFFFFF);

        subPaint.setColor(0xE0FFFFFF);
        subPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        subPaint.setShadowLayer(Ui.uf(12f), 0f, Ui.uf(2f), 0x88000000);

        greetPaint.setColor(0xD0FFFFFF);
        greetPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        greetPaint.setShadowLayer(Ui.uf(12f), 0f, Ui.uf(2f), 0x88000000);

        applyStyle();
        refreshTime();
    }

    void setStyle(int style, int layout) {
        this.clockStyle = style;
        this.clockLayout = layout;
        lastClockTop = -1f;
        applyStyle();
        invalidate();
    }

    void setShelfShown(boolean shown) {
        if (this.shelfShown == shown) return;
        this.shelfShown = shown;
        lastClockTop = -1f;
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
        timeText = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(now);
        dateText = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now);
        invalidate();
    }

    private void applyStyle() {
        boolean center = clockLayout == Prefs.LAYOUT_CENTER_DEPTH;
        float size = center ? 275f : 196f;
        Typeface tf;
        switch (clockStyle) {
            case Prefs.CLOCK_ULTRA_THIN:
                tf = Typeface.create("sans-serif-thin", Typeface.NORMAL);
                size = center ? 286f : 200f;
                break;
            case Prefs.CLOCK_EDITORIAL:
                tf = Typeface.create("serif", Typeface.BOLD);
                size = center ? 255f : 185f;
                break;
            case Prefs.CLOCK_CRISP:
                tf = Typeface.create("sans-serif-light", Typeface.NORMAL);
                size = center ? 268f : 192f;
                break;
            default:
                tf = Typeface.create("sans-serif", Typeface.BOLD);
                break;
        }
        fillPaint.setTypeface(tf);
        fillPaint.setTextSize(Ui.uf(size));
        fillPaint.setShadowLayer(Ui.uf(28f), 0f, Ui.uf(6f), 0x52000000);

        rimPaint.setTypeface(tf);
        rimPaint.setTextSize(Ui.uf(size));

        greetPaint.setTextSize(Ui.uf(center ? 30f : 34f));
        subPaint.setTextSize(Ui.uf(center ? 32f : 34f));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        boolean center = clockLayout == Prefs.LAYOUT_CENTER_DEPTH;
        float baselineY = center ? h * (shelfShown ? 0.345f : 0.388f) : h * 0.280f;
        Paint.FontMetrics fm = fillPaint.getFontMetrics();
        float topY = baselineY + fm.ascent * 0.85f;
        float botY = baselineY + fm.descent * 0.2f;

        if (Math.abs(topY - lastClockTop) > 1f || Math.abs(botY - lastClockBot) > 1f) {
            lastClockTop = topY;
            lastClockBot = botY;
            if (clockStyle == Prefs.CLOCK_CRISP) {
                fillPaint.setShader(new LinearGradient(0, topY, 0, botY,
                        new int[]{0xF2FFFFFF, 0xCCEEF5FF}, null, Shader.TileMode.CLAMP));
            } else {
                fillPaint.setShader(new LinearGradient(0, topY, 0, botY,
                        new int[]{0xE2FFFFFF, 0xB2ECF4FF, 0x6AD4E6FF},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            }
        }

        String subLine = dateText;
        if (!weatherText.isEmpty()) {
            subLine = dateText + "   ·   " + weatherText;
        }

        if (center) {
            float cx = w * 0.50f;
            float infoY = topY - Ui.uf(20f);
            if (!greetingText.isEmpty()) {
                float gw = greetPaint.measureText(greetingText);
                canvas.drawText(greetingText, cx - gw / 2f, infoY - Ui.uf(38f), greetPaint);
            }
            float sw = subPaint.measureText(subLine);
            canvas.drawText(subLine, cx - sw / 2f, infoY, subPaint);

            float tw = fillPaint.measureText(timeText);
            float tx = cx - tw / 2f;
            canvas.drawText(timeText, tx, baselineY, fillPaint);
            if (clockStyle != Prefs.CLOCK_CRISP) {
                canvas.drawText(timeText, tx, baselineY, rimPaint);
            }
        } else {
            float x = Ui.uf(96f);
            if (!greetingText.isEmpty()) {
                canvas.drawText(greetingText, x, topY - Ui.uf(12f), greetPaint);
            }
            canvas.drawText(timeText, x, baselineY, fillPaint);
            if (clockStyle != Prefs.CLOCK_CRISP) {
                canvas.drawText(timeText, x, baselineY, rimPaint);
            }
            canvas.drawText(subLine, x + Ui.uf(4f), baselineY + Ui.uf(48f), subPaint);
        }
    }
}
