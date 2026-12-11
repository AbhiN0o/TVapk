package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.View;

/**
 * Ambient glow rising seamlessly from behind the dock in the focused app's accent color.
 *
 * Uses a square 160x160 mask whose radial gradient reaches exact 0% alpha well inside
 * the bitmap borders (radius 72 < 80), eliminating the hard horizontal clipping seam
 * that previously appeared around 32-35% from the top of the screen.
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
    private int filterColor = -1;

    GlowView(Context c) {
        super(c);
        paint.setAlpha(108);
        blend = new Spring(55f, 1f, 0.005f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                int next = mix(from, to, Ui.clamp01(v));
                if (next != current) {
                    current = next;
                    invalidate();
                }
            }
        });
        blend.set(1f);
    }

    void setOn(boolean on) {
        if (this.on == on) return;
        this.on = on;
        setVisibility(on ? VISIBLE : GONE);
        invalidate();
    }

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
        if (filterColor != current) {
            filterColor = current;
            paint.setColorFilter(new PorterDuffColorFilter(current, PorterDuff.Mode.SRC_IN));
        }
        int w = getWidth();
        int h = getHeight();
        // Smooth elliptical stretch centered near bottom dock; reaches 0 alpha well before top edge.
        dst.set(-w / 4, Math.round(h * 0.18f), w + w / 4, Math.round(h * 1.42f));
        canvas.drawBitmap(mask, null, dst, paint);
    }

    static void releaseShared() {
        mask = null;
    }

    private static Bitmap buildMask() {
        int s = 160;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        // Radius 72 inside half-size 80 guarantees 8px of pure transparent margin on all 4 edges!
        p.setShader(new RadialGradient(s / 2f, s / 2f, 72f,
                new int[]{0xFFFFFFFF, 0xA8FFFFFF, 0x38FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.36f, 0.72f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(s / 2f, s / 2f, 72f, p);
        return b;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }
}
