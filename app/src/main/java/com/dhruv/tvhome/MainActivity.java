package com.dhruv.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.Calendar;

public class MainActivity extends Activity {

    // ===== EDIT THESE TO CUSTOMISE =====
    // Your name for the greeting. Use "" for no name.
    private static final String NAME = "Dhruv";

    // Dock order, left to right. Apps that are not installed are skipped.
    private static final String[] FAVORITES = {
            "com.google.android.youtube.tv",
            "in.startv.hotstar",
            "com.spotify.tv.android",
            "org.videolan.vlc",
            "com.sportzx.live",
            "app.netmirror.newtv",
            "tv.lumen.browse.test",
            "com.internet.tvbrowser",
            "com.nvidia.geforcenow",
            "com.yodo1.crossyroad",
            "com.FDGEntertainment.redball4.gp",
            "com.puransoftware.cricketblack",
            "fr.baka_neko.nightriders",
            "com.yablio.sendfilestotv",
            "com.android.vending",
            "com.android.tv.settings"
    };
    // ===================================

    private LinearLayout row;
    private HorizontalScrollView scroller;
    private TextView greeting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0B1020, 0xFF1B1F3B, 0xFF05060A}));

        // Top-left: greeting, clock, date
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(dp(64), dp(48), dp(64), 0);

        greeting = new TextView(this);
        greeting.setTextColor(0xAAFFFFFF);
        greeting.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        top.addView(greeting);

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("H:mm");
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 72);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        top.addView(clock);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        date.setTextColor(0x99FFFFFF);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        top.addView(date);

        root.addView(top, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Bottom: scrolling dock row
        scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFocusable(false);
        scroller.setClipToPadding(false);
        scroller.setClipChildren(false);

        row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(54), dp(30), dp(54), dp(30));
        row.setClipChildren(false);
        scroller.addView(row, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams dockParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        dockParams.bottomMargin = dp(40);
        root.addView(scroller, dockParams);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateGreeting();
        buildDock();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home pressed while already on the home screen: jump back to the first tile.
        scroller.smoothScrollTo(0, 0);
        if (row.getChildCount() > 0) row.getChildAt(0).requestFocus();
    }

    @Override
    public void onBackPressed() {
        // A launcher has nowhere to go back to.
    }

    private void updateGreeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String g = h < 12 ? "Good morning" : (h < 17 ? "Good afternoon" : "Good evening");
        if (NAME != null && !NAME.isEmpty()) g += ", " + NAME;
        greeting.setText(g);
    }

    private void buildDock() {
        row.removeAllViews();
        PackageManager pm = getPackageManager();
        for (String pkg : FAVORITES) {
            Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) continue; // not installed or not launchable
            row.addView(makeTile(pm, pkg, launch));
        }
        if (row.getChildCount() > 0) row.getChildAt(0).requestFocus();
    }

    private View makeTile(PackageManager pm, String pkg, final Intent launch) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setFocusable(true);
        tile.setClickable(true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMargins(dp(10), 0, dp(10), 0);
        tile.setLayoutParams(tp);

        // Card with the app's banner (or icon if it has no banner)
        final ImageView card = new ImageView(this);
        Drawable art = null;
        boolean isBanner = false;
        try {
            art = pm.getApplicationBanner(pkg);
            isBanner = art != null;
            if (art == null) art = pm.getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        card.setImageDrawable(art);
        card.setScaleType(isBanner ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        int pad = isBanner ? 0 : dp(26);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(cardBg(0x22FFFFFF));
        card.setClipToOutline(true);
        tile.addView(card, new LinearLayout.LayoutParams(dp(224), dp(126)));

        // Label
        TextView label = new TextView(this);
        String name = pkg;
        try {
            name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        label.setText(name);
        label.setTextColor(Color.WHITE);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        label.setSingleLine(true);
        label.setAlpha(0f);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(224),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        tile.addView(label, lp);

        final TextView labelRef = label;
        tile.setOnFocusChangeListener((v, hasFocus) -> {
            float s = hasFocus ? 1.12f : 1f;
            v.animate().scaleX(s).scaleY(s).setDuration(150).start();
            card.setBackground(cardBg(hasFocus ? 0x55FFFFFF : 0x22FFFFFF));
            labelRef.animate().alpha(hasFocus ? 1f : 0f).setDuration(150).start();
        });

        tile.setOnClickListener(v -> {
            try {
                startActivity(launch);
            } catch (ActivityNotFoundException ignored) {
            }
        });
        return tile;
    }

    private GradientDrawable cardBg(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(16));
        return d;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }
}
