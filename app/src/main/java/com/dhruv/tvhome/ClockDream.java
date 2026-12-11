package com.dhruv.tvhome;

import android.service.dreams.DreamService;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** System screensaver ("Daydream") running the 5 3D Living Installations & Depth Aerial. */
public class ClockDream extends DreamService {

    private SaverScene scene;
    private ThreadPoolExecutor worker;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(true);
        Ui.init(this);
        Fonts.init(this);
        final Prefs prefs = new Prefs(this);
        final int style = prefs.saverStyle();
        scene = new SaverScene(this, style, prefs.livingArtMode(), prefs.livingArtGallery(), prefs.watchFinish());
        setContentView(scene);
        if (style == Prefs.SAVER_DEPTH_AERIAL || style == Prefs.SAVER_AMBIENT_PAN) {
            worker = new ThreadPoolExecutor(0, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        final Wallpapers.Rendered r = Wallpapers.renderCurrent(
                                ClockDream.this, prefs, Config.latFor(prefs), Config.lonFor(prefs),
                                Wallpapers.WALL_W, Wallpapers.WALL_H, -1);
                        final SaverScene s = scene;
                        if (s != null) {
                            s.post(new Runnable() {
                                @Override
                                public void run() {
                                    s.setLayers(r.wall, r.fg, r.clouds);
                                }
                            });
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
        }
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        if (scene != null) scene.start();
    }

    @Override
    public void onDreamingStopped() {
        if (scene != null) scene.stop();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (scene != null) scene.stop();
        if (worker != null) worker.shutdownNow();
        scene = null;
        super.onDetachedFromWindow();
    }
}
