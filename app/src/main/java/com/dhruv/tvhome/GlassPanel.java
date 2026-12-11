package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Frosted-glass panel WITHOUT any live blur.
 *
 * The wallpaper was blurred once (tiny 240x135 copy, see Wallpapers). Here we
 * just paint the part of that blurred picture that sits behind the panel, using
 * a BitmapShader (one cheap textured rounded rect), then add a white tint and a
 * soft rim light. Cost per frame is the same as drawing a rounded rectangle.
 *
 * Limit: it frosts the WALLPAPER, not whatever moves behind it.
 */
final class GlassPanel extends FrameLayout {

    private final Backdrop backdrop;
    private final float radius;
    private final Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF rimRect = new RectF();
    private final Matrix matrix = new Matrix();
    private final int[] loc = new int[2];

    private int tintTop = 0x34FFFFFF;
    private int tintBottom = 0x18FFFFFF;
    private boolean rim = true;

    private Bitmap shaderBmpA;
    private BitmapShader shaderA;
    private Bitmap shaderBmpB;
    private BitmapShader shaderB;

    GlassPanel(Context c, Backdrop backdrop, float radiusPx) {
        super(c);
        this.backdrop = backdrop;
        this.radius = radiusPx;
        setWillNotDraw(false);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(Ui.uf(2f));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        backdrop.attach(this); // repaint when the wallpaper (cross-)fades
    }

    @Override
    protected void onDetachedFromWindow() {
        backdrop.detach(this); // menus come and go: never keep dead views alive
        super.onDetachedFromWindow();
    }

    /** Colours of the overlay on top of the frosted picture (ARGB, top and bottom). */
    void setTint(int top, int bottom) {
        tintTop = top;
        tintBottom = bottom;
        rebuildTint(getHeight());
        invalidate();
    }

    void setRim(boolean rim) {
        this.rim = rim;
        invalidate();
    }

    private void rebuildTint(int h) {
        if (h <= 0) return;
        tintPaint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{tintTop, tintBottom}, null, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildTint(h);
        rimPaint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x70FFFFFF, 0x16FFFFFF, 0x30FFFFFF}, new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        rect.set(0, 0, w, h);
        float inset = Ui.uf(1f);
        rimRect.set(inset, inset, w - inset, h - inset);

        getLocationInWindow(loc);
        View root = getRootView();
        float sw = root.getWidth();
        float sh = root.getHeight();

        boolean fading = backdrop.prevBlur != null;
        if (fading) drawBlur(canvas, backdrop.prevBlur, 255, sw, sh);
        if (backdrop.blur != null) {
            drawBlur(canvas, backdrop.blur,
                    fading ? (int) (Ui.clamp01(backdrop.fade) * 255f) : 255, sw, sh);
        }
        canvas.drawRoundRect(rect, radius, radius, tintPaint);
        if (rim) canvas.drawRoundRect(rimRect, radius, radius, rimPaint);
    }

    private void drawBlur(Canvas canvas, Bitmap bmp, int alpha, float screenW, float screenH) {
        BitmapShader shader = shaderFor(bmp);
        // Map the tiny blurred picture onto the whole screen, then shift it so the
        // part behind this panel lines up with the panel.
        matrix.setScale(screenW / bmp.getWidth(), screenH / bmp.getHeight());
        matrix.postTranslate(-loc[0], -loc[1]);
        shader.setLocalMatrix(matrix);
        blurPaint.setShader(shader);
        blurPaint.setAlpha(alpha);
        canvas.drawRoundRect(rect, radius, radius, blurPaint);
    }

    private BitmapShader shaderFor(Bitmap bmp) {
        if (bmp == shaderBmpA) return shaderA;
        if (bmp == shaderBmpB) return shaderB;
        BitmapShader s = new BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        // Two slots (old + new picture). Only replace a slot whose bitmap is no
        // longer shown, so a cross-fade never loses the shader it is still using.
        boolean aStale = shaderBmpA != backdrop.blur && shaderBmpA != backdrop.prevBlur;
        if (aStale) {
            shaderBmpA = bmp;
            shaderA = s;
        } else {
            shaderBmpB = bmp;
            shaderB = s;
        }
        return s;
    }

    /** Called when the backdrop drops its bitmaps (memory trim). */
    void releaseShaders() {
        shaderBmpA = null;
        shaderA = null;
        shaderBmpB = null;
        shaderB = null;
    }
}
