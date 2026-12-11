package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/**
 * Flagship tvOS menu row: crisp left vector glyph + Lato typography + smooth spring
 * elevation into a luminous pearl-white frosted capsule on focus.
 */
final class MenuRow extends View {

    private final int glyph;
    private final String text;
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();
    private final Spring focusSpring;
    private float focusVal;

    MenuRow(Context c, String text, float sizeDesignPx) {
        this(c, Glyphs.NONE, text, sizeDesignPx);
    }

    MenuRow(Context c, int glyph, String text, float sizeDesignPx) {
        super(c);
        this.glyph = glyph;
        this.text = text;
        setFocusable(true);
        setClickable(true);

        textPaint.setTypeface(Fonts.regular());
        textPaint.setTextSize(Ui.uf(sizeDesignPx));

        focusSpring = new Spring(480f, 0.78f, 0.002f, new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                focusVal = value;
                float s = 1f + 0.022f * value;
                setScaleX(s);
                setScaleY(s);
                setTranslationZ(value > 0.02f ? 3f : 0f);
                invalidate();
            }
        });
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        if (focusSpring != null) focusSpring.animateTo(gained ? 1f : 0f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float t = Ui.clamp01(focusVal);
        float rad = Ui.uf(20f);

        if (t > 0.01f) {
            int a = (int) (t * 244f);
            bgPaint.setColor((a << 24) | 0x00F4F7FC);
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, rad, rad, bgPaint);
        }

        int fg = t > 0.45f ? 0xFF0E121B : 0xEBFFFFFF;
        textPaint.setTypeface(t > 0.45f ? Fonts.semibold() : Fonts.regular());
        textPaint.setColor(fg);

        float x = Ui.uf(28f);
        if (glyph != Glyphs.NONE) {
            float gSize = Ui.uf(26f);
            Glyphs.draw(canvas, glyph, x + gSize * 0.5f, h * 0.5f, gSize, fg, 3);
            x += gSize + Ui.uf(20f);
        }

        float avail = Math.max(10f, w - x - Ui.uf(24f));
        CharSequence ellip = TextUtils.ellipsize(text, textPaint, avail, TextUtils.TruncateAt.END);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float ty = h * 0.5f - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(ellip, 0, ellip.length(), x, ty, textPaint);
    }
}
