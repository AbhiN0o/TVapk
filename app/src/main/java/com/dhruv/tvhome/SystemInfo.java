package com.dhruv.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import java.util.List;

/** Network signal level, parent-friendly Wi-Fi status, and safe RAM cleaner. */
final class SystemInfo {

    static final class NetState {
        final boolean connected;
        final boolean ethernet;
        final int bars; // 0=offline, 1..3=weak/good/strong
        final String shortLabel;
        final String detailLabel;

        NetState(boolean connected, boolean ethernet, int bars, String shortLabel, String detailLabel) {
            this.connected = connected;
            this.ethernet = ethernet;
            this.bars = bars;
            this.shortLabel = shortLabel;
            this.detailLabel = detailLabel;
        }
    }

    private SystemInfo() {
    }

    static long availMb(Context c) {
        ActivityManager am = (ActivityManager) c.getApplicationContext().getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem / (1024L * 1024L);
    }

    @SuppressWarnings("deprecation")
    static NetState netState(Context c) {
        try {
            Context app = c.getApplicationContext();
            ConnectivityManager cm = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            if (ni == null || !ni.isConnected()) {
                return new NetState(false, false, 0, "No Wi-Fi", "Offline");
            }
            if (ni.getType() == ConnectivityManager.TYPE_ETHERNET) {
                return new NetState(true, true, 3, "Wired", "Ethernet");
            }
            if (ni.getType() == ConnectivityManager.TYPE_WIFI) {
                WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi = wm == null ? null : wm.getConnectionInfo();
                if (wi == null) return new NetState(true, false, 2, "Wi-Fi", "Wi-Fi");
                int lvl5 = WifiManager.calculateSignalLevel(wi.getRssi(), 5); // 0..4
                int bars = lvl5 >= 3 ? 3 : (lvl5 >= 2 ? 2 : 1);
                String q = lvl5 >= 4 ? "Excellent" : (lvl5 == 3 ? "Good" : (lvl5 == 2 ? "Fair" : "Weak"));
                int speed = wi.getLinkSpeed();
                String detail = speed > 0 ? "Wi-Fi · " + q + " · " + speed + " Mbps" : "Wi-Fi · " + q;
                return new NetState(true, false, bars, "Wi-Fi", detail);
            }
            return new NetState(true, false, 3, "Online", "Online");
        } catch (Throwable t) {
            return new NetState(true, false, 2, "Wi-Fi", "Wi-Fi");
        }
    }

    static String network(Context c) {
        return netState(c).detailLabel;
    }

    static int freeMemory(Context c, List<String> packages) {
        ActivityManager am = (ActivityManager) c.getApplicationContext().getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        int n = 0;
        for (String p : packages) {
            if (AppList.isProtected(p)) continue;
            try {
                am.killBackgroundProcesses(p);
                n++;
            } catch (Throwable ignored) {
            }
        }
        return n;
    }
}
