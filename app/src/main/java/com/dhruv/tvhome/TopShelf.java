package com.dhruv.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Apple TV-style Top Shelf backed by Android TV's Watch Next provider.
 *
 * Grant once via ADB to activate live Continue Watching posters:
 *   adb shell pm grant com.dhruv.home android.permission.READ_TV_LISTINGS
 *   adb shell pm grant com.dhruv.home com.android.providers.tv.permission.READ_EPG_DATA
 *
 * Gracefully returns an empty list if ungranted (MainActivity falls back to Recent / Suggested).
 */
final class TopShelf {

    private static final Uri WATCH_NEXT_URI = Uri.parse("content://android.media.tv/watch_next_program");
    private static final HashMap<String, Bitmap> POSTER_CACHE = new HashMap<>();

    static final class Program {
        final String title;
        final String appName;
        final String intentUri;
        final String pkg;
        final float progress; // 0..1
        final Bitmap poster;
        final int accent;

        Program(String title, String appName, String intentUri, String pkg,
                float progress, Bitmap poster, int accent) {
            this.title = title;
            this.appName = appName;
            this.intentUri = intentUri;
            this.pkg = pkg;
            this.progress = progress;
            this.poster = poster;
            this.accent = accent;
        }
    }

    private TopShelf() {
    }

    static boolean hasPermission(Context c) {
        return c.checkSelfPermission("android.permission.READ_TV_LISTINGS") == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission("com.android.providers.tv.permission.READ_EPG_DATA") == PackageManager.PERMISSION_GRANTED;
    }

    /** Queries Android TV Watch Next and loads poster bitmaps. Background thread only. */
    static List<Program> loadWatchNext(Context c, int max) {
        ArrayList<Program> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT < 26) return out;
        Cursor cursor = null;
        try {
            cursor = c.getContentResolver().query(WATCH_NEXT_URI, null, null, null, null);
            if (cursor == null) return out;
            int idxTitle = cursor.getColumnIndex("title");
            int idxPoster = cursor.getColumnIndex("poster_art_uri");
            int idxIntent = cursor.getColumnIndex("intent_uri");
            int idxPos = cursor.getColumnIndex("last_playback_position_millis");
            int idxDur = cursor.getColumnIndex("duration_millis");
            int idxPkg = cursor.getColumnIndex("package_name");
            PackageManager pm = c.getPackageManager();

            while (cursor.moveToNext() && out.size() < max) {
                String title = idxTitle >= 0 ? cursor.getString(idxTitle) : null;
                String intentUri = idxIntent >= 0 ? cursor.getString(idxIntent) : null;
                if (title == null || title.trim().isEmpty() || intentUri == null) continue;
                String posterUri = idxPoster >= 0 ? cursor.getString(idxPoster) : null;
                String pkg = idxPkg >= 0 ? cursor.getString(idxPkg) : "";
                long pos = idxPos >= 0 ? cursor.getLong(idxPos) : 0L;
                long dur = idxDur >= 0 ? cursor.getLong(idxDur) : 0L;
                float prog = (dur > 0 && pos > 0) ? Ui.clamp01(pos / (float) dur) : 0f;

                String appName = "";
                if (pkg != null && !pkg.isEmpty()) {
                    try {
                        appName = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
                    } catch (Throwable ignored) {
                    }
                }
                Bitmap poster = loadPoster(c, posterUri);
                int accent = poster != null ? CardArt.averageColor(poster) : 0xFF4F6BFF;
                out.add(new Program(title.trim(), appName, intentUri, pkg, prog, poster, accent));
            }
        } catch (Throwable ignored) {
            // Permission not granted or provider unavailable on this box
        } finally {
            if (cursor != null) cursor.close();
        }
        return out;
    }

    static boolean launch(Context c, Program p) {
        try {
            Intent i = Intent.parseUri(p.intentUri, Intent.URI_INTENT_SCHEME);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            if (p.pkg != null && !p.pkg.isEmpty()) {
                Intent fallback = c.getPackageManager().getLeanbackLaunchIntentForPackage(p.pkg);
                if (fallback == null) fallback = c.getPackageManager().getLaunchIntentForPackage(p.pkg);
                if (fallback != null) {
                    try {
                        c.startActivity(fallback);
                        return true;
                    } catch (Throwable ignored) {
                    }
                }
            }
            return false;
        }
    }

    private static Bitmap loadPoster(Context c, String uriStr) {
        if (uriStr == null || uriStr.isEmpty()) return null;
        synchronized (POSTER_CACHE) {
            Bitmap cached = POSTER_CACHE.get(uriStr);
            if (cached != null) return cached;
        }
        InputStream is = null;
        HttpURLConnection conn = null;
        try {
            if (uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
                conn = (HttpURLConnection) new URL(uriStr).openConnection();
                conn.setConnectTimeout(3500);
                conn.setReadTimeout(3500);
                is = conn.getInputStream();
            } else {
                is = c.getContentResolver().openInputStream(Uri.parse(uriStr));
            }
            if (is == null) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap raw = BitmapFactory.decodeStream(is, null, o);
            if (raw == null) return null;
            int targetW = Ui.u(360);
            int targetH = Ui.u(202);
            Bitmap scaled = Bitmap.createScaledBitmap(raw, Math.max(1, targetW), Math.max(1, targetH), true);
            if (scaled != raw) raw.recycle();
            synchronized (POSTER_CACHE) {
                if (POSTER_CACHE.size() > 24) POSTER_CACHE.clear();
                POSTER_CACHE.put(uriStr, scaled);
            }
            return scaled;
        } catch (Throwable ignored) {
            return null;
        } finally {
            try {
                if (is != null) is.close();
            } catch (Throwable ignored) {
            }
            if (conn != null) conn.disconnect();
        }
    }

    static void clearCache() {
        synchronized (POSTER_CACHE) {
            POSTER_CACHE.clear();
        }
    }

    /** Focusable 16:9 Watch Next poster card with Liquid Glass focus rim & resume bar. */
    static final class ProgramTile extends FrameLayout {

        interface FocusCallback {
            void onProgramFocused(ProgramTile tile);
        }

        final Program program;
        private final FrameLayout card;
        private final View rim;
        private final Spring focus;
        private FocusCallback callback;

        ProgramTile(Context c, Program p) {
            super(c);
            this.program = p;
            setClipChildren(false);
            setClipToPadding(false);
            setFocusable(true);
            setClickable(true);

            final int w = Ui.u(300);
            final int h = Ui.u(168);
            final float r = Ui.uf(22f);

            card = new FrameLayout(c);
            card.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View v, Outline outline) {
                    outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
                }
            });
            card.setClipToOutline(true);
            addView(card, new LayoutParams(w, h));

            ImageView img = new ImageView(c);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (p.poster != null) {
                img.setImageBitmap(p.poster);
            } else {
                img.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{0xFF28345A, 0xFF14182C}));
            }
            card.addView(img, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            // Bottom readability gradient inside card
            View scrim = new View(c);
            scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, 0xCC060914}));
            card.addView(scrim, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(86), Gravity.BOTTOM));

            TextView title = new TextView(c);
            title.setText(p.title);
            title.setTypeface(Fonts.semibold());
            title.setTextColor(0xFFFFFFFF);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(23f));
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            tlp.leftMargin = Ui.u(16);
            tlp.rightMargin = Ui.u(16);
            tlp.bottomMargin = Ui.u(p.progress > 0.02f ? 22 : 12);
            card.addView(title, tlp);

            if (p.progress > 0.02f) {
                View track = new View(c);
                track.setBackground(Ui.round(0x44FFFFFF, Ui.uf(3f)));
                LayoutParams tr = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(5), Gravity.BOTTOM);
                tr.leftMargin = Ui.u(16);
                tr.rightMargin = Ui.u(16);
                tr.bottomMargin = Ui.u(10);
                card.addView(track, tr);

                View bar = new View(c);
                bar.setBackground(Ui.round(0xFFFFFFFF, Ui.uf(3f)));
                int bw = Math.max(Ui.u(14), Math.round((w - Ui.u(32)) * p.progress));
                LayoutParams br = new LayoutParams(bw, Ui.u(5), Gravity.BOTTOM | Gravity.LEFT);
                br.leftMargin = Ui.u(16);
                br.bottomMargin = Ui.u(10);
                card.addView(bar, br);
            }

            rim = new View(c);
            GradientDrawable rd = new GradientDrawable();
            rd.setColor(0x00000000);
            rd.setCornerRadius(r);
            rd.setStroke(Math.max(2, Ui.u(3f)), 0xDDFFFFFF);
            rim.setBackground(rd);
            rim.setAlpha(0f);
            card.addView(rim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            focus = new Spring(400f, 0.65f, 0.002f, new Spring.Listener() {
                @Override
                public void onSpring(float v) {
                    float s = 1f + 0.10f * v;
                    card.setScaleX(s);
                    card.setScaleY(s);
                    card.setTranslationY(-Ui.uf(6f) * v);
                    rim.setAlpha(Ui.clamp01(v));
                    setTranslationZ(v > 0.01f ? 3f : 0f);
                }
            });
        }

        void setFocusCallback(FocusCallback cb) {
            this.callback = cb;
        }

        @Override
        protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            if (focus == null) return;
            focus.animateTo(gained ? 1f : 0f);
            if (gained && callback != null) callback.onProgramFocused(this);
        }
    }
}
