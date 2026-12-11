package com.dhruv.tvhome;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Sleek Apple TV frosted Liquid Glass volume HUD that auto-hides after 2.2s. */
final class VolumeOverlay extends FrameLayout {

    private final GlassPanel pill;
    private final TextView icon;
    private final View barFill;
    private final TextView pct;
    private final Spring appear;
    private final Spring level;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int trackW;

    VolumeOverlay(Context c, Backdrop backdrop) {
        super(c);
        setAlpha(0f);
        setVisibility(GONE);
        trackW = Ui.u(300);

        pill = new GlassPanel(c, backdrop, Ui.uf(36f));
        pill.setTint(0x9C121828, 0xB20A0E18);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.u(28), Ui.u(15), Ui.u(28), Ui.u(15));

        icon = new TextView(c);
        icon.setText("VOL");
        icon.setTypeface(Fonts.semibold());
        icon.setTextColor(0xE8FFFFFF);
        icon.setLetterSpacing(0.08f);
        icon.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(20f));
        row.addView(icon);

        FrameLayout trackWrap = new FrameLayout(c);
        LinearLayout.LayoutParams tw = new LinearLayout.LayoutParams(trackW, Ui.u(8));
        tw.leftMargin = Ui.u(20);
        tw.rightMargin = Ui.u(20);
        View track = new View(c);
        track.setBackground(Ui.round(0x36FFFFFF, Ui.uf(5f)));
        trackWrap.addView(track, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        barFill = new View(c);
        barFill.setBackground(Ui.round(0xF5FFFFFF, Ui.uf(5f)));
        trackWrap.addView(barFill, new LayoutParams(trackW, LayoutParams.MATCH_PARENT));
        barFill.setPivotX(0f);
        barFill.setScaleX(0f);
        row.addView(trackWrap, tw);

        pct = new TextView(c);
        pct.setText("50%");
        pct.setTypeface(Fonts.semibold());
        pct.setTextColor(0xD8FFFFFF);
        pct.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(22f));
        pct.setGravity(Gravity.RIGHT);
        row.addView(pct, new LinearLayout.LayoutParams(Ui.u(68), LayoutParams.WRAP_CONTENT));

        pill.addView(row, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        addView(pill, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        appear = new Spring(420f, 0.85f, 0.004f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                float a = Ui.clamp01(v);
                setAlpha(a);
                pill.setTranslationY((1f - v) * -Ui.uf(16f));
                if (a <= 0.005f && !appear.active) setVisibility(GONE);
            }
        });
        level = new Spring(320f, 0.85f, 0.004f, new Spring.Listener() {
            @Override
            public void onSpring(float v) {
                barFill.setScaleX(Ui.clamp01(v));
            }
        });
    }

    void showVolume(int current, int max, boolean muted) {
        float frac = (max <= 0 || muted) ? 0f : Ui.clamp01(current / (float) max);
        icon.setText(muted || current == 0 ? "MUTE" : "VOL");
        pct.setText(muted ? "0%" : Math.round(frac * 100f) + "%");
        setVisibility(VISIBLE);
        appear.animateTo(1f);
        level.animateTo(frac);
        handler.removeCallbacks(hideTask);
        handler.postDelayed(hideTask, 2200L);
    }

    private final Runnable hideTask = new Runnable() {
        @Override
        public void run() {
            appear.animateTo(0f);
        }
    };
}
