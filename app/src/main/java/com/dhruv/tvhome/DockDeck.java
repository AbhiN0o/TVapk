package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Smooth Vertical Row-Rolling Dock Deck:
 * Instead of jumping to a jarring full-screen grid when you press Down, the active
 * front dock row glides smoothly upward and fades out while the next app row
 * (Recent / Media / Games / Tools) springs smoothly up into the Liquid Glass dock!
 *
 * All rows are pre-built once off the main thread and stay idle when hidden, using
 * temporary LAYER_TYPE_HARDWARE only during the ~300ms vertical glide for locked 60fps.
 */
final class DockDeck extends FrameLayout {

    interface Callbacks {
        void onRowChanged(int rowIndex, int rowCount, String title);
        void onRowHorizontalScroll(float offsetPx, float maxOffsetPx);
    }

    static final class RowData {
        final String title;
        final List<AppTile> tiles;

        RowData(String title, List<AppTile> tiles) {
            this.title = title;
            this.tiles = tiles;
        }
    }

    private final FrameLayout rowViewport;
    private final LinearLayout tabStrip;
    private final LinearLayout pipStrip;

    private final ArrayList<String> rowTitles = new ArrayList<>();
    private final ArrayList<Dock> rows = new ArrayList<>();
    private final ArrayList<TextView> tabViews = new ArrayList<>();
    private final ArrayList<View> pipViews = new ArrayList<>();

    private final Spring rollSpring;
    private int currentRow = 0;
    private int outgoingRow = -1;
    private int rollDir = 1; // +1 going down to next row, -1 going up to prev row
    private boolean hwTransitionActive;
    private Callbacks callbacks;

    DockDeck(Context c) {
        super(c);
        setClipChildren(false);
        setClipToPadding(false);

        // Row title pill strip cleanly aligned above the Liquid Glass dock!
        tabStrip = new LinearLayout(c);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, Ui.u(44), Gravity.TOP | Gravity.LEFT);
        tlp.leftMargin = Ui.u(52);
        tlp.topMargin = 0;
        addView(tabStrip, tlp);

        // Clipped viewport matching the Liquid Glass dock right below the tabs
        rowViewport = new FrameLayout(c);
        rowViewport.setClipChildren(true);
        rowViewport.setClipToPadding(false);
        LayoutParams vlp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(316), Gravity.BOTTOM);
        addView(rowViewport, vlp);

        // Subtle vertical row indicator pips on the right edge of the dock
        pipStrip = new LinearLayout(c);
        pipStrip.setOrientation(LinearLayout.VERTICAL);
        pipStrip.setGravity(Gravity.CENTER);
        LayoutParams plp = new LayoutParams(Ui.u(20), LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.RIGHT);
        plp.rightMargin = Ui.u(14);
        plp.bottomMargin = Ui.u(132);
        addView(pipStrip, plp);

        rollSpring = new Spring(320f, 0.84f, 0.003f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                applyRoll(v);
            }
        });
        rollSpring.set(1f);
    }

    void setCallbacks(Callbacks cb) {
        this.callbacks = cb;
    }

    int rowCount() {
        return rows.size();
    }

    int currentRowIndex() {
        return currentRow;
    }

    Dock activeDock() {
        if (rows.isEmpty()) return null;
        return rows.get(Math.min(currentRow, rows.size() - 1));
    }

    Dock dockAt(int idx) {
        if (idx < 0 || idx >= rows.size()) return null;
        return rows.get(idx);
    }

    List<AppTile> allTiles() {
        ArrayList<AppTile> out = new ArrayList<>();
        for (Dock d : rows) out.addAll(d.tiles());
        return out;
    }

    void clearAll() {
        rowViewport.removeAllViews();
        tabStrip.removeAllViews();
        pipStrip.removeAllViews();
        rows.clear();
        rowTitles.clear();
        tabViews.clear();
        pipViews.clear();
        currentRow = 0;
        outgoingRow = -1;
        rollSpring.set(1f);
    }

    void setRows(List<RowData> data, int keepRowIndex) {
        clearAll();
        Context c = getContext();
        for (int i = 0; i < data.size(); i++) {
            final int rowIdx = i;
            RowData rd = data.get(i);
            rowTitles.add(rd.title);

            Dock d = new Dock(c, 312, 38, 56, 56, 36, 100);
            d.setTiles(rd.tiles);
            d.setScrollListener(new Dock.ScrollListener() {
                @Override
                public void onDockScroll(float offsetPx, float maxOffsetPx) {
                    if (rowIdx == currentRow && callbacks != null) {
                        callbacks.onRowHorizontalScroll(offsetPx, maxOffsetPx);
                    }
                }
            });
            rows.add(d);
            rowViewport.addView(d, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            // Row header label
            TextView tv = new TextView(c);
            tv.setText(rd.title);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(24f));
            tv.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            tv.setSingleLine(true);
            tv.setPadding(Ui.u(20), Ui.u(6), Ui.u(20), Ui.u(6));
            tv.setShadowLayer(Ui.uf(8f), 0f, Ui.uf(1f), 0x88000000);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = Ui.u(10);
            tabStrip.addView(tv, lp);
            tabViews.add(tv);

            // Vertical pip
            View pip = new View(c);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(Ui.u(7), Ui.u(7));
            if (i > 0) pp.topMargin = Ui.u(9);
            pipStrip.addView(pip, pp);
            pipViews.add(pip);
        }

        currentRow = rows.isEmpty() ? 0 : Math.max(0, Math.min(keepRowIndex, rows.size() - 1));
        outgoingRow = -1;
        for (int i = 0; i < rows.size(); i++) {
            Dock d = rows.get(i);
            if (i == currentRow) {
                d.setVisibility(VISIBLE);
                d.setAlpha(1f);
                d.setTranslationY(0f);
                d.setScaleX(1f);
                d.setScaleY(1f);
            } else {
                d.setVisibility(GONE);
            }
        }
        updateIndicators();
    }

    /**
     * Smoothly rolls vertically to the next (+1) or previous (-1) row inside the dock!
     * Preserves the focused column index so cruising up/down feels natural.
     * @return true if rolled to another row, false if already at the boundary.
     */
    boolean rollRow(int dir, AppTile currentlyFocused) {
        int next = currentRow + dir;
        if (next < 0 || next >= rows.size()) return false;

        int colIndex = 0;
        Dock oldDock = rows.get(currentRow);
        if (currentlyFocused != null) {
            int found = oldDock.tiles().indexOf(currentlyFocused);
            if (found >= 0) colIndex = found;
        }

        // Clean up any prior interrupted transition
        if (outgoingRow >= 0 && outgoingRow < rows.size() && outgoingRow != currentRow && outgoingRow != next) {
            rows.get(outgoingRow).setVisibility(GONE);
            rows.get(outgoingRow).setLayerType(LAYER_TYPE_NONE, null);
        }

        outgoingRow = currentRow;
        currentRow = next;
        rollDir = dir;

        Dock inDock = rows.get(currentRow);
        inDock.setVisibility(VISIBLE);
        if (!hwTransitionActive) {
            hwTransitionActive = true;
            oldDock.setLayerType(LAYER_TYPE_HARDWARE, null);
            inDock.setLayerType(LAYER_TYPE_HARDWARE, null);
        }

        rollSpring.set(0f);
        applyRoll(0f);
        rollSpring.animateTo(1f);
        updateIndicators();

        // Transfer focus seamlessly to matching column slot in the incoming row
        List<AppTile> nextTiles = inDock.tiles();
        if (!nextTiles.isEmpty()) {
            int targetIdx = Math.min(colIndex, nextTiles.size() - 1);
            AppTile targetTile = nextTiles.get(targetIdx);
            inDock.ensureVisible(targetTile);
            targetTile.requestFocus();
        }

        if (callbacks != null) {
            callbacks.onRowChanged(currentRow, rows.size(), rowTitles.get(currentRow));
        }
        return true;
    }

    void jumpToRow0() {
        if (rows.isEmpty()) return;
        if (currentRow != 0) {
            rollRow(-currentRow, null);
        }
        Dock d = rows.get(0);
        d.scrollToStart();
    }

    private void applyRoll(float v) {
        float t = Ui.clamp01(v);
        float shift = Ui.uf(92f);

        if (outgoingRow >= 0 && outgoingRow < rows.size()) {
            Dock out = rows.get(outgoingRow);
            out.setAlpha(1f - t);
            out.setTranslationY(-rollDir * shift * t);
            float sOut = 1f - 0.08f * t;
            out.setScaleX(sOut);
            out.setScaleY(sOut);
        }
        if (currentRow >= 0 && currentRow < rows.size()) {
            Dock in = rows.get(currentRow);
            in.setAlpha(t);
            in.setTranslationY(rollDir * shift * (1f - v));
            float sIn = 0.92f + 0.08f * v;
            in.setScaleX(sIn);
            in.setScaleY(sIn);
        }

        if (!rollSpring.active) {
            if (outgoingRow >= 0 && outgoingRow < rows.size()) {
                Dock out = rows.get(outgoingRow);
                out.setVisibility(GONE);
                out.setLayerType(LAYER_TYPE_NONE, null);
            }
            if (currentRow >= 0 && currentRow < rows.size()) {
                Dock in = rows.get(currentRow);
                in.setAlpha(1f);
                in.setTranslationY(0f);
                in.setScaleX(1f);
                in.setScaleY(1f);
                in.setLayerType(LAYER_TYPE_NONE, null);
            }
            outgoingRow = -1;
            hwTransitionActive = false;
        }
    }

    private void updateIndicators() {
        GradientDrawable activePill = Ui.round(0x46FFFFFF, Ui.uf(22f));
        activePill.setStroke(Ui.u(1.5f), 0x80FFFFFF);

        for (int i = 0; i < tabViews.size(); i++) {
            TextView tv = tabViews.get(i);
            boolean active = (i == currentRow);
            tv.setTextColor(active ? 0xFFFFFFFF : 0x7EFFFFFF);
            tv.setBackground(active ? activePill : null);
            tv.animate().scaleX(active ? 1.04f : 0.96f).scaleY(active ? 1.04f : 0.96f)
                    .setDuration(180L).start();
        }
        for (int i = 0; i < pipViews.size(); i++) {
            View pip = pipViews.get(i);
            boolean active = (i == currentRow);
            ViewGroup.LayoutParams lp = pip.getLayoutParams();
            lp.height = Ui.u(active ? 22 : 7);
            pip.setLayoutParams(lp);
            pip.setBackground(Ui.round(active ? 0xF0FFFFFF : 0x48FFFFFF, Ui.uf(4f)));
        }
        pipStrip.setVisibility(rows.size() > 1 ? VISIBLE : GONE);
    }
}
