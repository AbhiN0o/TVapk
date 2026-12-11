package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;

/** Layer 0: Full-screen sky/backdrop wallpaper with overscan for 3-plane parallax. */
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
        int pad = Ui.u(36);
        dst.set(-pad, -pad / 2, getWidth() + pad, getHeight() + pad / 2);
        boolean fading = backdrop.prevWall != null;
        if (fading) {
            paint.setAlpha(255);
            canvas.drawBitmap(backdrop.prevWall, null, dst, paint);
        }
        paint.setAlpha(fading ? (int) (Ui.clamp01(backdrop.fade) * 255f) : 255);
        canvas.drawBitmap(backdrop.wall, null, dst, paint);
    }
}
