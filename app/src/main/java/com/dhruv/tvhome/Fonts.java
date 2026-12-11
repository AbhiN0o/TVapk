package com.dhruv.tvhome;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Typeface;

/**
 * Bundled SIL-OFL luxury typography system so zero default Android Roboto appears anywhere.
 * Loaded once on startup from app/src/main/assets/fonts/.
 */
final class Fonts {

    private static Typeface light;
    private static Typeface regular;
    private static Typeface semibold;
    private static Typeface displayBold;
    private static Typeface editorial;

    private Fonts() {
    }

    static void init(Context c) {
        if (regular != null) return;
        AssetManager am = c.getApplicationContext().getAssets();
        light = load(am, "fonts/Lato-Light.ttf", Typeface.create("sans-serif-light", Typeface.NORMAL));
        regular = load(am, "fonts/Lato-Regular.ttf", Typeface.create("sans-serif", Typeface.NORMAL));
        semibold = load(am, "fonts/Lato-Semibold.ttf", Typeface.create("sans-serif-medium", Typeface.NORMAL));
        displayBold = load(am, "fonts/NotoSansDisplay-Bold.ttf", Typeface.create("sans-serif", Typeface.BOLD));
        editorial = load(am, "fonts/NotoSerifDisplay-SemiBold.ttf", Typeface.create("serif", Typeface.BOLD));
    }

    private static Typeface load(AssetManager am, String path, Typeface fallback) {
        try {
            return Typeface.createFromAsset(am, path);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static Typeface light() {
        return light != null ? light : Typeface.create("sans-serif-light", Typeface.NORMAL);
    }

    static Typeface regular() {
        return regular != null ? regular : Typeface.SANS_SERIF;
    }

    static Typeface semibold() {
        return semibold != null ? semibold : Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    static Typeface displayBold() {
        return displayBold != null ? displayBold : Typeface.DEFAULT_BOLD;
    }

    static Typeface editorial() {
        return editorial != null ? editorial : Typeface.SERIF;
    }
}
