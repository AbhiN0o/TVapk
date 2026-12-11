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
import android.view.animation.DecelerateInterpolator;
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
 * Dhruv Home - Milestone 7:
 *  - 8 Purpose-Built Dynamic Layered Worlds (Gargantua Black Hole, Cyberpunk Neo-Tokyo,
 *    Blood Moon Eclipse, Astral Portal, Boreal Aurora, Floating Sky Islands, Bioluminescent Abyss, Liquid Obsidian)
 *  - 12 Curated UHD Scenic Depth Photos + Sky-Aware Depth Cutout
 *  - Reactive Liquid Glass Clock (reacts to wallpaper energy + focused app color + ambient light pulse!)
 *  - 4 Insane Dynamic 3D Screensavers (Solar Chronometer w/ H/M/S, Chrono Chain Reaction, Gargantua Vortex, Eldritch Rings)
 *  - Gear Orb = Android TV System Settings by default; Dedicated Customize Orb = Launcher Settings!
 *  - Floating top-bar tooltip ONLY while focused; Minimalist Icon-Only Concentric Dock (App Labels Off by default!)
 */
public class MainActivity extends Activity implements Overlay.Host {

    private static final int[] SLEEP_MINUTES = {0, 15, 30, 45, 60, 90};
    private static final int[] DIMMER_ALPHA = {0x00000000, 0x42000000, 0x76000000, 0xA8000000};
    private static final String[] DIMMER_LABELS = {"Off", "25%", "45%", "65%"};
    private static final String[] SOURCE_NAMES = {"Dynamic Layered Worlds", "Curated UHD Depth", "Bing Daily UHD", "My Photos"};
    private static final String[] STRETCH_NAMES = {"Tall (iOS 26)", "Ultra-Tall Glass", "Classic"};
    private static final String[] LABEL_MODE_NAMES = {"Off (Icons Only)", "Focused Only", "Always On"};
    private static boolean bootAutoLaunchChecked;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(
            0, 1, 15, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    private Prefs prefs;
    private Backdrop backdrop;
    private FrameLayout root;
    private WallpaperLayer wallLayer;
    private DynamicEffectLayer dynamicFxLayer;
    private DepthClockView depthClock;
    private DepthForegroundView depthFg;
    private GlowView glow;
    private FrameLayout content;
    private GlassPanel dockGlass;
    private DockDeck dockDeck;

    private LinearLayout shelf;
    private TextView shelfTitle;
    private HorizontalScrollView watchScroll;
    private LinearLayout watchRow;

    private TextView statusBadge;
    private TextView topBarTooltip;

    // Top-right flagship controls:
    //   [Now Playing]  [Wi-Fi (Parents)]  [Sparkle: 3D Art]  [Sliders: Control]  [Customize: Launcher Settings]  [Gear: TV System Settings!]
    private IconPill pillNowPlaying;
    private IconPill pillWifi;
    private IconPill orbLivingArt;
    private IconPill orbControl;
    private IconPill orbLauncherSettings;
    private IconPill orbSystemSettings;

    private View dimmerVeil;
    private VolumeOverlay volumeOverlay;

    private Spring verticalParallaxSpring;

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
        Fonts.init(this);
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
        refreshWifiPill();
        refreshNowPlaying();
        applyDimmer();
        applyDockGeometry();
        applyDepthVisualSettings();

        if (content.getAlpha() < 0.99f || content.getScaleX() < 0.99f) {
            content.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(240L).setInterpolator(new DecelerateInterpolator(2f)).start();
        }

        if (heavyReleased) {
            heavyReleased = false;
            appsDirty = true;
        }
        glow.setOn(prefs.glow() && fxTier != Prefs.FX_LITE);
        depthFg.setRunning(true);
        dynamicFxLayer.setRunning(stack.isEmpty() && saver == null);

        if (!backdrop.hasWallpaper()) {
            loadWallpaper(false);
        }
        refreshWeather(false);

        if (appsDirty || dockDeck.rowCount() == 0) loadApps();
        else refreshOptionalWatchNextShelf();

        scheduleRotation();
        scheduleIdle();
        updateStatusBadge();
    }

    @Override
    protected void onStop() {
        super.onStop();
        started = false;
        depthFg.setRunning(false);
        dynamicFxLayer.setRunning(false);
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
        dockDeck.jumpToRow0();
        Dock d = dockDeck.dockAt(0);
        if (d != null && !d.tiles().isEmpty()) d.tiles().get(0).requestFocus();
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
        depthClock.releaseShaders();
        dockDeck.clearAll();
        watchRow.removeAllViews();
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
        } else if (dockDeck.currentRowIndex() > 0) {
            dockDeck.jumpToRow0();
            focusDock();
        } else if (getCurrentFocus() instanceof IconPill) {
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
            if (down) {
                if (saver.handleSaverKey(code)) {
                    if (prefs.sounds()) root.playSoundEffect(SoundEffectConstants.CLICK);
                    return true;
                }
                hideSaver();
            }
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

        if (dpad && dy != 0 && stack.isEmpty() && before instanceof AppTile) {
            AppTile tile = (AppTile) before;
            if (tile.kind == AppTile.KIND_DOCK) {
                if (dy == 1) {
                    if (dockDeck.rollRow(1, tile)) {
                        if (prefs.sounds()) root.playSoundEffect(SoundEffectConstants.NAVIGATION_DOWN);
                        return true;
                    } else {
                        triggerBump(tile, 0, 1);
                        return true;
                    }
                } else {
                    if (dockDeck.currentRowIndex() > 0) {
                        dockDeck.rollRow(-1, tile);
                        if (prefs.sounds()) root.playSoundEffect(SoundEffectConstants.NAVIGATION_UP);
                        return true;
                    } else {
                        if (shelf.getVisibility() == View.VISIBLE && watchRow.getChildCount() > 0) {
                            watchRow.getChildAt(0).requestFocus();
                        } else {
                            pillWifi.requestFocus();
                        }
                        if (prefs.sounds()) root.playSoundEffect(SoundEffectConstants.NAVIGATION_UP);
                        return true;
                    }
                }
            }
        }

        boolean handled = super.dispatchKeyEvent(e);
        if (dpad) {
            View after = getCurrentFocus();
            if (after != before && after != null) {
                if (prefs.sounds()) root.playSoundEffect(soundFor(dx, dy));
            } else if (before instanceof AppTile && stack.isEmpty()) {
                triggerBump((AppTile) before, dx, dy);
            }
        }
        return handled;
    }

    private void triggerBump(AppTile t, int dx, int dy) {
        long now = System.currentTimeMillis();
        if (now - lastBumpAt > 300) {
            lastBumpAt = now;
            t.bump(dx, dy);
        }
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

        // Layer 0: Base Wallpaper (Dynamic Layered Worlds / Curated UHD / Bing / My Photos)
        wallLayer = new WallpaperLayer(this, backdrop);
        root.addView(wallLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 0.5: Live Dynamic Ambient FX (plasma sparks, cyberpunk searchlights/rain, embers, aurora pulses)
        dynamicFxLayer = new DynamicEffectLayer(this, backdrop);
        dynamicFxLayer.setPulseListener(new DynamicEffectLayer.LightPulseListener() {
            @Override
            public void onDynamicLightPhase(float phase01) {
                depthClock.setLightPhase(phase01);
            }
        });
        root.addView(dynamicFxLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1: Reactive iOS 26 Stretched Liquid Glass Clock
        depthClock = new DepthClockView(this, backdrop);
        root.addView(depthClock, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 2: Foreground Depth Occlusion (Black Hole Event Horizon / Neon Skyscrapers / Peaks) + Drifting Clouds
        depthFg = new DepthForegroundView(this, backdrop);
        root.addView(depthFg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 3: Seamless Ambient App Glow
        glow = new GlowView(this);
        root.addView(glow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content = new FrameLayout(this);
        content.setClipChildren(false);
        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        verticalParallaxSpring = new Spring(220f, 0.88f, 0.1f, new Spring.Listener() {
            @Override
            public void onSpring(float py) {
                if (!prefs.parallax() || fxTier == Prefs.FX_LITE) {
                    wallLayer.setTranslationY(0f);
                    depthClock.setTranslationY(0f);
                    depthFg.setParallaxY(0f);
                    return;
                }
                wallLayer.setTranslationY(py * 0.28f);
                depthClock.setTranslationY(py * 0.55f);
                depthFg.setParallaxY(py * 1.05f);
            }
        });
        verticalParallaxSpring.set(0f);

        // ---- Top-Right Controls: Wi-Fi (Parents) + 3D Screensavers + Control + Launcher Settings + TV System Settings ----
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setClipChildren(false);
        topBar.setClipToPadding(false);

        pillNowPlaying = new IconPill(this, Glyphs.MUSIC, "");
        pillNowPlaying.setMaxWidthPx(Ui.u(320));
        pillNowPlaying.setVisibility(View.GONE);

        pillWifi = new IconPill(this, Glyphs.WIFI, "Wi-Fi");
        pillWifi.setDotColor(0xFF34D399);

        orbLivingArt = new IconPill(this, Glyphs.SPARKLE, null);
        orbControl = new IconPill(this, Glyphs.SLIDERS, null);
        // Dedicated Special Button for Launcher Settings!
        orbLauncherSettings = new IconPill(this, Glyphs.CUSTOMIZE, null);
        // Default Gear Icon = Android TV System Settings!
        orbSystemSettings = new IconPill(this, Glyphs.GEAR, null);

        final IconPill[] topItems = {
                pillNowPlaying, pillWifi, orbLivingArt, orbControl, orbLauncherSettings, orbSystemSettings
        };
        final String[] tipLabels = {
                "Play / Pause", "Wi-Fi Settings", "3D Screensavers", "Control Center", "Launcher Settings", "TV System Settings"
        };

        for (int i = 0; i < topItems.length; i++) {
            final int idx = i;
            topItems[i].setId(View.generateViewId());
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = Ui.u(13);
            topBar.addView(topItems[i], plp);
            topItems[i].setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        showTopTooltip(tipLabels[idx]);
                    } else {
                        main.post(hideTooltipIfNoTopFocus);
                    }
                }
            });
            topItems[i].setOnKeyListener(new View.OnKeyListener() {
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
                main.postDelayed(new Runnable() { @Override public void run() { refreshNowPlaying(); } }, 350L);
            }
        });
        pillWifi.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openActionSetting(Settings.ACTION_WIFI_SETTINGS); }
        });
        orbLivingArt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { showSaver(Prefs.SAVER_LIVING_ART); }
        });
        orbControl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openControlCenter(); }
        });
        orbLauncherSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openLauncherSettings(); }
        });
        orbSystemSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openSettings(); }
        });

        FrameLayout.LayoutParams tblp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.RIGHT);
        tblp.topMargin = Ui.u(44);
        tblp.rightMargin = Ui.u(64);
        content.addView(topBar, tblp);

        // Whisper-quiet tooltip right under top bar (ONLY visible while a top orb is focused!)
        topBarTooltip = new TextView(this);
        topBarTooltip.setTypeface(Fonts.semibold());
        topBarTooltip.setTextColor(0xDCFFFFFF);
        topBarTooltip.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(19f));
        topBarTooltip.setLetterSpacing(0.06f);
        topBarTooltip.setShadowLayer(Ui.uf(10f), 0f, Ui.uf(2f), 0xAA000000);
        topBarTooltip.setAlpha(0f);
        FrameLayout.LayoutParams ttlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.RIGHT);
        ttlp.topMargin = Ui.u(112);
        ttlp.rightMargin = Ui.u(70);
        content.addView(topBarTooltip, ttlp);

        // ---- Optional Floating Watch Next Shelf ----
        shelf = new LinearLayout(this);
        shelf.setOrientation(LinearLayout.VERTICAL);
        shelf.setClipChildren(false);
        shelfTitle = new TextView(this);
        shelfTitle.setTypeface(Fonts.semibold());
        shelfTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(24f));
        shelfTitle.setTextColor(0xD8FFFFFF);
        shelfTitle.setShadowLayer(Ui.uf(10f), 0f, Ui.uf(2f), 0x70000000);
        LinearLayout.LayoutParams stl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stl.leftMargin = Ui.u(104);
        stl.bottomMargin = Ui.u(4);
        shelf.addView(shelfTitle, stl);

        watchScroll = new HorizontalScrollView(this);
        watchScroll.setHorizontalScrollBarEnabled(false);
        watchScroll.setClipChildren(false);
        watchScroll.setClipToPadding(false);
        watchRow = new LinearLayout(this);
        watchRow.setOrientation(LinearLayout.HORIZONTAL);
        watchRow.setClipChildren(false);
        watchRow.setPadding(Ui.u(96), Ui.u(14), Ui.u(96), Ui.u(14));
        watchScroll.addView(watchRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        shelf.addView(watchScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(204)));

        FrameLayout.LayoutParams shl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        shl.bottomMargin = Ui.u(360);
        shelf.setVisibility(View.GONE);
        content.addView(shelf, shl);

        // ---- Concentric Liquid Glass Floating Dock Capsule (sibling behind DockDeck!) ----
        dockGlass = new GlassPanel(this, backdrop, Ui.uf(44f));
        dockGlass.setTint(0x1EFFFFFF, 0x0AFFFFFF);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(DockDeck.GLASS_H_COMPACT), Gravity.BOTTOM);
        glp.leftMargin = Ui.u(52);
        glp.rightMargin = Ui.u(52);
        glp.bottomMargin = Ui.u(34);
        content.addView(dockGlass, glp);

        dockDeck = new DockDeck(this);
        dockDeck.setCallbacks(new DockDeck.Callbacks() {
            @Override
            public void onRowChanged(int rowIndex, int rowCount, String title) {
                float normY = rowCount <= 1 ? 0f : (rowIndex / (float) (rowCount - 1));
                verticalParallaxSpring.animateTo(-normY * Ui.uf(26f));
            }

            @Override
            public void onRowHorizontalScroll(float offsetPx, float maxOffsetPx) {
                applyParallaxX(offsetPx, maxOffsetPx);
            }
        });
        FrameLayout.LayoutParams deckLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(DockDeck.GLASS_H_COMPACT + DockDeck.TAB_HEADER_H), Gravity.BOTTOM);
        deckLp.leftMargin = Ui.u(52);
        deckLp.rightMargin = Ui.u(52);
        deckLp.bottomMargin = Ui.u(34);
        content.addView(dockDeck, deckLp);

        // ---- Transient Status Badge (ONLY visible during Reorder or Sleep Timer) ----
        statusBadge = new TextView(this);
        statusBadge.setTypeface(Fonts.semibold());
        statusBadge.setTextColor(0xF0FFFFFF);
        statusBadge.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(21f));
        statusBadge.setPadding(Ui.u(26), Ui.u(10), Ui.u(26), Ui.u(10));
        statusBadge.setBackground(Ui.round(0xB80E121E, Ui.uf(24f)));
        statusBadge.setVisibility(View.GONE);
        FrameLayout.LayoutParams sblp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT);
        sblp.leftMargin = Ui.u(64);
        sblp.topMargin = Ui.u(48);
        content.addView(statusBadge, sblp);

        dimmerVeil = new View(this);
        dimmerVeil.setBackgroundColor(0x00000000);
        root.addView(dimmerVeil, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        volumeOverlay = new VolumeOverlay(this, backdrop);
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        vlp.topMargin = Ui.u(42);
        root.addView(volumeOverlay, vlp);

        setContentView(root);
        applyDockGeometry();
        applyDepthVisualSettings();
        updateGreetingAndClock();
        refreshWifiPill();
    }

    private void showTopTooltip(String label) {
        topBarTooltip.setText(label.toUpperCase());
        topBarTooltip.animate().alpha(1f).setDuration(150L).start();
    }

    private final Runnable hideTooltipIfNoTopFocus = new Runnable() {
        @Override
        public void run() {
            View f = getCurrentFocus();
            if (!(f instanceof IconPill)) {
                topBarTooltip.animate().alpha(0f).setDuration(160L).start();
            }
        }
    };

    private void applyDockGeometry() {
        boolean compact = (prefs.labelMode() == Prefs.LABELS_OFF);
        dockDeck.setCompactMode(compact);
        int glassH = Ui.u(compact ? DockDeck.GLASS_H_COMPACT : DockDeck.GLASS_H_LABELED);
        int deckH = glassH + Ui.u(DockDeck.TAB_HEADER_H);

        ViewGroup.LayoutParams glp = dockGlass.getLayoutParams();
        if (glp.height != glassH) {
            glp.height = glassH;
            dockGlass.setLayoutParams(glp);
        }
        ViewGroup.LayoutParams dlp = dockDeck.getLayoutParams();
        if (dlp.height != deckH) {
            dlp.height = deckH;
            dockDeck.setLayoutParams(dlp);
        }
        FrameLayout.LayoutParams shl = (FrameLayout.LayoutParams) shelf.getLayoutParams();
        shl.bottomMargin = deckH + Ui.u(52);
        shelf.setLayoutParams(shl);
    }

    private void applyParallaxX(float offsetPx, float maxOffsetPx) {
        if (!prefs.parallax() || fxTier == Prefs.FX_LITE) {
            wallLayer.setTranslationX(0f);
            depthClock.setTranslationX(0f);
            depthFg.setParallaxX(0f);
            return;
        }
        float norm = maxOffsetPx <= 1f ? 0f : (offsetPx / maxOffsetPx) - 0.5f;
        float shift = -norm * Ui.uf(36f);
        wallLayer.setTranslationX(shift * 0.25f);
        depthClock.setTranslationX(shift * 0.50f);
        depthFg.setParallaxX(shift * 1.10f);
    }

    private void applyDepthVisualSettings() {
        depthClock.setStyle(prefs.clockStyle(), prefs.clockStretch(), prefs.clockLayout(), prefs.reactiveClock());
        depthFg.setDepthVisible(prefs.depthMask());
        depthFg.setDriftEnabled(prefs.cloudDrift() && fxTier != Prefs.FX_LITE);
        dynamicFxLayer.setFxEnabled(prefs.dynamicAmbientFx() && fxTier != Prefs.FX_LITE);
        if (!prefs.parallax() || fxTier == Prefs.FX_LITE) {
            wallLayer.setTranslationX(0f);
            wallLayer.setTranslationY(0f);
            depthClock.setTranslationX(0f);
            depthClock.setTranslationY(0f);
            depthFg.setParallaxX(0f);
            depthFg.setParallaxY(0f);
        }
    }

    private void applyDimmer() {
        int idx = Math.floorMod(prefs.dimmerLevel(), DIMMER_ALPHA.length);
        dimmerVeil.setBackgroundColor(DIMMER_ALPHA[idx]);
    }

    private void updateStatusBadge() {
        if (reorderTile != null) {
            statusBadge.setText("Move: Left / Right   \u00B7   OK to place");
            statusBadge.setVisibility(View.VISIBLE);
            return;
        }
        if (sleepEndAtMs > System.currentTimeMillis()) {
            long remMin = Math.max(1L, (sleepEndAtMs - System.currentTimeMillis() + 59999L) / 60000L);
            statusBadge.setText("Sleep in " + remMin + "m");
            statusBadge.setVisibility(View.VISIBLE);
            return;
        }
        statusBadge.setVisibility(View.GONE);
    }

    private void updateGreetingAndClock() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String g = h < 12 ? "Good morning" : (h < 17 ? "Good afternoon" : "Good evening");
        if (Config.NAME != null && !Config.NAME.isEmpty()) g += ", " + Config.NAME;
        depthClock.setGreeting(g);
        depthClock.refreshTime();
    }

    private void refreshWifiPill() {
        if (pillWifi == null) return;
        SystemInfo.NetState ns = SystemInfo.netState(this);
        pillWifi.setGlyph(ns.ethernet ? Glyphs.ETHERNET : Glyphs.WIFI, ns.bars);
        pillWifi.setLabel(ns.shortLabel);
        pillWifi.setDotColor(ns.connected ? 0xFF34D399 : 0xFFF59E0B);
    }

    // ================================================================== focus

    private final AppTile.FocusCallback dockFocus = new AppTile.FocusCallback() {
        @Override
        public void onTileFocused(AppTile tile) {
            lastFocusedPkg = tile.pkg;
            Dock d = dockDeck.activeDock();
            if (d != null) d.ensureVisible(tile);
            glow.setColor(tile.art.accent);
            depthClock.setFocusAccent(tile.art.accent, true);
        }
    };

    private void focusDock() {
        Dock d = dockDeck.activeDock();
        if (d == null) return;
        List<AppTile> list = d.tiles();
        AppTile target = null;
        if (lastFocusedPkg != null) {
            for (AppTile t : list) {
                if (t.pkg.equals(lastFocusedPkg)) {
                    target = t;
                    break;
                }
            }
        }
        if (target == null && !list.isEmpty()) target = list.get(0);
        if (target != null) target.requestFocus();
    }

    private void focusShelfOrDock() {
        if (shelf.getVisibility() == View.VISIBLE && watchRow.getChildCount() > 0) {
            watchRow.getChildAt(0).requestFocus();
            return;
        }
        focusDock();
    }

    // ================================================================== overlays

    private void pushOverlay(final Overlay o, View returnFocus) {
        if (stack.isEmpty()) {
            content.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            dynamicFxLayer.setRunning(false);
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
            if (started && saver == null) dynamicFxLayer.setRunning(true);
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

    // ================================================================== apps & rolling deck rows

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
        final String self = getPackageName();
        final List<String> favWanted = dockWanted();
        final Map<String, String> labels = prefs.allCustomLabels();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                List<String> allPkgs = AppList.launchable(pm, self);
                for (String fp : favWanted) {
                    if (!allPkgs.contains(fp)) allPkgs.add(fp);
                }
                final List<CardArt> loaded = CardArt.loadAll(pm, allPkgs, 312, labels);
                final CardArt allCard = CardArt.allApps(312);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        applyApps(loaded, favWanted, allCard);
                    }
                });
            }
        });
    }

    private void applyApps(List<CardArt> loaded, List<String> favWanted, CardArt allCard) {
        appsLoading = false;
        if (destroyed) return;
        if (heavyReleased) {
            appsDirty = true;
            return;
        }
        if (reorderTile != null) {
            reorderTile = null;
            updateStatusBadge();
        }

        applyDockGeometry();
        artCache.clear();
        for (CardArt a : loaded) artCache.put(a.pkg, a);

        Set<String> hidden = prefs.hidden();
        boolean firstBuild = !initialFocusDone;
        int keepRow = dockDeck.currentRowIndex();

        ArrayList<DockDeck.RowData> rowList = new ArrayList<>();

        ArrayList<AppTile> favTiles = new ArrayList<>();
        int idx = 0;
        for (String pkg : favWanted) {
            CardArt a = artCache.get(pkg);
            if (a != null && !hidden.contains(pkg)) {
                AppTile t = makeTile(a, AppTile.KIND_DOCK, 312);
                if (firstBuild && idx < 7) t.animateEntrance(idx * 24);
                favTiles.add(t);
                idx++;
            }
        }
        AppTile allTile = makeTile(allCard, AppTile.KIND_DOCK, 312);
        if (firstBuild && idx < 7) allTile.animateEntrance(idx * 24);
        favTiles.add(allTile);
        rowList.add(new DockDeck.RowData("Favorites", favTiles));

        if (prefs.topShelfMode() == Prefs.SHELF_IN_DOCK) {
            ArrayList<String> recentPkgs = new ArrayList<>();
            for (String p : prefs.recents(10)) {
                if (!hidden.contains(p) && artCache.containsKey(p) && !recentPkgs.contains(p)) recentPkgs.add(p);
            }
            if (recentPkgs.size() < 4) {
                int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
                for (String p : prefs.suggested(hr, 8, new HashSet<>(recentPkgs))) {
                    if (!hidden.contains(p) && artCache.containsKey(p) && !recentPkgs.contains(p)) recentPkgs.add(p);
                }
            }
            if (!recentPkgs.isEmpty()) {
                ArrayList<AppTile> rTiles = new ArrayList<>();
                for (String p : recentPkgs) rTiles.add(makeTile(artCache.get(p), AppTile.KIND_DOCK, 312));
                rowList.add(new DockDeck.RowData("Recent", rTiles));
            }
        }

        ArrayList<CardArt> media = new ArrayList<>();
        ArrayList<CardArt> games = new ArrayList<>();
        ArrayList<CardArt> tools = new ArrayList<>();
        for (CardArt a : loaded) {
            if (hidden.contains(a.pkg)) continue;
            if (a.category == CardArt.CAT_MEDIA) media.add(a);
            else if (a.category == CardArt.CAT_GAMES) games.add(a);
            else tools.add(a);
        }
        Comparator<CardArt> byName = new Comparator<CardArt>() {
            @Override
            public int compare(CardArt a, CardArt b) { return a.label.compareToIgnoreCase(b.label); }
        };
        Collections.sort(media, byName);
        Collections.sort(games, byName);
        Collections.sort(tools, byName);

        if (!media.isEmpty()) {
            ArrayList<AppTile> mTiles = new ArrayList<>();
            for (CardArt a : media) mTiles.add(makeTile(a, AppTile.KIND_DOCK, 312));
            rowList.add(new DockDeck.RowData("Media", mTiles));
        }
        if (!games.isEmpty()) {
            ArrayList<AppTile> gTiles = new ArrayList<>();
            for (CardArt a : games) gTiles.add(makeTile(a, AppTile.KIND_DOCK, 312));
            rowList.add(new DockDeck.RowData("Games", gTiles));
        }
        if (!tools.isEmpty()) {
            ArrayList<AppTile> uTiles = new ArrayList<>();
            for (CardArt a : tools) uTiles.add(makeTile(a, AppTile.KIND_DOCK, 312));
            rowList.add(new DockDeck.RowData("Tools", uTiles));
        }

        dockDeck.setRows(rowList, keepRow);

        if (stack.isEmpty() && (!initialFocusDone || getCurrentFocus() == null)) {
            initialFocusDone = true;
            dockDeck.post(new Runnable() {
                @Override
                public void run() {
                    if (!destroyed && stack.isEmpty()) focusDock();
                }
            });
        }

        refreshOptionalWatchNextShelf();

        if (reloadAfter) {
            reloadAfter = false;
            loadApps();
        }
    }

    private AppTile makeTile(CardArt a, int kind, int designW) {
        AppTile t = new AppTile(this, a, fxTier, designW, prefs.labelMode());
        t.kind = kind;
        t.setFocusCallback(dockFocus);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { launchTile((AppTile) v); }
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

    private void refreshOptionalWatchNextShelf() {
        if (heavyReleased || destroyed) return;
        if (prefs.topShelfMode() != Prefs.SHELF_WATCH_NEXT || !TopShelf.hasPermission(this)) {
            watchRow.removeAllViews();
            shelf.setVisibility(View.GONE);
            depthClock.setShelfShown(false);
            return;
        }
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final List<TopShelf.Program> programs = TopShelf.loadWatchNext(MainActivity.this, 10);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || heavyReleased) return;
                        if (programs.isEmpty()) {
                            watchRow.removeAllViews();
                            shelf.setVisibility(View.GONE);
                            depthClock.setShelfShown(false);
                        } else {
                            buildWatchNextShelf(programs);
                        }
                    }
                });
            }
        });
    }

    private void buildWatchNextShelf(List<TopShelf.Program> programs) {
        watchRow.removeAllViews();
        for (int i = 0; i < programs.size(); i++) {
            final TopShelf.Program p = programs.get(i);
            TopShelf.ProgramTile tile = new TopShelf.ProgramTile(this, p);
            tile.setFocusCallback(new TopShelf.ProgramTile.FocusCallback() {
                @Override
                public void onProgramFocused(TopShelf.ProgramTile t) {
                    glow.setColor(t.program.accent);
                    depthClock.setFocusAccent(t.program.accent, true);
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
        shelf.setVisibility(View.VISIBLE);
        depthClock.setShelfShown(true);
    }

    private void launchTile(AppTile t) {
        if (t.art.isAllApps()) {
            openAllApps();
            return;
        }
        if (t.launch == null) return;
        prefs.recordLaunch(t.pkg, Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
        if (fxTier != Prefs.FX_LITE) {
            content.animate().alpha(0.75f).scaleX(0.97f).scaleY(0.97f).setDuration(160L).start();
        }
        try {
            View card = t.cardView();
            ActivityOptions opts = ActivityOptions.makeScaleUpAnimation(
                    card, 0, 0, card.getWidth(), card.getHeight());
            startActivity(t.launch, opts.toBundle());
        } catch (Exception e) {
            try {
                startActivity(t.launch);
            } catch (Exception ignored) {
                content.setAlpha(1f);
                content.setScaleX(1f);
                content.setScaleY(1f);
            }
        }
    }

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
        items.add(new ActionSheet.Item(Glyphs.OPEN, "Open", new Runnable() {
            @Override public void run() { launchTile(t); }
        }));
        if (t.kind == AppTile.KIND_DOCK && dockDeck.currentRowIndex() == 0 && stack.isEmpty()) {
            items.add(new ActionSheet.Item(Glyphs.MOVE, "Move in Favorites", new Runnable() {
                @Override public void run() { beginReorder(t); }
            }));
        }
        items.add(new ActionSheet.Item(Glyphs.STAR, inDock ? "Remove from Favorites" : "Add to Favorites", new Runnable() {
            @Override public void run() { setInDock(pkg, !dockContains(pkg)); }
        }));
        items.add(new ActionSheet.Item(Glyphs.RENAME, "Rename app", new Runnable() {
            @Override public void run() { showRenameDialog(pkg, t.art.label); }
        }));
        items.add(new ActionSheet.Item(Glyphs.POWER, isBootApp ? "Disable launch on boot" : "Launch on TV boot", new Runnable() {
            @Override
            public void run() {
                boolean turnOn = !pkg.equals(prefs.bootApp());
                prefs.setBootApp(turnOn ? pkg : "");
                Toast.makeText(MainActivity.this,
                        turnOn ? t.art.label + " will open on boot" : "Boot auto-launch cleared",
                        Toast.LENGTH_SHORT).show();
            }
        }));
        items.add(new ActionSheet.Item(Glyphs.HIDE, isHidden ? "Unhide" : "Hide", new Runnable() {
            @Override public void run() { setHidden(pkg, !prefs.hidden().contains(pkg)); }
        }));
        items.add(new ActionSheet.Item(Glyphs.INFO, "App info", new Runnable() {
            @Override public void run() { openAppInfo(pkg); }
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
        Toast.makeText(this, in ? "Added to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
    }

    private void setHidden(String pkg, boolean hide) {
        Set<String> hidden = prefs.hidden();
        if (hide) hidden.add(pkg);
        else hidden.remove(pkg);
        prefs.setHidden(hidden);
        appsDirty = true;
        loadApps();
        if (allApps != null && allArts != null) rebuildGrid(pkg);
        Toast.makeText(this, hide ? "Hidden - restore via Launcher Settings" : "Unhidden", Toast.LENGTH_SHORT).show();
    }

    private void openAppInfo(String pkg) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "App info is not available here", Toast.LENGTH_SHORT).show();
        }
    }

    private void beginReorder(AppTile t) {
        Dock favDock = dockDeck.dockAt(0);
        if (favDock == null || !favDock.tiles().contains(t)) return;
        reorderTile = t;
        t.setGrabbed(true);
        t.requestFocus();
        updateStatusBadge();
    }

    private boolean handleReorderKey(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        Dock favDock = dockDeck.dockAt(0);
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (down && favDock != null) {
                int dir = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
                if (favDock.move(reorderTile, dir, favDock.count() - 2) && prefs.sounds()) {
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
        updateStatusBadge();
        Dock favDock = dockDeck.dockAt(0);
        if (favDock == null) return;
        ArrayList<String> shown = new ArrayList<>();
        for (AppTile t : favDock.tiles()) {
            if (!t.art.isAllApps()) shown.add(t.pkg);
        }
        ArrayList<String> merged = new ArrayList<>(shown);
        for (String p : prefs.dockOrder(Config.FAVORITES)) {
            if (!merged.contains(p)) merged.add(p);
        }
        prefs.setDockOrder(merged);
    }

    private final AllAppsScreen.Callbacks allAppsCallbacks = new AllAppsScreen.Callbacks() {
        @Override public void onLaunch(AppTile tile) { launchTile(tile); }
        @Override public void onMenu(AppTile tile) { showTileMenu(tile); }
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
                    public int compare(CardArt a, CardArt b) { return a.label.compareToIgnoreCase(b.label); }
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

    // ================================================================== screensavers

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

    private void showSaver(int style) {
        if (saver != null) return;
        saver = new SaverScene(this, style, prefs.livingArtMode(), prefs.livingArtGallery(), prefs.watchFinish());
        saver.setArtChangeListener(new SaverScene.ArtChangeListener() {
            @Override
            public void onArtChanged(int mode, int gallery) {
                prefs.setLivingArtMode(mode);
                prefs.setLivingArtGallery(gallery);
            }
        });
        saver.setLayers(backdrop.wall, backdrop.fg, backdrop.clouds);
        saver.setAlpha(0f);
        root.addView(saver, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        saver.animate().alpha(1f).setDuration(680).start();
        content.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        depthFg.setRunning(false);
        dynamicFxLayer.setRunning(false);
        saver.start();
    }

    private void hideSaver() {
        if (saver == null) return;
        saver.animate().cancel();
        saver.stop();
        root.removeView(saver);
        saver = null;
        if (stack.isEmpty()) content.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (started) {
            depthFg.setRunning(true);
            if (stack.isEmpty()) dynamicFxLayer.setRunning(true);
        }
        scheduleIdle();
    }

    private final Runnable sleepRunnable = new Runnable() {
        @Override
        public void run() {
            sleepEndAtMs = 0L;
            sleepOptionIdx = 0;
            updateStatusBadge();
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
        updateStatusBadge();
    }

    private String sleepLabel() {
        if (sleepEndAtMs <= System.currentTimeMillis()) return "Off";
        long rem = Math.max(1L, (sleepEndAtMs - System.currentTimeMillis() + 59999L) / 60000L);
        return rem + " min left";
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
                            backdrop.set(r.wall, r.blur, r.fg, r.clouds,
                                    r.accentPrimary, r.accentSecondary, r.dynamicFx, r.reactsToFocusApp, animate);
                            depthClock.onWallpaperUpdated();
                            dynamicFxLayer.invalidate();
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
                        weatherCloudPct = d.cloudPct;
                        if (prefs.weatherOn()) depthClock.setWeather(d.summary);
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
        if (prefs.rotateMin() > 0) main.postDelayed(rotateRunnable, prefs.rotateMin() * 60000L);
    }

    private void stepWallpaper(int dir) {
        stepWallpaperSilent(dir);
        Toast.makeText(this, currentSceneName(), Toast.LENGTH_SHORT).show();
    }

    private void stepWallpaperSilent(int dir) {
        int src = prefs.wallSource();
        if (src == Prefs.SRC_DYNAMIC_WORLDS) {
            prefs.setDepthScene(Math.floorMod(prefs.depthScene() + dir, DepthScenes.NAMES.length));
        } else if (src == Prefs.SRC_CURATED_UHD) {
            prefs.setCuratedIndex(Math.floorMod(prefs.curatedIndex() + dir, OnlineWallpapers.CURATED.length));
        } else if (src == Prefs.SRC_DAILY_BING) {
            prefs.setDailyIndex(Math.floorMod(prefs.dailyIndex() + dir, 14));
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
        if (src == Prefs.SRC_DYNAMIC_WORLDS) return DepthScenes.nameOf(prefs.depthScene());
        if (src == Prefs.SRC_CURATED_UHD) return OnlineWallpapers.CURATED[Math.floorMod(prefs.curatedIndex(), OnlineWallpapers.CURATED.length)].title;
        if (src == Prefs.SRC_DAILY_BING) return OnlineWallpapers.currentTitle();
        return "My Photos";
    }

    // ================================================================== status, Now Playing & Control Center

    private final NowPlayingService.Listener nowPlayingListener = new NowPlayingService.Listener() {
        @Override
        public void onNowPlayingChanged(final NowPlayingService.Track track) {
            main.post(new Runnable() {
                @Override
                public void run() { updateNowPlayingPill(track); }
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
            String txt = track.artist != null && !track.artist.isEmpty()
                    ? track.title + " \u00B7 " + track.artist : track.title;
            pillNowPlaying.setLabel(txt);
            pillNowPlaying.setDotColor(track.playing ? 0xFF38BDF8 : 0x88FFFFFF);
            pillNowPlaying.setVisibility(View.VISIBLE);
        }
    }

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateGreetingAndClock();
            refreshWifiPill();
            updateStatusBadge();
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
                try { Thread.sleep(900); } catch (InterruptedException ignored) {}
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
        String status = SystemInfo.network(this) + "   \u00B7   " + SystemInfo.availMb(this) + " MB free";
        List<TvInputs.Input> inputs = TvInputs.list(this);
        NowPlayingService.Track track = NowPlayingService.queryActive(this);
        String dimLbl = DIMMER_LABELS[Math.floorMod(prefs.dimmerLevel(), DIMMER_LABELS.length)];
        String stretchLbl = STRETCH_NAMES[Math.floorMod(prefs.clockStretch(), STRETCH_NAMES.length)];
        String labelModeLbl = LABEL_MODE_NAMES[Math.floorMod(prefs.labelMode(), LABEL_MODE_NAMES.length)];
        String artLbl = LivingArtView.MODE_NAMES[Math.floorMod(prefs.livingArtMode(), LivingArtView.MODE_NAMES.length)];

        ControlCenter cc = new ControlCenter(
                this, backdrop, status, sleepLabel(), dimLbl, currentSourceName(),
                currentSceneName(), stretchLbl, labelModeLbl, prefs.depthMask(), artLbl, inputs, track,
                new ControlCenter.Callbacks() {
                    @Override
                    public void onSwitchInput(TvInputs.Input input) {
                        if (!TvInputs.switchTo(MainActivity.this, input)) {
                            Toast.makeText(MainActivity.this, "Cannot open " + input.label, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override public void onCycleSleepTimer() { cycleSleepTimer(); }

                    @Override
                    public void onCycleDimmer() {
                        int next = (prefs.dimmerLevel() + 1) % DIMMER_ALPHA.length;
                        prefs.setDimmerLevel(next);
                        applyDimmer();
                        Toast.makeText(MainActivity.this, "Night dimmer: " + DIMMER_LABELS[next], Toast.LENGTH_SHORT).show();
                    }

                    @Override public void onNextWallpaper() { stepWallpaper(1); }

                    @Override
                    public void onCycleWallSource() {
                        int next = (prefs.wallSource() + 1) % SOURCE_NAMES.length;
                        prefs.setWallSource(next);
                        loadWallpaper(true);
                        scheduleRotation();
                        Toast.makeText(MainActivity.this, "Gallery: " + SOURCE_NAMES[next], Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onCycleClockStretch() {
                        int next = (prefs.clockStretch() + 1) % STRETCH_NAMES.length;
                        prefs.setClockStretch(next);
                        applyDepthVisualSettings();
                        Toast.makeText(MainActivity.this, "Clock: " + STRETCH_NAMES[next], Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onCycleLabelMode() {
                        int next = (prefs.labelMode() + 1) % LABEL_MODE_NAMES.length;
                        prefs.setLabelMode(next);
                        appsDirty = true;
                        loadApps();
                        Toast.makeText(MainActivity.this, "App Names: " + LABEL_MODE_NAMES[next], Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onToggleDepthClouds() {
                        prefs.setDepthMask(!prefs.depthMask());
                        applyDepthVisualSettings();
                        loadWallpaper(true);
                    }

                    @Override public void onLaunchLivingArt() { showSaver(Prefs.SAVER_LIVING_ART); }

                    @Override
                    public void onCycleLivingArtMode() {
                        int next = (prefs.livingArtMode() + 1) % LivingArtView.MODE_NAMES.length;
                        prefs.setLivingArtMode(next);
                        prefs.setSaverStyle(Prefs.SAVER_LIVING_ART);
                        showSaver(Prefs.SAVER_LIVING_ART);
                    }

                    @Override public void onOpenAllAppsGrid() { openAllApps(); }
                    @Override public void onFreeRam() { freeMemoryNow(); }

                    @Override
                    public void onNowPlayingToggle() {
                        NowPlayingService.togglePlayPause(MainActivity.this);
                        main.postDelayed(new Runnable() { @Override public void run() { refreshNowPlaying(); } }, 350L);
                    }

                    @Override
                    public void onNowPlayingNext() {
                        NowPlayingService.skipNext(MainActivity.this);
                        main.postDelayed(new Runnable() { @Override public void run() { refreshNowPlaying(); } }, 500L);
                    }

                    @Override public void onOpenWifi() { openActionSetting(Settings.ACTION_WIFI_SETTINGS); }
                    @Override public void onOpenBluetooth() { openActionSetting(Settings.ACTION_BLUETOOTH_SETTINGS); }
                    @Override public void onOpenDisplay() { openActionSetting(Settings.ACTION_DISPLAY_SETTINGS); }
                    @Override public void onOpenLauncherSettings() { openLauncherSettings(); }
                    @Override public void onOpenAndroidSettings() { openSettings(); }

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

    // ================================================================== launcher settings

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

        String[] curatedNames = new String[OnlineWallpapers.CURATED.length];
        for (int i = 0; i < curatedNames.length; i++) curatedNames[i] = OnlineWallpapers.CURATED[i].title;

        String[] cityNames = new String[Config.CITIES.length];
        for (int i = 0; i < cityNames.length; i++) cityNames[i] = Config.CITIES[i].name;

        String[] onOff = {"On", "Off"};

        ArrayList<SettingsSheet.Setting> s = new ArrayList<>();

        s.add(SettingsSheet.Setting.section("3D Dynamic & Fictional Screensavers"));
        s.add(new SettingsSheet.Setting("Screensaver Mode",
                new String[]{"3D Living Installations", "Depth Aerial", "3D Tourbillon Watch", "OLED Drift Clock"},
                Math.floorMod(prefs.saverStyle(), 4),
                new SettingsSheet.OnChange() {
                    @Override public void onChange(int i) { prefs.setSaverStyle(i); }
                }));
        s.add(new SettingsSheet.Setting("Active 3D Screensaver",
                LivingArtView.MODE_NAMES,
                Math.floorMod(prefs.livingArtMode(), LivingArtView.MODE_NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override public void onChange(int i) { prefs.setLivingArtMode(i); }
                }));
        s.add(new SettingsSheet.Setting("Screensaver Lighting Mood",
                LivingArtView.GALLERY_NAMES,
                Math.floorMod(prefs.livingArtGallery(), LivingArtView.GALLERY_NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override public void onChange(int i) { prefs.setLivingArtGallery(i); }
                }));
        s.add(new SettingsSheet.Setting("Screensaver Idle Delay",
                new String[]{"Never", "2 min", "5 min", "10 min", "15 min", "30 min"},
                indexOf(saverVals, prefs.saverMin()),
                new SettingsSheet.OnChange() {
                    @Override public void onChange(int i) { prefs.setSaverMin(saverVals[i]); }
                }));
        s.add(SettingsSheet.Setting.action("Launch Screensaver Now", new Runnable() {
            @Override
            public void run() {
                if (!stack.isEmpty()) {
                    stack.get(stack.size() - 1).overlay.close(new Runnable() {
                        @Override public void run() { showSaver(prefs.saverStyle()); }
                    });
                }
            }
        }));

        s.add(SettingsSheet.Setting.section("Dynamic Layered Wallpapers & Reactive Clock"));
        s.add(new SettingsSheet.Setting("Wallpaper Gallery",
                SOURCE_NAMES, Math.floorMod(prefs.wallSource(), SOURCE_NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setWallSource(i);
                        loadWallpaper(true);
                        scheduleRotation();
                    }
                }));
        s.add(new SettingsSheet.Setting("Dynamic Layered World (8 Worlds)",
                DepthScenes.NAMES, Math.floorMod(prefs.depthScene(), DepthScenes.NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setDepthScene(i);
                        prefs.setWallSource(Prefs.SRC_DYNAMIC_WORLDS);
                        loadWallpaper(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Curated UHD Depth Photo (12 Picks)",
                curatedNames, Math.floorMod(prefs.curatedIndex(), curatedNames.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setCuratedIndex(i);
                        prefs.setWallSource(Prefs.SRC_CURATED_UHD);
                        loadWallpaper(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Reactive Glass Clock Tint & Pulse",
                onOff, prefs.reactiveClock() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setReactiveClock(i == 0);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("Live Wallpaper Ambient Motion",
                onOff, prefs.dynamicAmbientFx() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setDynamicAmbientFx(i == 0);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("Depth Occlusion & Clouds",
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
        s.add(new SettingsSheet.Setting("Clock Height / Stretch",
                STRETCH_NAMES, Math.floorMod(prefs.clockStretch(), STRETCH_NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setClockStretch(i);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("Clock Typography & Glass",
                new String[]{"Display Liquid Glass", "Lato Light Glass", "Editorial Serif Glass", "Crisp Solid"},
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

        s.add(SettingsSheet.Setting.section("Dock, Smoothness & Motion"));
        s.add(new SettingsSheet.Setting("App Names under Icons",
                LABEL_MODE_NAMES, Math.floorMod(prefs.labelMode(), LABEL_MODE_NAMES.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setLabelMode(i);
                        appsDirty = true;
                        loadApps();
                    }
                }));
        s.add(new SettingsSheet.Setting("Effects & Performance",
                new String[]{"Full (3D Tilt)", "Balanced (60fps)", "Lite"},
                fxTier,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        fxTier = i;
                        prefs.setEffectsTier(i);
                        for (AppTile t : dockDeck.allTiles()) t.setEffectsTier(fxTier);
                        glow.setOn(prefs.glow() && fxTier != Prefs.FX_LITE);
                        applyDepthVisualSettings();
                    }
                }));
        s.add(new SettingsSheet.Setting("2D Depth Camera Parallax",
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
                    @Override public void onChange(int i) { prefs.setVolumeOverlay(i == 0); }
                }));
        s.add(new SettingsSheet.Setting("Click Sounds",
                onOff, prefs.sounds() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override public void onChange(int i) { prefs.setSounds(i == 0); }
                }));

        s.add(SettingsSheet.Setting.section("Weather, Layout & System"));
        s.add(new SettingsSheet.Setting("Live Weather",
                onOff, prefs.weatherOn() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setWeatherOn(i == 0);
                        refreshWeather(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Location (Weather)",
                cityNames, Math.floorMod(prefs.cityIndex(), cityNames.length),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setCityIndex(i);
                        refreshWeather(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Middle Shelf Layout",
                new String[]{"Inside Dock Rows (Minimal Sky)", "Continue Watching Above Dock", "Hidden"},
                Math.floorMod(prefs.topShelfMode(), 3),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setTopShelfMode(i);
                        appsDirty = true;
                        loadApps();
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
                    @Override public void onChange(int i) { prefs.setShowHidden(i == 0); }
                }));
        s.add(SettingsSheet.Setting.action("Reset Favorites, Hidden & Boot App", new Runnable() {
            @Override
            public void run() {
                prefs.resetDock();
                appsDirty = true;
                loadApps();
                Toast.makeText(MainActivity.this, "Dock reset", Toast.LENGTH_SHORT).show();
            }
        }));
        s.add(SettingsSheet.Setting.action("Open Android TV Settings", new Runnable() {
            @Override public void run() { openSettings(); }
        }));

        SettingsSheet sheet = new SettingsSheet(this, backdrop, "Launcher Settings", s);
        pushOverlay(sheet, orbLauncherSettings);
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
                try { startActivity(i); } catch (Exception ignored) {}
            }
        }
    }
}
