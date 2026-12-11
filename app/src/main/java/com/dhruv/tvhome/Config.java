package com.dhruv.tvhome;

/** The few things you may want to edit by hand. */
final class Config {

    private Config() {
    }

    /** Name in the greeting. Use "" for no name. */
    static final String NAME = "Dhruv";

    /**
     * Your place on Earth, for the Daylight wallpaper (sunrise/sunset maths, no GPS or network).
     * Decimal degrees: north and east are positive. Currently the middle of India - set your city.
     */
    static final double LATITUDE = 22.0;
    static final double LONGITUDE = 79.0;

    /** Apps on the dock the very first time, in order. Anything not installed is skipped. */
    static final String[] FAVORITES = {
            "com.google.android.youtube.tv",
            "in.startv.hotstar",
            "com.spotify.tv.android",
            "org.videolan.vlc",
            "com.sportzx.live",
            "app.netmirror.newtv",
            "tv.lumen.browse.test",
            "com.internet.tvbrowser",
            "com.nvidia.geforcenow",
            "com.yodo1.crossyroad",
            "com.FDGEntertainment.redball4.gp",
            "com.puransoftware.cricketblack",
            "fr.baka_neko.nightriders",
            "com.yablio.sendfilestotv",
            "com.android.vending",
            "com.android.tv.settings"
    };
}
