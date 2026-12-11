package com.dhruv.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything the launcher remembers (SharedPreferences). Small and local. */
final class Prefs {

    static final int SRC_DAILY_UHD = 0;
    static final int SRC_DEPTH = 1;
    static final int SRC_THEMES = 2;
    static final int SRC_PHOTOS = 3;

    static final int FX_FULL = 0;
    static final int FX_BALANCED = 1;
    static final int FX_LITE = 2;

    static final int CLOCK_LIQUID_GLASS = 0;
    static final int CLOCK_ULTRA_THIN = 1;
    static final int CLOCK_EDITORIAL = 2;
    static final int CLOCK_CRISP = 3;

    static final int STRETCH_IOS26 = 0;      // Signature iOS 26 elongated tall glass clock!
    static final int STRETCH_ULTRA_TALL = 1; // Full-sky dramatic tall statement clock
    static final int STRETCH_CLASSIC = 2;    // Standard proportions

    static final int LAYOUT_CENTER_DEPTH = 0;
    static final int LAYOUT_TOP_LEFT = 1;

    static final int SHELF_IN_DOCK = 0;      // Clean unobstructed sky for giant iOS 26 clock; Recent lives in Dock rows!
    static final int SHELF_WATCH_NEXT = 1;   // Show Watch Next / Recent floating row above the dock
    static final int SHELF_OFF = 2;          // Strictly no middle shelf

    static final int SAVER_KINETIC_3D = 0;   // 3D Real-World Kinetic Art Sculptures!
    static final int SAVER_DEPTH_AERIAL = 1;
    static final int SAVER_WATCH_3D = 2;     // Optional 3D Tourbillon Watch
    static final int SAVER_DRIFT_OLED = 3;
    static final int SAVER_AMBIENT_PAN = 4;

    private final SharedPreferences sp;
    private History history;

    Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("home", Context.MODE_PRIVATE);
    }

    // ---- wallpaper & depth ----
    int wallSource() { return sp.getInt("wallSourceV4", SRC_DAILY_UHD); }
    void setWallSource(int i) { sp.edit().putInt("wallSourceV4", i).apply(); }

    int dailyIndex() { return sp.getInt("dailyIndex", 0); }
    void setDailyIndex(int i) { sp.edit().putInt("dailyIndex", i).apply(); }

    int depthScene() { return sp.getInt("depthScene", 0); }
    void setDepthScene(int i) { sp.edit().putInt("depthScene", i).apply(); }

    int theme() { return sp.getInt("theme", 0); }
    void setTheme(int i) { sp.edit().putInt("theme", i).apply(); }

    int photoIndex() { return sp.getInt("photoIndex", 0); }
    void setPhotoIndex(int i) { sp.edit().putInt("photoIndex", i).apply(); }

    boolean depthMask() { return sp.getBoolean("depthMask", true); }
    void setDepthMask(boolean v) { sp.edit().putBoolean("depthMask", v).apply(); }

    boolean cloudDrift() { return sp.getBoolean("cloudDrift", true); }
    void setCloudDrift(boolean v) { sp.edit().putBoolean("cloudDrift", v).apply(); }

    boolean parallax() { return sp.getBoolean("parallax", true); }
    void setParallax(boolean v) { sp.edit().putBoolean("parallax", v).apply(); }

    int clockStyle() { return sp.getInt("clockStyle", CLOCK_LIQUID_GLASS); }
    void setClockStyle(int i) { sp.edit().putInt("clockStyle", i).apply(); }

    int clockStretch() { return sp.getInt("clockStretch", STRETCH_IOS26); }
    void setClockStretch(int i) { sp.edit().putInt("clockStretch", i).apply(); }

    int clockLayout() { return sp.getInt("clockLayout", LAYOUT_CENTER_DEPTH); }
    void setClockLayout(int i) { sp.edit().putInt("clockLayout", i).apply(); }

    int rotateMin() { return sp.getInt("rotateMin", 30); }
    void setRotateMin(int m) { sp.edit().putInt("rotateMin", m).apply(); }

    // ---- performance & look ----
    int effectsTier() {
        if (sp.contains("effectsTier")) return sp.getInt("effectsTier", FX_BALANCED);
        return sp.getBoolean("lite", false) ? FX_LITE : FX_BALANCED;
    }
    void setEffectsTier(int t) {
        sp.edit().putInt("effectsTier", t).putBoolean("lite", t == FX_LITE).apply();
    }

    boolean glow() { return sp.getBoolean("glow", true); }
    void setGlow(boolean v) { sp.edit().putBoolean("glow", v).apply(); }

    boolean sounds() { return sp.getBoolean("sounds", true); }
    void setSounds(boolean v) { sp.edit().putBoolean("sounds", v).apply(); }

    // ---- power features ----
    boolean weatherOn() { return sp.getBoolean("weatherOn", true); }
    void setWeatherOn(boolean v) { sp.edit().putBoolean("weatherOn", v).apply(); }

    int cityIndex() { return sp.getInt("cityIndex", 0); }
    void setCityIndex(int i) { sp.edit().putInt("cityIndex", i).apply(); }

    int topShelfMode() { return sp.getInt("topShelfModeV5", SHELF_IN_DOCK); }
    void setTopShelfMode(int m) { sp.edit().putInt("topShelfModeV5", m).apply(); }

    boolean volumeOverlay() { return sp.getBoolean("volumeOverlay", true); }
    void setVolumeOverlay(boolean v) { sp.edit().putBoolean("volumeOverlay", v).apply(); }

    int dimmerLevel() { return sp.getInt("dimmerLevel", 0); }
    void setDimmerLevel(int lvl) { sp.edit().putInt("dimmerLevel", lvl).apply(); }

    String bootApp() { return sp.getString("bootApp", ""); }
    void setBootApp(String pkg) { sp.edit().putString("bootApp", pkg == null ? "" : pkg).apply(); }

    // ---- 3D kinetic screensaver & optional watch ----
    int saverMin() { return sp.getInt("saverMin", 5); }
    void setSaverMin(int m) { sp.edit().putInt("saverMin", m).apply(); }

    int saverStyle() { return sp.getInt("saverStyleV5", SAVER_KINETIC_3D); }
    void setSaverStyle(int s) { sp.edit().putInt("saverStyleV5", s).apply(); }

    int kineticMode() { return sp.getInt("kineticMode", KineticTimeView.MODE_CLOCKCLOCK); }
    void setKineticMode(int m) { sp.edit().putInt("kineticMode", m).apply(); }

    int kineticFinish() { return sp.getInt("kineticFinish", 0); }
    void setKineticFinish(int f) { sp.edit().putInt("kineticFinish", f).apply(); }

    int watchFinish() { return sp.getInt("watchFinish", 0); }
    void setWatchFinish(int f) { sp.edit().putInt("watchFinish", f).apply(); }

    // ---- apps & custom names ----
    boolean showHidden() { return sp.getBoolean("showHidden", false); }
    void setShowHidden(boolean v) { sp.edit().putBoolean("showHidden", v).apply(); }

    String customLabel(String pkg) {
        return sp.getString("lbl_" + pkg, null);
    }

    void setCustomLabel(String pkg, String label) {
        if (label == null || label.trim().isEmpty()) {
            sp.edit().remove("lbl_" + pkg).apply();
        } else {
            sp.edit().putString("lbl_" + pkg, label.trim()).apply();
        }
    }

    Map<String, String> allCustomLabels() {
        HashMap<String, String> out = new HashMap<>();
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (e.getKey().startsWith("lbl_") && e.getValue() instanceof String) {
                out.put(e.getKey().substring(4), (String) e.getValue());
            }
        }
        return out;
    }

    ArrayList<String> dockOrder(String[] defaults) {
        String s = sp.getString("dock", null);
        if (s == null) return new ArrayList<>(Arrays.asList(defaults));
        ArrayList<String> out = new ArrayList<>();
        if (!s.isEmpty()) {
            for (String p : s.split(",")) {
                if (!p.isEmpty() && !out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    void setDockOrder(List<String> order) {
        StringBuilder sb = new StringBuilder();
        for (String p : order) {
            if (sb.length() > 0) sb.append(',');
            sb.append(p);
        }
        sp.edit().putString("dock", sb.toString()).apply();
    }

    void resetDock() {
        sp.edit().remove("dock").remove("hidden").remove("bootApp").apply();
    }

    Set<String> hidden() {
        return new HashSet<>(sp.getStringSet("hidden", new HashSet<String>()));
    }

    void setHidden(Set<String> set) {
        sp.edit().putStringSet("hidden", new HashSet<>(set)).apply();
    }

    // ---- history ----
    private History history() {
        if (history == null) history = History.parse(sp.getString("hist", ""), sp.getString("recent", ""));
        return history;
    }

    private void saveHistory() {
        sp.edit().putString("hist", history().serializeHistory())
                .putString("recent", history().serializeRecent()).apply();
    }

    void recordLaunch(String pkg, int hour) {
        history().record(pkg, hour);
        saveHistory();
    }

    List<String> recents(int max) { return history().recents(max); }

    void removeRecent(String pkg) {
        history().removeRecent(pkg);
        saveHistory();
    }

    List<String> suggested(int hour, int max, Set<String> exclude) {
        return history().suggested(hour, max, exclude);
    }
}
