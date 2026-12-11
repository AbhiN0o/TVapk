package com.dhruv.tvhome;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Tiny Open-Meteo weather fetcher (no API key, no tracking, 30-minute memory cache).
 * Provides live temperature, condition label, and cloud-cover % (used to scale clouds
 * in the Alpine Clouds Live Sky depth wallpaper).
 */
final class Weather {

    static final class Data {
        final int tempC;
        final int cloudPct;
        final String label;
        final String summary;

        Data(int tempC, int cloudPct, String label) {
            this.tempC = tempC;
            this.cloudPct = cloudPct;
            this.label = label;
            this.summary = tempC + "°C · " + label;
        }
    }

    private static Data cached;
    private static long cachedAt;
    private static double cachedLat;
    private static double cachedLon;

    private Weather() {
    }

    static Data cached() {
        return cached;
    }

    /** Fetches current weather on a background thread. Returns cached data if fresh (<30m). */
    static Data fetch(double lat, double lon, boolean force) {
        long now = System.currentTimeMillis();
        if (!force && cached != null && (now - cachedAt) < 30 * 60000L
                && Math.abs(lat - cachedLat) < 0.01 && Math.abs(lon - cachedLon) < 0.01) {
            return cached;
        }
        HttpURLConnection conn = null;
        try {
            String u = String.format(Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,cloud_cover",
                    lat, lon);
            conn = (HttpURLConnection) new URL(u).openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setRequestMethod("GET");
            if (conn.getResponseCode() != 200) return cached;

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONObject root = new JSONObject(sb.toString());
            JSONObject cur = root.optJSONObject("current");
            if (cur == null) return cached;

            int temp = (int) Math.round(cur.optDouble("temperature_2m", 24.0));
            int code = cur.optInt("weather_code", 0);
            int cloud = cur.optInt("cloud_cover", 40);
            cached = new Data(temp, cloud, describe(code));
            cachedAt = now;
            cachedLat = lat;
            cachedLon = lon;
            return cached;
        } catch (Throwable ignored) {
            return cached;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String describe(int code) {
        if (code == 0) return "Clear";
        if (code <= 2) return "Partly Cloudy";
        if (code == 3) return "Overcast";
        if (code == 45 || code == 48) return "Mist";
        if (code >= 51 && code <= 57) return "Drizzle";
        if (code >= 61 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Thunderstorm";
        return "Clear";
    }
}
