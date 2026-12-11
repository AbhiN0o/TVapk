package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Scrollable Liquid Glass settings sheet with section headers. */
final class SettingsSheet extends Overlay {

    interface OnChange {
        void onChange(int index);
    }

    static final class Setting {
        final String title;
        final String[] options;
        final boolean header;
        int index;
        final OnChange onChange;

        Setting(String title, String[] options, int index, OnChange onChange) {
            this.title = title;
            this.options = options;
            this.index = index;
            this.onChange = onChange;
            this.header = false;
        }

        private Setting(String headerTitle) {
            this.title = headerTitle;
            this.options = null;
            this.index = 0;
            this.onChange = null;
            this.header = true;
        }

        static Setting section(String title) {
            return new Setting(title);
        }

        static Setting action(String title, final Runnable r) {
            return new Setting(title, null, 0, new OnChange() {
                @Override
                public void onChange(int index) {
                    r.run();
                }
            });
        }
    }

    private final GlassPanel card;

    SettingsSheet(Context c, Backdrop backdrop, String title, List<Setting> settings) {
        super(c);
        View scrim = new View(c);
        scrim.setBackgroundColor(0xAA000000);
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        card = new GlassPanel(c, backdrop, Ui.uf(40f));
        card.setTint(0x94141A2E, 0xA80C101E);

        LinearLayout outer = new LinearLayout(c);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(Ui.u(32), Ui.u(28), Ui.u(32), Ui.u(24));

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(40f));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(Ui.u(28), 0, Ui.u(28), Ui.u(14));
        outer.addView(t);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(true);
        sv.setSmoothScrollingEnabled(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);

        for (Setting s : settings) {
            if (s.header) {
                TextView h = new TextView(c);
                h.setText(s.title.toUpperCase());
                h.setTextColor(0x99A8C5FF);
                h.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(20f));
                h.setLetterSpacing(0.12f);
                h.setPadding(Ui.u(28), Ui.u(18), Ui.u(28), Ui.u(6));
                col.addView(h);
            } else {
                col.addView(new Row(c, s), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(64)));
            }
        }
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(760)));

        card.addView(outer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(card, new LayoutParams(Ui.u(1120), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    @Override
    protected View contentView() {
        return card;
    }

    private static final class Row extends FrameLayout {
        private final Setting setting;
        private final TextView title;
        private final TextView value;
        private final GradientDrawable lit = Ui.round(0xF5FFFFFF, Ui.uf(20f));

        Row(Context c, Setting s) {
            super(c);
            this.setting = s;
            setFocusable(true);
            setClickable(true);

            title = new TextView(c);
            title.setText(s.title);
            title.setTextColor(0xFFFFFFFF);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(28f));
            title.setSingleLine(true);
            LayoutParams tl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT | Gravity.CENTER_VERTICAL);
            tl.leftMargin = Ui.u(28);
            title.setGravity(Gravity.CENTER_VERTICAL);
            addView(title, tl);

            value = new TextView(c);
            value.setTextColor(0xCCFFFFFF);
            value.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(28f));
            value.setSingleLine(true);
            value.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams vl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            vl.rightMargin = Ui.u(28);
            addView(value, vl);
            refresh(false);

            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    step(1);
                }
            });
            setOnKeyListener(new OnKeyListener() {
                @Override
                public boolean onKey(View v, int keyCode, KeyEvent e) {
                    if (setting.options == null) return false;
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        if (e.getAction() == KeyEvent.ACTION_DOWN) {
                            step(keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
                        }
                        return true;
                    }
                    return false;
                }
            });
        }

        private void step(int dir) {
            if (setting.options != null) {
                int n = setting.options.length;
                setting.index = ((setting.index + dir) % n + n) % n;
                refresh(isFocused());
            }
            if (setting.onChange != null) setting.onChange.onChange(setting.index);
        }

        private void refresh(boolean focused) {
            if (setting.options == null) {
                value.setText(focused ? "›" : "");
            } else {
                String v = setting.options[setting.index];
                value.setText(focused ? "‹  " + v + "  ›" : v);
            }
        }

        @Override
        protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            if (lit == null) return;
            setBackground(gained ? lit : null);
            title.setTextColor(gained ? 0xFF10131F : 0xFFFFFFFF);
            value.setTextColor(gained ? 0xFF10131F : 0xCCFFFFFF);
            refresh(gained);
        }
    }
}
