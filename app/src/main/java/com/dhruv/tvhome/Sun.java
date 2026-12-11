package com.dhruv.tvhome;

/**
 * Sunrise / sunset from latitude, longitude and date. Pure maths (NOAA's
 * published approximation), no network, no location permission. Good to a few
 * minutes, which is plenty for a wallpaper.
 */
final class Sun {

    private Sun() {
    }

    /**
     * @param lat       degrees, north positive
     * @param lon       degrees, east positive
     * @param dayOfYear 1..366
     * @param utcOffset hours east of UTC for the local clock (India = 5.5)
     * @return {sunriseMinute, sunsetMinute} counted from local midnight,
     *         or null when the sun never rises or never sets that day
     */
    static double[] sunriseSunset(double lat, double lon, int dayOfYear, double utcOffset) {
        double g = 2.0 * Math.PI / 365.0 * (dayOfYear - 1 + (12 - 12) / 24.0);
        double eqTime = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g)
                - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g)
                - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g)
                - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        double latR = Math.toRadians(lat);
        double cosHa = Math.cos(Math.toRadians(90.833)) / (Math.cos(latR) * Math.cos(decl))
                - Math.tan(latR) * Math.tan(decl);
        if (cosHa > 1.0 || cosHa < -1.0) return null;
        double ha = Math.toDegrees(Math.acos(cosHa));
        double sunriseUtc = 720.0 - 4.0 * (lon + ha) - eqTime;
        double sunsetUtc = 720.0 - 4.0 * (lon - ha) - eqTime;
        double off = utcOffset * 60.0;
        return new double[]{sunriseUtc + off, sunsetUtc + off};
    }
}
