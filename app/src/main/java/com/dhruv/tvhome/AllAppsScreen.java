package com.dhruv.tvhome;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Full-screen frosted grid of every app. Hold OK on an app for its menu. */
final class AllAppsScreen extends Overlay {

    interface Callbacks {
        void onLaunch(AppTile tile);

        void onMenu(AppTile tile);
    }

    private final Grid grid;
    private final TextView subtitle;
    private final Callbacks callbacks;

    AllAppsScreen(Context c, Backdrop backdrop, Callbacks callbacks) {
        super(c);
        this.callbacks = callbacks;

        GlassPanel panel = new GlassPanel(c, backdrop, 0f);
        panel.setRim(false);
        panel.setTint(0xB8101524, 0xDC0A0D18);
        addView(panel, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(c);
        title.setText("All Apps");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(64f));
        title.setIncludeFontPadding(false);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        LayoutParams tl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        tl.leftMargin = Ui.u(96);
        tl.topMargin = Ui.u(54);
        addView(title, tl);

        subtitle = new TextView(c);
        subtitle.setText("Loading apps\u2026");
        subtitle.setTextColor(0xB3FFFFFF);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(28f));
        subtitle.setIncludeFontPadding(false);
        LayoutParams sl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        sl.leftMargin = Ui.u(100);
        sl.topMargin = Ui.u(134);
        addView(subtitle, sl);

        grid = new Grid(c, 6, 40, 20, 96, 34, 80, 44);
        LayoutParams gl = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        gl.topMargin = Ui.u(190);
        addView(grid, gl);
    }

    /** Build the tiles once the artwork is ready (main thread). */
    void setApps(List<CardArt> arts, Set<String> hidden, boolean lite, final String focusPkg) {
        ArrayList<AppTile> tiles = new ArrayList<>();
        for (CardArt a : arts) {
            AppTile t = new AppTile(getContext(), a, lite, 240);
            t.kind = AppTile.KIND_GRID;
            if (hidden.contains(a.pkg)) t.setLabelText(a.label + " (hidden)");
            t.setFocusCallback(new AppTile.FocusCallback() {
                @Override
                public void onTileFocused(AppTile tile) {
                    grid.ensureVisible(tile);
                }
            });
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    callbacks.onLaunch((AppTile) v);
                }
            });
            t.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    callbacks.onMenu((AppTile) v);
                    return true;
                }
            });
            tiles.add(t);
        }
        grid.setTiles(tiles);
        subtitle.setText(tiles.size() + " apps   \u00B7   Hold OK for options   \u00B7   Back to close");
        if (!tiles.isEmpty()) {
            grid.post(new Runnable() {
                @Override
                public void run() {
                    if (grid.count() == 0 || isClosing()) return;
                    AppTile target = grid.get(0);
                    if (focusPkg != null) {
                        for (int i = 0; i < grid.count(); i++) {
                            if (grid.get(i).pkg.equals(focusPkg)) {
                                target = grid.get(i);
                                break;
                            }
                        }
                    }
                    target.requestFocus();
                }
            });
        }
    }

    /** Frees the grid's tiles and bitmaps. */
    void release() {
        grid.clear();
    }

    @Override
    protected View contentView() {
        return null;
    }
}
