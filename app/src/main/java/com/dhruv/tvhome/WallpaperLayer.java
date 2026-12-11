package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;

/**
 * Layer 0: Full-screen sky/UHD wallpaper with overscan for 2D X+Y depth parallax
 * and a subtle cinematic lens settle (1.04 -> 1.00) when cross-fading to a new scene.
 */
final class WallpaperLayer extends View {

    private static final int FALLBACK = 0xFF0A0F24;

    private final Backdrop backdrop;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect();

    WallpaperLayer(Context c, Backdrop backdrop) {
        super(c);
        this.backdrop = backdrop;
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

    @Override
    protected void onDraw(Canvas canvas) {
        if (backdrop.wall == null) {
            canvas.drawColor(FALLBACK);
            return;
        }
        int w = getWidth();
        int h = getHeight();
        int padX = Ui.u(42);
        int padY = Ui.u(28);
        dst.set(-padX, -padY, w + padX, h + padY);
        boolean fading = backdrop.prevWall != null;
        if (fading) {
            paint.setAlpha(255);
            canvas.drawBitmap(backdrop.prevWall, null, dst, paint);
            float f = Ui.clamp01(backdrop.fade);
            float settleScale = 1f + 0.036f * (1f - f);
            canvas.save();
            canvas.scale(settleScale, settleScale, w * 0.5f, h * 0.5f);
            paint.setAlpha((int) (f * 255f));
            canvas.drawBitmap(backdrop.wall, null, dst, paint);
            canvas.restore();
        } else {
            paint.setAlpha(255);
            canvas.drawBitmap(backdrop.wall, null, dst, paint);
        }
    }
}
