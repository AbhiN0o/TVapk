package com.dhruv.tvhome;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What you launch, and when. Pure Java (unit-tested), stored as two small strings.
 *
 * - recents: the last apps launched from Home, newest first
 * - suggestions: apps you usually open around this time of day
 *   (day is split into six 4-hour blocks; this block counts most, its neighbours less)
 *
 * It stays on the TV. Nothing is sent anywhere.
 */
final class History {

    private static final int MAX_APPS = 60;
    private static final int MAX_RECENT = 20;
    static final int BLOCKS = 6;

    /** pkg -> [total, block0 .. block5] */
    private final LinkedHashMap<String, int[]> counts = new LinkedHashMap<>();
    private final ArrayList<String> recent = new ArrayList<>();

    static History parse(String hist, String recentCsv) {
        History h = new History();
        if (hist != null && !hist.isEmpty()) {
            for (String line : hist.split("\n")) {
                String[] p = line.split("\\|");
                if (p.length != 3) continue;
                String[] b = p[2].split(",");
                if (b.length != BLOCKS) continue;
                try {
                    int[] v = new int[BLOCKS + 1];
                    v[0] = Integer.parseInt(p[1]);
                    for (int i = 0; i < BLOCKS; i++) v[i + 1] = Integer.parseInt(b[i]);
                    h.counts.put(p[0], v);
                } catch (NumberFormatException ignored) {
                    // skip a damaged line
                }
            }
        }
        if (recentCsv != null && !recentCsv.isEmpty()) {
            for (String s : recentCsv.split(",")) {
                if (!s.isEmpty() && !h.recent.contains(s)) h.recent.add(s);
            }
        }
        return h;
    }

    String serializeHistory() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            int[] v = e.getValue();
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey()).append('|').append(v[0]).append('|');
            for (int i = 0; i < BLOCKS; i++) {
                if (i > 0) sb.append(',');
                sb.append(v[i + 1]);
            }
        }
        return sb.toString();
    }

    String serializeRecent() {
        StringBuilder sb = new StringBuilder();
        for (String s : recent) {
            if (sb.length() > 0) sb.append(',');
            sb.append(s);
        }
        return sb.toString();
    }

    void record(String pkg, int hour) {
        int[] v = counts.get(pkg);
        if (v == null) {
            v = new int[BLOCKS + 1];
            counts.put(pkg, v);
        }
        v[0]++;
        v[1 + block(hour)]++;
        recent.remove(pkg);
        recent.add(0, pkg);
        while (recent.size() > MAX_RECENT) recent.remove(recent.size() - 1);
        trim();
    }

    List<String> recents(int max) {
        return new ArrayList<>(recent.subList(0, Math.min(max, recent.size())));
    }

    void removeRecent(String pkg) {
        recent.remove(pkg);
    }

    /** Apps usually opened around this hour, best first, skipping anything in exclude. */
    List<String> suggested(int hour, int max, Set<String> exclude) {
        final int cur = block(hour);
        final int prev = (cur + BLOCKS - 1) % BLOCKS;
        final int next = (cur + 1) % BLOCKS;
        ArrayList<String> keys = new ArrayList<>();
        final ArrayList<Float> scores = new ArrayList<>();
        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            if (exclude != null && exclude.contains(e.getKey())) continue;
            int[] v = e.getValue();
            float score = 3f * v[1 + cur] + v[1 + prev] + v[1 + next] + 0.25f * v[0];
            if (score <= 0f) continue;
            // insertion sort, descending (tiny lists)
            int pos = 0;
            while (pos < keys.size() && scores.get(pos) >= score) pos++;
            keys.add(pos, e.getKey());
            scores.add(pos, score);
        }
        return new ArrayList<>(keys.subList(0, Math.min(max, keys.size())));
    }

    static int block(int hour) {
        int h = hour < 0 ? 0 : (hour > 23 ? 23 : hour);
        return h / 4;
    }

    /** Drop the least-used apps so the stored string stays small. */
    private void trim() {
        while (counts.size() > MAX_APPS) {
            String worst = null;
            int worstTotal = Integer.MAX_VALUE;
            for (Map.Entry<String, int[]> e : counts.entrySet()) {
                if (recent.contains(e.getKey())) continue;
                if (e.getValue()[0] < worstTotal) {
                    worstTotal = e.getValue()[0];
                    worst = e.getKey();
                }
            }
            if (worst == null) return;
            counts.remove(worst);
        }
    }
}
