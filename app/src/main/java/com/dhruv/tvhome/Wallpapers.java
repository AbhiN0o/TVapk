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
 * Unified 1280x720 wallpaper engine supporting:
 *   0 = Daily UHD Photos (real curated landscape photography + automatic Sky Depth Mask)
 *   1 = Studio Depth Art (8 cinema-grade fBm fractal/aurora/cloud scenes)
 *   2 = Classic Themes   (smooth mesh-like dark gradients)
 *   3 = My Photos        (your own adb-pushed wallpapers + automatic Sky Depth Mask)
 */
final class Wallpapers {

    static final int WALL_W = 1280;
    static final int WALL_H = 720;
    static final int BLUR_W = 240;
    static final int BLUR_H = 135;

    static final class Rendered {
        final Bitmap wall;
        final Bitmap blur;
        final Bitmap fg;
        final Bitmap clouds;

        Rendered(Bitmap wall, Bitmap blur, Bitmap fg, Bitmap clouds) {
            this.wall = wall;
            this.blur = blur;
            this.fg = fg;
            this.clouds = clouds;
        }
    }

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
            new Theme("Midnight Velvet", 0xFF070B1E, 0xFF171E4A, 0xFF04050C,
                    new Blob(0.76f, 0.20f, 0.58f, 0x6250FF, 0.52f),
                    new Blob(0.20f, 0.62f, 0.62f, 0x1E88E5, 0.34f),
                    new Blob(0.58f, 0.96f, 0.52f, 0x8E5CF6, 0.30f)),
            new Theme("Emerald Mist", 0xFF031218, 0xFF0A3739, 0xFF02080C,
                    new Blob(0.26f, 0.22f, 0.60f, 0x00E5A0, 0.36f),
                    new Blob(0.80f, 0.34f, 0.56f, 0x00B8FF, 0.34f),
                    new Blob(0.52f, 0.95f, 0.52f, 0x9C5CFF, 0.26f)),
            new Theme("Crimson Ember", 0xFF180920, 0xFF561D46, 0xFF10060F,
                    new Blob(0.74f, 0.26f, 0.62f, 0xFF7B47, 0.48f),
                    new Blob(0.20f, 0.36f, 0.52f, 0xFF3E80, 0.38f),
                    new Blob(0.50f, 1.00f, 0.72f, 0xFFB347, 0.24f)),
            new Theme("Deep Pacific", 0xFF021422, 0xFF094266, 0xFF02070E,
                    new Blob(0.30f, 0.24f, 0.62f, 0x29B6F6, 0.38f),
                    new Blob(0.84f, 0.50f, 0.52f, 0x26C6DA, 0.30f),
                    new Blob(0.45f, 1.00f, 0.62f, 0x3949AB, 0.34f)),
            new Theme("Obsidian Gold", 0xFF0D0E12, 0xFF21242C, 0xFF060608,
                    new Blob(0.72f, 0.22f, 0.58f, 0xD4A853, 0.22f),
                    new Blob(0.22f, 0.70f, 0.52f, 0x8F9BB3, 0.16f)),
    };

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

    static void finish(Bitmap bmp, int seed, boolean dither) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setDither(true);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x38000000, 0x08000000, 0x00000000, 0x22000000, 0x6E000000},
                new float[]{0f, 0.20f, 0.45f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.76f,
                new int[]{0x00000000, 0x00000000, 0x44000000}, new float[]{0f, 0.62f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        if (dither) dither(bmp, seed);
    }

    static void dither(Bitmap bmp, int seed) {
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

    static Bitmap blur(Bitmap src) {
        Bitmap cur = src;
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

    static Rendered renderCurrent(Context c, Prefs prefs, double lat, double lon,
                                  int w, int h, int weatherCloudPct) {
        int src = prefs.wallSource();
        boolean depthMask = prefs.depthMask();

        if (src == Prefs.SRC_DAILY_UHD) {
            Bitmap photo = OnlineWallpapers.loadDaily(c, prefs.dailyIndex(), w, h);
            if (photo != null) {
                Bitmap fg = depthMask ? OnlineWallpapers.extractDepthForeground(photo) : null;
                Bitmap mist = depthMask ? DepthScenes.generatePhotoMist(w, h) : null;
                return new Rendered(photo, blur(photo), fg, mist);
            }
            // Offline fallback: seamlessly render Studio Depth Art
            DepthScenes.Bundle b = DepthScenes.generate(
                    prefs.depthScene(), w, h, Calendar.getInstance(), lat, lon, depthMask, weatherCloudPct);
            return new Rendered(b.bg, blur(b.bg), b.fg, b.clouds);
        }

        if (src == Prefs.SRC_DEPTH) {
            DepthScenes.Bundle b = DepthScenes.generate(
                    prefs.depthScene(), w, h, Calendar.getInstance(), lat, lon, depthMask, weatherCloudPct);
            return new Rendered(b.bg, blur(b.bg), b.fg, b.clouds);
        }

        if (src == Prefs.SRC_PHOTOS) {
            File[] files = photoFiles(c);
            if (files.length > 0) {
                int i = Math.floorMod(prefs.photoIndex(), files.length);
                Bitmap bg = fromPhoto(files[i], w, h);
                if (bg != null) {
                    Bitmap fg = depthMask ? OnlineWallpapers.extractDepthForeground(bg) : null;
                    Bitmap mist = depthMask ? DepthScenes.generatePhotoMist(w, h) : null;
                    return new Rendered(bg, blur(bg), fg, mist);
                }
            }
        }

        Bitmap bg = generate(prefs.theme(), w, h);
        Bitmap clouds = depthMask ? DepthScenes.generatePhotoMist(w, h) : null;
        return new Rendered(bg, blur(bg), null, clouds);
    }
}
