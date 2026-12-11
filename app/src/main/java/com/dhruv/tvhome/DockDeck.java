package com.dhruv.tvhome;

import android.content.Context;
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
 * Minimalist Apple TV Rolling Dock Deck:
 *  - Clean Lato typography-only row tabs (NO boxy outlines!) with a single luminous
 *    spring-gliding underline bar sliding smoothly to the active row.
 *  - Pressing Down glides the active row smoothly upward/away while the next curated
 *    row (Recent / Media / Games / Tools) springs cleanly into the Liquid Glass dock.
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
    private final FrameLayout tabHeaderWrap;
    private final LinearLayout tabStrip;
    private final View tabUnderline;
    private final LinearLayout pipStrip;

    private final ArrayList<String> rowTitles = new ArrayList<>();
    private final ArrayList<Dock> rows = new ArrayList<>();
    private final ArrayList<TextView> tabViews = new ArrayList<>();
    private final ArrayList<View> pipViews = new ArrayList<>();

    private final Spring rollSpring;
    private final Spring underlineX;
    private final Spring underlineW;

    private int currentRow = 0;
    private int outgoingRow = -1;
    private int rollDir = 1;
    private boolean hwTransitionActive;
    private Callbacks callbacks;

    DockDeck(Context c) {
        super(c);
        setClipChildren(false);
        setClipToPadding(false);

        tabHeaderWrap = new FrameLayout(c);
        tabHeaderWrap.setClipChildren(false);
        LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, Ui.u(44), Gravity.TOP | Gravity.LEFT);
        tlp.leftMargin = Ui.u(54);
        addView(tabHeaderWrap, tlp);

        tabStrip = new LinearLayout(c);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setGravity(Gravity.CENTER_VERTICAL);
        tabHeaderWrap.addView(tabStrip, new LayoutParams(LayoutParams.WRAP_CONTENT, Ui.u(36)));

        // Single sleek luminous underline pill sliding smoothly beneath the active tab
        tabUnderline = new View(c);
        tabUnderline.setBackground(Ui.round(0xE8FFFFFF, Ui.uf(2f)));
        LayoutParams ulp = new LayoutParams(Ui.u(40), Ui.u(3), Gravity.BOTTOM | Gravity.LEFT);
        tabHeaderWrap.addView(tabUnderline, ulp);

        rowViewport = new FrameLayout(c);
        rowViewport.setClipChildren(true);
        rowViewport.setClipToPadding(false);
        addView(rowViewport, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(316), Gravity.BOTTOM));

        pipStrip = new LinearLayout(c);
        pipStrip.setOrientation(LinearLayout.VERTICAL);
        pipStrip.setGravity(Gravity.CENTER);
        LayoutParams plp = new LayoutParams(Ui.u(18), LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.RIGHT);
        plp.rightMargin = Ui.u(16);
        plp.bottomMargin = Ui.u(132);
        addView(pipStrip, plp);

        rollSpring = new Spring(320f, 0.85f, 0.003f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                applyRoll(v);
            }
        });
        rollSpring.set(1f);

        underlineX = new Spring(340f, 0.84f, 0.5f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                tabUnderline.setTranslationX(v);
            }
        });
        underlineW = new Spring(340f, 0.84f, 0.5f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                ViewGroup.LayoutParams lp = tabUnderline.getLayoutParams();
                int w = Math.max(Ui.u(16), Math.round(v));
                if (lp.width != w) {
                    lp.width = w;
                    tabUnderline.setLayoutParams(lp);
                }
            }
        });
    }

    void setCallbacks(Callbacks cb) { this.callbacks = cb; }
    int rowCount() { return rows.size(); }
    int currentRowIndex() { return currentRow; }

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

            TextView tv = new TextView(c);
            tv.setText(rd.title);
            tv.setTypeface(Fonts.semibold());
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(23f));
            tv.setLetterSpacing(0.03f);
            tv.setSingleLine(true);
            tv.setPadding(Ui.u(6), 0, Ui.u(6), 0);
            tv.setShadowLayer(Ui.uf(8f), 0f, Ui.uf(1f), 0x80000000);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = Ui.u(34);
            tabStrip.addView(tv, lp);
            tabViews.add(tv);

            View pip = new View(c);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(Ui.u(5), Ui.u(5));
            if (i > 0) pp.topMargin = Ui.u(8);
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
        updateIndicators(false);
    }

    boolean rollRow(int dir, AppTile currentlyFocused) {
        int next = currentRow + dir;
        if (next < 0 || next >= rows.size()) return false;

        int colIndex = 0;
        Dock oldDock = rows.get(currentRow);
        if (currentlyFocused != null) {
            int found = oldDock.tiles().indexOf(currentlyFocused);
            if (found >= 0) colIndex = found;
        }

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
        updateIndicators(true);

        List<AppTile> nextTiles = inDock.tiles();
        if (!nextTiles.isEmpty()) {
            int targetIdx = Math.min(colIndex, nextTiles.size() - 1);
            AppTile targetTile = nextTiles.get(targetIdx);
            inDock.ensureVisible(targetTile);
            targetTile.requestFocus();
        }

        if (callbacks != null) callbacks.onRowChanged(currentRow, rows.size(), rowTitles.get(currentRow));
        return true;
    }

    void jumpToRow0() {
        if (rows.isEmpty()) return;
        if (currentRow != 0) rollRow(-currentRow, null);
        rows.get(0).scrollToStart();
    }

    private void applyRoll(float v) {
        float t = Ui.clamp01(v);
        float shift = Ui.uf(88f);

        if (outgoingRow >= 0 && outgoingRow < rows.size()) {
            Dock out = rows.get(outgoingRow);
            out.setAlpha(1f - t);
            out.setTranslationY(-rollDir * shift * t);
            float sOut = 1f - 0.07f * t;
            out.setScaleX(sOut);
            out.setScaleY(sOut);
        }
        if (currentRow >= 0 && currentRow < rows.size()) {
            Dock in = rows.get(currentRow);
            in.setAlpha(t);
            in.setTranslationY(rollDir * shift * (1f - v));
            float sIn = 0.93f + 0.07f * v;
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

    private void updateIndicators(final boolean animate) {
        for (int i = 0; i < tabViews.size(); i++) {
            TextView tv = tabViews.get(i);
            boolean active = (i == currentRow);
            tv.setTextColor(active ? 0xF5FFFFFF : 0x6EFFFFFF);
        }
        for (int i = 0; i < pipViews.size(); i++) {
            View pip = pipViews.get(i);
            boolean active = (i == currentRow);
            ViewGroup.LayoutParams lp = pip.getLayoutParams();
            lp.height = Ui.u(active ? 18 : 5);
            pip.setLayoutParams(lp);
            pip.setBackground(Ui.round(active ? 0xE8FFFFFF : 0x3EFFFFFF, Ui.uf(3f)));
        }
        pipStrip.setVisibility(rows.size() > 1 ? VISIBLE : GONE);
        tabUnderline.setVisibility(tabViews.isEmpty() ? GONE : VISIBLE);

        if (!tabViews.isEmpty()) {
            tabStrip.post(new Runnable() {
                @Override
                public void run() {
                    if (currentRow < 0 || currentRow >= tabViews.size()) return;
                    TextView activeTv = tabViews.get(currentRow);
                    float tx = activeTv.getLeft() + Ui.uf(6f);
                    float tw = Math.max(Ui.uf(20f), activeTv.getWidth() - Ui.uf(12f));
                    if (animate) {
                        underlineX.animateTo(tx);
                        underlineW.animateTo(tw);
                    } else {
                        underlineX.snap(tx);
                        underlineW.snap(tw);
                    }
                }
            });
        }
    }
}
