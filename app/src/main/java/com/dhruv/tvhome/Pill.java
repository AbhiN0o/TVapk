package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** Small rounded quick-action button (top right). Glass when idle, white when focused. */
final class Pill extends TextView {

    private final GradientDrawable idle;
    private final GradientDrawable lit;
    private final Spring focusSpring;

    Pill(Context c, String text) {
        super(c);
        setText(text);
        setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(26f));
        setGravity(Gravity.CENTER);
        setSingleLine(true);
        setPadding(Ui.u(32), Ui.u(14), Ui.u(32), Ui.u(14));
        setFocusable(true);
        setClickable(true);

        idle = Ui.round(0x30FFFFFF, Ui.uf(40f));
        idle.setStroke(Ui.u(2), 0x3CFFFFFF);
        lit = Ui.round(0xF5FFFFFF, Ui.uf(40f));
        setBackground(idle);
        setTextColor(0xFFFFFFFF);
        setShadowLayer(Ui.uf(4f), 0f, Ui.uf(1f), 0x66000000);

        focusSpring = new Spring(500f, 0.7f, 0.002f, new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                float s = 1f + 0.08f * value;
                setScaleX(s);
                setScaleY(s);
            }
        });
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        if (focusSpring == null || idle == null || lit == null) return; // during construction
        setBackground(gained ? lit : idle);
        setTextColor(gained ? 0xFF10131F : 0xFFFFFFFF);
        setShadowLayer(gained ? 0f : Ui.uf(4f), 0f, Ui.uf(1f), gained ? 0 : 0x66000000);
        focusSpring.animateTo(gained ? 1f : 0f);
    }
}
