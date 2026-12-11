package com.dhruv.tvhome;

import android.graphics.Bitmap;
import android.service.dreams.DreamService;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The system screensaver ("Daydream") version of the clock. Android starts it
 * when the TV has been idle; costs nothing while it isn't running.
 *
 * Choose it with:
 *   settings put secure screensaver_components com.dhruv.home/com.dhruv.tvhome.ClockDream
 *   settings put secure screensaver_enabled 1
 */
public class ClockDream extends DreamService {

    private SaverScene scene;
    private ThreadPoolExecutor worker;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        Ui.init(this);
        final Prefs prefs = new Prefs(this);
        scene = new SaverScene(this, prefs.saverStyle());
        setContentView(scene);
        if (prefs.saverStyle() == 1) {
            worker = new ThreadPoolExecutor(0, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        final Bitmap b = Wallpapers.renderCurrent(ClockDream.this, prefs,
                                Config.LATITUDE, Config.LONGITUDE, Wallpapers.WALL_W, Wallpapers.WALL_H);
                        final SaverScene s = scene;
                        if (s != null) {
                            s.post(new Runnable() {
                                @Override
                                public void run() {
                                    s.setWallpaper(b);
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
