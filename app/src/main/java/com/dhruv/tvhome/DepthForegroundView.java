package com.dhruv.tvhome;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

/**
 * Layer 2: Foreground peaks/silhouettes + GPU-drifting volumetric translucent clouds
 * rendered IN FRONT OF DepthClockView with 2D spatial parallax (X + Y).
 */
final class DepthForegroundView extends FrameLayout {

    private final Backdrop backdrop;
    private final PeakView peakView;
    private final CloudView cloudView;
    private ObjectAnimator driftAnim;
    private boolean driftEnabled;
    private boolean visibleOnScreen;

    DepthForegroundView(Context c, Backdrop backdrop) {
        super(c);
        this.backdrop = backdrop;
        setClipChildren(false);
        setClipToPadding(false);

        peakView = new PeakView(c);
        addView(peakView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        cloudView = new CloudView(c);
        addView(cloudView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    void setDepthVisible(boolean show) {
        setVisibility(show ? VISIBLE : GONE);
        updateDrift();
    }

    void setDriftEnabled(boolean enabled) {
        this.driftEnabled = enabled;
        updateDrift();
    }

    void setRunning(boolean running) {
        this.visibleOnScreen = running;
        updateDrift();
    }

    void setParallaxX(float px) {
        peakView.setTranslationX(px * 0.65f);
        setTranslationX(px * 0.35f);
    }

    void setParallaxY(float py) {
        peakView.setTranslationY(py * 0.65f);
        setTranslationY(py * 0.35f);
    }

    private void updateDrift() {
        boolean shouldRun = driftEnabled && visibleOnScreen && getVisibility() == VISIBLE;
        if (shouldRun) {
            if (driftAnim == null) {
                float span = Ui.uf(85f);
                cloudView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                driftAnim = ObjectAnimator.ofFloat(cloudView, View.TRANSLATION_X, -span, span);
                driftAnim.setDuration(42000L);
                driftAnim.setRepeatMode(ValueAnimator.REVERSE);
                driftAnim.setRepeatCount(ValueAnimator.INFINITE);
                driftAnim.setInterpolator(new LinearInterpolator());
                driftAnim.start();
            } else if (driftAnim.isPaused()) {
                driftAnim.resume();
            }
        } else {
            if (driftAnim != null) {
                driftAnim.cancel();
                driftAnim = null;
            }
            cloudView.setTranslationX(0f);
            cloudView.setLayerType(View.LAYER_TYPE_NONE, null);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        backdrop.attach(peakView);
        backdrop.attach(cloudView);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (driftAnim != null) {
            driftAnim.cancel();
            driftAnim = null;
        }
        backdrop.detach(peakView);
        backdrop.detach(cloudView);
        super.onDetachedFromWindow();
    }

    private final class PeakView extends View {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect dst = new Rect();

        PeakView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (backdrop.fg == null && backdrop.prevFg == null) return;
            int padX = Ui.u(46);
            int padY = Ui.u(24);
            dst.set(-padX, -padY, getWidth() + padX, getHeight() + padY);
            boolean fading = backdrop.prevWall != null;
            if (fading && backdrop.prevFg != null) {
                paint.setAlpha((int) ((1f - Ui.clamp01(backdrop.fade)) * 255f));
                canvas.drawBitmap(backdrop.prevFg, null, dst, paint);
            }
            if (backdrop.fg != null) {
                paint.setAlpha(fading ? (int) (Ui.clamp01(backdrop.fade) * 255f) : 255);
                canvas.drawBitmap(backdrop.fg, null, dst, paint);
            }
        }
    }

    private final class CloudView extends View {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect dst = new Rect();

        CloudView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (backdrop.clouds == null && backdrop.prevClouds == null) return;
            int extra = Math.round(getWidth() * 0.14f);
            int padY = Ui.u(20);
            dst.set(-extra, -padY, getWidth() + extra, getHeight() + padY);
            boolean fading = backdrop.prevWall != null;
            if (fading && backdrop.prevClouds != null) {
                paint.setAlpha((int) ((1f - Ui.clamp01(backdrop.fade)) * 235f));
                canvas.drawBitmap(backdrop.prevClouds, null, dst, paint);
            }
            if (backdrop.clouds != null) {
                paint.setAlpha(fading ? (int) (Ui.clamp01(backdrop.fade) * 235f) : 235);
                canvas.drawBitmap(backdrop.clouds, null, dst, paint);
            }
        }
    }
}
