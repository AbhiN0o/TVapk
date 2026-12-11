package com.dhruv.tvhome;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Dhruv Home - milestone 2.
 *
 * Light by design: no libraries, no services, no polling. Springs only run while
 * something moves, wallpaper + blur are baked once, receivers are passive, timers
 * only run while Home is on screen, and heavy bitmaps are dropped when Android
 * asks for memory.
 */
public class MainActivity extends Activity implements Overlay.Host {

    private static final String[] NO_PKGS = new String[0];

    private final Handler main = new Handler(Looper.getMainLooper());
    // Background worker with NO resident thread: it exits 15 s after the last job.
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(
            0, 1, 15, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    private Prefs prefs;
    private Backdrop backdrop;
    private FrameLayout root;
    private FrameLayout content;
    private GlowView glow;
    private GlassPanel panel;
    private Dock dock;
    private LinearLayout shelf;
    private TextView shelfTitle;
    private Dock shelfDock;
    private TextView greeting;
    private TextView hint;
    private Pill pillNet;
    private Pill pillRam;
    private Pill pillSettings;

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

    private boolean lite;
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

    // ================================================================== lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        prefs = new Prefs(this);
        lite = prefs.lite();
        backdrop = new Backdrop();
        buildUi();
        // The wallpaper layer is fully opaque, so the window background is just wasted overdraw.
        getWindow().setBackgroundDrawable(null);
        Wallpapers.photosDir(this); // make sure the photo folder exists for `adb push`

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        registerReceiver(packageReceiver, f);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        registerReceivers();
        updateGreeting();
        refreshStatus();
        if (heavyReleased) {
            heavyReleased = false;
            appsDirty = true;
        }
        glow.setOn(prefs.glow() && !lite);
        if (!backdrop.hasWallpaper()) {
            loadWallpaper(false);
        } else if (prefs.wallSource() == Prefs.SRC_DAYLIGHT) {
            loadWallpaper(true); // sky has moved on while we were away
        }
        if (appsDirty || dockTiles.isEmpty()) loadApps();
        else refreshShelf();
        scheduleRotation();
        scheduleIdle();
    }

    @Override
    protected void onStop() {
        super.onStop();
        started = false;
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
        // Home pressed (from an app or from Home itself): back to a clean first screen.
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
        // Only when we are NOT on screen and Android is really evicting (not on every app switch).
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
        wallGen++; // drop any wallpaper still being generated
        closeOverlaysNow();
        backdrop.clear();
        panel.releaseShaders();
        dock.clearTiles();
        shelfDock.clearTiles();
        dockTiles.clear();
        shelfTiles.clear();
        artCache.clear();
        AppTile.releaseShared();
        GlowView.releaseShared();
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
        // A launcher never "goes back" out of Home.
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

        // Screensaver: any key wakes it and is swallowed.
        if (saver != null) {
            if (down) hideSaver();
            return true;
        }
        // Reorder mode owns the D-pad until you press OK / Back.
        if (reorderTile != null && isNavKey(code)) {
            return handleReorderKey(e);
        }

        int dx = 0;
        int dy = 0;
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) dx = -1;
        else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) dx = 1;
        else if (code == KeyEvent.KEYCODE_DPAD_UP) dy = -1;
        else if (code == KeyEvent.KEYCODE_DPAD_DOWN) dy = 1;

        boolean dpad = down && (dx != 0 || dy != 0);
        if (dpad) {
            AppTile.dirX = dx; // tiles read this to lean the right way on arrival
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
                    openAllApps(); // pressing Down past the dock opens All Apps
                } else {
                    long now = System.currentTimeMillis();
                    if (now - lastBumpAt > 350) { // rubber-band nudge at the edge
                        lastBumpAt = now;
                        t.bump(dx, dy);
                    }
                }
            }
        }
        return handled;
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
        root.addView(new WallpaperLayer(this, backdrop), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        glow = new GlowView(this);
        root.addView(glow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content = new FrameLayout(this);
        content.setClipChildren(false);
        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- greeting + big clock + date (top left) ----
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);

        greeting = new TextView(this);
        style(greeting, 36f, 0xDDFFFFFF);
        header.addView(greeting);

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("H:mm");
        style(clock, 180f, 0xFFFFFFFF);
        clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.u(6);
        header.addView(clock, clp);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        style(date, 36f, 0xCCFFFFFF);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.u(2);
        header.addView(date, dlp);

        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT);
        hlp.leftMargin = Ui.u(96);
        hlp.topMargin = Ui.u(56);
        content.addView(header, hlp);

        // ---- quick actions (top right) ----
        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pillNet = new Pill(this, "Wi-Fi");
        pillRam = new Pill(this, "RAM");
        pillSettings = new Pill(this, "Settings");
        Pill[] all = {pillNet, pillRam, pillSettings};
        for (int i = 0; i < all.length; i++) {
            all[i].setId(View.generateViewId());
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = Ui.u(20);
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
        pillNet.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openNetworkSettings();
            }
        });
        pillRam.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                freeMemoryNow();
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
        plp.topMargin = Ui.u(70);
        plp.rightMargin = Ui.u(96);
        content.addView(pills, plp);

        // ---- shelf: recent / suggested apps above the dock ----
        shelf = new LinearLayout(this);
        shelf.setOrientation(LinearLayout.VERTICAL);
        shelfTitle = new TextView(this);
        style(shelfTitle, 30f, 0xCCFFFFFF);
        LinearLayout.LayoutParams stl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stl.leftMargin = Ui.u(104); // lines up with the first dock card
        stl.bottomMargin = Ui.u(6);
        shelf.addView(shelfTitle, stl);
        shelfDock = new Dock(this, 240, 32, 48, 48, 26, 60);
        LinearLayout.LayoutParams sdl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(232));
        sdl.leftMargin = Ui.u(56);
        sdl.rightMargin = Ui.u(56);
        shelf.addView(shelfDock, sdl);
        FrameLayout.LayoutParams shl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        shl.bottomMargin = Ui.u(394);
        shelf.setVisibility(View.GONE);
        content.addView(shelf, shl);

        // ---- frosted dock (bottom) ----
        panel = new GlassPanel(this, backdrop, Ui.uf(48f));
        dock = new Dock(this, 320, 40, 56, 56, 40, 100);
        panel.addView(dock, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(330), Gravity.BOTTOM);
        glp.leftMargin = Ui.u(48);
        glp.rightMargin = Ui.u(48);
        glp.bottomMargin = Ui.u(44);
        content.addView(panel, glp);

        // ---- one-line hint under the dock ----
        hint = new TextView(this);
        hint.setTextColor(0x88FFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(22f));
        hint.setIncludeFontPadding(false);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hl.bottomMargin = Ui.u(10);
        content.addView(hint, hl);
        resetHint();

        setContentView(root);
        updateGreeting();
    }

    private void style(TextView t, float designPx, int color) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(designPx));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setShadowLayer(Ui.uf(12f), 0f, Ui.uf(2f), 0x66000000);
    }

    private void resetHint() {
        hint.setText("Down: all apps      Hold OK: options");
    }

    private void updateGreeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String g = h < 12 ? "Good morning" : (h < 17 ? "Good afternoon" : "Good evening");
        if (Config.NAME != null && !Config.NAME.isEmpty()) g += ", " + Config.NAME;
        greeting.setText(g);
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
        if (shelf.getVisibility() == View.VISIBLE && !shelfTiles.isEmpty()) {
            shelfTiles.get(0).requestFocus();
        } else {
            focusDock();
        }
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

    /** Remove every overlay immediately (Home pressed, memory trim). */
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
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final List<CardArt> arts = CardArt.loadAll(pm, want, 320);
                final CardArt all = CardArt.allApps(320);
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
        if (heavyReleased) { // trimmed while loading: drop it, onStart will reload
            appsDirty = true;
            return;
        }
        if (reorderTile != null) {
            reorderTile = null;
            resetHint();
        }
        dockTiles.clear();
        for (CardArt a : arts) {
            artCache.put(a.pkg, a);
            dockTiles.add(makeTile(a, AppTile.KIND_DOCK, 320));
        }
        dockTiles.add(makeTile(allCard, AppTile.KIND_DOCK, 320));
        dock.setTiles(dockTiles);

        // First load, or the focused tile was just replaced: put focus back on the dock.
        if (stack.isEmpty() && (!initialFocusDone || getCurrentFocus() == null)) {
            initialFocusDone = true;
            dock.post(new Runnable() {
                @Override
                public void run() {
                    if (!destroyed && stack.isEmpty()) focusDock();
                }
            });
        }
        refreshShelf();
        if (reloadAfter) {
            reloadAfter = false;
            loadApps();
        }
    }

    private AppTile makeTile(CardArt a, int kind, int designW) {
        AppTile t = new AppTile(this, a, lite, designW);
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

    // ---- shelf (recent / suggested) ----

    private void refreshShelf() {
        if (heavyReleased || destroyed) return;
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
            buildShelf(list, fromRecents);
            return;
        }
        final PackageManager pm = getPackageManager();
        final List<String> toLoad = missing;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final List<CardArt> arts = CardArt.loadAll(pm, toLoad, 320);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || heavyReleased) return;
                        for (CardArt a : arts) artCache.put(a.pkg, a);
                        buildShelf(list, fromRecents);
                    }
                });
            }
        });
    }

    private void buildShelf(List<String> pkgs, boolean fromRecents) {
        shelfTiles.clear();
        for (String p : pkgs) {
            CardArt a = artCache.get(p);
            if (a != null) shelfTiles.add(makeTile(a, AppTile.KIND_SHELF, 240));
        }
        if (shelfTiles.isEmpty()) {
            shelfDock.clearTiles();
            shelf.setVisibility(View.GONE);
            return;
        }
        shelfTitle.setText(fromRecents ? "Recent" : "Suggested for now");
        shelfDock.setTiles(shelfTiles);
        shelf.setVisibility(View.VISIBLE);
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
                // App vanished or can't be started: stay on Home.
            }
        }
    }

    // ---- hold-OK menu ----

    private boolean dockContains(String pkg) {
        return prefs.dockOrder(Config.FAVORITES).contains(pkg);
    }

    private void showTileMenu(final AppTile t) {
        if (t.art.isAllApps() || !stack.isEmpty() && allApps == null) return;
        final String pkg = t.pkg;
        boolean inDock = dockContains(pkg);
        boolean isHidden = prefs.hidden().contains(pkg);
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
        if (inDock) {
            items.add(new ActionSheet.Item("Remove from dock", new Runnable() {
                @Override
                public void run() {
                    setInDock(pkg, false);
                }
            }));
        } else {
            items.add(new ActionSheet.Item("Add to dock", new Runnable() {
                @Override
                public void run() {
                    setInDock(pkg, true);
                }
            }));
        }
        if (t.kind == AppTile.KIND_SHELF) {
            items.add(new ActionSheet.Item("Remove from Recent", new Runnable() {
                @Override
                public void run() {
                    prefs.removeRecent(pkg);
                    refreshShelf();
                }
            }));
        }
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
        Toast.makeText(this, hide ? "Hidden - restore via Settings > Show hidden apps"
                : "Unhidden", Toast.LENGTH_SHORT).show();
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
        hint.setText("Left / Right: move      OK: place it");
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
        return true; // swallow every navigation key while moving a tile
    }

    private void endReorder() {
        if (reorderTile == null) return;
        reorderTile.setGrabbed(false);
        reorderTile = null;
        resetHint();
        // Save the new order, keeping hidden / uninstalled apps where they were (at the end).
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
        worker.execute(new Runnable() {
            @Override
            public void run() {
                List<String> pkgs = AppList.launchable(pm, self);
                final List<CardArt> arts = CardArt.loadAll(pm, pkgs, 240);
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
        allApps.setApps(shown, hidden, lite, focusPkg);
    }

    // ================================================================== screensaver

    private final Runnable idleRunnable = new Runnable() {
        @Override
        public void run() {
            if (started && stack.isEmpty() && saver == null && reorderTile == null) showSaver();
        }
    };

    private void scheduleIdle() {
        main.removeCallbacks(idleRunnable);
        int min = prefs.saverMin();
        if (started && min > 0 && stack.isEmpty() && saver == null) {
            main.postDelayed(idleRunnable, min * 60000L);
        }
    }

    private void showSaver() {
        if (saver != null) return;
        saver = new SaverScene(this, prefs.saverStyle());
        if (backdrop.wall != null) saver.setWallpaper(backdrop.wall);
        saver.setAlpha(0f);
        root.addView(saver, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        saver.animate().alpha(1f).setDuration(900).start();
        content.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        saver.start();
    }

    private void hideSaver() {
        if (saver == null) return;
        saver.animate().cancel();
        saver.stop();
        root.removeView(saver);
        saver = null;
        if (stack.isEmpty()) content.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        scheduleIdle();
    }

    // ================================================================== wallpaper

    private void loadWallpaper(final boolean animate) {
        final int gen = ++wallGen;
        final Prefs p = prefs;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final Bitmap wall = Wallpapers.renderCurrent(MainActivity.this, p,
                            Config.LATITUDE, Config.LONGITUDE, Wallpapers.WALL_W, Wallpapers.WALL_H);
                    final Bitmap blur = Wallpapers.blur(wall);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || heavyReleased || gen != wallGen) return;
                            backdrop.set(wall, blur, animate);
                        }
                    });
                } catch (Throwable ignored) {
                    // Out of memory etc.: keep whatever is showing.
                }
            }
        });
    }

    private final Runnable rotateRunnable = new Runnable() {
        @Override
        public void run() {
            advanceWallpaper();
            scheduleRotation();
        }
    };

    /** Daylight refreshes every 10 min; other sources change every N minutes if you asked for that. */
    private void scheduleRotation() {
        main.removeCallbacks(rotateRunnable);
        if (!started) return;
        long delay = 0L;
        if (prefs.wallSource() == Prefs.SRC_DAYLIGHT) delay = 10 * 60000L;
        else if (prefs.rotateMin() > 0) delay = prefs.rotateMin() * 60000L;
        if (delay > 0L) main.postDelayed(rotateRunnable, delay);
    }

    private void advanceWallpaper() {
        int src = prefs.wallSource();
        if (src == Prefs.SRC_THEMES) {
            prefs.setTheme((prefs.theme() + 1) % Wallpapers.THEMES.length);
        } else if (src == Prefs.SRC_PHOTOS) {
            prefs.setPhotoIndex(prefs.photoIndex() + 1);
        }
        loadWallpaper(true);
    }

    // ================================================================== status pills

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateGreeting();
            refreshStatus();
        }
    };

    private final Runnable statusRunnable = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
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
        registerReceiver(statusReceiver, f);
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

    private void refreshStatus() {
        if (pillNet == null) return;
        pillNet.setText(SystemInfo.network(this));
        pillRam.setText("RAM " + SystemInfo.availMb(this) + " MB free");
    }

    private void freeMemoryNow() {
        final long before = SystemInfo.availMb(this);
        pillRam.setText("Cleaning\u2026");
        final PackageManager pm = getPackageManager();
        final Context app = getApplicationContext();
        final String self = getPackageName();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                List<String> pkgs = AppList.launchable(pm, self);
                SystemInfo.freeMemory(app, pkgs);
                try {
                    Thread.sleep(900); // kills are asynchronous; give Android a moment
                } catch (InterruptedException ignored) {
                }
                final long after = SystemInfo.availMb(app);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) return;
                        long freed = Math.max(0L, after - before);
                        pillRam.setText(freed > 0 ? "Freed " + freed + " MB" : "Already lean");
                        main.removeCallbacks(statusRunnable);
                        main.postDelayed(statusRunnable, 3500);
                    }
                });
            }
        });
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
        String[] onOff = {"On", "Off"};

        ArrayList<SettingsSheet.Setting> s = new ArrayList<>();
        s.add(new SettingsSheet.Setting("Wallpaper",
                new String[]{"Themes", "Daylight sky", "My photos"}, prefs.wallSource(),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setWallSource(i);
                        loadWallpaper(true);
                        scheduleRotation();
                    }
                }));
        s.add(new SettingsSheet.Setting("Theme", themeNames, prefs.theme(),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setTheme(i);
                        if (prefs.wallSource() == Prefs.SRC_THEMES) loadWallpaper(true);
                    }
                }));
        s.add(new SettingsSheet.Setting("Change wallpaper automatically",
                new String[]{"Never", "Every 5 min", "Every 15 min", "Every 30 min", "Every hour"},
                indexOf(rotVals, prefs.rotateMin()),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setRotateMin(rotVals[i]);
                        scheduleRotation();
                    }
                }));
        s.add(new SettingsSheet.Setting("Effects", new String[]{"Full", "Lite"}, lite ? 1 : 0,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        lite = i == 1;
                        prefs.setLite(lite);
                        for (AppTile t : dockTiles) t.setLite(lite);
                        for (AppTile t : shelfTiles) t.setLite(lite);
                        glow.setOn(prefs.glow() && !lite);
                    }
                }));
        s.add(new SettingsSheet.Setting("Ambient glow", onOff, prefs.glow() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setGlow(i == 0);
                        glow.setOn(prefs.glow() && !lite);
                    }
                }));
        s.add(new SettingsSheet.Setting("Click sounds", onOff, prefs.sounds() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setSounds(i == 0);
                    }
                }));
        s.add(new SettingsSheet.Setting("Screensaver after",
                new String[]{"Never", "2 min", "5 min", "10 min", "15 min", "30 min"},
                indexOf(saverVals, prefs.saverMin()),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setSaverMin(saverVals[i]);
                    }
                }));
        s.add(new SettingsSheet.Setting("Screensaver style",
                new String[]{"Drift clock", "Ambient"}, prefs.saverStyle(),
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setSaverStyle(i);
                    }
                }));
        s.add(new SettingsSheet.Setting("Show hidden apps in All Apps", onOff, prefs.showHidden() ? 0 : 1,
                new SettingsSheet.OnChange() {
                    @Override
                    public void onChange(int i) {
                        prefs.setShowHidden(i == 0);
                    }
                }));
        s.add(SettingsSheet.Setting.action("Preview screensaver", new Runnable() {
            @Override
            public void run() {
                // run after the sheet has closed
                if (!stack.isEmpty()) {
                    stack.get(stack.size() - 1).overlay.close(new Runnable() {
                        @Override
                        public void run() {
                            showSaver();
                        }
                    });
                }
            }
        }));
        s.add(SettingsSheet.Setting.action("Reset dock and hidden apps", new Runnable() {
            @Override
            public void run() {
                prefs.resetDock();
                appsDirty = true;
                loadApps();
                Toast.makeText(MainActivity.this, "Dock reset", Toast.LENGTH_SHORT).show();
            }
        }));
        s.add(SettingsSheet.Setting.action("Android settings", new Runnable() {
            @Override
            public void run() {
                openSettings();
            }
        }));
        int photos = Wallpapers.photoFiles(this).length;
        SettingsSheet sheet = new SettingsSheet(this, backdrop,
                "Settings   \u00B7   " + photos + " photo" + (photos == 1 ? "" : "s") + " in wallpaper folder", s);
        pushOverlay(sheet, pillSettings);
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

    private void openNetworkSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            openSettings();
        }
    }
}
