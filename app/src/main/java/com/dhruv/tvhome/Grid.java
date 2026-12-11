package com.dhruv.tvhome;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/** Vertical grid of tiles with spring-glide scrolling (used by All Apps). */
final class Grid extends ViewGroup {

    private final int columns;
    private final int gapX;
    private final int gapY;
    private final int padX;
    private final int padTop;
    private final int padBottom;
    private final int edgeMargin;

    private final ArrayList<AppTile> tiles = new ArrayList<>();
    private final Spring scroll;
    private float targetOffset;

    /** All values in design px. */
    Grid(Context c, int columns, int gapX, int gapY, int padX, int padTop, int padBottom, int edgeMargin) {
        super(c);
        this.columns = columns;
        this.gapX = gapX;
        this.gapY = gapY;
        this.padX = padX;
        this.padTop = padTop;
        this.padBottom = padBottom;
        this.edgeMargin = edgeMargin;
        setClipChildren(false);
        scroll = new Spring(210f, 0.92f, 0.5f, new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                setScrollOffsetPx(value);
            }
        });
    }

    private void setScrollOffsetPx(float v) {
        for (int i = 0; i < tiles.size(); i++) tiles.get(i).setTranslationY(-v);
    }

    void setTiles(List<AppTile> list) {
        removeAllViews();
        tiles.clear();
        for (AppTile t : list) {
            addView(t, new ViewGroup.LayoutParams(t.tileWidthPx(), t.tileHeightPx()));
            tiles.add(t);
        }
        targetOffset = 0f;
        scroll.set(0f);
        requestLayout();
    }

    void clear() {
        removeAllViews();
        tiles.clear();
        targetOffset = 0f;
        scroll.set(0f);
    }

    int count() {
        return tiles.size();
    }

    AppTile get(int i) {
        return tiles.get(i);
    }

    private int rowHeightPx() {
        if (tiles.isEmpty()) return 0;
        return tiles.get(0).tileHeightPx() + Ui.u(gapY);
    }

    private float contentHeight() {
        int rows = (tiles.size() + columns - 1) / columns;
        return Ui.uf(padTop) + rows * rowHeightPx() - Ui.uf(gapY) + Ui.uf(padBottom);
    }

    /** Scroll just enough to keep this tile (and its label) comfortably in view. */
    void ensureVisible(View tile) {
        int i = tiles.indexOf(tile);
        int viewport = getHeight();
        if (i < 0 || viewport <= 0) return;
        int row = i / columns;
        float top = Ui.uf(padTop) + row * rowHeightPx();
        float bottom = top + tiles.get(i).tileHeightPx();
        float margin = Ui.uf(edgeMargin);
        float t = targetOffset;
        if (top - t < margin) {
            t = top - margin;
        } else if (bottom - t > viewport - margin) {
            t = bottom + margin - viewport;
        }
        float max = Math.max(0f, contentHeight() - viewport);
        t = t < 0f ? 0f : (t > max ? max : t);
        if (t != targetOffset) {
            targetOffset = t;
            scroll.animateTo(t);
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        for (int i = 0; i < tiles.size(); i++) {
            AppTile t = tiles.get(i);
            t.measure(MeasureSpec.makeMeasureSpec(t.tileWidthPx(), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(t.tileHeightPx(), MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (tiles.isEmpty()) return;
        int tw = tiles.get(0).tileWidthPx();
        // Centre the columns horizontally inside the padding.
        float avail = (r - l) - 2f * Ui.uf(padX);
        float used = columns * tw + (columns - 1) * Ui.uf(gapX);
        float startX = Ui.uf(padX) + Math.max(0f, (avail - used) / 2f);
        for (int i = 0; i < tiles.size(); i++) {
            AppTile tile = tiles.get(i);
            int row = i / columns;
            int col = i % columns;
            int left = Math.round(startX + col * (tw + Ui.uf(gapX)));
            int top = Math.round(Ui.uf(padTop) + row * rowHeightPx());
            tile.layout(left, top, left + tile.tileWidthPx(), top + tile.tileHeightPx());
        }
        setScrollOffsetPx(scroll.value);
    }
}
