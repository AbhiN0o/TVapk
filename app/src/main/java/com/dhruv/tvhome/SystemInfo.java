package com.dhruv.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import java.util.List;

/** Small read-outs for the quick-action pills, plus the "free memory" routine. */
final class SystemInfo {

    private SystemInfo() {
    }

    /** RAM Android considers available right now (free + easily reclaimable), in MB. */
    static long availMb(Context c) {
        ActivityManager am = (ActivityManager) c.getApplicationContext().getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem / (1024L * 1024L);
    }

    /** "Wi-Fi · Good · 433 Mbps", "Ethernet" or "Offline". */
    @SuppressWarnings("deprecation")
    static String network(Context c) {
        try {
            Context app = c.getApplicationContext();
            ConnectivityManager cm = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            if (ni == null || !ni.isConnected()) return "Offline";
            if (ni.getType() == ConnectivityManager.TYPE_ETHERNET) return "Ethernet";
            if (ni.getType() == ConnectivityManager.TYPE_WIFI) {
                WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi = wm == null ? null : wm.getConnectionInfo();
                if (wi == null) return "Wi-Fi";
                int level = WifiManager.calculateSignalLevel(wi.getRssi(), 5); // 0..4
                String q = level >= 4 ? "Excellent" : (level == 3 ? "Good" : (level == 2 ? "Fair" : "Weak"));
                int speed = wi.getLinkSpeed();
                return speed > 0 ? "Wi-Fi \u00B7 " + q + " \u00B7 " + speed + " Mbps" : "Wi-Fi \u00B7 " + q;
            }
            return "Online";
        } catch (Throwable t) {
            return "Network";
        }
    }

    /**
     * Asks Android to drop background processes of the given apps, as if it had run
     * low on memory. It cannot touch the app on screen or anything with a foreground
     * service (like music playing), and protected system packages are skipped.
     * Call on a background thread.
     * @return how many apps were asked
     */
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
