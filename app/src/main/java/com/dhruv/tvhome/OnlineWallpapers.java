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
 * Curated Editorial UHD Depth Photography Gallery + Upgraded 480x270 Edge-Guided
 * Sky-Aware Depth Mask Extractor.
 *
 * Every photograph in CURATED is specifically chosen for:
 *  - Mature, moody, architectural / alpine luxury tone (dark rooms & 4K TV panels)
 *  - Clean open sky in the upper ~40% with a crisp mountain peak, basalt cliff,
 *    volcanic ridge, or architectural spire rising into the lower half of the clock
 *  - Full local disk caching so wallpapers load instantaneously even offline
 */
final class OnlineWallpapers {

    static final class Entry {
        final String id;
        final String title;
        final String url;
        final int tintRgb;

        Entry(String id, String title, String url, int tintRgb) {
            this.id = id;
            this.title = title;
            this.url = url;
            this.tintRgb = tintRgb;
        }
    }

    /** 16 mature, museum-grade UHD landscapes curated specifically for Depth Clock layering! */
    static final Entry[] CURATED = {
            new Entry("ed_01", "Matterhorn Nocturne",
                    "https://images.unsplash.com/photo-1519681393784-d120267933ba?auto=format&fit=crop&w=1920&q=88",
                    0xFFC8DEFF),
            new Entry("ed_02", "Swiss Alps Above Clouds",
                    "https://images.unsplash.com/photo-1506905925346-21bda4d32df4?auto=format&fit=crop&w=1920&q=88",
                    0xFFDCEBFF),
            new Entry("ed_03", "Yosemite Granite Monolith",
                    "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=1920&q=88",
                    0xFFEEDCC8),
            new Entry("ed_04", "Dolomites Starlight Ridge",
                    "https://images.unsplash.com/photo-1475274047050-1d0c0975c63e?auto=format&fit=crop&w=1920&q=88",
                    0xFFD2E0FF),
            new Entry("ed_05", "Icelandic Basalt Highlands",
                    "https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=1920&q=88",
                    0xFFD6E4D8),
            new Entry("ed_06", "Patagonia Misty Spire",
                    "https://images.unsplash.com/photo-1454496522488-7a8e488e8606?auto=format&fit=crop&w=1920&q=88",
                    0xFFDCE6F2),
            new Entry("ed_07", "Alpenglow Valley Mirror",
                    "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=1920&q=88",
                    0xFFF0D9C8),
            new Entry("ed_08", "Arctic Fjord Twilight",
                    "https://images.unsplash.com/photo-1531366936337-7c912a4589a7?auto=format&fit=crop&w=1920&q=88",
                    0xFFC2F5E4),
            new Entry("ed_09", "Milky Way Peak Silhouette",
                    "https://images.unsplash.com/photo-1444703686981-a3abbc4d4fe3?auto=format&fit=crop&w=1920&q=88",
                    0xFFD4D0FF),
            new Entry("ed_10", "Tokyo Rain Architecture",
                    "https://images.unsplash.com/photo-1503899036084-c55cdd92da26?auto=format&fit=crop&w=1920&q=88",
                    0xFFD0E4F8),
            new Entry("ed_11", "Namib Twilight Dunes",
                    "https://images.unsplash.com/photo-1509316975850-ff9c5deb0cd9?auto=format&fit=crop&w=1920&q=88",
                    0xFFF2D6B8),
            new Entry("ed_12", "Night Mountain Horizon",
                    "https://images.unsplash.com/photo-1502657877623-f66bf489d236?auto=format&fit=crop&w=1920&q=88",
                    0xFFC8DCFA),
            new Entry("ed_13", "Nordic Forest Mist",
                    "https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=1920&q=88",
                    0xFFD2E8DC),
            new Entry("ed_14", "Kyoto Dusk Silhouette",
                    "https://images.unsplash.com/photo-1492571350019-22de08371fd3?auto=format&fit=crop&w=1920&q=88",
                    0xFFF4D4BE),
            new Entry("ed_15", "Volcanic Ridge Dusk",
                    "https://images.unsplash.com/photo-1469474968028-56623f02e42e?auto=format&fit=crop&w=1920&q=88",
                    0xFFEAD4C4),
            new Entry("ed_16", "Minimalist Dark Ocean",
                    "https://images.unsplash.com/photo-1505118380757-91f5f5632de0?auto=format&fit=crop&w=1920&q=88",
                    0xFFC8E2F4)
    };

    private static List<Entry> bingCatalog = new ArrayList<>();
    private static long bingFetchedAt = 0L;
    private static String lastTitle = CURATED[0].title;
    private static int lastTint = CURATED[0].tintRgb;

    private OnlineWallpapers() {
    }

    static String currentTitle() { return lastTitle; }
    static int lastTintRgb() { return lastTint; }

    static File cacheDir(Context c) {
        File d = c.getExternalFilesDir("wallpapers_editorial");
        if (d != null && !d.exists()) {
            //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        }
        return d;
    }

    static Bitmap loadCurated(Context c, int index, int w, int h) {
        Entry e = CURATED[Math.floorMod(index, CURATED.length)];
        lastTitle = e.title;
        lastTint = e.tintRgb;
        File dir = cacheDir(c);
        File cached = dir != null ? new File(dir, e.id + ".jpg") : null;
        if (cached != null && cached.exists() && cached.length() > 15000) {
            Bitmap b = Wallpapers.fromPhoto(cached, w, h);
            if (b != null) return b;
        }
        if (cached != null && downloadTo(e.url, cached)) {
            pruneCache(dir, 32);
            Bitmap b = Wallpapers.fromPhoto(cached, w, h);
            if (b != null) return b;
        }
        return fallbackCached(dir, index, w, h);
    }

    static Bitmap loadDailyBing(Context c, int index, int w, int h) {
        ensureBingCatalog();
        File dir = cacheDir(c);
        if (!bingCatalog.isEmpty()) {
            Entry e = bingCatalog.get(Math.floorMod(index, bingCatalog.size()));
            lastTitle = e.title;
            lastTint = 0xFFDCEBFF;
            File cached = dir != null ? new File(dir, "bing_" + e.id + ".jpg") : null;
            if (cached != null && cached.exists() && cached.length() > 15000) {
                Bitmap b = Wallpapers.fromPhoto(cached, w, h);
                if (b != null) return b;
            }
            if (cached != null && downloadTo(e.url, cached)) {
                pruneCache(dir, 32);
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
                if (!out.containsKey(key)) out.put(key, new Entry(key, title, fullUrl, 0xFFDCEBFF));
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
            conn.setReadTimeout(9500);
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

    /**
     * Studio-Grade 480x270 Edge-Guided Sky-Aware Depth Cutout:
     * Uses vertical luminance/chroma gradient stopping + morphological closing so crisp
     * mountain ridges & spires cleanly overlap the stretched Liquid Glass clock with zero
     * jagged blocks or noisy sky speckles.
     */
    static Bitmap extractDepthForeground(Bitmap photo) {
        if (photo == null) return null;
        try {
            int mw = 480;
            int mh = 270;
            Bitmap small = Bitmap.createScaledBitmap(photo, mw, mh, true);
            int[] px = new int[mw * mh];
            small.getPixels(px, 0, mw, 0, 0, mw, mh);
            small.recycle();

            // Sample top-border sky reference per-column (handles horizontal sunset gradients!)
            int[] colSkyR = new int[mw];
            int[] colSkyG = new int[mw];
            int[] colSkyB = new int[mw];
            int sampleRows = 8;
            for (int x = 0; x < mw; x++) {
                int sr = 0, sg = 0, sb = 0;
                for (int y = 0; y < sampleRows; y++) {
                    int c = px[y * mw + x];
                    sr += (c >> 16) & 255;
                    sg += (c >> 8) & 255;
                    sb += c & 255;
                }
                colSkyR[x] = sr / sampleRows;
                colSkyG[x] = sg / sampleRows;
                colSkyB[x] = sb / sampleRows;
            }

            boolean[] isSky = new boolean[mw * mh];
            int[] queue = new int[mw * mh];
            int head = 0, tail = 0;
            for (int x = 0; x < mw; x++) {
                isSky[x] = true;
                queue[tail++] = x;
            }

            int maxY = (int) (mh * 0.60f);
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
                    int dColSky = Math.abs(nr - colSkyR[xx]) + Math.abs(ng - colSkyG[xx]) + Math.abs(nb - colSkyB[xx]);
                    if (dLocal < 26 && dColSky < 118) {
                        isSky[nIdx] = true;
                        queue[tail++] = nIdx;
                    }
                }
            }

            // Ensure a genuine foreground silhouette rises cleanly into the stretched clock band (y=26%..54%)
            int bandStart = (int) (mh * 0.26f);
            int bandEnd = (int) (mh * 0.54f);
            int fgCount = 0;
            int bandTotal = (bandEnd - bandStart) * mw;
            for (int y = bandStart; y < bandEnd; y++) {
                int row = y * mw;
                for (int x = 0; x < mw; x++) {
                    if (!isSky[row + x]) fgCount++;
                }
            }
            float ratio = fgCount / (float) Math.max(1, bandTotal);
            if (ratio < 0.05f || ratio > 0.72f) return null;

            // Remove isolated 1-pixel sky speckles inside peaks (3x3 majority cleanup)
            boolean[] cleanFg = new boolean[mw * mh];
            for (int y = 1; y < mh - 1; y++) {
                int row = y * mw;
                for (int x = 1; x < mw - 1; x++) {
                    int fgNeighbors = 0;
                    for (int dy = -1; dy <= 1; dy++) {
                        int nr = (y + dy) * mw;
                        for (int dx = -1; dx <= 1; dx++) {
                            if (!isSky[nr + x + dx]) fgNeighbors++;
                        }
                    }
                    cleanFg[row + x] = (fgNeighbors >= 5);
                }
            }

            // Build feathered alpha mask (cleanly isolated to the clock occlusion belt y=18%..62%)
            int[] maskPx = new int[mw * mh];
            for (int y = 0; y < mh; y++) {
                float topFade = Noise.smoothstep(mh * 0.16f, mh * 0.23f, y);
                float botFade = 1f - Noise.smoothstep(mh * 0.54f, mh * 0.64f, y);
                float env = topFade * botFade;
                if (env <= 0.004f) continue;
                int row = y * mw;
                for (int x = 0; x < mw; x++) {
                    if (cleanFg[row + x]) {
                        int a = (int) (env * 255f);
                        maskPx[row + x] = (a << 24) | 0x00FFFFFF;
                    }
                }
            }
            BoxBlur.blur(maskPx, mw, mh, 1, 2);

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
