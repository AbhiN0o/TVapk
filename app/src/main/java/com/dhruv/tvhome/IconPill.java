package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/**
 * Minimalist Apple TV / visionOS frosted glass top-bar control:
 *  - Circular icon orb (when label is null/empty) -> ultra-clean, zero clutter!
 *  - Capsule icon+label pill (used for Parents' easy-access Wi-Fi & Now Playing)
 *  - Optional tiny status dot (green = Wi-Fi connected, amber = offline)
 *  - Silky spring scale (1.11x) + pure pearl-white frosted highlight on focus!
 */
final class IconPill extends View {

    private int glyph;
    private int glyphLevel = 3;
    private String label;
    private int dotColor = 0;
    private int maxWidthPx;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Spring focusSpring;

    private float focusVal;

    IconPill(Context c, int glyph, String label) {
        super(c);
        this.glyph = glyph;
        this.label = label;
        setFocusable(true);
        setClickable(true);

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(Ui.uf(1.6f));

        textPaint.setTypeface(Fonts.semibold());
        textPaint.setTextSize(Ui.uf(22f));

        maxWidthPx = Ui.u(360);

        focusSpring = new Spring(480f, 0.72f, 0.002f, new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                focusVal = value;
                float s = 1f + 0.11f * value;
                setScaleX(s);
                setScaleY(s);
                setTranslationZ(value > 0.02f ? 4f : 0f);
                invalidate();
            }
        });
    }

    void setGlyph(int glyph, int level) {
        this.glyph = glyph;
        this.glyphLevel = level;
        invalidate();
    }

    void setLabel(String text) {
        this.label = text;
        requestLayout();
        invalidate();
    }

    void setDotColor(int color) {
        this.dotColor = color;
        invalidate();
    }

    void setMaxWidthPx(int maxPx) {
        this.maxWidthPx = maxPx;
        requestLayout();
    }

    private boolean hasLabel() {
        return label != null && !label.isEmpty();
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        if (focusSpring != null) focusSpring.animateTo(gained ? 1f : 0f);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = Ui.u(56);
        int w;
        if (!hasLabel()) {
            w = h; // Perfect Apple TV circular glass orb!
        } else {
            float tw = textPaint.measureText(label);
            int extra = Ui.u(glyph != Glyphs.NONE ? 78 : 44) + (dotColor != 0 ? Ui.u(16) : 0);
            w = Math.min(maxWidthPx, Math.round(tw) + extra);
            w = Math.max(h, w);
        }
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float rad = h * 0.5f;
        float t = Ui.clamp01(focusVal);

        // Soft elevation shadow when focused
        if (t > 0.02f) {
            bgPaint.setColor(((int) (t * 80f) << 24));
            rect.set(Ui.uf(2f), Ui.uf(4f), w - Ui.uf(2f), h + Ui.uf(4f));
            canvas.drawRoundRect(rect, rad, rad, bgPaint);
        }

        // Translucent dark-smoke glass at rest -> luminous pearl white on focus
        int bgA = (int) (44 + (246 - 44) * t);
        int bgR = (int) (22 + (248 - 22) * t);
        int bgG = (int) (28 + (250 - 28) * t);
        int bgB = (int) (42 + (255 - 42) * t);
        bgPaint.setColor((bgA << 24) | (bgR << 16) | (bgG << 8) | bgB);
        rect.set(0f, 0f, w, h);
        canvas.drawRoundRect(rect, rad, rad, bgPaint);

        // Hairline Liquid Glass rim
        int rimA = (int) (78 + (180 - 78) * t);
        rimPaint.setColor((rimA << 24) | 0x00FFFFFF);
        float inset = Ui.uf(0.9f);
        rect.set(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(rect, rad, rad, rimPaint);

        // Foreground color: pure crisp white idle -> deep slate ink when focused
        int fg = t > 0.45f ? 0xFF0E121B : 0xF2FFFFFF;
        float iconSize = Ui.uf(26f);

        if (!hasLabel()) {
            Glyphs.draw(canvas, glyph, w * 0.5f, h * 0.5f, iconSize, fg, glyphLevel);
        } else {
            float x = Ui.uf(22f);
            if (glyph != Glyphs.NONE) {
                Glyphs.draw(canvas, glyph, x + iconSize * 0.48f, h * 0.5f, iconSize, fg, glyphLevel);
                x += iconSize + Ui.uf(10f);
            }
            if (dotColor != 0) {
                dotPaint.setColor(dotColor);
                canvas.drawCircle(x + Ui.uf(4f), h * 0.5f, Ui.uf(4.5f), dotPaint);
                x += Ui.uf(15f);
            }
            textPaint.setColor(fg);
            float avail = w - x - Ui.uf(18f);
            CharSequence ellip = android.text.TextUtils.ellipsize(
                    label, new android.text.TextPaint(textPaint), Math.max(10f, avail),
                    android.text.TextUtils.TruncateAt.END);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float ty = h * 0.5f - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(ellip, 0, ellip.length(), x, ty, textPaint);
        }
    }
}
