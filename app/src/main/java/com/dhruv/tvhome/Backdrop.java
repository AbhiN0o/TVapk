package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.view.View;

import java.util.ArrayList;

/** Holds the current wallpaper, blurred glass texture, foreground depth cutout, and tint metadata. */
final class Backdrop {

    Bitmap wall;
    Bitmap blur;
    Bitmap fg;
    Bitmap clouds;

    Bitmap prevWall;
    Bitmap prevBlur;
    Bitmap prevFg;
    Bitmap prevClouds;

    int tintRgb = 0xFFEAF2FF;
    boolean liveShader = false;
    int shaderIndex = 0;

    float fade = 1f;

    private final ArrayList<View> clients = new ArrayList<>();
    private final Spring spring;

    Backdrop() {
        spring = new Spring(30f, 1f, 0.004f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                fade = v;
                if (v >= 1f) {
                    prevWall = null;
                    prevBlur = null;
                    prevFg = null;
                    prevClouds = null;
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

    void set(Bitmap newWall, Bitmap newBlur, Bitmap newFg, Bitmap newClouds,
             int tint, boolean isLiveShader, int sIdx, boolean animate) {
        tintRgb = tint;
        liveShader = isLiveShader;
        shaderIndex = sIdx;

        if (!animate || wall == null) {
            wall = newWall;
            blur = newBlur;
            fg = newFg;
            clouds = newClouds;
            prevWall = null;
            prevBlur = null;
            prevFg = null;
            prevClouds = null;
            fade = 1f;
            spring.snap(1f);
            invalidateClients();
            return;
        }
        prevWall = wall;
        prevBlur = blur;
        prevFg = fg;
        prevClouds = clouds;
        wall = newWall;
        blur = newBlur;
        fg = newFg;
        clouds = newClouds;
        fade = 0f;
        spring.snap(0f);
        spring.animateTo(1f);
    }

    void clear() {
        wall = null;
        blur = null;
        fg = null;
        clouds = null;
        prevWall = null;
        prevBlur = null;
        prevFg = null;
        prevClouds = null;
        fade = 1f;
        spring.snap(1f);
    }

    private void invalidateClients() {
        for (int i = 0; i < clients.size(); i++) clients.get(i).invalidate();
    }
}
