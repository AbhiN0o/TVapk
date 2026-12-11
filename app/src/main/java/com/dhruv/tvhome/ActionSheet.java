package com.dhruv.tvhome;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Hold-OK frosted Liquid Glass action sheet with crisp vector glyphs and Lato typography. */
final class ActionSheet extends Overlay {

    static final class Item {
        final int glyph;
        final String label;
        final Runnable action;

        Item(int glyph, String label, Runnable action) {
            this.glyph = glyph;
            this.label = label;
            this.action = action;
        }
    }

    private final GlassPanel card;

    ActionSheet(Context c, Backdrop backdrop, String title, List<Item> items) {
        super(c);
        View scrim = new View(c);
        scrim.setBackgroundColor(0x98000000);
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        card = new GlassPanel(c, backdrop, Ui.uf(36f));
        card.setTint(0xC2090C12, 0xDC05070B);

        LinearLayout outer = new LinearLayout(c);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(Ui.u(28), Ui.u(32), Ui.u(28), Ui.u(26));

        TextView t = new TextView(c);
        t.setText(title);
        t.setTypeface(Fonts.semibold());
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(34f));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(Ui.u(28), 0, Ui.u(28), Ui.u(18));
        outer.addView(t);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        for (final Item item : items) {
            MenuRow row = new MenuRow(c, item.glyph, item.label, 27f);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    close(item.action);
                }
            });
            col.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(70)));
        }
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        card.addView(outer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(card, new LayoutParams(Ui.u(640), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    @Override
    protected View contentView() {
        return card;
    }
}
