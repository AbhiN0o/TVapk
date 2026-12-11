package com.dhruv.tvhome;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Full-screen frosted Liquid Glass app library with Media / Games / Tools category tabs. */
final class AllAppsScreen extends Overlay {

    interface Callbacks {
        void onLaunch(AppTile tile);
        void onMenu(AppTile tile);
    }

    private final Grid grid;
    private final TextView subtitle;
    private final Callbacks callbacks;
    private final Pill[] tabs;

    private List<CardArt> sourceArts = new ArrayList<>();
    private Set<String> hiddenSet;
    private int fxTier;
    private int activeCat = 0; // 0=All, 1=Media, 2=Games, 3=Tools

    AllAppsScreen(Context c, Backdrop backdrop, Callbacks callbacks) {
        super(c);
        this.callbacks = callbacks;

        GlassPanel panel = new GlassPanel(c, backdrop, 0f);
        panel.setRim(false);
        panel.setTint(0xBC0F1424, 0xE2080B14);
        addView(panel, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(c);
        title.setText("All Apps");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(62f));
        title.setIncludeFontPadding(false);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        LayoutParams tl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        tl.leftMargin = Ui.u(96);
        tl.topMargin = Ui.u(48);
        addView(title, tl);

        // Category tabs on top right
        LinearLayout tabBar = new LinearLayout(c);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"All", "Media", "Games", "Tools"};
        tabs = new Pill[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            Pill p = new Pill(c, labels[i]);
            p.setSelectedPill(i == 0);
            p.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectCategory(idx);
                }
            });
            p.setOnKeyListener(new OnKeyListener() {
                @Override
                public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && event.getAction() == KeyEvent.ACTION_DOWN) {
                        if (grid.count() > 0) {
                            grid.get(0).requestFocus();
                            return true;
                        }
                    }
                    return false;
                }
            });
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = Ui.u(16);
            tabBar.addView(p, plp);
            tabs[i] = p;
        }
        LayoutParams tbl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.RIGHT);
        tbl.topMargin = Ui.u(58);
        tbl.rightMargin = Ui.u(96);
        addView(tabBar, tbl);

        subtitle = new TextView(c);
        subtitle.setText("Loading apps…");
        subtitle.setTextColor(0xB3FFFFFF);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(26f));
        subtitle.setIncludeFontPadding(false);
        LayoutParams sl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        sl.leftMargin = Ui.u(100);
        sl.topMargin = Ui.u(126);
        addView(subtitle, sl);

        grid = new Grid(c, 6, 40, 20, 96, 34, 80, 44);
        LayoutParams gl = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        gl.topMargin = Ui.u(184);
        addView(grid, gl);
    }

    private void selectCategory(int cat) {
        if (activeCat == cat) return;
        activeCat = cat;
        for (int i = 0; i < tabs.length; i++) tabs[i].setSelectedPill(i == cat);
        renderFiltered(null, false);
    }

    void setApps(List<CardArt> arts, Set<String> hidden, int fxTier, final String focusPkg) {
        this.sourceArts = arts;
        this.hiddenSet = hidden;
        this.fxTier = fxTier;
        renderFiltered(focusPkg, true);
    }

    private void renderFiltered(final String focusPkg, boolean focusGrid) {
        ArrayList<AppTile> tiles = new ArrayList<>();
        int idx = 0;
        for (CardArt a : sourceArts) {
            if (activeCat != 0 && a.category != activeCat) continue;
            AppTile t = new AppTile(getContext(), a, fxTier, 240);
            t.kind = AppTile.KIND_GRID;
            if (hiddenSet != null && hiddenSet.contains(a.pkg)) t.setLabelText(a.label + " (hidden)");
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
            if (idx < 18) t.animateEntrance(idx * 16);
            idx++;
            tiles.add(t);
        }
        grid.setTiles(tiles);
        String catName = activeCat == 0 ? "all apps"
                : (activeCat == CardArt.CAT_MEDIA ? "media apps"
                : (activeCat == CardArt.CAT_GAMES ? "games" : "tools"));
        subtitle.setText(tiles.size() + " " + catName + "   ·   Hold OK for options   ·   Back to close");
        if (focusGrid && !tiles.isEmpty()) {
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

    void release() {
        grid.clear();
    }

    @Override
    protected View contentView() {
        return null;
    }
}
