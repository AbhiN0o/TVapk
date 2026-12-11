package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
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
 * Screensaver container supporting:
 *   0 = 5 Interactive Showcase Screensavers (QLOCKTWO, Solar System, ClockClock, Grand Watch, Chain Reaction)
 *   1 = Depth Photo Aerial
 *   2 = OLED Drift Clock
 */
final class SaverScene extends FrameLayout {

    interface ArtChangeListener {
        void onArtChanged(int mode, int finish);
    }

    private final LivingArtView livingArt;
    private final CanvasSaverView canvasView;
    private ArtChangeListener artListener;

    SaverScene(Context c, int style, int showcaseMode, int showcaseFinish) {
        super(c);
        setBackgroundColor(0xFF000000);
        if (style == Prefs.SAVER_SHOWCASE) {
            livingArt = new LivingArtView(c, showcaseMode, showcaseFinish);
            canvasView = null;
            addView(livingArt, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            livingArt = null;
            canvasView = new CanvasSaverView(c, style);
            addView(canvasView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
    }

    void setArtChangeListener(ArtChangeListener l) { this.artListener = l; }

    /**
     * Left/Right switches among the 5 screensavers, Up/Down cycles finish,
     * OK/Enter triggers interactive mode (Planet Zoom / Seconds Grid / Macro Watch Zoom / Wave / Turbo Surge).
     * Back or any other key returns false so Home wakes cleanly.
     */
    boolean handleSaverKey(int keyCode) {
        if (livingArt == null) return false;
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            livingArt.cycleMode(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
            if (artListener != null) artListener.onArtChanged(livingArt.currentMode(), livingArt.currentFinish());
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            livingArt.cycleFinish(keyCode == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
            if (artListener != null) artListener.onArtChanged(livingArt.currentMode(), livingArt.currentFinish());
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            livingArt.onInteractOk();
            return true;
        }
        return false;
    }

    void setLayers(Bitmap wall, Bitmap fg, Bitmap clouds) {
        if (canvasView != null) canvasView.setLayers(wall, fg, clouds);
    }

    void start() {
        if (livingArt != null) livingArt.start();
        if (canvasView != null) canvasView.start();
    }

    void stop() {
        if (livingArt != null) livingArt.stop();
        if (canvasView != null) canvasView.stop();
    }

    private static final class CanvasSaverView extends View {
        private final int style;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect dst = new Rect();
        private final Spring driftX;
        private final Spring driftY;

        private Bitmap wallpaper;
        private Bitmap fg;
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
                rimPaint.setStrokeWidth(Ui.uf(2.2f));
                rimPaint.setColor(0x55FFFFFF);
            } else {
                timePaint.setColor(0xFFFFFFFF);
                timePaint.setTypeface(Fonts.light());
                timePaint.setTextSize(Ui.uf(290f));
                timePaint.setAlpha(235);
            }
            datePaint.setColor(0xFFFFFFFF);
            datePaint.setTypeface(Fonts.regular());
            datePaint.setTextSize(Ui.uf(34f));
            datePaint.setLetterSpacing(0.10f);
            datePaint.setAlpha(185);
            Spring.Listener inval = new Spring.Listener() {
                @Override public void onSpring(float value) { invalidate(); }
            };
            driftX = new Spring(6f, 1f, 0.3f, inval);
            driftY = new Spring(6f, 1f, 0.3f, inval);
            refreshText();
        }

        void setLayers(Bitmap wall, Bitmap fg, Bitmap clouds) {
            this.wallpaper = wall;
            this.fg = fg;
            invalidate();
        }

        void start() {
            if (running) return;
            running = true;
            startMs = System.currentTimeMillis();
            refreshText();
            moveDrift(false);
            scheduleMinute();
            if (style == Prefs.SAVER_DEPTH_AERIAL) handler.postDelayed(frame, 66);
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
            float tx = (float) Math.cos(minute * 0.9) * Ui.uf(style == Prefs.SAVER_DEPTH_AERIAL ? 75f : 220f);
            float ty = (float) Math.sin(minute * 1.3) * Ui.uf(style == Prefs.SAVER_DEPTH_AERIAL ? 18f : 100f);
            if (animate) { driftX.animateTo(tx); driftY.animateTo(ty); }
            else { driftX.set(tx); driftY.set(ty); }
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
                        new int[]{0xE0FFFFFF, 0xAAE8F2FF, 0x58C8DEFF}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                float tw = timePaint.measureText(timeText);
                canvas.drawText(timeText, cx - tw / 2f, baseY, timePaint);
                canvas.drawText(timeText, cx - tw / 2f, baseY, rimPaint);

                float dw = datePaint.measureText(dateText);
                canvas.drawText(dateText, cx - dw / 2f, baseY - Ui.uf(250f), datePaint);

                if (fg != null) {
                    int fgShift = Math.round(phase * Ui.uf(30f));
                    dst.set(-pad + fgShift, 0, w + pad + fgShift, h);
                    bmpPaint.setAlpha(255);
                    canvas.drawBitmap(fg, null, dst, bmpPaint);
                }
                canvas.drawColor(0x28000000);
                return;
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
