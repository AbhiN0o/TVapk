package com.dhruv.tvhome;

import android.view.Choreographer;

import java.util.ArrayList;

/**
 * Drives every active {@link Spring} from a single Choreographer callback.
 * The callback is only posted while at least one spring is moving.
 * Main thread only.
 */
final class Motion implements Choreographer.FrameCallback {

    private static final Motion INSTANCE = new Motion();

    private final ArrayList<Spring> springs = new ArrayList<>();
    private long lastNanos;
    private boolean scheduled;

    private Motion() {
    }

    static void start(Spring s) {
        INSTANCE.add(s);
    }

    private void add(Spring s) {
        if (!springs.contains(s)) springs.add(s);
        if (!scheduled) {
            scheduled = true;
            lastNanos = 0L;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        float dt = lastNanos == 0L ? (1f / 60f) : (frameTimeNanos - lastNanos) / 1_000_000_000f;
        lastNanos = frameTimeNanos;
        if (dt > 0.05f) dt = 0.05f; // a long hitch must not make the physics explode
        if (dt < 0f) dt = 0f;

        for (int i = 0; i < springs.size(); i++) {
            Spring s = springs.get(i);
            if (!s.advance(dt)) {
                springs.remove(i);
                i--;
            }
        }

        if (springs.isEmpty()) {
            scheduled = false;
            lastNanos = 0L;
        } else {
            Choreographer.getInstance().postFrameCallback(this);
        }
    }
}
