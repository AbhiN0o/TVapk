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
import java.util.Comparator;

/**
 * Zero-lag 1280x720 Dark iOS Depth Wallpaper Engine:
 *   0 = Editorial UHD Depth (16 hand-curated centered-peak dark/moody UHD photographs + edge-guided sky cutout)
 *   1 = Dark Studio Depth   (8 minimalist dark architectural & alpine scenes engineered for centered tall clock)
 *   2 = Bing Daily UHD Archive
 *   3 = My Photos (local folder + automatic edge-guided sky cutout)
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
        final int tintRgb;

        Rendered(Bitmap wall, Bitmap blur, Bitmap fg, Bitmap clouds, int tintRgb) {
            this.wall = wall;
            this.blur = blur;
            this.fg = fg;
            this.clouds = clouds;
            this.tintRgb = tintRgb;
        }
    }

    private Wallpapers() {
    }

    static void finish(Bitmap bmp, int seed, boolean dither) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setDither(true);
        // Subtle dark-environment vignette keeping the sky clear for the centered stretched glass clock
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x38000000, 0x06000000, 0x00000000, 0x2A000000, 0x82000000},
                new float[]{0f, 0.15f, 0.44f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.78f,
                new int[]{0x00000000, 0x00000000, 0x46000000}, new float[]{0f, 0.64f, 1f},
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
            public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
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

        if (src == Prefs.SRC_DARK_STUDIO) {
            DarkStudioWalls.Bundle b = DarkStudioWalls.generate(prefs.darkStudioIndex(), w, h, depthMask);
            return new Rendered(b.bg, blur(b.bg), b.fg, null, b.tintRgb);
        }

        if (src == Prefs.SRC_CURATED_UHD) {
            Bitmap photo = OnlineWallpapers.loadCurated(c, prefs.curatedIndex(), w, h);
            if (photo != null) {
                Bitmap fg = depthMask ? OnlineWallpapers.extractDepthForeground(photo) : null;
                return new Rendered(photo, blur(photo), fg, null, OnlineWallpapers.lastTintRgb());
            }
        }

        if (src == Prefs.SRC_DAILY_BING) {
            Bitmap photo = OnlineWallpapers.loadDailyBing(c, prefs.dailyIndex(), w, h);
            if (photo != null) {
                Bitmap fg = depthMask ? OnlineWallpapers.extractDepthForeground(photo) : null;
                return new Rendered(photo, blur(photo), fg, null, OnlineWallpapers.lastTintRgb());
            }
        }

        if (src == Prefs.SRC_PHOTOS) {
            File[] files = photoFiles(c);
            if (files.length > 0) {
                int i = Math.floorMod(prefs.photoIndex(), files.length);
                Bitmap bg = fromPhoto(files[i], w, h);
                if (bg != null) {
                    Bitmap fg = depthMask ? OnlineWallpapers.extractDepthForeground(bg) : null;
                    return new Rendered(bg, blur(bg), fg, null, 0xFFE6EEFA);
                }
            }
        }

        // Seamless offline fallback -> Dark Studio Depth Collection (never blank, zero lag!)
        DarkStudioWalls.Bundle b = DarkStudioWalls.generate(prefs.darkStudioIndex(), w, h, depthMask);
        return new Rendered(b.bg, blur(b.bg), b.fg, null, b.tintRgb);
    }
}
