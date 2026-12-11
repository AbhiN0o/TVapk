package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.view.View;

import java.util.ArrayList;

/**
 * Holds the current wallpaper and its tiny pre-blurred copy, and cross-fades
 * between old and new. The wallpaper view and the frosted panels both read
 * from here, so they always agree.
 */
final class Backdrop {

    Bitmap wall;
    Bitmap blur;
    Bitmap prevWall;
    Bitmap prevBlur;
    /** 0 = old wallpaper only, 1 = new wallpaper only. */
    float fade = 1f;

    private final ArrayList<View> clients = new ArrayList<>();
    private final Spring spring;

    Backdrop() {
        spring = new Spring(36f, 1f, 0.004f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                fade = v;
                if (v >= 1f) {
                    prevWall = null;
                    prevBlur = null;
                }
                invalidateClients();
            }
        });
        spring.set(1f);
    }

    void attach(View v) {
        if (!clients.contains(v)) clients.add(v);
    }

    void detach(View v) {
        clients.remove(v);
    }

    boolean hasWallpaper() {
        return wall != null;
    }

    /** Show a new wallpaper (cross-fading when animate is true and one is already showing). */
    void set(Bitmap newWall, Bitmap newBlur, boolean animate) {
        if (!animate || wall == null) {
            wall = newWall;
            blur = newBlur;
            prevWall = null;
            prevBlur = null;
            fade = 1f;
            spring.snap(1f);
            invalidateClients();
            return;
        }
        prevWall = wall;
        prevBlur = blur;
        wall = newWall;
        blur = newBlur;
        fade = 0f;
        spring.snap(0f);
        spring.animateTo(1f);
    }

    /** Drop all bitmaps (memory trim). */
    void clear() {
        wall = null;
        blur = null;
        prevWall = null;
        prevBlur = null;
        fade = 1f;
        spring.snap(1f);
    }

    private void invalidateClients() {
        for (int i = 0; i < clients.size(); i++) clients.get(i).invalidate();
    }
}
