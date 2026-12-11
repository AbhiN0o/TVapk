package com.dhruv.tvhome;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Finds launchable apps, and knows which packages must never be touched. */
final class AppList {

    private AppList() {
    }

    /** Packages with a TV or normal launcher entry, excluding this launcher itself. */
    static List<String> launchable(PackageManager pm, String self) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        String[] cats = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
        for (String cat : cats) {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            List<ResolveInfo> list = pm.queryIntentActivities(i, 0);
            if (list == null) continue;
            for (ResolveInfo ri : list) {
                if (ri.activityInfo == null) continue;
                String p = ri.activityInfo.packageName;
                if (p != null && !p.equals(self)) set.add(p);
            }
        }
        return new ArrayList<>(set);
    }

    /**
     * Packages the memory cleaner must leave alone (system UI, settings, installers,
     * Play services/store, Cast, Wi-Fi/Bluetooth, vendor TV services, audio/display drivers).
     */
    static boolean isProtected(String pkg) {
        if (pkg == null) return true;
        String[] exact = {
                "android", "com.android.systemui", "com.android.settings", "com.android.tv.settings",
                "com.android.packageinstaller", "com.google.android.packageinstaller",
                "com.android.permissioncontroller", "com.google.android.permissioncontroller",
                "com.google.android.gms", "com.google.android.gsf", "com.android.vending",
                "com.google.android.setupwraith", "com.google.android.tungsten.setupwraith",
                "com.google.android.apps.mediashell", "mitv.service",
                "com.xiaomi.mitv.partnercustomizer", "com.dhruv.home"
        };
        for (String e : exact) {
            if (e.equals(pkg)) return true;
        }
        String[] prefixes = {
                "com.droidlogic", "com.android.bluetooth", "com.android.providers.",
                "com.android.wifi", "com.android.ethernet", "com.android.networkstack",
                "com.google.android.gms.", "com.android.inputdevices", "com.android.keychain"
        };
        for (String p : prefixes) {
            if (pkg.startsWith(p)) return true;
        }
        return false;
    }
}
