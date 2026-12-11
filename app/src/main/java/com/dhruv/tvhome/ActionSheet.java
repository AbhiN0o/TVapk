package com.dhruv.tvhome;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** The hold-OK menu: a frosted card with a title and a short list of actions. */
final class ActionSheet extends Overlay {

    static final class Item {
        final String label;
        final Runnable action;

        Item(String label, Runnable action) {
            this.label = label;
            this.action = action;
        }
    }

    private final GlassPanel card;

    ActionSheet(Context c, Backdrop backdrop, String title, List<Item> items) {
        super(c);
        View scrim = new View(c);
        scrim.setBackgroundColor(0x99000000);
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        card = new GlassPanel(c, backdrop, Ui.uf(36f));
        card.setTint(0x88141A2E, 0x960E1220);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.u(28), Ui.u(32), Ui.u(28), Ui.u(28));

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(36f));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(Ui.u(32), 0, Ui.u(32), Ui.u(18));
        col.addView(t);

        for (final Item item : items) {
            MenuRow row = new MenuRow(c, item.label, 32f);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    close(item.action);
                }
            });
            col.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(80)));
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(card, new LayoutParams(Ui.u(660), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    @Override
    protected View contentView() {
        return card;
    }
}
