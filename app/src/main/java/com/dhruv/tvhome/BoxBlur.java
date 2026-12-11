package com.dhruv.tvhome;

/**
 * Cheap CPU blur for TINY bitmaps (we only ever blur a ~240x135 copy of the
 * wallpaper, once per wallpaper). A few box-blur passes approximate a gaussian.
 */
final class BoxBlur {

    private BoxBlur() {
    }

    /** Blurs an ARGB int array in place. */
    static void blur(int[] px, int w, int h, int radius, int passes) {
        if (radius < 1 || passes < 1) return;
        int[] in = new int[Math.max(w, h)];
        int[] out = new int[Math.max(w, h)];
        for (int p = 0; p < passes; p++) {
            for (int y = 0; y < h; y++) {
                int base = y * w;
                System.arraycopy(px, base, in, 0, w);
                line(in, out, w, radius);
                System.arraycopy(out, 0, px, base, w);
            }
            for (int x = 0; x < w; x++) {
                for (int y = 0; y < h; y++) in[y] = px[y * w + x];
                line(in, out, h, radius);
                for (int y = 0; y < h; y++) px[y * w + x] = out[y];
            }
        }
    }

    /** One running-sum box blur over a single row/column, edges clamped. */
    static void line(int[] in, int[] out, int n, int r) {
        int win = 2 * r + 1;
        int half = win / 2; // rounding, so repeated passes don't slowly darken the image
        int sa = 0, sr = 0, sg = 0, sb = 0;
        for (int i = -r; i <= r; i++) {
            int p = in[clamp(i, n)];
            sa += p >>> 24;
            sr += (p >> 16) & 255;
            sg += (p >> 8) & 255;
            sb += p & 255;
        }
        for (int i = 0; i < n; i++) {
            out[i] = (((sa + half) / win) << 24) | (((sr + half) / win) << 16)
                    | (((sg + half) / win) << 8) | ((sb + half) / win);
            int add = in[clamp(i + r + 1, n)];
            int rem = in[clamp(i - r, n)];
            sa += (add >>> 24) - (rem >>> 24);
            sr += ((add >> 16) & 255) - ((rem >> 16) & 255);
            sg += ((add >> 8) & 255) - ((rem >> 8) & 255);
            sb += (add & 255) - (rem & 255);
        }
    }

    private static int clamp(int i, int n) {
        return i < 0 ? 0 : (i >= n ? n - 1 : i);
    }
}
