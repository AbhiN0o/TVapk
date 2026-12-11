package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** One focusable line in a menu: transparent when idle, white pill when focused. */
final class MenuRow extends TextView {

    private final GradientDrawable lit;

    MenuRow(Context c, String text, float sizeDesignPx) {
        super(c);
        setText(text);
        setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(sizeDesignPx));
        setTextColor(0xFFFFFFFF);
        setGravity(Gravity.CENTER_VERTICAL);
        setSingleLine(true);
        setPadding(Ui.u(32), 0, Ui.u(32), 0);
        setFocusable(true);
        setClickable(true);
        lit = Ui.round(0xF2FFFFFF, Ui.uf(22f));
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        if (lit == null) return;
        setBackground(gained ? lit : null);
        setTextColor(gained ? 0xFF10131F : 0xFFFFFFFF);
    }
}
