package com.dhruv.tvhome;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * A horizontal row of tiles: a clipped viewport holding one strip that is moved
 * with translationX, driven by a spring (soft glide, no re-layout while moving).
 *
 * The strip positions tiles by their ORDER in a list, not by child index, so two
 * tiles can swap places (reorder) without removing views - focus is never lost,
 * and each tile glides to its new spot.
 */
final class Dock extends ViewGroup {

    private final int tileW;
    private final int gap;
    private final int padStart;
    private final int padEnd;
    private final int padTop;
    private final int edgeMargin;

    private final Strip strip;
    private final Spring scroll;
    private float targetOffset;

    /** All values in design px. */
    Dock(Context c, int tileW, int gap, int padStart, int padEnd, int padTop, int edgeMargin) {
        super(c);
        this.tileW = tileW;
        this.gap = gap;
        this.padStart = padStart;
        this.padEnd = padEnd;
        this.padTop = padTop;
        this.edgeMargin = edgeMargin;
        setClipChildren(true);
        strip = new Strip(c);
        addView(strip, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scroll = new Spring(200f, 0.92f, 0.5f, new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                strip.setTranslationX(-value);
            }
        });
    }

    List<AppTile> tiles() {
        return new ArrayList<>(strip.order);
    }

    int count() {
        return strip.order.size();
    }

    void setTiles(List<AppTile> tiles) {
        strip.removeAllViews();
        strip.order.clear();
        for (AppTile t : tiles) {
            strip.addView(t, new ViewGroup.LayoutParams(t.tileWidthPx(), t.tileHeightPx()));
            strip.order.add(t);
        }
        targetOffset = 0f;
        scroll.snap(0f);
        strip.requestLayout();
    }

    void clearTiles() {
        strip.removeAllViews();
        strip.order.clear();
        targetOffset = 0f;
        scroll.snap(0f);
    }

    void scrollToStart() {
        targetOffset = 0f;
        scroll.animateTo(0f);
    }

    /** x of the left edge of slot i, in px (matches Strip layout). */
    private float slotX(int i) {
        return Ui.uf(padStart) + i * (Ui.uf(tileW) + Ui.uf(gap));
    }

    /** Scroll just enough to keep this tile comfortably on screen. */
    void ensureVisible(View tile) {
        int i = strip.order.indexOf(tile);
        int viewport = getWidth();
        if (i < 0 || viewport <= 0) return;
        float t = targetOffset;
        float left = slotX(i);
        float right = left + Ui.uf(tileW);
        float margin = Ui.uf(edgeMargin);
        if (left - t < margin) {
            t = left - margin;
        } else if (right - t > viewport - margin) {
            t = right + margin - viewport;
        }
        t = clampOffset(t);
        if (t != targetOffset) {
            targetOffset = t;
            scroll.animateTo(t);
        }
    }

    /**
     * Move a tile one slot left (-1) or right (+1), swapping with its neighbour.
     * @param lastMovable highest slot index the tile may move to (keeps the "All Apps" card last)
     * @return true if it moved
     */
    boolean move(AppTile t, int dir, int lastMovable) {
        int i = strip.order.indexOf(t);
        int j = i + dir;
        if (i < 0 || j < 0 || j > lastMovable || j >= strip.order.size()) return false;
        AppTile other = strip.order.get(j);
        float xi = slotX(i);
        float xj = slotX(j);
        strip.order.set(i, other);
        strip.order.set(j, t);
        strip.requestLayout();
        t.slideFrom(xi - xj);      // looks like it is still at the old slot, then glides over
        other.slideFrom(xj - xi);
        ensureVisible(t);
        return true;
    }

    private float clampOffset(float t) {
        float max = Math.max(0f, strip.totalWidth() - getWidth());
        return t < 0f ? 0f : (t > max ? max : t);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        strip.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        strip.layout(0, 0, strip.getMeasuredWidth(), strip.getMeasuredHeight());
    }

    /** Lays tiles out left to right in list order. */
    private final class Strip extends ViewGroup {

        final ArrayList<AppTile> order = new ArrayList<>();

        Strip(Context c) {
            super(c);
            setClipChildren(false);
            setClipToPadding(false);
        }

        int totalWidth() {
            int n = order.size();
            if (n == 0) return Ui.u(padStart + padEnd);
            return Math.round(Ui.uf(padStart) + n * Ui.uf(tileW) + (n - 1) * Ui.uf(gap) + Ui.uf(padEnd));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            for (int i = 0; i < order.size(); i++) {
                AppTile t = order.get(i);
                t.measure(MeasureSpec.makeMeasureSpec(t.tileWidthPx(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(t.tileHeightPx(), MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(totalWidth(), MeasureSpec.getSize(heightSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            for (int i = 0; i < order.size(); i++) {
                AppTile tile = order.get(i);
                int left = Math.round(slotX(i));
                int top = Ui.u(padTop);
                tile.layout(left, top, left + tile.tileWidthPx(), top + tile.tileHeightPx());
            }
        }
    }
}
