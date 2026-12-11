package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** Rounded Liquid Glass pill button (top bar, Now Playing, category filters). */
final class Pill extends TextView {

    private final GradientDrawable idle;
    private final GradientDrawable selectedIdle;
    private final GradientDrawable lit;
    private final Spring focusSpring;
    private boolean selectedState;

    Pill(Context c, String text) {
        super(c);
        setText(text);
        setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(24f));
        setGravity(Gravity.CENTER);
        setSingleLine(true);
        setEllipsize(android.text.TextUtils.TruncateAt.END);
        setPadding(Ui.u(26), Ui.u(12), Ui.u(26), Ui.u(12));
        setFocusable(true);
        setClickable(true);

        idle = Ui.round(0x2EFFFFFF, Ui.uf(40f));
        idle.setStroke(Ui.u(2), 0x48FFFFFF);
        selectedIdle = Ui.round(0x52FFFFFF, Ui.uf(40f));
        selectedIdle.setStroke(Ui.u(2), 0x88FFFFFF);
        lit = Ui.round(0xF8FFFFFF, Ui.uf(40f));

        applyVisual(false);

        focusSpring = new Spring(500f, 0.70f, 0.002f, new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                float s = 1f + 0.08f * value;
                setScaleX(s);
                setScaleY(s);
            }
        });
    }

    void setSelectedPill(boolean sel) {
        selectedState = sel;
        applyVisual(isFocused());
    }

    private void applyVisual(boolean focused) {
        if (focused) {
            setBackground(lit);
            setTextColor(0xFF10131F);
            setShadowLayer(0f, 0f, 0f, 0);
        } else {
            setBackground(selectedState ? selectedIdle : idle);
            setTextColor(0xFFFFFFFF);
            setShadowLayer(Ui.uf(4f), 0f, Ui.uf(1f), 0x66000000);
        }
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        if (focusSpring == null || idle == null || lit == null) return;
        applyVisual(gained);
        focusSpring.animateTo(gained ? 1f : 0f);
    }
}
