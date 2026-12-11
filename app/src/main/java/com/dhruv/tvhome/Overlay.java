package com.dhruv.tvhome;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/** Base for full-screen modal layers and right-edge slide-over drawers (Control Center). */
abstract class Overlay extends FrameLayout {

    interface Host {
        void onOverlayGone(Overlay overlay);
    }

    Runnable afterClose;

    private final Spring appear;
    private Host host;
    private boolean closing;

    Overlay(Context c) {
        super(c);
        setAlpha(0f);
        appear = new Spring(400f, 0.88f, 0.003f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                setAlpha(Ui.clamp01(v));
                View content = contentView();
                if (content != null) {
                    if (isDrawer()) {
                        content.setTranslationX((1f - v) * Ui.uf(420f));
                    } else {
                        float s = 0.94f + 0.06f * v;
                        content.setScaleX(s);
                        content.setScaleY(s);
                        content.setTranslationY((1f - v) * Ui.uf(24f));
                    }
                }
                if (closing && !appear.active && host != null) host.onOverlayGone(Overlay.this);
            }
        });
    }

    protected abstract View contentView();

    protected boolean isDrawer() {
        return false;
    }

    void show(Host host) {
        this.host = host;
        closing = false;
        appear.animateTo(1f);
    }

    void close(Runnable then) {
        if (closing) return;
        closing = true;
        afterClose = then;
        appear.animateTo(0f);
    }

    boolean isClosing() {
        return closing;
    }

    boolean handleBack() {
        close(null);
        return true;
    }
}
