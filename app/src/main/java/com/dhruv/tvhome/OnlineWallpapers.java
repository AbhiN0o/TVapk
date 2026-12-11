package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;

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
 * Fetches breathtaking daily 1920x1080 UHD landscape photography (Bing Daily UHD archive),
 * caches images cleanly on disk for instant offline reuse, and extracts a feathered
 * sky-aware foreground depth mask so the giant translucent clock can tuck behind real
 * mountain peaks, skylines, and clouds!
 */
final class OnlineWallpapers {

    static final class Entry {
        final String id;
        final String title;
        final String url;

        Entry(String id, String title, String url) {
            this.id = id;
            this.title = title;
            this.url = url;
        }
    }

    private static List<Entry> catalog = new ArrayList<>();
    private static long catalogFetchedAt = 0L;
    private static String lastTitle = "Daily UHD Photo";

    private OnlineWallpapers() {
    }

    static String currentTitle() {
        return lastTitle;
    }

    static File cacheDir(Context c) {
        File d = c.getExternalFilesDir("wallpapers_daily");
        if (d != null && !d.exists()) {
            //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        }
        return d;
    }

    /** Ensures we have a fresh daily catalog of up to 14 real UHD photographs. Background thread. */
    private static void ensureCatalog() {
        long now = System.currentTimeMillis();
        if (!catalog.isEmpty() && (now - catalogFetchedAt) < 4 * 3600000L) return;

        LinkedHashMap<String, Entry> map = new LinkedHashMap<>();
        fetchBatch(0, 8, map);
        fetchBatch(7, 7, map);
        if (!map.isEmpty()) {
            catalog = new ArrayList<>(map.values());
            catalogFetchedAt = now;
        }
    }

    private static void fetchBatch(int idx, int n, Map<String, Entry> out) {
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
                String fullUrl;
                if (!urlBase.isEmpty()) {
                    fullUrl = "https://www.bing.com" + urlBase + "_1920x1080.jpg";
                } else if (!relUrl.isEmpty()) {
                    fullUrl = relUrl.startsWith("http") ? relUrl : ("https://www.bing.com" + relUrl);
                } else {
                    continue;
                }
                String key = !startDate.isEmpty() ? startDate : ("img_" + i + "_" + idx);
                if (!out.containsKey(key)) {
                    out.put(key, new Entry(key, title, fullUrl));
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** Loads daily UHD wallpaper #index (downloading and disk-caching if needed). Null if offline & uncached. */
    static Bitmap loadDaily(Context c, int index, int w, int h) {
        ensureCatalog();
        File dir = cacheDir(c);
        if (!catalog.isEmpty()) {
            Entry e = catalog.get(Math.floorMod(index, catalog.size()));
            lastTitle = e.title;
            File cached = dir != null ? new File(dir, "bing_" + e.id + ".jpg") : null;
            if (cached != null && cached.exists() && cached.length() > 15000) {
                Bitmap b = Wallpapers.fromPhoto(cached, w, h);
                if (b != null) return b;
            }
            if (cached != null && downloadTo(e.url, cached)) {
                pruneCache(dir, 16);
                Bitmap b = Wallpapers.fromPhoto(cached, w, h);
                if (b != null) return b;
            }
        }

        // Offline fallback: use any previously cached daily UHD photos on disk!
        if (dir != null) {
            File[] files = dir.listFiles();
            if (files != null && files.length > 0) {
                Arrays.sort(files, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        return b.getName().compareToIgnoreCase(a.getName());
                    }
                });
                File pick = files[Math.floorMod(index, files.length)];
                lastTitle = "Cached UHD Photo";
                return Wallpapers.fromPhoto(pick, w, h);
            }
        }
        return null;
    }

    private static boolean downloadTo(String urlStr, File dest) {
        HttpURLConnection conn = null;
        InputStream is = null;
        FileOutputStream fos = null;
        File tmp = new File(dest.getAbsolutePath() + ".tmp");
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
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
     * Automatic Sky-Aware Depth Mask Extractor for real photographs:
     * Identifies sky pixels from the top edge via fast BFS flood-fill, isolates crisp
     * foreground silhouettes (peaks, trees, skylines) rising into the clock band (y=18%..50%),
     * feathers the alpha edge smoothly, and skips cleanly if the photo has no clear sky horizon.
     */
    static Bitmap extractDepthForeground(Bitmap photo) {
        if (photo == null) return null;
        try {
            int mw = 320;
            int mh = 180;
            Bitmap small = Bitmap.createScaledBitmap(photo, mw, mh, true);
            int[] px = new int[mw * mh];
            small.getPixels(px, 0, mw, 0, 0, mw, mh);
            small.recycle();

            // Compute average sky RGB along the top 5% band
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

            // Top-down BFS flood-fill to mark contiguous sky pixels
            boolean[] isSky = new boolean[mw * mh];
            int[] queue = new int[mw * mh];
            int head = 0, tail = 0;
            for (int x = 0; x < mw; x++) {
                isSky[x] = true;
                queue[tail++] = x;
            }

            int maxY = (int) (mh * 0.54f);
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
                    if (dLocal < 28 && dGlobal < 125) {
                        isSky[nIdx] = true;
                        queue[tail++] = nIdx;
                    }
                }
            }

            // Sanity-check the clock occlusion band (y=22%..44%): only enable if clean foreground exists
            int bandStart = (int) (mh * 0.22f);
            int bandEnd = (int) (mh * 0.44f);
            int fgCount = 0;
            int bandTotal = (bandEnd - bandStart) * mw;
            for (int y = bandStart; y < bandEnd; y++) {
                int row = y * mw;
                for (int x = 0; x < mw; x++) {
                    if (!isSky[row + x]) fgCount++;
                }
            }
            float ratio = fgCount / (float) Math.max(1, bandTotal);
            if (ratio < 0.08f || ratio > 0.68f) {
                return null; // No clear sky-vs-subject horizon; skip cutout cleanly
            }

            // Build feathered alpha mask (fade out above y=18% and below y=52%)
            int[] maskPx = new int[mw * mh];
            for (int y = 0; y < mh; y++) {
                float topFade = Noise.smoothstep(mh * 0.16f, mh * 0.24f, y);
                float botFade = 1f - Noise.smoothstep(mh * 0.45f, mh * 0.56f, y);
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

            // Composite original photo pixels using feathered alpha mask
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
