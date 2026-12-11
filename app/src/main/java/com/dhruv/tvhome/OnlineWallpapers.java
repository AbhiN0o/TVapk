package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * High-res UHD photography loader with two galleries:
 *   1. CURATED DEPTH GALLERY (12 hand-picked dark/dramatic UHD scenic photos built with
 *      clean sky-vs-mountain/skyline horizons specifically for the stretched depth clock!)
 *   2. BING DAILY UHD ARCHIVE (fresh daily landscapes)
 *
 * Every loaded photo is disk-cached for instant offline reuse and automatically processed
 * through our feathered Sky-Aware Depth Mask Extractor!
 */
final class OnlineWallpapers {

    static final class Entry {
        final String id;
        final String title;
        final String url;
        final int accent1;
        final int accent2;

        Entry(String id, String title, String url, int accent1, int accent2) {
            this.id = id;
            this.title = title;
            this.url = url;
            this.accent1 = accent1;
            this.accent2 = accent2;
        }
    }

    /** 12 hand-picked, verified ultra-aesthetic UHD scenic depth photographs! */
    static final Entry[] CURATED = {
            new Entry("cur_01", "Starry Alpine Summit",
                    "https://images.unsplash.com/photo-1519681393784-d120267933ba?auto=format&fit=crop&w=1920&q=85",
                    0xFFD8EEFF, 0xFF6B9EFF),
            new Entry("cur_02", "Dolomites Milky Way",
                    "https://images.unsplash.com/photo-1475274047050-1d0c0975c63e?auto=format&fit=crop&w=1920&q=85",
                    0xFFD0E4FF, 0xFF8C7BFF),
            new Entry("cur_03", "Swiss Alps Above Clouds",
                    "https://images.unsplash.com/photo-1506905925346-21bda4d32df4?auto=format&fit=crop&w=1920&q=85",
                    0xFFEAF4FF, 0xFF7CB4FF),
            new Entry("cur_04", "Yosemite Granite Peaks",
                    "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=1920&q=85",
                    0xFFFFE4C4, 0xFF8BA8D6),
            new Entry("cur_05", "Cyberpunk Tokyo Rain",
                    "https://images.unsplash.com/photo-1503899036084-c55cdd92da26?auto=format&fit=crop&w=1920&q=85",
                    0xFF66F0FF, 0xFFFF52D9),
            new Entry("cur_06", "Alpenglow Mountain Mirror",
                    "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=1920&q=85",
                    0xFFFFDFC8, 0xFF82B8E8),
            new Entry("cur_07", "Milky Way Silhouette",
                    "https://images.unsplash.com/photo-1444703686981-a3abbc4d4fe3?auto=format&fit=crop&w=1920&q=85",
                    0xFFD8D0FF, 0xFF5C88FF),
            new Entry("cur_08", "Shibuya Golden Dusk",
                    "https://images.unsplash.com/photo-1492571350019-22de08371fd3?auto=format&fit=crop&w=1920&q=85",
                    0xFFFFCFA0, 0xFFFF7A6B),
            new Entry("cur_09", "Namib Golden Dunes",
                    "https://images.unsplash.com/photo-1682687220063-4742bd7fd538?auto=format&fit=crop&w=1920&q=85",
                    0xFFFFDFB0, 0xFFE68A4C),
            new Entry("cur_10", "Night Mountain Horizon",
                    "https://images.unsplash.com/photo-1502657877623-f66bf489d236?auto=format&fit=crop&w=1920&q=85",
                    0xFFC8E4FF, 0xFF6284D6),
            new Entry("cur_11", "Black Forest Morning Mist",
                    "https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=1920&q=85",
                    0xFFD4F5E0, 0xFF62B88C),
            new Entry("cur_12", "Dark Obsidian Abstract",
                    "https://images.unsplash.com/photo-1620207418302-439b387441b0?auto=format&fit=crop&w=1920&q=85",
                    0xFFD8E8FF, 0xFF8874FF)
    };

    private static List<Entry> bingCatalog = new ArrayList<>();
    private static long bingFetchedAt = 0L;
    private static String lastTitle = "Starry Alpine Summit";
    private static int lastAccent1 = 0xFFE8F4FF;
    private static int lastAccent2 = 0xFF9AC8FF;

    private OnlineWallpapers() {
    }

    static String currentTitle() { return lastTitle; }
    static int lastAccentPrimary() { return lastAccent1; }
    static int lastAccentSecondary() { return lastAccent2; }

    static File cacheDir(Context c) {
        File d = c.getExternalFilesDir("wallpapers_uhd");
        if (d != null && !d.exists()) {
            //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        }
        return d;
    }

    /** Loads curated UHD depth photo #index (disk-cached). Null only if offline & uncached. */
    static Bitmap loadCurated(Context c, int index, int w, int h) {
        Entry e = CURATED[Math.floorMod(index, CURATED.length)];
        lastTitle = e.title;
        lastAccent1 = e.accent1;
        lastAccent2 = e.accent2;
        File dir = cacheDir(c);
        File cached = dir != null ? new File(dir, e.id + ".jpg") : null;
        if (cached != null && cached.exists() && cached.length() > 15000) {
            Bitmap b = Wallpapers.fromPhoto(cached, w, h);
            if (b != null) return b;
        }
        if (cached != null && downloadTo(e.url, cached)) {
            pruneCache(dir, 28);
            Bitmap b = Wallpapers.fromPhoto(cached, w, h);
            if (b != null) return b;
        }
        return fallbackCached(dir, index, w, h);
    }

    /** Loads Bing Daily UHD wallpaper #index. */
    static Bitmap loadDailyBing(Context c, int index, int w, int h) {
        ensureBingCatalog();
        File dir = cacheDir(c);
        if (!bingCatalog.isEmpty()) {
            Entry e = bingCatalog.get(Math.floorMod(index, bingCatalog.size()));
            lastTitle = e.title;
            lastAccent1 = 0xFFEAF4FF;
            lastAccent2 = 0xFF9AC4FF;
            File cached = dir != null ? new File(dir, "bing_" + e.id + ".jpg") : null;
            if (cached != null && cached.exists() && cached.length() > 15000) {
                Bitmap b = Wallpapers.fromPhoto(cached, w, h);
                if (b != null) return b;
            }
            if (cached != null && downloadTo(e.url, cached)) {
                pruneCache(dir, 28);
                Bitmap b = Wallpapers.fromPhoto(cached, w, h);
                if (b != null) return b;
            }
        }
        return fallbackCached(dir, index, w, h);
    }

    private static Bitmap fallbackCached(File dir, int index, int w, int h) {
        if (dir == null) return null;
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) return null;
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return b.getName().compareToIgnoreCase(a.getName());
            }
        });
        return Wallpapers.fromPhoto(files[Math.floorMod(index, files.length)], w, h);
    }

    private static void ensureBingCatalog() {
        long now = System.currentTimeMillis();
        if (!bingCatalog.isEmpty() && (now - bingFetchedAt) < 4 * 3600000L) return;
        LinkedHashMap<String, Entry> map = new LinkedHashMap<>();
        fetchBingBatch(0, 8, map);
        fetchBingBatch(7, 7, map);
        if (!map.isEmpty()) {
            bingCatalog = new ArrayList<>(map.values());
            bingFetchedAt = now;
        }
    }

    private static void fetchBingBatch(int idx, int n, Map<String, Entry> out) {
        HttpURLConnection conn = null;
        try {
            String api = "https://www.bing.com/HPImageArchive.aspx?format=js&idx=" + idx + "&n=" + n + "&mkt=en-US";
            conn = (HttpURLConnection) new URL(api).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            if (conn.getResponseCode() != 200) return;

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONObject root = new JSONObject(sb.toString());
            JSONArray imgs = root.optJSONArray("images");
            if (imgs == null) return;

            for (int i = 0; i < imgs.length(); i++) {
                JSONObject o = imgs.optJSONObject(i);
                if (o == null) continue;
                String startDate = o.optString("startdate", "");
                String urlBase = o.optString("urlbase", "");
                String relUrl = o.optString("url", "");
                String title = o.optString("title", "");
                if (title.isEmpty()) {
                    String cp = o.optString("copyright", "Daily Landscape");
                    int paren = cp.indexOf('(');
                    title = paren > 0 ? cp.substring(0, paren).trim() : cp;
                }
                String fullUrl = !urlBase.isEmpty()
                        ? ("https://www.bing.com" + urlBase + "_1920x1080.jpg")
                        : (relUrl.startsWith("http") ? relUrl : ("https://www.bing.com" + relUrl));
                if (fullUrl.isEmpty()) continue;
                String key = !startDate.isEmpty() ? startDate : ("img_" + i + "_" + idx);
                if (!out.containsKey(key)) {
                    out.put(key, new Entry(key, title, fullUrl, 0xFFEAF4FF, 0xFF9AC4FF));
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean downloadTo(String urlStr, File dest) {
        HttpURLConnection conn = null;
        InputStream is = null;
        FileOutputStream fos = null;
        File tmp = new File(dest.getAbsolutePath() + ".tmp");
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(6500);
            conn.setReadTimeout(9000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            if (conn.getResponseCode() != 200) return false;
            is = conn.getInputStream();
            fos = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            int r;
            long total = 0;
            while ((r = is.read(buf)) > 0) {
                fos.write(buf, 0, r);
                total += r;
            }
            fos.flush();
            fos.close();
            fos = null;
            if (total > 15000) {
                if (dest.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    dest.delete();
                }
                return tmp.renameTo(dest);
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        } finally {
            try { if (is != null) is.close(); } catch (Throwable ignored) {}
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            if (tmp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
            if (conn != null) conn.disconnect();
        }
    }

    private static void pruneCache(File dir, int maxKeep) {
        if (dir == null) return;
        File[] files = dir.listFiles();
        if (files == null || files.length <= maxKeep) return;
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        for (int i = maxKeep; i < files.length; i++) {
            //noinspection ResultOfMethodCallIgnored
            files[i].delete();
        }
    }

    /** Sky-Aware Depth Mask Extractor: cuts clean foreground peaks/skylines to overlap the stretched clock! */
    static Bitmap extractDepthForeground(Bitmap photo) {
        if (photo == null) return null;
        try {
            int mw = 320;
            int mh = 180;
            Bitmap small = Bitmap.createScaledBitmap(photo, mw, mh, true);
            int[] px = new int[mw * mh];
            small.getPixels(px, 0, mw, 0, 0, mw, mh);
            small.recycle();

            long sr = 0, sg = 0, sb = 0;
            int topRows = Math.max(3, mh / 20);
            int cnt = mw * topRows;
            for (int i = 0; i < cnt; i++) {
                int c = px[i];
                sr += (c >> 16) & 255;
                sg += (c >> 8) & 255;
                sb += c & 255;
            }
            int skyR = (int) (sr / cnt);
            int skyG = (int) (sg / cnt);
            int skyB = (int) (sb / cnt);

            boolean[] isSky = new boolean[mw * mh];
            int[] queue = new int[mw * mh];
            int head = 0, tail = 0;
            for (int x = 0; x < mw; x++) {
                isSky[x] = true;
                queue[tail++] = x;
            }

            int maxY = (int) (mh * 0.58f);
            while (head < tail) {
                int idx = queue[head++];
                int x = idx % mw;
                int y = idx / mw;
                int cur = px[idx];
                int cr = (cur >> 16) & 255;
                int cg = (cur >> 8) & 255;
                int cb = cur & 255;

                int[] nx = {x - 1, x + 1, x, x};
                int[] ny = {y, y, y + 1, y - 1};
                for (int k = 0; k < 4; k++) {
                    int xx = nx[k];
                    int yy = ny[k];
                    if (xx < 0 || xx >= mw || yy < 0 || yy >= maxY) continue;
                    int nIdx = yy * mw + xx;
                    if (isSky[nIdx]) continue;
                    int nc = px[nIdx];
                    int nr = (nc >> 16) & 255;
                    int ng = (nc >> 8) & 255;
                    int nb = nc & 255;

                    int dLocal = Math.abs(nr - cr) + Math.abs(ng - cg) + Math.abs(nb - cb);
                    int dGlobal = Math.abs(nr - skyR) + Math.abs(ng - skyG) + Math.abs(nb - skyB);
                    if (dLocal < 30 && dGlobal < 130) {
                        isSky[nIdx] = true;
                        queue[tail++] = nIdx;
                    }
                }
            }

            // Verify there is a meaningful foreground silhouette inside the stretched clock zone (y=24%..52%)
            int bandStart = (int) (mh * 0.24f);
            int bandEnd = (int) (mh * 0.52f);
            int fgCount = 0;
            int bandTotal = (bandEnd - bandStart) * mw;
            for (int y = bandStart; y < bandEnd; y++) {
                int row = y * mw;
                for (int x = 0; x < mw; x++) {
                    if (!isSky[row + x]) fgCount++;
                }
            }
            float ratio = fgCount / (float) Math.max(1, bandTotal);
            if (ratio < 0.06f || ratio > 0.72f) return null;

            int[] maskPx = new int[mw * mh];
            for (int y = 0; y < mh; y++) {
                float topFade = Noise.smoothstep(mh * 0.16f, mh * 0.24f, y);
                float botFade = 1f - Noise.smoothstep(mh * 0.52f, mh * 0.62f, y);
                float env = topFade * botFade;
                if (env <= 0.005f) continue;
                int row = y * mw;
                for (int x = 0; x < mw; x++) {
                    if (!isSky[row + x]) {
                        int a = (int) (env * 255f);
                        maskPx[row + x] = (a << 24) | 0x00FFFFFF;
                    }
                }
            }
            BoxBlur.blur(maskPx, mw, mh, 2, 2);

            int pw = photo.getWidth();
            int ph = photo.getHeight();
            Bitmap alphaBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888);
            alphaBmp.setPixels(maskPx, 0, mw, 0, 0, mw, mh);
            Bitmap scaledAlpha = Bitmap.createScaledBitmap(alphaBmp, pw, ph, true);
            alphaBmp.recycle();

            int[] outPx = new int[pw * ph];
            int[] aPx = new int[pw * ph];
            photo.getPixels(outPx, 0, pw, 0, 0, pw, ph);
            scaledAlpha.getPixels(aPx, 0, pw, 0, 0, pw, ph);
            scaledAlpha.recycle();

            for (int i = 0; i < outPx.length; i++) {
                int a = (aPx[i] >>> 24);
                outPx[i] = (a << 24) | (outPx[i] & 0x00FFFFFF);
            }
            Bitmap fg = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            fg.setPixels(outPx, 0, pw, 0, 0, pw, ph);
            return fg;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
