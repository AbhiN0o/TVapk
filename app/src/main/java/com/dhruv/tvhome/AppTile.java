package com.dhruv.tvhome;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.HashMap;

/**
 * Apple TV flagship 16:9 app card with concentric corners (22px card inside 44px dock)
 * and 3 clean label visibility modes: Off (pure minimalist icons), Focused Only, or Always.
 */
final class AppTile extends FrameLayout {

    static final int KIND_DOCK = 0;
    static final int KIND_SHELF = 1;
    static final int KIND_GRID = 2;

    private static final int SHADOW_PAD = 48;

    static int dirX;
    static int dirY;

    private static final HashMap<Integer, Bitmap> SHADOWS = new HashMap<>();

    interface FocusCallback {
        void onTileFocused(AppTile tile);
    }

    final String pkg;
    final Intent launch;
    final CardArt art;
    int kind;

    private final int dw;
    private final int dh;
    private final int labelH;

    private final FrameLayout card;
    private final ImageView icon;
    private final View gloss;
    private final View glassRim;
    private final ImageView shadow;
    private final TextView labelView;

    private final Spring focus;
    private final Spring tiltX;
    private final Spring tiltY;
    private final Spring bump;
    private final Spring press;
    private final Spring grab;
    private final Spring slide;

    private final float lift;
    private final float nudgeX;
    private final float nudgeY;
    private final float parallax;
    private final float glossShift;

    private int fxTier;
    private int labelMode;
    private int bumpDx;
    private int bumpDy;
    private boolean hwLayerActive;
    private FocusCallback focusCallback;

    AppTile(Context c, CardArt a, int fxTier, int designW) {
        this(c, a, fxTier, designW, Prefs.LABELS_FOCUSED);
    }

    AppTile(Context c, CardArt a, int fxTier, int designW, int labelMode) {
        super(c);
        this.art = a;
        this.pkg = a.pkg;
        this.launch = a.launch;
        this.fxTier = fxTier;
        this.labelMode = labelMode;
        this.dw = designW;
        this.dh = Math.round(designW * 9f / 16f);
        this.labelH = (labelMode == Prefs.LABELS_OFF) ? 0 : Math.round(62f * designW / 320f);
        final float k = designW / 320f;

        lift = Ui.uf(9f * k);
        nudgeX = Ui.uf(16f * k);
        nudgeY = Ui.uf(12f * k);
        parallax = Ui.uf(1.7f * k);
        glossShift = Ui.uf(20f * k);

        setClipChildren(false);
        setClipToPadding(false);
        setFocusable(true);
        setClickable(true);

        shadow = new ImageView(c);
        shadow.setImageBitmap(shadowBitmap(dw, dh));
        shadow.setScaleType(ImageView.ScaleType.FIT_XY);
        shadow.setAlpha(0f);
        int sp = Ui.u(SHADOW_PAD * k);
        LayoutParams slp = new LayoutParams(Ui.u(dw) + 2 * sp, Ui.u(dh) + 2 * sp);
        slp.leftMargin = -sp;
        slp.topMargin = -sp;
        addView(shadow, slp);

        card = new FrameLayout(c);
        final float radius = Ui.uf(22f * k); // Concentric with 44px dock radius!
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
            }
        });
        card.setClipToOutline(true);
        card.setCameraDistance(Ui.uf(dw) * 11f);
        addView(card, new LayoutParams(Ui.u(dw), Ui.u(dh)));

        ImageView plate = new ImageView(c);
        plate.setScaleType(ImageView.ScaleType.FIT_XY);
        if (a.banner != null) {
            plate.setImageBitmap(a.banner);
        } else {
            plate.setImageDrawable(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{a.plateTop != 0 ? a.plateTop : 0xFF2E3350,
                            a.plateBottom != 0 ? a.plateBottom : 0xFF181B2E}));
        }
        card.addView(plate, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        if (a.icon != null) {
            icon = new ImageView(c);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImageBitmap(a.icon);
            int side = Math.round(a.icon.getWidth() / 1.2f * (dw / (float) a.designW));
            card.addView(icon, new LayoutParams(side, side, Gravity.CENTER));
        } else {
            icon = null;
        }

        View idleRim = new View(c);
        GradientDrawable idleD = new GradientDrawable();
        idleD.setColor(0x00000000);
        idleD.setCornerRadius(radius);
        idleD.setStroke(Math.max(1, Ui.u(1.2f * k)), 0x26FFFFFF);
        idleRim.setBackground(idleD);
        card.addView(idleRim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        gloss = new View(c);
        gloss.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00FFFFFF, 0x42FFFFFF, 0x00FFFFFF}));
        gloss.setRotation(20f);
        gloss.setAlpha(0f);
        card.addView(gloss, new LayoutParams(Ui.u(165 * k), Ui.u(dh * 2), Gravity.CENTER));

        glassRim = new View(c);
        GradientDrawable rimDrawable = new GradientDrawable();
        rimDrawable.setColor(0x00000000);
        rimDrawable.setCornerRadius(radius);
        rimDrawable.setStroke(Math.max(2, Ui.u(2.8f * k)), 0xECFFFFFF);
        glassRim.setBackground(rimDrawable);
        glassRim.setAlpha(0f);
        card.addView(glassRim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        labelView = new TextView(c);
        labelView.setText(a.label);
        labelView.setTypeface(Fonts.semibold());
        labelView.setTextColor(0xFFFFFFFF);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(designW >= 300 ? 25f : 22f));
        labelView.setLetterSpacing(0.02f);
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        labelView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labelView.setShadowLayer(Ui.uf(8f), 0f, Ui.uf(2f), 0xAA000000);
        if (labelMode == Prefs.LABELS_OFF) {
            labelView.setVisibility(GONE);
        } else {
            LayoutParams llp = new LayoutParams(Ui.u(dw), Ui.u(Math.max(32f, labelH - 14f * k)));
            llp.topMargin = Ui.u(dh) + Ui.u(20f * k);
            addView(labelView, llp);
        }

        Spring.Listener update = new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                apply();
            }
        };
        focus = new Spring(400f, 0.66f, 0.002f, update);
        tiltX = new Spring(250f, 0.54f, 0.06f, update);
        tiltY = new Spring(250f, 0.54f, 0.06f, update);
        bump = new Spring(520f, 0.42f, 0.002f, update);
        press = new Spring(620f, 0.80f, 0.002f, update);
        grab = new Spring(420f, 0.70f, 0.002f, update);
        slide = new Spring(310f, 0.82f, 0.4f, update);

        apply();
    }

    int tileWidthPx() { return Ui.u(dw); }
    int tileHeightPx() { return Ui.u(dh + labelH); }
    View cardView() { return card; }
    void setFocusCallback(FocusCallback cb) { focusCallback = cb; }

    void setEffectsTier(int tier) {
        this.fxTier = tier;
        apply();
    }

    void setLabelText(CharSequence s) {
        labelView.setText(s);
    }

    void animateEntrance(int delayMs) {
        if (fxTier == Prefs.FX_LITE) return;
        setAlpha(0f);
        setTranslationY(Ui.uf(20f));
        animate().alpha(1f).translationY(0f)
                .setStartDelay(delayMs)
                .setDuration(260L)
                .setInterpolator(new DecelerateInterpolator(2f))
                .start();
    }

    void bump(int dx, int dy) {
        bumpDx = dx;
        bumpDy = dy;
        bump.set(0f);
        bump.kick(42f);
        bump.animateTo(0f);
    }

    void setGrabbed(boolean grabbed) { grab.animateTo(grabbed ? 1f : 0f); }

    void slideFrom(float dx) {
        slide.set(dx);
        slide.animateTo(0f);
        apply();
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        if (focus == null) return;
        if (gained) {
            focus.animateTo(1f);
            if (fxTier == Prefs.FX_FULL) {
                tiltX.set(-dirX * 7.0f);
                tiltY.set(dirY * 6.0f);
                tiltX.animateTo(0f);
                tiltY.animateTo(0f);
            }
            if (focusCallback != null) focusCallback.onTileFocused(this);
        } else {
            focus.animateTo(0f);
            if (tiltX.active || tiltX.value != 0f) tiltX.animateTo(0f);
            if (tiltY.active || tiltY.value != 0f) tiltY.animateTo(0f);
        }
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        if (press != null) press.animateTo(pressed ? 1f : 0f);
    }

    private void apply() {
        boolean full = fxTier == Prefs.FX_FULL;
        boolean lite = fxTier == Prefs.FX_LITE;

        boolean moving = focus.active || tiltX.active || tiltY.active || bump.active || press.active || grab.active;
        if (moving && !hwLayerActive) {
            hwLayerActive = true;
            card.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        } else if (!moving && hwLayerActive) {
            hwLayerActive = false;
            card.setLayerType(View.LAYER_TYPE_NONE, null);
        }

        float p = focus.value;
        float a = Ui.clamp01(p);
        float scaleDelta = full ? 0.14f : (lite ? 0.08f : 0.115f);
        float s = 1f + scaleDelta * p + 0.08f * grab.value - 0.035f * press.value;
        float b = bump.value;

        setTranslationX(slide.value);
        card.setScaleX(s);
        card.setScaleY(s);
        card.setAlpha(0.88f + 0.12f * a);
        card.setTranslationX(b * bumpDx * nudgeX);
        card.setTranslationY(-lift * (p + grab.value) + b * bumpDy * nudgeY);

        shadow.setAlpha(Ui.clamp01(a + 0.4f * grab.value) * (lite ? 0.42f : 0.70f));
        shadow.setScaleX(s);
        shadow.setScaleY(s);
        shadow.setTranslationY(Ui.uf(11f) * (p + grab.value));

        glassRim.setAlpha(a * (lite ? 0.85f : 1f));

        if (labelMode == Prefs.LABELS_ALWAYS) {
            labelView.setAlpha(0.72f + 0.28f * a);
            labelView.setTranslationY((1f - a) * -Ui.uf(3f));
        } else if (labelMode == Prefs.LABELS_FOCUSED) {
            labelView.setAlpha(a);
            labelView.setTranslationY((1f - a) * -Ui.uf(6f));
        }

        if (full) {
            float ry = tiltX.value - b * bumpDx * 7.0f;
            float rx = tiltY.value + b * bumpDy * 6.0f;
            card.setRotationY(ry);
            card.setRotationX(rx);
            if (icon != null) {
                icon.setTranslationX(-ry * parallax);
                icon.setTranslationY(rx * parallax);
            }
            gloss.setTranslationX(ry * glossShift);
            gloss.setAlpha(a * 0.88f);
        } else {
            card.setRotationX(0f);
            card.setRotationY(0f);
            if (icon != null) {
                icon.setTranslationX(0f);
                icon.setTranslationY(0f);
            }
            gloss.setTranslationX(0f);
            gloss.setAlpha(lite ? 0f : a * 0.36f);
        }

        setTranslationZ(p > 0.01f || grab.value > 0.01f ? 3f : 0f);
    }

    private static Bitmap shadowBitmap(int dw, int dh) {
        Bitmap cached = SHADOWS.get(dw);
        if (cached != null) return cached;
        float k = dw / 320f;
        int pad = Ui.u(SHADOW_PAD * k);
        int w = Ui.u(dw) + 2 * pad;
        int h = Ui.u(dh) + 2 * pad;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF000000);
        p.setMaskFilter(new BlurMaskFilter(Ui.uf(26f * k), BlurMaskFilter.Blur.NORMAL));
        RectF r = new RectF(pad, pad + Ui.uf(14f * k), w - pad, h - pad + Ui.uf(10f * k));
        c.drawRoundRect(r, Ui.uf(22f * k), Ui.uf(22f * k), p);
        SHADOWS.put(dw, bmp);
        return bmp;
    }

    static void releaseShared() {
        SHADOWS.clear();
    }
}
