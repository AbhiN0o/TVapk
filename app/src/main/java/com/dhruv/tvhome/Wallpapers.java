package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;

import java.io.File;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Comparator;

/**
 * Built-in wallpapers, drawn in code (no image files, no network).
 *
 * Every wallpaper is baked ONCE at 960x540 with its darkening scrim and vignette
 * already painted in, so at runtime it is a single texture. The frosted-glass
 * blur is a ~240x135 copy blurred once on the CPU.
 */
final class Wallpapers {

    static final int WALL_W = 960;
    static final int WALL_H = 540;
    static final int BLUR_W = 240;
    static final int BLUR_H = 135;

    private Wallpapers() {
    }

    static final class Blob {
        final float x, y, r, a;
        final int rgb;

        Blob(float x, float y, float r, int rgb, float a) {
            this.x = x;
            this.y = y;
            this.r = r;
            this.rgb = rgb;
            this.a = a;
        }
    }

    static final class Theme {
        final String name;
        final int top, mid, bottom;
        final Blob[] blobs;

        Theme(String name, int top, int mid, int bottom, Blob... blobs) {
            this.name = name;
            this.top = top;
            this.mid = mid;
            this.bottom = bottom;
            this.blobs = blobs;
        }
    }

    static final Theme[] THEMES = {
            new Theme("Midnight", 0xFF0A0F24, 0xFF1B1F4B, 0xFF05060F,
                    new Blob(0.78f, 0.18f, 0.55f, 0x5B4BFF, 0.55f),
                    new Blob(0.18f, 0.62f, 0.60f, 0x1E88E5, 0.35f),
                    new Blob(0.60f, 0.98f, 0.50f, 0x7E57C2, 0.30f)),
            new Theme("Aurora", 0xFF04141A, 0xFF0B3B3A, 0xFF030A0D,
                    new Blob(0.25f, 0.20f, 0.60f, 0x00E5A0, 0.38f),
                    new Blob(0.80f, 0.35f, 0.55f, 0x00B8FF, 0.35f),
                    new Blob(0.55f, 0.95f, 0.50f, 0xB14DFF, 0.28f)),
            new Theme("Sunset", 0xFF1A0B24, 0xFF5A1F4A, 0xFF140812,
                    new Blob(0.75f, 0.25f, 0.60f, 0xFF7A45, 0.50f),
                    new Blob(0.20f, 0.35f, 0.50f, 0xFF3D81, 0.40f),
                    new Blob(0.50f, 1.00f, 0.70f, 0xFFB347, 0.25f)),
            new Theme("Ocean", 0xFF031826, 0xFF0A4A6E, 0xFF02080F,
                    new Blob(0.30f, 0.25f, 0.60f, 0x29B6F6, 0.38f),
                    new Blob(0.85f, 0.50f, 0.50f, 0x26C6DA, 0.30f),
                    new Blob(0.45f, 1.00f, 0.60f, 0x3949AB, 0.35f)),
            new Theme("Graphite", 0xFF121316, 0xFF2A2D35, 0xFF08080A,
                    new Blob(0.70f, 0.20f, 0.60f, 0xB0B8C8, 0.18f),
                    new Blob(0.20f, 0.70f, 0.50f, 0x8A7F72, 0.15f)),
    };

    static String nameOf(int index) {
        return THEMES[Math.floorMod(index, THEMES.length)].name;
    }

    /** Draws theme #index at w x h. Call on a background thread. */
    static Bitmap generate(int index, int w, int h) {
        Theme t = THEMES[Math.floorMod(index, THEMES.length)];
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setDither(true);

        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{t.top, t.mid, t.bottom}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        for (Blob b : t.blobs) {
            int center = (b.rgb & 0x00FFFFFF) | (((int) (b.a * 255f)) << 24);
            int edge = b.rgb & 0x00FFFFFF;
            p.setShader(new RadialGradient(b.x * w, b.y * h, b.r * w,
                    new int[]{center, edge}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }

        p.setShader(null);
        finish(bmp, 0x9E3779B1 ^ (index * 7919), true);
        return bmp;
    }

    /**
     * Shared finishing touches for every wallpaper source: darken the top (clock
     * legibility) and the bottom (dock area), soft vignette, optional dither noise.
     */
    static void finish(Bitmap bmp, int seed, boolean dither) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x66000000, 0x00000000, 0x00000000, 0x59000000},
                new float[]{0f, 0.42f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.72f,
                new int[]{0x00000000, 0x00000000, 0x4D000000}, new float[]{0f, 0.6f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        if (dither) dither(bmp, seed);
    }

    /** +/-2 levels of noise so dark gradients don't show visible banding steps. */
    private static void dither(Bitmap bmp, int seed) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        int s = seed | 1;
        for (int i = 0; i < px.length; i++) {
            s ^= s << 13;
            s ^= s >>> 17;
            s ^= s << 5;
            int n = ((s >>> 28) % 5) - 2;
            int p = px[i];
            int r = ((p >> 16) & 255) + n;
            int g = ((p >> 8) & 255) + n;
            int b = (p & 255) + n;
            r = r < 0 ? 0 : (r > 255 ? 255 : r);
            g = g < 0 ? 0 : (g > 255 ? 255 : g);
            b = b < 0 ? 0 : (b > 255 ? 255 : b);
            px[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h);
    }

    /** Tiny, strongly blurred copy used by the frosted panels. Background thread. */
    static Bitmap blur(Bitmap src) {
        Bitmap cur = src;
        // Halve repeatedly (cheap and avoids aliasing), then land exactly on BLUR_W x BLUR_H.
        while (cur.getWidth() / 2 >= BLUR_W && cur.getHeight() / 2 >= BLUR_H) {
            cur = Bitmap.createScaledBitmap(cur, cur.getWidth() / 2, cur.getHeight() / 2, true);
        }
        if (cur.getWidth() != BLUR_W || cur.getHeight() != BLUR_H) {
            cur = Bitmap.createScaledBitmap(cur, BLUR_W, BLUR_H, true);
        }
        int[] px = new int[BLUR_W * BLUR_H];
        cur.getPixels(px, 0, BLUR_W, 0, 0, BLUR_W, BLUR_H);
        BoxBlur.blur(px, BLUR_W, BLUR_H, 5, 3);
        Bitmap out = Bitmap.createBitmap(BLUR_W, BLUR_H, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, BLUR_W, 0, 0, BLUR_W, BLUR_H);
        return out;
    }

    // ------------------------------------------------------------------ photos

    /** Folder you can adb-push pictures into. No storage permission needed (app-specific folder). */
    static File photosDir(Context c) {
        File d = c.getExternalFilesDir("wallpapers");
        if (d != null && !d.exists()) {
            //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        }
        return d;
    }

    static File[] photoFiles(Context c) {
        File d = photosDir(c);
        if (d == null) return new File[0];
        File[] f = d.listFiles(new java.io.FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
                String n = name.toLowerCase();
                return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp");
            }
        });
        if (f == null) return new File[0];
        Arrays.sort(f, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        return f;
    }

    /** Decode a picture (down-sampled), centre-crop to w x h, add scrim + vignette. Null on failure. */
    static Bitmap fromPhoto(File file, int w, int h) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int sample = 1;
            while (o.outWidth / (sample * 2) >= w && o.outHeight / (sample * 2) >= h) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap src = BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            if (src == null) return null;
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            float sc = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
            int dw = Math.round(src.getWidth() * sc);
            int dh = Math.round(src.getHeight() * sc);
            int l = (w - dw) / 2;
            int t = (h - dh) / 2;
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(src, null, new Rect(l, t, l + dw, t + dh), p);
            src.recycle();
            finish(out, 0, false);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------------ the one entry point

    /**
     * Renders whatever the current settings ask for. Background thread only.
     * Falls back to a built-in theme if the photo folder is empty or a file is unreadable.
     */
    static Bitmap renderCurrent(Context c, Prefs prefs, double lat, double lon, int w, int h) {
        int src = prefs.wallSource();
        if (src == Prefs.SRC_DAYLIGHT) {
            return Daylight.generate(w, h, Calendar.getInstance(), lat, lon);
        }
        if (src == Prefs.SRC_PHOTOS) {
            File[] files = photoFiles(c);
            if (files.length > 0) {
                int i = Math.floorMod(prefs.photoIndex(), files.length);
                Bitmap b = fromPhoto(files[i], w, h);
                if (b != null) return b;
            }
        }
        return generate(prefs.theme(), w, h);
    }
}
