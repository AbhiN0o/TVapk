package com.dhruv.tvhome;

/** User-editable defaults and built-in city presets for sunrise/sunset & live weather. */
final class Config {

    private Config() {
    }

    /** Name in the greeting. Use "" for no name. */
    static final String NAME = "Dhruv";

    static final double LATITUDE = 23.2599;
    static final double LONGITUDE = 77.4126;

    static final class City {
        final String name;
        final double lat;
        final double lon;

        City(String name, double lat, double lon) {
            this.name = name;
            this.lat = lat;
            this.lon = lon;
        }
    }

    /** Selectable right inside Settings -> Location (no rebuild needed). */
    static final City[] CITIES = {
            new City("Central India (Default)", 23.2599, 77.4126),
            new City("Bengaluru", 12.9716, 77.5946),
            new City("Mumbai", 19.0760, 72.8777),
            new City("New Delhi", 28.6139, 77.2090),
            new City("Hyderabad", 17.3850, 78.4867),
            new City("Chennai", 13.0827, 80.2707),
            new City("Kolkata", 22.5726, 88.3639),
            new City("Pune", 18.5204, 73.8567),
            new City("Indore", 22.7196, 75.8577),
            new City("Jaipur", 26.9124, 75.7873),
            new City("Ahmedabad", 23.0225, 72.5714),
            new City("Dubai", 25.2048, 55.2708),
            new City("London", 51.5074, -0.1278),
            new City("New York", 40.7128, -74.0060),
            new City("Tokyo", 35.6762, 139.6503),
    };

    static double latFor(Prefs prefs) {
        int i = Math.floorMod(prefs.cityIndex(), CITIES.length);
        return CITIES[i].lat;
    }

    static double lonFor(Prefs prefs) {
        int i = Math.floorMod(prefs.cityIndex(), CITIES.length);
        return CITIES[i].lon;
    }

    static String cityNameFor(Prefs prefs) {
        int i = Math.floorMod(prefs.cityIndex(), CITIES.length);
        return CITIES[i].name;
    }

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
