package com.dhruv.tvhome;

import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Discovers and launches TV hardware inputs (HDMI 1/2/3, AV, Optical/Tuner). */
final class TvInputs {

    static final class Input {
        final String id;
        final String label;
        final int type;

        Input(String id, String label, int type) {
            this.id = id;
            this.label = label;
            this.type = type;
        }
    }

    private TvInputs() {
    }

    static List<Input> list(Context c) {
        ArrayList<Input> out = new ArrayList<>();
        try {
            TvInputManager mgr = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
            if (mgr == null) return out;
            List<TvInputInfo> all = mgr.getTvInputList();
            if (all == null) return out;
            for (TvInputInfo info : all) {
                if (info == null) continue;
                int type = info.getType();
                boolean hardware = info.isPassthroughInput()
                        || type == TvInputInfo.TYPE_HDMI
                        || type == TvInputInfo.TYPE_COMPOSITE
                        || type == TvInputInfo.TYPE_COMPONENT
                        || type == TvInputInfo.TYPE_VGA
                        || type == TvInputInfo.TYPE_DISPLAY_PORT;
                if (!hardware) continue;
                CharSequence cs = info.loadLabel(c);
                String name = cs != null && cs.length() > 0 ? cs.toString() : fallbackName(type, out.size() + 1);
                out.add(new Input(info.getId(), name, type));
            }
            Collections.sort(out, new Comparator<Input>() {
                @Override
                public int compare(Input a, Input b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
        } catch (Throwable ignored) {
        }
        return out;
    }

    static boolean switchTo(Context c, Input input) {
        try {
            Uri uri = TvContract.buildChannelUriForPassthroughInput(input.id);
            Intent i = new Intent(Intent.ACTION_VIEW, uri);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String fallbackName(int type, int n) {
        if (type == TvInputInfo.TYPE_HDMI) return "HDMI " + n;
        if (type == TvInputInfo.TYPE_COMPOSITE || type == TvInputInfo.TYPE_COMPONENT) return "AV " + n;
        if (type == TvInputInfo.TYPE_DISPLAY_PORT) return "DisplayPort";
        return "Input " + n;
    }
}
