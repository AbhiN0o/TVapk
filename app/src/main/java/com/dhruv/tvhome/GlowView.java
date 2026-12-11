package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.View;

/**
 * Ambient glow: a big soft light that rises from behind the dock and takes the
 * colour of the focused app, blending smoothly as you move.
 *
 * Cost: ONE stretched 128x72 bitmap drawn with a colour filter. Only repaints
 * while the colour is changing.
 */
final class GlowView extends View {

    private static Bitmap mask;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect();
    private final Spring blend;
    private boolean on = true;
    private int from = 0xFF5B4BFF;
    private int to = 0xFF5B4BFF;
    private int current = 0xFF5B4BFF;

    GlowView(Context c) {
        super(c);
        blend = new Spring(60f, 1f, 0.004f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                current = mix(from, to, Ui.clamp01(v));
                invalidate();
            }
        });
        blend.set(1f);
    }

    void setOn(boolean on) {
        this.on = on;
        invalidate();
    }

    /** Fade the glow to a new colour. */
    void setColor(int color) {
        if (color == to) return;
        from = current;
        to = color;
        blend.set(0f);
        blend.animateTo(1f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!on) return;
        if (mask == null) mask = buildMask();
        int w = getWidth();
        int h = getHeight();
        // Ellipse centred a little above the bottom edge, rising behind the dock.
        dst.set(-w / 5, Math.round(h * 0.30f), w + w / 5, Math.round(h * 1.30f));
        paint.setColorFilter(new PorterDuffColorFilter(current, PorterDuff.Mode.SRC_IN));
        paint.setAlpha(120);
        canvas.drawBitmap(mask, null, dst, paint);
    }

    /** Releases the shared mask (memory trim). */
    static void releaseShared() {
        mask = null;
    }

    private static Bitmap buildMask() {
        int w = 128;
        int h = 72;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        p.setDither(true);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w / 2f,
                new int[]{0xFFFFFFFF, 0x80FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        return b;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }
}
