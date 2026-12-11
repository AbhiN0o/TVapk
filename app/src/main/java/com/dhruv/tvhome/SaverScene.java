package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 5-mode screensaver shared by in-launcher idle and Android Daydream (ClockDream):
 *   0 = 3D Living Installations (Ferrolic / Planétarium / Fluid Dreams / Zen Rain / QLOCKTWO)
 *   1 = Depth Aerial            (wallpaper + giant translucent clock + peaks + drifting clouds)
 *   2 = 3D Tourbillon Watch     (mechanical watch caliber)
 *   3 = OLED Drift Clock        (pure black burn-in-safe wandering thin clock)
 *   4 = Ambient Pan             (slow Ken Burns dimmed wallpaper + drifting clock)
 */
final class SaverScene extends FrameLayout {

    interface ArtChangeListener {
        void onArtChanged(int mode, int gallery);
    }

    private final LivingArtView livingArt;
    private final MechanicalWatchView watchView;
    private final CanvasSaverView canvasView;
    private ArtChangeListener artListener;

    SaverScene(Context c, int style, int artMode, int artGallery, int watchFinish) {
        super(c);
        setBackgroundColor(0xFF000000);
        if (style == Prefs.SAVER_LIVING_ART) {
            livingArt = new LivingArtView(c, artMode, artGallery);
            watchView = null;
            canvasView = null;
            addView(livingArt, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else if (style == Prefs.SAVER_WATCH_3D) {
            livingArt = null;
            watchView = new MechanicalWatchView(c, watchFinish);
            canvasView = null;
            addView(watchView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            livingArt = null;
            watchView = null;
            canvasView = new CanvasSaverView(c, style);
            addView(canvasView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
    }

    void setArtChangeListener(ArtChangeListener l) {
        this.artListener = l;
    }

    /** Left/Right cycles the 5 Living Installations live; Up/Down switches gallery mood. */
    boolean handleSaverKey(int keyCode) {
        if (livingArt == null) return false;
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            livingArt.cycleMode(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
            if (artListener != null) artListener.onArtChanged(livingArt.currentMode(), livingArt.currentGallery());
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            livingArt.cycleGallery(keyCode == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
            if (artListener != null) artListener.onArtChanged(livingArt.currentMode(), livingArt.currentGallery());
            return true;
        }
        return false;
    }

    void setLayers(Bitmap wall, Bitmap fg, Bitmap clouds) {
        if (canvasView != null) canvasView.setLayers(wall, fg, clouds);
    }

    void start() {
        if (livingArt != null) livingArt.start();
        if (watchView != null) watchView.start();
        if (canvasView != null) canvasView.start();
    }

    void stop() {
        if (livingArt != null) livingArt.stop();
        if (watchView != null) watchView.stop();
        if (canvasView != null) canvasView.stop();
    }

    private static final class CanvasSaverView extends View {
        private final int style;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Matrix matrix = new Matrix();
        private final Rect dst = new Rect();
        private final Spring driftX;
        private final Spring driftY;

        private Bitmap wallpaper;
        private Bitmap fg;
        private Bitmap clouds;
        private String timeText = "";
        private String dateText = "";
        private boolean running;
        private long startMs;

        CanvasSaverView(Context c, int style) {
            super(c);
            this.style = style;
            setBackgroundColor(0xFF000000);
            if (style == Prefs.SAVER_DEPTH_AERIAL) {
                timePaint.setTypeface(Fonts.displayBold());
                timePaint.setTextSize(Ui.uf(320f));
                timePaint.setColor(0xD8FFFFFF);
                rimPaint.setTypeface(Fonts.displayBold());
                rimPaint.setTextSize(Ui.uf(320f));
                rimPaint.setStyle(Paint.Style.STROKE);
                rimPaint.setStrokeWidth(Ui.uf(2.5f));
                rimPaint.setColor(0x55FFFFFF);
            } else {
                timePaint.setColor(0xFFFFFFFF);
                timePaint.setTypeface(Fonts.light());
                timePaint.setTextSize(Ui.uf(290f));
                timePaint.setAlpha(235);
            }
            datePaint.setColor(0xFFFFFFFF);
            datePaint.setTypeface(Fonts.regular());
            datePaint.setTextSize(Ui.uf(36f));
            datePaint.setLetterSpacing(0.08f);
            datePaint.setAlpha(190);
            Spring.Listener inval = new Spring.Listener() {
                @Override
                public void onSpring(float value) {
                    invalidate();
                }
            };
            driftX = new Spring(6f, 1f, 0.3f, inval);
            driftY = new Spring(6f, 1f, 0.3f, inval);
            refreshText();
        }

        void setLayers(Bitmap wall, Bitmap fg, Bitmap clouds) {
            this.wallpaper = wall;
            this.fg = fg;
            this.clouds = clouds;
            invalidate();
        }

        void start() {
            if (running) return;
            running = true;
            startMs = System.currentTimeMillis();
            refreshText();
            moveDrift(false);
            scheduleMinute();
            if (style == Prefs.SAVER_DEPTH_AERIAL || style == Prefs.SAVER_AMBIENT_PAN) {
                handler.postDelayed(frame, 66);
            }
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
                handler.postDelayed(this, 66);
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
            dateText = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now).toUpperCase(Locale.getDefault());
        }

        private void moveDrift(boolean animate) {
            long minute = System.currentTimeMillis() / 60000L;
            float tx = (float) Math.cos(minute * 0.9) * Ui.uf(style == Prefs.SAVER_DEPTH_AERIAL ? 90f : 230f);
            float ty = (float) Math.sin(minute * 1.3) * Ui.uf(style == Prefs.SAVER_DEPTH_AERIAL ? 22f : 110f);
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
            if (w <= 0 || h <= 0) return;

            if (style == Prefs.SAVER_DEPTH_AERIAL && wallpaper != null) {
                float phase = (float) Math.sin((System.currentTimeMillis() - startMs) / 28000.0);
                int pad = Ui.u(28);
                int bgShift = Math.round(phase * Ui.uf(16f));
                dst.set(-pad + bgShift, -pad / 2, w + pad + bgShift, h + pad / 2);
                bmpPaint.setAlpha(255);
                canvas.drawBitmap(wallpaper, null, dst, bmpPaint);

                float cx = w / 2f + driftX.value;
                float baseY = h * 0.43f + driftY.value;
                timePaint.setShader(new LinearGradient(0, baseY - Ui.uf(240f), 0, baseY,
                        new int[]{0xE0FFFFFF, 0xAAE8F2FF, 0x58C8DEFF}, new float[]{0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP));
                float tw = timePaint.measureText(timeText);
                canvas.drawText(timeText, cx - tw / 2f, baseY, timePaint);
                canvas.drawText(timeText, cx - tw / 2f, baseY, rimPaint);

                float dw = datePaint.measureText(dateText);
                canvas.drawText(dateText, cx - dw / 2f, baseY - Ui.uf(255f), datePaint);

                if (fg != null) {
                    int fgShift = Math.round(phase * Ui.uf(32f));
                    dst.set(-pad + fgShift, 0, w + pad + fgShift, h);
                    bmpPaint.setAlpha(255);
                    canvas.drawBitmap(fg, null, dst, bmpPaint);
                }
                if (clouds != null) {
                    int extra = Math.round(w * 0.14f);
                    int cShift = Math.round(phase * Ui.uf(90f));
                    dst.set(-extra + cShift, 0, w + extra + cShift, h);
                    bmpPaint.setAlpha(235);
                    canvas.drawBitmap(clouds, null, dst, bmpPaint);
                }
                canvas.drawColor(0x28000000);
                return;
            }

            if (style == Prefs.SAVER_AMBIENT_PAN && wallpaper != null) {
                float t = ((System.currentTimeMillis() - startMs) % 180000L) / 180000f;
                float pp = t < 0.5f ? t * 2f : (1f - t) * 2f;
                float scale = Math.max(w / (float) wallpaper.getWidth(), h / (float) wallpaper.getHeight()) * (1.10f + 0.10f * pp);
                float sw = wallpaper.getWidth() * scale;
                float sh = wallpaper.getHeight() * scale;
                float tx = -(sw - w) * (0.5f + 0.4f * (pp - 0.5f));
                float ty = -(sh - h) * (0.5f - 0.4f * (pp - 0.5f));
                matrix.setScale(scale, scale);
                matrix.postTranslate(tx, ty);
                bmpPaint.setAlpha(255);
                canvas.drawBitmap(wallpaper, matrix, bmpPaint);
                canvas.drawColor(0xB8000000);
            }
            float cx = w / 2f + driftX.value;
            float cy = h / 2f + driftY.value;
            float tw = timePaint.measureText(timeText);
            canvas.drawText(timeText, cx - tw / 2f, cy + Ui.uf(90f), timePaint);
            float dw = datePaint.measureText(dateText);
            canvas.drawText(dateText, cx - dw / 2f, cy + Ui.uf(156f), datePaint);
        }
    }
}
