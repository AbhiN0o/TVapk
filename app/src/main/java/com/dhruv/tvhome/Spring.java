package com.dhruv.tvhome;

/**
 * A tiny damped spring (mass = 1). Main thread only.
 *
 * Driven by {@link Motion} (one Choreographer callback for ALL springs), and it
 * only runs while the value is actually moving, so an idle home screen costs
 * nothing. It ignores the system "animator duration scale" on purpose: some
 * boxes have it set to 0 for speed, which would make normal animators snap.
 */
final class Spring {

    interface Listener {
        void onSpring(float value);
    }

    /** Integration step (seconds). Small enough to stay stable for our stiffness values. */
    private static final float STEP = 1f / 120f;

    float value;
    float velocity;
    float target;
    boolean active;

    private final float stiffness;
    private final float damping;
    private final float restDelta;
    private final Listener listener;

    Spring(float stiffness, float dampingRatio, float restDelta, Listener listener) {
        this.stiffness = stiffness;
        this.damping = 2f * dampingRatio * (float) Math.sqrt(stiffness);
        this.restDelta = restDelta;
        this.listener = listener;
    }

    /** Put the spring at v, at rest, without calling the listener. */
    void set(float v) {
        value = v;
        target = v;
        velocity = 0f;
    }

    /** Put the spring at v, at rest, and tell the listener. */
    void snap(float v) {
        set(v);
        if (listener != null) listener.onSpring(v);
    }

    void animateTo(float t) {
        target = t;
        if (!active) {
            active = true;
            Motion.start(this);
        }
    }

    /** Add speed (units per second), e.g. to make a small bounce. */
    void kick(float v) {
        velocity += v;
        if (!active) {
            active = true;
            Motion.start(this);
        }
    }

    /**
     * Advance the physics by dt seconds and notify the listener.
     * @return true while still moving (Motion keeps calling), false once at rest.
     */
    boolean advance(float dt) {
        if (!active) return false;
        float remaining = dt;
        while (remaining > 0f) {
            float h = remaining > STEP ? STEP : remaining;
            float accel = -stiffness * (value - target) - damping * velocity;
            velocity += accel * h;
            value += velocity * h;
            remaining -= h;
        }
        if (Math.abs(value - target) <= restDelta && Math.abs(velocity) <= restDelta * 10f) {
            value = target;
            velocity = 0f;
            active = false;
        }
        // The listener may call animateTo() again, which sets active = true.
        if (listener != null) listener.onSpring(value);
        return active;
    }
}
