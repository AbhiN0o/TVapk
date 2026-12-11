package com.dhruv.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Everything the launcher remembers (SharedPreferences). Small and local. */
final class Prefs {

    static final int SRC_THEMES = 0;
    static final int SRC_DAYLIGHT = 1;
    static final int SRC_PHOTOS = 2;

    private final SharedPreferences sp;
    private History history;

    Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("home", Context.MODE_PRIVATE);
    }

    // ---- look ----
    int theme() { return sp.getInt("theme", 0); }
    void setTheme(int i) { sp.edit().putInt("theme", i).apply(); }

    /** 0 themes, 1 daylight sky, 2 your photos. */
    int wallSource() { return sp.getInt("wallSource", SRC_THEMES); }
    void setWallSource(int i) { sp.edit().putInt("wallSource", i).apply(); }

    int photoIndex() { return sp.getInt("photoIndex", 0); }
    void setPhotoIndex(int i) { sp.edit().putInt("photoIndex", i).apply(); }

    /** Minutes between wallpaper changes, 0 = never. */
    int rotateMin() { return sp.getInt("rotateMin", 0); }
    void setRotateMin(int m) { sp.edit().putInt("rotateMin", m).apply(); }

    boolean lite() { return sp.getBoolean("lite", false); }
    void setLite(boolean v) { sp.edit().putBoolean("lite", v).apply(); }

    boolean glow() { return sp.getBoolean("glow", true); }
    void setGlow(boolean v) { sp.edit().putBoolean("glow", v).apply(); }

    boolean sounds() { return sp.getBoolean("sounds", true); }
    void setSounds(boolean v) { sp.edit().putBoolean("sounds", v).apply(); }

    // ---- screensaver ----
    /** Minutes of no key presses on Home before the clock screensaver, 0 = off. */
    int saverMin() { return sp.getInt("saverMin", 10); }
    void setSaverMin(int m) { sp.edit().putInt("saverMin", m).apply(); }

    /** 0 = drifting clock on black, 1 = ambient (slow-moving wallpaper + clock). */
    int saverStyle() { return sp.getInt("saverStyle", 0); }
    void setSaverStyle(int s) { sp.edit().putInt("saverStyle", s).apply(); }

    // ---- apps ----
    boolean showHidden() { return sp.getBoolean("showHidden", false); }
    void setShowHidden(boolean v) { sp.edit().putBoolean("showHidden", v).apply(); }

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
        sp.edit().remove("dock").remove("hidden").apply();
    }

    Set<String> hidden() {
        // getStringSet's result must never be modified, so always copy.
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
