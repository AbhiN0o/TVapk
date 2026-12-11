package com.dhruv.tvhome;

/**
 * Fast, allocation-free deterministic 2D value noise, Fractal Brownian Motion (fBm),
 * and ridged multifractal terrain noise used to paint cinema-grade clouds, mountains,
 * aurora curtains, water ripples, and deep-space nebulae.
 */
final class Noise {

    private Noise() {
    }

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= (h >>> 16);
        return (h & 0x00FFFFFF) / 16777215f;
    }

    static float value2D(float x, float y, int seed) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        float fx = x - xi;
        float fy = y - yi;
        // Quintic Hermite fade for C2 continuity (zero grid artifacts)
        float u = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f);
        float v = fy * fy * fy * (fy * (fy * 6f - 15f) + 10f);

        float a = hash(xi, yi, seed);
        float b = hash(xi + 1, yi, seed);
        float c = hash(xi, yi + 1, seed);
        float d = hash(xi + 1, yi + 1, seed);

        float x1 = a + (b - a) * u;
        float x2 = c + (d - c) * u;
        return x1 + (x2 - x1) * v;
    }

    static float value1D(float x, int seed) {
        int xi = (int) Math.floor(x);
        float fx = x - xi;
        float u = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f);
        float a = hash(xi, 0, seed);
        float b = hash(xi + 1, 0, seed);
        return a + (b - a) * u;
    }

    /** Multi-octave fBm in [0, 1]. */
    static float fbm(float x, float y, int octaves, int seed) {
        float sum = 0f;
        float amp = 0.5f;
        float freq = 1f;
        float norm = 0f;
        for (int i = 0; i < octaves; i++) {
            sum += amp * value2D(x * freq, y * freq, seed + i * 1013);
            norm += amp;
            freq *= 2.03f;
            amp *= 0.5f;
        }
        return sum / norm;
    }

    /** 1D ridged multifractal profile for dramatic natural alpine peaks in [0, 1]. */
    static float ridge1D(float x, int octaves, int seed) {
        float sum = 0f;
        float amp = 0.5f;
        float freq = 1f;
        float norm = 0f;
        for (int i = 0; i < octaves; i++) {
            float n = value1D(x * freq, seed + i * 7919);
            float r = 1f - Math.abs(n * 2f - 1f);
            r = r * r;
            sum += amp * r;
            norm += amp;
            freq *= 2.08f;
            amp *= 0.48f;
        }
        return sum / norm;
    }

    /** Smoothstep in [0, 1]. */
    static float smoothstep(float edge0, float edge1, float x) {
        if (edge1 == edge0) return x < edge0 ? 0f : 1f;
        float t = (x - edge0) / (edge1 - edge0);
        if (t < 0f) t = 0f;
        else if (t > 1f) t = 1f;
        return t * t * (3f - 2f * t);
    }
}
