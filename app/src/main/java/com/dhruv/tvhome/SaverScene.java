package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The clock screensaver. Shared by the system screensaver slot (ClockDream) and
 * the in-launcher idle trigger.
 *
 * Style 0 "Drift": a huge thin clock on black that glides to a new spot every
 * minute, so no pixel is lit for long (burn-in safe). Redraws once a minute.
 * Style 1 "Ambient": your wallpaper, dimmed, panning and zooming very slowly
 * (one texture, ~20 fps) with the same drifting clock on top.
 */
final class SaverScene extends View {

    private final int style;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private final Spring driftX;
    private final Spring driftY;

    private Bitmap wallpaper;
    private String timeText = "";
    private String dateText = "";
    private boolean running;
    private long startMs;

    SaverScene(Context c, int style) {
        super(c);
        this.style = style;
        setBackgroundColor(0xFF000000);
        timePaint.setColor(0xFFFFFFFF);
        timePaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        timePaint.setTextSize(Ui.uf(300f));
        timePaint.setAlpha(235);
        datePaint.setColor(0xFFFFFFFF);
        datePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        datePaint.setTextSize(Ui.uf(44f));
        datePaint.setAlpha(190);
        Spring.Listener inval = new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                invalidate();
            }
        };
        driftX = new Spring(6f, 1f, 0.3f, inval);   // very soft: ~2.5 s glide
        driftY = new Spring(6f, 1f, 0.3f, inval);
        refreshText();
    }

    /** Wallpaper for the Ambient style (may arrive a moment after start). */
    void setWallpaper(Bitmap b) {
        wallpaper = b;
        invalidate();
    }

    void start() {
        if (running) return;
        running = true;
        startMs = System.currentTimeMillis();
        refreshText();
        moveDrift(false);
        scheduleMinute();
        if (style == 1) handler.postDelayed(frame, 50);
    }

    void stop() {
        running = false;
        handler.removeCallbacksAndMessages(null);
    }

    private final Runnable minuteTick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            refreshText();
            moveDrift(true);
            invalidate();
            scheduleMinute();
        }
    };

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            invalidate();
            handler.postDelayed(this, 50);
        }
    };

    private void scheduleMinute() {
        long now = System.currentTimeMillis();
        handler.postDelayed(minuteTick, 60000L - (now % 60000L) + 50L);
    }

    private void refreshText() {
        Date now = new Date();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        timeText = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.getDefault()).format(now);
        dateText = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now);
    }

    /** Pick a new resting spot from the minute of the day (a smooth wandering path). */
    private void moveDrift(boolean animate) {
        long minute = System.currentTimeMillis() / 60000L;
        float tx = (float) Math.cos(minute * 0.9) * Ui.uf(230f);
        float ty = (float) Math.sin(minute * 1.3) * Ui.uf(110f);
        if (animate) {
            driftX.animateTo(tx);
            driftY.animateTo(ty);
        } else {
            driftX.set(tx);
            driftY.set(ty);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (style == 1 && wallpaper != null) {
            // Slow ping-pong zoom + pan over ~3 minutes; the picture is always larger than the screen.
            float t = ((System.currentTimeMillis() - startMs) % 180000L) / 180000f;
            float pp = t < 0.5f ? t * 2f : (1f - t) * 2f; // 0..1..0
            float scale = Math.max(w / (float) wallpaper.getWidth(), h / (float) wallpaper.getHeight()) * (1.10f + 0.10f * pp);
            float sw = wallpaper.getWidth() * scale;
            float sh = wallpaper.getHeight() * scale;
            float tx = -(sw - w) * (0.5f + 0.4f * (pp - 0.5f));
            float ty = -(sh - h) * (0.5f - 0.4f * (pp - 0.5f));
            matrix.setScale(scale, scale);
            matrix.postTranslate(tx, ty);
            canvas.drawBitmap(wallpaper, matrix, bmpPaint);
            canvas.drawColor(0xB8000000); // dim: it's a night-time screensaver
        }
        float cx = w / 2f + driftX.value;
        float cy = h / 2f + driftY.value;
        float tw = timePaint.measureText(timeText);
        canvas.drawText(timeText, cx - tw / 2f, cy + Ui.uf(90f), timePaint);
        float dw = datePaint.measureText(dateText);
        canvas.drawText(dateText, cx - dw / 2f, cy + Ui.uf(160f), datePaint);
    }
}
