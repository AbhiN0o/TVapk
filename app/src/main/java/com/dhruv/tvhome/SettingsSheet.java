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
import android.widget.TextView;

import java.util.List;

/**
 * Launcher settings. Each row is either a value (Left/Right or OK changes it, live)
 * or an action (OK runs it).
 */
final class SettingsSheet extends Overlay {

    interface OnChange {
        void onChange(int index);
    }

    static final class Setting {
        final String title;
        final String[] options; // null for an action row
        int index;
        final OnChange onChange;

        Setting(String title, String[] options, int index, OnChange onChange) {
            this.title = title;
            this.options = options;
            this.index = index;
            this.onChange = onChange;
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
        card.setTint(0x90141A2E, 0xA00E1220);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.u(32), Ui.u(28), Ui.u(32), Ui.u(24));

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(42f));
        t.setPadding(Ui.u(28), 0, Ui.u(28), Ui.u(14));
        col.addView(t);

        for (Setting s : settings) {
            col.addView(new Row(c, s), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(68)));
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(card, new LayoutParams(Ui.u(1040), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    @Override
    protected View contentView() {
        return card;
    }

    /** Title on the left, "< value >" on the right. */
    private static final class Row extends FrameLayout {
        private final Setting setting;
        private final TextView title;
        private final TextView value;
        private final GradientDrawable lit = Ui.round(0xF2FFFFFF, Ui.uf(22f));

        Row(Context c, Setting s) {
            super(c);
            this.setting = s;
            setFocusable(true);
            setClickable(true);

            title = new TextView(c);
            title.setText(s.title);
            title.setTextColor(0xFFFFFFFF);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(30f));
            title.setSingleLine(true);
            LayoutParams tl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT | Gravity.CENTER_VERTICAL);
            tl.leftMargin = Ui.u(28);
            title.setGravity(Gravity.CENTER_VERTICAL);
            addView(title, tl);

            value = new TextView(c);
            value.setTextColor(0xCCFFFFFF);
            value.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(30f));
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
            setting.onChange.onChange(setting.index);
        }

        private void refresh(boolean focused) {
            if (setting.options == null) {
                value.setText("");
            } else {
                String v = setting.options[setting.index];
                value.setText(focused ? "<  " + v + "  >" : v);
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
