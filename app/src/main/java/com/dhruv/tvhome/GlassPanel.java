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
 * Refined tvOS 26 Liquid Glass surface without live blur overhead.
 * Samples pre-blurred wallpaper, overlays a restrained smoke-glass gradient,
 * subtle top sheen, and a razor-thin 1.3px specular hairline rim.
 */
final class GlassPanel extends FrameLayout {

    private final Backdrop backdrop;
    private final float radius;
    private final Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF rimRect = new RectF();
    private final Matrix matrix = new Matrix();
    private final int[] loc = new int[2];

    private int tintTop = 0x20FFFFFF;
    private int tintBottom = 0x0BFFFFFF;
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
        rimPaint.setStrokeWidth(Ui.uf(1.4f));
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

    void setTint(int top, int bottom) {
        tintTop = top;
        tintBottom = bottom;
        rebuildShaders(getWidth(), getHeight());
        invalidate();
    }

    void setRim(boolean rim) {
        this.rim = rim;
        invalidate();
    }

    private void rebuildShaders(int w, int h) {
        if (w <= 0 || h <= 0) return;
        tintPaint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{tintTop, tintBottom}, null, Shader.TileMode.CLAMP));
        sheenPaint.setShader(new LinearGradient(0, 0, 0, Math.max(1f, h * 0.24f),
                new int[]{0x18FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        // Hairline catchlight: brightest along top edge, fading softly into glass sides
        rimPaint.setShader(new LinearGradient(0, 0, w * 0.25f, h,
                new int[]{0x64FFFFFF, 0x16FFFFFF, 0x26FFFFFF}, new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildShaders(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        rect.set(0, 0, w, h);
        float inset = Ui.uf(0.8f);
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
        if (rim) {
            canvas.drawRoundRect(rect, radius, radius, sheenPaint);
            canvas.drawRoundRect(rimRect, radius, radius, rimPaint);
        }
    }

    private void drawBlur(Canvas canvas, Bitmap bmp, int alpha, float screenW, float screenH) {
        if (screenW <= 0 || screenH <= 0) return;
        BitmapShader shader = shaderFor(bmp);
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

    void releaseShaders() {
        shaderBmpA = null;
        shaderA = null;
        shaderBmpB = null;
        shaderB = null;
    }
}
