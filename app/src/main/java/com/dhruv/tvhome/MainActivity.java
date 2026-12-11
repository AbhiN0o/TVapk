package com.dhruv.tvhome;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Dhruv Home - Milestone 4:
 *  - Fixed the 35% horizontal line seam (GlowView square seamless radial gradient)
 *  - Daily 1920x1080 UHD Photography + automatic Sky-Aware Depth Mask
 *  - 8 Cinema-Grade fBm Fractal & Volumetric Cloud Studio Depth Art scenes
 *  - 3D Openworked Flying Tourbillon Mechanical Watch Screensaver (3 finishes)
 *  - tvOS 26 Liquid Glass UI, Control Center, Top Shelf Watch Next, Now Playing & Live Weather
 */
public class MainActivity extends Activity implements Overlay.Host {

    private static final int[] SLEEP_MINUTES = {0, 15, 30, 45, 60, 90};
    private static final int[] DIMMER_ALPHA = {0x00000000, 0x42000000, 0x76000000, 0xA8000000};
    private static final String[] DIMMER_LABELS = {"Off", "25%", "45%", "65%"};
    private static final String[] SOURCE_NAMES = {"Daily UHD Photos", "Studio Depth Art", "Velvet Themes", "My Photos"};
    private static boolean bootAutoLaunchChecked;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(
            0, 1, 15, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    private Prefs prefs;
    private Backdrop backdrop;
    private FrameLayout root;
    private WallpaperLayer wallLayer;
    private DepthClockView depthClock;
    private DepthForegroundView depthFg;
    private GlowView glow;
    private FrameLayout content;
    private GlassPanel dockGlass;
    private Dock dock;

    private LinearLayout shelf;
    private TextView shelfTitle;
    private Dock shelfDock;
    private HorizontalScrollView watchScroll;
    private LinearLayout watchRow;

    private TextView hint;
    private Pill pillNowPlaying;
    private Pill pillWatch;
    private Pill pillControl;
    private Pill pillSettings;
    private View dimmerVeil;
    private VolumeOverlay volumeOverlay;

    private final ArrayList<AppTile> dockTiles = new ArrayList<>();
    private final ArrayList<AppTile> shelfTiles = new ArrayList<>();
    private final HashMap<String, CardArt> artCache = new HashMap<>();
    private String lastFocusedPkg;

    private static final class Entry {
        final Overlay overlay;
        final View returnFocus;

        Entry(Overlay overlay, View returnFocus) {
            this.overlay = overlay;
            this.returnFocus = returnFocus;
        }
    }

    private final ArrayList<Entry> stack = new ArrayList<>();
    private AllAppsScreen allApps;
    private List<CardArt> allArts;
    private SaverScene saver;
    private AppTile reorderTile;

    private int fxTier;
    private boolean started;
    private boolean destroyed;
    private boolean heavyReleased;
    private boolean appsDirty = true;
    private boolean appsLoading;
    private boolean reloadAfter;
    private boolean initialFocusDone;
    private boolean receiversOn;
    private int wallGen;
    private long lastBumpAt;
    private int weatherCloudPct = -1;

    private int sleepOptionIdx = 0;
    private long sleepEndAtMs = 0L;

    // ================================================================== lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        prefs = new Prefs(this);
        fxTier = prefs.effectsTier();
        backdrop = new Backdrop();
        buildUi();
        getWindow().setBackgroundDrawable(null);
        Wallpapers.photosDir(this);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        registerSafe(packageReceiver, f);

        maybeAutoLaunchBootApp();
    }

    private void registerSafe(BroadcastReceiver receiver, IntentFilter filter) {
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    private void maybeAutoLaunchBootApp() {
        if (bootAutoLaunchChecked) return;
        bootAutoLaunchChecked = true;
        if (SystemClock.elapsedRealtime() > 90000L) return;
        final String pkg = prefs.bootApp();
        if (pkg == null || pkg.isEmpty()) return;
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (destroyed || !started) return;
                Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
                if (i == null) i = getPackageManager().getLaunchIntentForPackage(pkg);
                if (i != null) {
                    try {
                        startActivity(i);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, 1400L);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        registerReceivers();
        NowPlayingService.setListener(nowPlayingListener);
        updateGreetingAndClock();
        refreshNowPlaying();
        applyDimmer();
        applyDepthVisualSettings();

        if (heavyReleased) {
            heavyReleased = false;
            appsDirty = true;
        }
        glow.setOn(prefs.glow() && fxTier != Prefs.FX_LITE);
        depthFg.setRunning(true);

        if (!backdrop.hasWallpaper()) {
            loadWallpaper(false);
        } else if (prefs.wallSource() == Prefs.SRC_DEPTH && prefs.depthScene() == 0) {
            loadWallpaper(true);
        }
        refreshWeather(false);

        if (appsDirty || dockTiles.isEmpty()) loadApps();
        else refreshTopShelf();

        scheduleRotation();
        scheduleIdle();
        updateSleepUi();
    }

    @Override
    protected void onStop() {
        super.onStop();
        started = false;
        depthFg.setRunning(false);
        NowPlayingService.setListener(null);
        unregisterReceivers();
        main.removeCallbacks(rotateRunnable);
        main.removeCallbacks(idleRunnable);
        if (saver != null) hideSaver();
        if (reorderTile != null) endReorder();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        main.removeCallbacksAndMessages(null);
        try {
            unregisterReceiver(packageReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        unregisterReceivers();
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        closeOverlaysNow();
        if (saver != null) hideSaver();
        if (reorderTile != null) endReorder();
        if (!dockTiles.isEmpty()) {
            dock.scrollToStart();
            dockTiles.get(0).requestFocus();
        }
        scheduleIdle();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (!started && level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) releaseHeavy();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (!started) releaseHeavy();
    }

    private void releaseHeavy() {
        if (heavyReleased) return;
        heavyReleased = true;
        wallGen++;
        closeOverlaysNow();
        backdrop.clear();
        dockGlass.releaseShaders();
        dock.clearTiles();
        shelfDock.clearTiles();
        watchRow.removeAllViews();
        dockTiles.clear();
        shelfTiles.clear();
        artCache.clear();
        AppTile.releaseShared();
        GlowView.releaseShared();
        TopShelf.clearCache();
        appsDirty = true;
    }

    @Override
    public void onBackPressed() {
        if (saver != null) {
            hideSaver();
        } else if (reorderTile != null) {
            endReorder();
        } else if (!stack.isEmpty()) {
            stack.get(stack.size() - 1).overlay.handleBack();
        } else if (getCurrentFocus() instanceof Pill) {
            focusDock();
        }
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        scheduleIdle();
    }

    // ================================================================== keys

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;

        if (saver != null) {
            if (down) hideSaver();
            return true;
        }
        if (reorderTile != null && isNavKey(code)) {
            return handleReorderKey(e);
        }

        if (prefs.volumeOverlay()
                && (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN
                || code == KeyEvent.KEYCODE_VOLUME_MUTE)) {
            if (down) handleVolumeKey(code);
            return true;
        }

        // Menu / Info opens Control Center; Channel Up/Down cycles wallpapers effortlessly!
        if (down && e.getRepeatCount() == 0 && stack.isEmpty()) {
            if (code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_INFO) {
                openControlCenter();
                return true;
            }
            if (code == KeyEvent.KEYCODE_CHANNEL_UP || code == KeyEvent.KEYCODE_MEDIA_NEXT) {
                stepWallpaper(1);
                return true;
            }
            if (code == KeyEvent.KEYCODE_CHANNEL_DOWN || code == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
                stepWallpaper(-1);
                return true;
            }
        }

        int dx = 0;
        int dy = 0;
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) dx = -1;
        else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) dx = 1;
        else if (code == KeyEvent.KEYCODE_DPAD_UP) dy = -1;
        else if (code == KeyEvent.KEYCODE_DPAD_DOWN) dy = 1;

        boolean dpad = down && (dx != 0 || dy != 0);
        if (dpad) {
            AppTile.dirX = dx;
            AppTile.dirY = dy;
        }
        View before = getCurrentFocus();
        boolean handled = super.dispatchKeyEvent(e);
        if (dpad) {
            View after = getCurrentFocus();
            if (after != before && after != null) {
                if (prefs.sounds()) root.playSoundEffect(soundFor(dx, dy));
            } else if (before instanceof AppTile && stack.isEmpty()) {
                AppTile t = (AppTile) before;
                if (dy == 1 && t.kind == AppTile.KIND_DOCK) {
                    openAllApps();
                } else {
                    long now = System.currentTimeMillis();
                    if (now - lastBumpAt > 350) {
                        lastBumpAt = now;
                        t.bump(dx, dy);
                    }
                }
            }
        }
        return handled;
    }

    private void handleVolumeKey(int keyCode) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        int dir = keyCode == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE
                : (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_TOGGLE_MUTE);
        try {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0);
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            boolean muted = am.isStreamMute(AudioManager.STREAM_MUSIC);
            volumeOverlay.showVolume(cur, max, muted);
        } catch (Throwable ignored) {
        }
    }

    private static boolean isNavKey(int code) {
        return code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                || code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_BACK;
    }

    private static int soundFor(int dx, int dy) {
        if (dx < 0) return SoundEffectConstants.NAVIGATION_LEFT;
        if (dx > 0) return SoundEffectConstants.NAVIGATION_RIGHT;
        if (dy < 0) return SoundEffectConstants.NAVIGATION_UP;
        return SoundEffectConstants.NAVIGATION_DOWN;
    }

    // ================================================================== UI

    private void buildUi() {
        root = new FrameLayout(this);
        root.setClipChildren(false);

        wallLayer = new WallpaperLayer(this, backdrop);
        root.addView(wallLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        depthClock = new DepthClockView(this);
        root.addView(depthClock, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        depthFg = new DepthForegroundView(this, backdrop);
        root.addView(depthFg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        glow = new GlowView(this);
        root.addView(glow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content = new FrameLayout(this);
        content.setClipChildren(false);
        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- top bar quick pills ----
        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pillNowPlaying = new Pill(this, "");
        pillNowPlaying.setMaxWidth(Ui.u(390));
        pillNowPlaying.setVisibility(View.GONE);
        pillWatch = new Pill(this, "3D Watch");
        pillControl = new Pill(this, "Control");
        pillSettings = new Pill(this, "Settings");

        Pill[] all = {pillNowPlaying, pillWatch, pillControl, pillSettings};
        for (int i = 0; i < all.length; i++) {
            all[i].setId(View.generateViewId());
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = Ui.u(14);
            pills.addView(all[i], plp);
            all[i].setOnKeyListener(new View.OnKeyListener() {
                @Override
                public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        if (event.getAction() == KeyEvent.ACTION_DOWN) focusShelfOrDock();
                        return true;
                    }
                    return false;
                }
            });
        }
        pillNowPlaying.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                NowPlayingService.togglePlayPause(MainActivity.this);
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        refreshNowPlaying();
                    }
                }, 350L);
            }
        });
        pillWatch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWatchSaverNow();
            }
        });
        pillControl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openControlCenter();
            }
        });
        pillSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openLauncherSettings();
            }
        });
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.RIGHT);
        plp.topMargin = Ui.u(48);
        plp.rightMargin = Ui.u(74);
        content.addView(pills, plp);

        // ---- Top Shelf: Watch Next posters OR Recent / Suggested ----
        shelf = new LinearLayout(this);
        shelf.setOrientation(LinearLayout.VERTICAL);
        shelf.setClipChildren(false);
        shelfTitle = new TextView(this);
        style(shelfTitle, 26f, 0xD4FFFFFF);
        LinearLayout.LayoutParams stl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stl.leftMargin = Ui.u(104);
        stl.bottomMargin = Ui.u(6);
        shelf.addView(shelfTitle, stl);

        shelfDock = new Dock(this, 240, 30, 48, 48, 22, 60);
        LinearLayout.LayoutParams sdl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(220));
        sdl.leftMargin = Ui.u(56);
        sdl.rightMargin = Ui.u(56);
        shelf.addView(shelfDock, sdl);

        watchScroll = new HorizontalScrollView(this);
        watchScroll.setHorizontalScrollBarEnabled(false);
        watchScroll.setClipChildren(false);
        watchScroll.setClipToPadding(false);
        watchRow = new LinearLayout(this);
        watchRow.setOrientation(LinearLayout.HORIZONTAL);
        watchRow.setClipChildren(false);
        watchRow.setPadding(Ui.u(96), Ui.u(18), Ui.u(96), Ui.u(18));
        watchScroll.addView(watchRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        watchScroll.setVisibility(View.GONE);
        shelf.addView(watchScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(214)));

        FrameLayout.LayoutParams shl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        shl.bottomMargin = Ui.u(372);
        shelf.setVisibility(View.GONE);
        content.addView(shelf, shl);

        // ---- SIBLING Liquid Glass Dock Backdrop + Dock ----
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(316), Gravity.BOTTOM);
        glp.leftMargin = Ui.u(48);
        glp.rightMargin = Ui.u(48);
        glp.bottomMargin = Ui.u(42);

        dockGlass = new GlassPanel(this, backdrop, Ui.uf(48f));
        dockGlass.setTint(0x30FFFFFF, 0x14FFFFFF);
        content.addView(dockGlass, glp);

        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(316), Gravity.BOTTOM);
        dlp.leftMargin = Ui.u(48);
        dlp.rightMargin = Ui.u(48);
        dlp.bottomMargin = Ui.u(42);
        dock = new Dock(this, 312, 38, 56, 56, 36, 100);
        dock.setScrollListener(new Dock.ScrollListener() {
            @Override
            public void onDockScroll(float offsetPx, float maxOffsetPx) {
                applyParallax(offsetPx, maxOffsetPx);
            }
        });
        content.addView(dock, dlp);

        // ---- subtle hint bar under the dock ----
        hint = new TextView(this);
        hint.setTextColor(0x88FFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(21f));
        hint.setIncludeFontPadding(false);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hl.bottomMargin = Ui.u(10);
        content.addView(hint, hl);
        resetHint();

        dimmerVeil = new View(this);
        dimmerVeil.setBackgroundColor(0x00000000);
        root.addView(dimmerVeil, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        volumeOverlay = new VolumeOverlay(this, backdrop);
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        vlp.topMargin = Ui.u(38);
        root.addView(volumeOverlay, vlp);

        setContentView(root);
        applyDepthVisualSettings();
        updateGreetingAndClock();
    }

    private void applyParallax(float offsetPx, float maxOffsetPx) {
        if (!prefs.parallax() || fxTier == Prefs.FX_LITE) {
            wallLayer.setTranslationX(0f);
            depthClock.setTranslationX(0f);
            depthFg.setParallax(0f);
            return;
        }
        float norm = maxOffsetPx <= 1f ? 0f : (offsetPx / maxOffsetPx) - 0.5f;
        float maxShift = Ui.uf(36f);
        float shift = -norm * maxShift;
        wallLayer.setTranslationX(shift * 0.25f);
        depthClock.setTranslationX(shift * 0.50f);
        depthFg.setParallax(shift * 1.10f);
    }

    private void applyDepthVisualSettings() {
        depthClock.setStyle(prefs.clockStyle(), prefs.clockLayout());
        depthFg.setDepthVisible(prefs.depthMask());
        depthFg.setDriftEnabled(prefs.cloudDrift() && fxTier != Prefs.FX_LITE);
        if (!prefs.parallax() || fxTier == Prefs.FX_LITE) {
            wallLayer.setTranslationX(0f);
            depthClock.setTranslationX(0f);
            depthFg.setParallax(0f);
        }
    }

    private void applyDimmer() {
        int idx = Math.floorMod(prefs.dimmerLevel(), DIMMER_ALPHA.length);
        dimmerVeil.setBackgroundColor(DIMMER_ALPHA[idx]);
    }

    private void style(TextView t, float designPx, int color) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(designPx));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setShadowLayer(Ui.uf(12f), 0f, Ui.uf(2f), 0x70000000);
    }

    private void resetHint() {
        String s = "Down: All Apps   \u00B7   Hold OK: Options   \u00B7   CH+/CH-: Next Wallpaper";
        if (sleepEndAtMs > System.currentTimeMillis()) {
            long remMin = Math.max(1L, (sleepEndAtMs - System.currentTimeMillis() + 59999L) / 60000L);
            s += "   \u00B7   Sleep in " + remMin + "m";
        }
        hint.setText(s);
    }

    private void updateGreetingAndClock() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String g = h < 12 ? "Good morning" : (h < 17 ? "Good afternoon" : "Good evening");
        if (Config.NAME != null && !Config.NAME.isEmpty()) g += ", " + Config.NAME;
        depthClock.setGreeting(g);
        depthClock.refreshTime();
    }

    // ================================================================== focus

    private final AppTile.FocusCallback dockFocus = new AppTile.FocusCallback() {
        @Override
        public void onTileFocused(AppTile tile) {
            lastFocusedPkg = tile.pkg;
            dock.ensureVisible(tile);
            glow.setColor(tile.art.accent);
        }
    };

    private final AppTile.FocusCallback shelfFocus = new AppTile.FocusCallback() {
        @Override
        public void onTileFocused(AppTile tile) {
            shelfDock.ensureVisible(tile);
            glow.setColor(tile.art.accent);
        }
    };

    private void focusDock() {
        AppTile target = null;
        if (lastFocusedPkg != null) {
            for (AppTile t : dockTiles) {
                if (t.pkg.equals(lastFocusedPkg)) {
                    target = t;
                    break;
                }
            }
        }
        if (target == null && !dockTiles.isEmpty()) target = dockTiles.get(0);
        if (target != null) target.requestFocus();
    }

    private void focusShelfOrDock() {
        if (shelf.getVisibility() == View.VISIBLE) {
            if (watchScroll.getVisibility() == View.VISIBLE && watchRow.getChildCount() > 0) {
                watchRow.getChildAt(0).requestFocus();
                return;
            }
            if (shelfDock.getVisibility() == View.VISIBLE && !shelfTiles.isEmpty()) {
                shelfTiles.get(0).requestFocus();
                return;
            }
        }
        focusDock();
    }

    // ================================================================== overlays

    private void pushOverlay(final Overlay o, View returnFocus) {
        if (stack.isEmpty()) {
            content.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        } else {
            stack.get(stack.size() - 1).overlay.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        }
        stack.add(new Entry(o, returnFocus));
        root.addView(o, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        o.show(this);
        o.post(new Runnable() {
            @Override
            public void run() {
                if (!o.isClosing() && !destroyed) o.requestFocus();
            }
        });
        main.removeCallbacks(idleRunnable);
    }

    @Override
    public void onOverlayGone(Overlay o) {
        root.removeView(o);
        Entry gone = null;
        for (int i = 0; i < stack.size(); i++) {
            if (stack.get(i).overlay == o) {
                gone = stack.remove(i);
                break;
            }
        }
        if (o == allApps) {
            allApps.release();
            allApps = null;
            allArts = null;
        }
        if (stack.isEmpty()) {
            content.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        } else {
            stack.get(stack.size() - 1).overlay.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        }
        View r = gone != null ? gone.returnFocus : null;
        boolean ok = r != null && r.isAttachedToWindow() && r.requestFocus();
        if (!ok) {
            if (stack.isEmpty()) focusDock();
            else stack.get(stack.size() - 1).overlay.requestFocus();
        }
        Runnable then = o.afterClose;
        o.afterClose = null;
        if (then != null) then.run();
        scheduleIdle();
    }

    private void closeOverlaysNow() {
        for (Entry e : stack) root.removeView(e.overlay);
        stack.clear();
        if (allApps != null) {
            allApps.release();
            allApps = null;
            allArts = null;
        }
        content.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
    }

    // ================================================================== apps

    private final Runnable reloadApps = new Runnable() {
        @Override
        public void run() {
            if (started) loadApps();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Uri d = intent.getData();
            String pkg = d != null ? d.getSchemeSpecificPart() : null;
            if (pkg == null || pkg.equals(getPackageName())) return;
            appsDirty = true;
            main.removeCallbacks(reloadApps);
            if (started) main.postDelayed(reloadApps, 1200);
        }
    };

    private List<String> dockWanted() {
        ArrayList<String> order = prefs.dockOrder(Config.FAVORITES);
        Set<String> hidden = prefs.hidden();
        ArrayList<String> want = new ArrayList<>();
        for (String p : order) {
            if (!hidden.contains(p)) want.add(p);
        }
        return want;
    }

    private void loadApps() {
        if (appsLoading) {
            reloadAfter = true;
            return;
        }
        appsLoading = true;
        appsDirty = false;
        final PackageManager pm = getPackageManager();
        final List<String> want = dockWanted();
        final Map<String, String> labels = prefs.allCustomLabels();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final List<CardArt> arts = CardArt.loadAll(pm, want, 312, labels);
                final CardArt all = CardArt.allApps(312);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        applyApps(arts, all);
                    }
                });
            }
        });
    }

    private void applyApps(List<CardArt> arts, CardArt allCard) {
        appsLoading = false;
        if (destroyed) return;
        if (heavyReleased) {
            appsDirty = true;
            return;
        }
        if (reorderTile != null) {
            reorderTile = null;
            resetHint();
        }
        boolean firstBuild = !initialFocusDone;
        dockTiles.clear();
        int idx = 0;
        for (CardArt a : arts) {
            artCache.put(a.pkg, a);
            AppTile t = makeTile(a, AppTile.KIND_DOCK, 312);
            if (firstBuild && idx < 7) t.animateEntrance(idx * 28);
            dockTiles.add(t);
            idx++;
        }
        AppTile allTile = makeTile(allCard, AppTile.KIND_DOCK, 312);
        if (firstBuild && idx < 7) allTile.animateEntrance(idx * 28);
        dockTiles.add(allTile);
        dock.setTiles(dockTiles);

        if (stack.isEmpty() && (!initialFocusDone || getCurrentFocus() == null)) {
            initialFocusDone = true;
            dock.post(new Runnable() {
                @Override
                public void run() {
                    if (!destroyed && stack.isEmpty()) focusDock();
                }
            });
        }
        refreshTopShelf();
        if (reloadAfter) {
            reloadAfter = false;
            loadApps();
        }
    }

    private AppTile makeTile(CardArt a, int kind, int designW) {
        AppTile t = new AppTile(this, a, fxTier, designW);
        t.kind = kind;
        t.setFocusCallback(kind == AppTile.KIND_DOCK ? dockFocus : shelfFocus);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchTile((AppTile) v);
            }
        });
        if (!a.isAllApps()) {
            t.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    showTileMenu((AppTile) v);
                    return true;
                }
            });
        }
        return t;
    }

    // ---- Top Shelf ----

    private void refreshTopShelf() {
        if (heavyReleased || destroyed) return;
        int mode = prefs.topShelfMode();
        if (mode == Prefs.SHELF_OFF) {
            shelfDock.clearTiles();
            watchRow.removeAllViews();
            shelf.setVisibility(View.GONE);
            depthClock.setShelfShown(false);
            return;
        }
        if (mode == Prefs.SHELF_AUTO && TopShelf.hasPermission(this)) {
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    final List<TopShelf.Program> programs = TopShelf.loadWatchNext(MainActivity.this, 10);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || heavyReleased) return;
                            if (!programs.isEmpty()) {
                                buildWatchNextShelf(programs);
                            } else {
                                refreshRecentShelf();
                            }
                        }
                    });
                }
            });
            return;
        }
        refreshRecentShelf();
    }

    private void buildWatchNextShelf(List<TopShelf.Program> programs) {
        shelfDock.clearTiles();
        shelfDock.setVisibility(View.GONE);
        watchRow.removeAllViews();
        for (int i = 0; i < programs.size(); i++) {
            final TopShelf.Program p = programs.get(i);
            TopShelf.ProgramTile tile = new TopShelf.ProgramTile(this, p);
            tile.setFocusCallback(new TopShelf.ProgramTile.FocusCallback() {
                @Override
                public void onProgramFocused(TopShelf.ProgramTile t) {
                    glow.setColor(t.program.accent);
                }
            });
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!TopShelf.launch(MainActivity.this, p)) {
                        Toast.makeText(MainActivity.this, "Cannot open " + p.title, Toast.LENGTH_SHORT).show();
                    }
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = Ui.u(28);
            watchRow.addView(tile, lp);
        }
        shelfTitle.setText("Continue Watching");
        watchScroll.setVisibility(View.VISIBLE);
        shelf.setVisibility(View.VISIBLE);
        depthClock.setShelfShown(true);
    }

    private void refreshRecentShelf() {
        watchRow.removeAllViews();
        watchScroll.setVisibility(View.GONE);
        shelfDock.setVisibility(View.VISIBLE);

        final int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        Set<String> hidden = prefs.hidden();
        final ArrayList<String> list = new ArrayList<>();
        final List<String> recents = prefs.recents(10);
        for (String p : recents) {
            if (!hidden.contains(p) && !list.contains(p)) list.add(p);
        }
        if (list.size() < 4) {
            for (String p : prefs.suggested(hour, 8, new HashSet<>(list))) {
                if (!hidden.contains(p) && !list.contains(p)) list.add(p);
                if (list.size() >= 6) break;
            }
        }
        while (list.size() > 8) list.remove(list.size() - 1);
        final boolean fromRecents = !recents.isEmpty();

        ArrayList<String> missing = new ArrayList<>();
        for (String p : list) {
            if (!artCache.containsKey(p)) missing.add(p);
        }
        if (missing.isEmpty()) {
            buildRecentShelf(list, fromRecents);
            return;
        }
        final PackageManager pm = getPackageManager();
        final List<String> toLoad = missing;
        final Map<String, String> labels = prefs.allCustomLabels();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final List<CardArt> arts = CardArt.loadAll(pm, toLoad, 312, labels);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || heavyReleased) return;
                        for (CardArt a : arts) artCache.put(a.pkg, a);
                        buildRecentShelf(list, fromRecents);
                    }
                });
            }
        });
    }

    private void buildRecentShelf(List<String> pkgs, boolean fromRecents) {
        shelfTiles.clear();
        for (String p : pkgs) {
            CardArt a = artCache.get(p);
            if (a != null) shelfTiles.add(makeTile(a, AppTile.KIND_SHELF, 240));
        }
        if (shelfTiles.isEmpty()) {
            shelfDock.clearTiles();
            shelf.setVisibility(View.GONE);
            depthClock.setShelfShown(false);
            return;
        }
        shelfTitle.setText(fromRecents ? "Recent" : "Suggested for now");
        shelfDock.setTiles(shelfTiles);
        shelf.setVisibility(View.VISIBLE);
        depthClock.setShelfShown(true);
    }

    // ---- launching ----

    private void launchTile(AppTile t) {
        if (t.art.isAllApps()) {
            openAllApps();
            return;
        }
        if (t.launch == null) return;
        prefs.recordLaunch(t.pkg, Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
        try {
            View card = t.cardView();
            ActivityOptions opts = ActivityOptions.makeScaleUpAnimation(
                    card, 0, 0, card.getWidth(), card.getHeight());
            startActivity(t.launch, opts.toBundle());
        } catch (Exception e) {
            try {
                startActivity(t.launch);
            } catch (Exception ignored) {
            }
        }
    }

    // ---- hold-OK menu ----

    private boolean dockContains(String pkg) {
        return prefs.dockOrder(Config.FAVORITES).contains(pkg);
    }

    private void showTileMenu(final AppTile t) {
        if (t.art.isAllApps() || (!stack.isEmpty() && allApps == null)) return;
        final String pkg = t.pkg;
        boolean inDock = dockContains(pkg);
        boolean isHidden = prefs.hidden().contains(pkg);
        boolean isBootApp = pkg.equals(prefs.bootApp());
        ArrayList<ActionSheet.Item> items = new ArrayList<>();
        items.add(new ActionSheet.Item("Open", new Runnable() {
            @Override
            public void run() {
                launchTile(t);
            }
        }));
        if (t.kind == AppTile.KIND_DOCK) {
            items.add(new ActionSheet.Item("Move", new Runnable() {
                @Override
                public void run() {
                    beginReorder(t);
                }
            }));
        }
        items.add(new ActionSheet.Item(inDock ? "Remove from dock" : "Add to dock", new Runnable() {
            @Override
            public void run() {
                setInDock(pkg, !dockContains(pkg));
            }
        }));
        if (t.kind == AppTile.KIND_SHELF) {
            items.add(new ActionSheet.Item("Remove from Recent", new Runnable() {
                @Override
                public void run() {
                    prefs.removeRecent(pkg);
                    refreshTopShelf();
                }
            }));
        }
        items.add(new ActionSheet.Item("Rename app", new Runnable() {
            @Override
            public void run() {
                showRenameDialog(pkg, t.art.label);
            }
        }));
        items.add(new ActionSheet.Item(isBootApp ? "Disable launch on boot" : "Launch on TV boot", new Runnable() {
            @Override
            public void run() {
                boolean turnOn = !pkg.equals(prefs.bootApp());
                prefs.setBootApp(turnOn ? pkg : "");
                Toast.makeText(MainActivity.this,
                        turnOn ? t.art.label + " will open on boot" : "Boot auto-launch cleared",
                        Toast.LENGTH_SHORT).show();
            }
        }));
        items.add(new ActionSheet.Item(isHidden ? "Unhide" : "Hide", new Runnable() {
            @Override
            public void run() {
                setHidden(pkg, !prefs.hidden().contains(pkg));
            }
        }));
        items.add(new ActionSheet.Item("App info", new Runnable() {
            @Override
            public void run() {
                openAppInfo(pkg);
            }
        }));
        pushOverlay(new ActionSheet(this, backdrop, t.art.label, items), t);
    }

    private void showRenameDialog(final String pkg, String currentLabel) {
        final EditText input = new EditText(this);
        input.setText(currentLabel);
        input.setSingleLine(true);
        input.setSelection(currentLabel.length());
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Rename App")
                .setMessage("Leave blank to restore default name.")
                .setView(input)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        prefs.setCustomLabel(pkg, input.getText().toString());
                        artCache.remove(pkg);
                        appsDirty = true;
                        loadApps();
                        if (allApps != null) allApps.close(null);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setInDock(String pkg, boolean in) {
        ArrayList<String> order = prefs.dockOrder(Config.FAVORITES);
        order.remove(pkg);
        if (in) order.add(pkg);
        prefs.setDockOrder(order);
        appsDirty = true;
        loadApps();
        Toast.makeText(this, in ? "Added to dock" : "Removed from dock", Toast.LENGTH_SHORT).show();
    }

    private void setHidden(String pkg, boolean hide) {
        Set<String> hidden = prefs.hidden();
        if (hide) hidden.add(pkg);
        else hidden.remove(pkg);
        prefs.setHidden(hidden);
        appsDirty = true;
        loadApps();
        if (allApps != null && allArts != null) rebuildGrid(pkg);
        Toast.makeText(this, hide ? "Hidden - restore via Settings" : "Unhidden", Toast.LENGTH_SHORT).show();
    }

    private void openAppInfo(String pkg) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "App info is not available here", Toast.LENGTH_SHORT).show();
        }
    }

    // ---- reorder mode ----

    private void beginReorder(AppTile t) {
        if (t.kind != AppTile.KIND_DOCK || !dockTiles.contains(t)) return;
        reorderTile = t;
        t.setGrabbed(true);
        t.requestFocus();
        hint.setText("Left / Right: move   \u00B7   OK: place it");
    }

    private boolean handleReorderKey(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (down) {
                int dir = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
                if (dock.move(reorderTile, dir, dock.count() - 2) && prefs.sounds()) {
                    root.playSoundEffect(soundFor(dir, 0));
                }
            }
        } else if (down && e.getRepeatCount() == 0
                && (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_BACK)) {
            endReorder();
        }
        return true;
    }

    private void endReorder() {
        if (reorderTile == null) return;
        reorderTile.setGrabbed(false);
        reorderTile = null;
        resetHint();
        ArrayList<String> shown = new ArrayList<>();
        for (AppTile t : dock.tiles()) {
            if (!t.art.isAllApps()) shown.add(t.pkg);
        }
        ArrayList<String> merged = new ArrayList<>(shown);
        for (String p : prefs.dockOrder(Config.FAVORITES)) {
            if (!merged.contains(p)) merged.add(p);
        }
        prefs.setDockOrder(merged);
    }

    // ---- All Apps ----

    private final AllAppsScreen.Callbacks allAppsCallbacks = new AllAppsScreen.Callbacks() {
        @Override
        public void onLaunch(AppTile tile) {
            launchTile(tile);
        }

        @Override
        public void onMenu(AppTile tile) {
            showTileMenu(tile);
        }
    };

    private void openAllApps() {
        if (allApps != null || !stack.isEmpty()) return;
        final AllAppsScreen screen = new AllAppsScreen(this, backdrop, allAppsCallbacks);
        allApps = screen;
        pushOverlay(screen, getCurrentFocus());
        final PackageManager pm = getPackageManager();
        final String self = getPackageName();
        final Map<String, String> labels = prefs.allCustomLabels();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                List<String> pkgs = AppList.launchable(pm, self);
                final List<CardArt> arts = CardArt.loadAll(pm, pkgs, 240, labels);
                Collections.sort(arts, new Comparator<CardArt>() {
                    @Override
                    public int compare(CardArt a, CardArt b) {
                        return a.label.compareToIgnoreCase(b.label);
                    }
                });
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || allApps != screen || screen.isClosing()) return;
                        allArts = arts;
                        rebuildGrid(null);
                    }
                });
            }
        });
    }

    private void rebuildGrid(String focusPkg) {
        if (allApps == null || allArts == null) return;
        Set<String> hidden = prefs.hidden();
        boolean showHidden = prefs.showHidden();
        ArrayList<CardArt> shown = new ArrayList<>();
        for (CardArt a : allArts) {
            if (showHidden || !hidden.contains(a.pkg)) shown.add(a);
        }
        allApps.setApps(shown, hidden, fxTier, focusPkg);
    }

    // ================================================================== screensaver & 3D Watch

    private final Runnable idleRunnable = new Runnable() {
        @Override
        public void run() {
            if (started && stack.isEmpty() && saver == null && reorderTile == null) showSaver(prefs.saverStyle());
        }
    };

    private void scheduleIdle() {
        main.removeCallbacks(idleRunnable);
        int min = prefs.saverMin();
        if (started && min > 0 && stack.isEmpty() && saver == null) {
            main.postDelayed(idleRunnable, min * 60000L);
        }
    }

    private void showWatchSaverNow() {
        showSaver(Prefs.SAVER_WATCH_3D);
    }

    private void showSaver(int style) {
        if (saver != null) return;
        saver = new SaverScene(this, style, prefs.watchFinish());
        saver.setLayers(backdrop.wall, backdrop.fg, backdrop.clouds);
        saver.setAlpha(0f);
        root.addView(saver, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        saver.animate().alpha(1f).setDuration(750).start();
        content.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        depthFg.setRunning(false);
        saver.start();
    }

    private void hideSaver() {
        if (saver == null) return;
        saver.animate().cancel();
        saver.stop();
        root.removeView(saver);
        saver = null;
        if (stack.isEmpty()) content.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (started) depthFg.setRunning(true);
        scheduleIdle();
    }

    private final Runnable sleepRunnable = new Runnable() {
        @Override
        public void run() {
            sleepEndAtMs = 0L;
            sleepOptionIdx = 0;
            updateSleepUi();
            NowPlayingService.Track t = NowPlayingService.queryActive(MainActivity.this);
            if (t != null && t.playing) NowPlayingService.togglePlayPause(MainActivity.this);
            closeOverlaysNow();
            if (saver != null) hideSaver();
            showSaver(Prefs.SAVER_DRIFT_OLED);
        }
    };

    private void cycleSleepTimer() {
        sleepOptionIdx = (sleepOptionIdx + 1) % SLEEP_MINUTES.length;
        main.removeCallbacks(sleepRunnable);
        int mins = SLEEP_MINUTES[sleepOptionIdx];
        if (mins == 0) {
            sleepEndAtMs = 0L;
            Toast.makeText(this, "Sleep timer off", Toast.LENGTH_SHORT).show();
        } else {
            sleepEndAtMs = System.currentTimeMillis() + mins * 60000L;
            main.postDelayed(sleepRunnable, mins * 60000L);
            Toast.makeText(this, "Sleep timer: " + mins + " min", Toast.LENGTH_SHORT).show();
        }
        updateSleepUi();
    }

    private String sleepLabel() {
        if (sleepEndAtMs <= System.currentTimeMillis()) return "Off";
        long rem = Math.max(1L, (sleepEndAtMs - System.currentTimeMillis() + 59999L) / 60000L);
        return rem + " min left";
    }

    private void updateSleepUi() {
        if (reorderTile == null) resetHint();
    }

    // ================================================================== wallpaper & weather

    private void loadWallpaper(final boolean animate) {
        final int gen = ++wallGen;
        final Prefs p = prefs;
        final double lat = Config.latFor(p);
        final double lon = Config.lonFor(p);
        final int cloudPct = weatherCloudPct;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final Wallpapers.Rendered r = Wallpapers.renderCurrent(
                            MainActivity.this, p, lat, lon,
                            Wallpapers.WALL_W, Wallpapers.WALL_H, cloudPct);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || heavyReleased || gen != wallGen) return;
                            backdrop.set(r.wall, r.blur, r.fg, r.clouds, animate);
                        }
                    });
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void refreshWeather(final boolean force) {
        if (!prefs.weatherOn()) {
            depthClock.setWeather("");
            return;
        }
        Weather.Data cached = Weather.cached();
        if (cached != null) {
            depthClock.setWeather(cached.summary);
            weatherCloudPct = cached.cloudPct;
        }
        final double lat = Config.latFor(prefs);
        final double lon = Config.lonFor(prefs);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final Weather.Data d = Weather.fetch(lat, lon, force);
                if (d == null) return;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) return;
                        boolean cloudChanged = Math.abs(d.cloudPct - weatherCloudPct) >= 20;
                        weatherCloudPct = d.cloudPct;
                        if (prefs.weatherOn()) depthClock.setWeather(d.summary);
                        if (cloudChanged && prefs.wallSource() == Prefs.SRC_DEPTH && prefs.depthScene() == 0) {
                            loadWallpaper(true);
                        }
                    }
                });
            }
        });
    }

    private final Runnable rotateRunnable = new Runnable() {
        @Override
        public void run() {
            stepWallpaperSilent(1);
            scheduleRotation();
        }
    };

    private void scheduleRotation() {
        main.removeCallbacks(rotateRunnable);
        if (!started) return;
        long delay = 0L;
        int src = prefs.wallSource();
        if (src == Prefs.SRC_DEPTH && prefs.depthScene() == 0 && prefs.rotateMin() == 0) {
            delay = 10 * 60000L;
        } else if (prefs.rotateMin() > 0) {
            delay = prefs.rotateMin() * 60000L;
        }
        if (delay > 0L) main.postDelayed(rotateRunnable, delay);
    }

    private void stepWallpaper(int dir) {
        stepWallpaperSilent(dir);
        Toast.makeText(this, currentSceneName(), Toast.LENGTH_SHORT).show();
    }

    private void stepWallpaperSilent(int dir) {
        int src = prefs.wallSource();
        if (src == Prefs.SRC_DAILY_UHD) {
            prefs.setDailyIndex(Math.floorMod(prefs.dailyIndex() + dir, 14));
        } else if (src == Prefs.SRC_DEPTH) {
            prefs.setDepthScene(Math.floorMod(prefs.depthScene() + dir, DepthScenes.NAMES.length));
        } else if (src == Prefs.SRC_THEMES) {
            prefs.setTheme(Math.floorMod(prefs.theme() + dir, Wallpapers.THEMES.length));
        } else if (src == Prefs.SRC_PHOTOS) {
            prefs.setPhotoIndex(prefs.photoIndex() + dir);
        }
        loadWallpaper(true);
    }

    private String currentSourceName() {
        return SOURCE_NAMES[Math.floorMod(prefs.wallSource(), SOURCE_NAMES.length)];
    }

    private String currentSceneName() {
        int src = prefs.wallSource();
        if (src == Prefs.SRC_DAILY_UHD) return OnlineWallpapers.currentTitle();
        if (src == Prefs.SRC_DEPTH) return DepthScenes.nameOf(prefs.depthScene());
        if (src == Prefs.SRC_THEMES) return Wallpapers.THEMES[Math.floorMod(prefs.theme(), Wallpapers.THEMES.length)].name;
        return "My Photos";
    }

    // ================================================================== status, Now Playing & Control Center

    private final NowPlayingService.Listener nowPlayingListener = new NowPlayingService.Listener() {
        @Override
        public void onNowPlayingChanged(final NowPlayingService.Track track) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    updateNowPlayingPill(track);
                }
            });
        }
    };

    private void refreshNowPlaying() {
        updateNowPlayingPill(NowPlayingService.queryActive(this));
    }

    private void updateNowPlayingPill(NowPlayingService.Track track) {
        if (pillNowPlaying == null) return;
        if (track == null) {
            pillNowPlaying.setVisibility(View.GONE);
        } else {
            pillNowPlaying.setText(track.displayLabel());
            pillNowPlaying.setVisibility(View.VISIBLE);
        }
    }

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateGreetingAndClock();
            updateSleepUi();
            refreshNowPlaying();
        }
    };

    private void registerReceivers() {
        if (receiversOn) return;
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        f.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        registerSafe(statusReceiver, f);
        receiversOn = true;
    }

    private void unregisterReceivers() {
        if (!receiversOn) return;
        try {
            unregisterReceiver(statusReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        receiversOn = false;
    }

    private void freeMemoryNow() {
        final long before = SystemInfo.availMb(this);
        Toast.makeText(this, "Cleaning background RAM\u2026", Toast.LENGTH_SHORT).show();
        final PackageManager pm = getPackageManager();
        final Context app = getApplicationContext();
        final String self = getPackageName();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                List<String> pkgs = AppList.launchable(pm, self);
                SystemInfo.freeMemory(app, pkgs);
                try {
                    Thread.sleep(900);
                } catch (InterruptedException ignored) {
                }
                final long after = SystemInfo.availMb(app);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) return;
                        long freed = Math.max(0L, after - before);
                        Toast.makeText(MainActivity.this,
                                freed > 0 ? "Freed " + freed + " MB (" + after + " MB free)"
                                        : "Already lean (" + after + " MB free)",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void openControlCenter() {
        if (!stack.isEmpty()) return;
        String status = SystemInfo.network(this) + "   \u00B7   " + SystemInfo.availMb(this) + " MB RAM free";
        List<TvInputs.Input> inputs = TvInputs.list(this);
        NowPlayingService.Track track = NowPlayingService.queryActive(this);
        String dimLbl = DIMMER_LABELS[Math.floorMod(prefs.dimmerLevel(), DIMMER_LABELS.length)];
        String finishLbl = MechanicalWatchView.FINISH_NAMES[
                Math.floorMod(prefs.watchFinish(), MechanicalWatchView.FINISH_NAMES.length)];

        ControlCenter cc = new ControlCenter(
                this, backdrop, status, sleepLabel(), dimLbl, currentSourceName(),
                currentSceneName(), prefs.depthMask(), finishLbl, inputs, track,
                new ControlCenter.Callbacks() {
                    @Override
                    public void onSwitchInput(TvInputs.Input input) {
                        if (!TvInputs.switchTo(MainActivity.this, input)) {
                            Toast.makeText(MainActivity.this, "Cannot open " + input.label, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onCycleSleepTimer() {
                        cycleSleepTimer();
                    }

                    @Override
                    public void onCycleDimmer() {
                        int next = (prefs.dimmerLevel() + 1) % DIMMER_ALPHA.length;
                        prefs.setDimmerLevel(next);
                        applyDimmer();
                        Toast.makeText(MainActivity.this, "Night dimmer: " + DIMMER_LABELS[next], Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onNextWallpaper() {
                        stepWallpaper(1);
                    }

                    @Override
                    public void onCycleWallSource() {
                        int next = (prefs.wallSource() + 1) % SOURCE_NAMES.length;
                        prefs.setWallSource(next);
                        loadWallpaper(true);
                        scheduleRotation();
                        Toast.makeText(MainActivity.this, "Wallpaper: " + SOURCE_NAMES[next], Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onToggleDepthClouds() {
                        boolean next = !prefs.depthMask();
                        prefs.setDepthMask(next);
                        applyDepthVisualSettings();
                        loadWallpaper(true);
                    }

                    @Override
                    public void onLaunchWatchScreensaver() {
                        showWatchSaverNow();
                    }

                    @Override
                    public void onCycleWatchFinish() {
                        int next = (prefs.watchFinish() + 1) % MechanicalWatchView.FINISH_NAMES.length;
                        prefs.setWatchFinish(next);
                        Toast.makeText(MainActivity.this,
                                "Watch: " + MechanicalWatchView.FINISH_NAMES[next], Toast.LENGTH_SHORT).show();
                        showWatchSaverNow();
                    }

                    @Override
                    public void onFreeRam() {
                        freeMemoryNow();
                    }

                    @Override
                    public void onNowPlayingToggle() {
                        NowPlayingService.togglePlayPause(MainActivity.this);
                        main.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                refreshNowPlaying();
                            }
                        }, 350L);
                    }

                    @Override
                    public void onNowPlayingNext() {
                        NowPlayingService.skipNext(MainActivity.this);
                        main.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                refreshNowPlaying();
                            }
                        }, 500L);
                    }

                    @Override
                    public void onOpenWifi() {
                        openActionSetting(Settings.ACTION_WIFI_SETTINGS);
                    }

                    @Override
                    public void onOpenBluetooth() {
                        openActionSetting(Settings.ACTION_BLUETOOTH_SETTINGS);
                    }

                    @Override
                    public void onOpenDisplay() {
                        openActionSetting(Settings.ACTION_DISPLAY_SETTINGS);
                    }

                    @Override
                    public void onOpenLauncherSettings() {
                        openLauncherSettings();
                    }

                    @Override
                    public void onOpenAndroidSettings() {
                        openSettings();
                    }

                    @Override
                    public void onShowGrantHelp() {
                        String wn = TopShelf.hasPermission(MainActivity.this) ? "Granted" : "Needs ADB pm grant";
                        String np = NowPlayingService.isConnected() ? "Connected" : "Needs ADB allow_listener";
                        Toast.makeText(MainActivity.this,
                                "Watch Next: " + wn + "   |   Now Playing: " + np,
                                Toast.LENGTH_LONG).show();
                    }
                });
        pushOverlay(cc, getCurrentFocus());
    }

    // ================================================================== settings

    private static int indexOf(int[] values, int v) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == v) return i;
        }
        return 0;
    }

    private void openLauncherSettings() {
        if (!stack.isEmpty()) return;
        final int[] rotVals = {0, 5, 15, 30, 60};
        final int[] saverVals = {0, 2, 5, 10, 15, 30};

        String[] themeNames = new String[Wallpapers.THEMES.length];
        for (int i = 0; i < themeNames.length; i++) themeNames[i] = Wallpapers.THEMES[i].name;

        String[] cityNames = new String[Config.CITIES.length];
        for (int i = 0; i < cityNames.length; i++) cityNames[i] = Config.CITIES[i].name;

        String[] onOff = {"On", "Off"};

        ArrayList<SettingsSheet.Setting> s = new ArrayList<>();

        s.add(SettingsSheet.Setting.section("3D Mechanical Watch & Screensaver"));
        s.add(new SettingsSheet.Setting("Screensaver Style",
                new String[]{"3D Mechanical Watch", "Depth Aerial", "OLED Drift Clock", "Ambient Pan"},
                Math.floorMod(prefs.saverStyle(), 4),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setSaverStyle(i);
                    }
                }));
        s.add(new SettingsSheet.Setting("3D Watch Finish",
                MechanicalWatchView.FINISH_NAMES,
                Math.floorMod(prefs.watchFinish(), MechanicalWatchView.FINISH_NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setWatchFinish(i);
                    }
                }));
        s.add(new SettingsSheet.Setting("Screensaver Idle Delay",
                new String[]{"Never", "2 min", "5 min", "10 min", "15 min", "30 min"},
                indexOf(saverVals, prefs.saverMin()),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setSaverMin(saverVals[i]);
                    }
                }));
        s.add(SettingsSheet.Setting.action("Launch 3D Watch Screensaver Now", new Runnable() {
            @Override
            public void run() {
                if (!stack.isEmpty()) {
                    stack.get(stack.size() - 1).overlay.close(new Runnable() {
                        @Override
                        public void run() {
                            showSaver(prefs.saverStyle());
                        }
                    });
                }
            }
        }));

        s.add(SettingsSheet.Setting.section("Aesthetic Wallpapers & Layered Clock"));
        s.add(new SettingsSheet.Setting("Wallpaper Source",
                SOURCE_NAMES, Math.floorMod(prefs.wallSource(), SOURCE_NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setWallSource(i);
                        loadWallpaper(true);
                        scheduleRotation();
                    }
                }));
        s.add(SettingsSheet.Setting.action("Next Wallpaper Photo / Scene", new Runnable() {
            @Override
            public void run() {
                stepWallpaper(1);
            }
        }));
        s.add(new SettingsSheet.Setting("Studio Depth Scene (8 fBm Artworks)",
                DepthScenes.NAMES, Math.floorMod(prefs.depthScene(), DepthScenes.NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setDepthScene(i);
                        prefs.setWallSource(Prefs.SRC_DEPTH);
                        loadWallpaper(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Velvet Gradient Theme",
                themeNames, Math.floorMod(prefs.theme(), themeNames.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setTheme(i);
                        if (prefs.wallSource() == Prefs.SRC_THEMES) loadWallpaper(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Depth Occlusion & Clouds over Clock",
                onOff, prefs.depthMask() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setDepthMask(i == 0);
                        applyDepthVisualSettings();
                        loadWallpaper(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Drifting Cloud Motion",
                onOff, prefs.cloudDrift() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setCloudDrift(i == 0);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("Clock Style (Translucent Glass)",
                new String[]{"Glass Bold", "Ultra Thin", "Editorial Serif", "Crisp Light"},
                prefs.clockStyle(),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setClockStyle(i);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("Clock Position",
                new String[]{"Center Depth (Apple)", "Top Left"},
                prefs.clockLayout(),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setClockLayout(i);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("Auto-Rotate Wallpaper",
                new String[]{"Never", "Every 5 min", "Every 15 min", "Every 30 min", "Every hour"},
                indexOf(rotVals, prefs.rotateMin()),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setRotateMin(rotVals[i]);
                        scheduleRotation();
                    }
                }));

        s.add(SettingsSheet.Setting.section("Animations & Smoothness"));
        s.add(new SettingsSheet.Setting("Effects & Performance",
                new String[]{"Full (3D Tilt)", "Balanced (60fps)", "Lite"},
                fxTier,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        fxTier = i;
                        prefs.setEffectsTier(i);
                        for (AppTile t : dockTiles) t.setEffectsTier(fxTier);
                        for (AppTile t : shelfTiles) t.setEffectsTier(fxTier);
                        glow.setOn(prefs.glow() && fxTier != Prefs.FX_LITE);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("3-Plane Dock Parallax",
                onOff, prefs.parallax() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setParallax(i == 0);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("Ambient App Glow",
                onOff, prefs.glow() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setGlow(i == 0);
                        glow.setOn(prefs.glow() && fxTier != Prefs.FX_LITE);
                    }
                }));
        s.add(new SettingsSheet.Setting("Liquid Glass Volume HUD",
                onOff, prefs.volumeOverlay() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setVolumeOverlay(i == 0);
                    }
                }));
        s.add(new SettingsSheet.Setting("Click Sounds",
                onOff, prefs.sounds() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setSounds(i == 0);
                    }
                }));

        s.add(SettingsSheet.Setting.section("Weather, Top Shelf & System"));
        s.add(new SettingsSheet.Setting("Live Weather",
                onOff, prefs.weatherOn() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setWeatherOn(i == 0);
                        refreshWeather(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Location (Sun & Weather)",
                cityNames, Math.floorMod(prefs.cityIndex(), cityNames.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setCityIndex(i);
                        refreshWeather(true);
                        if (prefs.wallSource() == Prefs.SRC_DEPTH && prefs.depthScene() == 0) {
                            loadWallpaper(true);
                        }
                    }
                }));
        s.add(new SettingsSheet.Setting("Top Shelf Row",
                new String[]{"Auto (Watch Next / Recent)", "Recent Only", "Hidden (Clean Wallpaper)"},
                prefs.topShelfMode(),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setTopShelfMode(i);
                        refreshTopShelf();
                    }
                }));
        s.add(new SettingsSheet.Setting("Night Screen Dimmer",
                DIMMER_LABELS, Math.floorMod(prefs.dimmerLevel(), DIMMER_LABELS.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setDimmerLevel(i);
                        applyDimmer();
                    }
                }));
        s.add(new SettingsSheet.Setting("Show Hidden Apps in All Apps",
                onOff, prefs.showHidden() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setShowHidden(i == 0);
                    }
                }));
        s.add(SettingsSheet.Setting.action("Reset Dock, Hidden & Boot App", new Runnable() {
            @Override
            public void run() {
                prefs.resetDock();
                appsDirty = true;
                loadApps();
                Toast.makeText(MainActivity.this, "Dock reset", Toast.LENGTH_SHORT).show();
            }
        }));
        s.add(SettingsSheet.Setting.action("Android TV Settings", new Runnable() {
            @Override
            public void run() {
                openSettings();
            }
        }));

        int photos = Wallpapers.photoFiles(this).length;
        SettingsSheet sheet = new SettingsSheet(this, backdrop,
                "Settings   \u00B7   M4   \u00B7   " + photos + " local photo" + (photos == 1 ? "" : "s"), s);
        pushOverlay(sheet, pillSettings);
    }

    private void openActionSetting(String action) {
        try {
            startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            openSettings();
        }
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Intent i = getPackageManager().getLeanbackLaunchIntentForPackage("com.android.tv.settings");
            if (i != null) {
                try {
                    startActivity(i);
                } catch (Exception ignored) {
                }
            }
        }
    }
}
