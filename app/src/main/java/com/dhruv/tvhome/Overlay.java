package com.dhruv.tvhome;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Base for full-screen layers (menus, settings, All Apps): fades + scales in and
 * out with a spring, and tells the host when it has fully gone.
 */
abstract class Overlay extends FrameLayout {

    interface Host {
        void onOverlayGone(Overlay overlay);
    }

    /** Run by the host once this overlay has finished closing. */
    Runnable afterClose;

    private Spring appear;
    private Host host;
    private boolean closing;

    Overlay(Context c) {
        super(c);
        setAlpha(0f);
        appear = new Spring(420f, 0.9f, 0.003f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                setAlpha(Ui.clamp01(v));
                View content = contentView();
                if (content != null) {
                    float s = 0.94f + 0.06f * v;
                    content.setScaleX(s);
                    content.setScaleY(s);
                }
                if (closing && !appear.active && host != null) host.onOverlayGone(Overlay.this);
            }
        });
    }

    /** The view that gets the little zoom (usually the glass card). May be null. */
    protected abstract View contentView();

    void show(Host host) {
        this.host = host;
        closing = false;
        appear.animateTo(1f);
    }

    /** Animate out; the host removes the view, then runs `then`. */
    void close(Runnable then) {
        if (closing) return;
        closing = true;
        afterClose = then;
        appear.animateTo(0f);
    }

    boolean isClosing() {
        return closing;
    }

    /** Back button. Return true if handled. */
    boolean handleBack() {
        close(null);
        return true;
    }
}
