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
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.HashMap;

/**
 * One 16:9 app card with its label underneath. Used in three sizes: the dock,
 * the shelf above it, and the All Apps grid.
 *
 * The TILE is the focusable view and never moves by itself (so D-pad focus
 * search stays stable). Only the CARD inside it scales / tilts / lifts.
 *
 * All motion is spring-driven and only runs while something moves:
 *  - focus: scale + lift, soft shadow, gloss streak, label fade-in
 *  - arrival tilt toward where you came from, with icon parallax (depth)
 *  - bump: a rubber-band nudge when you press toward an edge and can't move
 *  - grab: lifted "picked up" look while you reorder
 *  - slide: smooth glide into place when neighbours swap places
 * "Lite" mode drops tilt / parallax / gloss and uses a smaller scale.
 */
final class AppTile extends FrameLayout {

    static final int KIND_DOCK = 0;
    static final int KIND_SHELF = 1;
    static final int KIND_GRID = 2;

    private static final int SHADOW_PAD = 48;

    /** Last D-pad direction, set by the activity just before focus moves. */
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

    /** Design px. */
    private final int dw;
    private final int dh;
    private final int labelH;

    private final FrameLayout card;
    private final ImageView icon;
    private final View gloss;
    private final ImageView shadow;
    private final TextView labelView;

    private final Spring focus;
    private final Spring tiltX;   // degrees, left/right lean (rotationY)
    private final Spring tiltY;   // degrees, up/down lean (rotationX)
    private final Spring bump;
    private final Spring press;
    private final Spring grab;
    private final Spring slide;   // px, tile-level translationX

    private final float lift;
    private final float nudgeX;
    private final float nudgeY;
    private final float parallax;
    private final float glossShift;

    private boolean lite;
    private int bumpDx;
    private int bumpDy;
    private FocusCallback focusCallback;

    AppTile(Context c, CardArt a, boolean lite, int designW) {
        super(c);
        this.art = a;
        this.pkg = a.pkg;
        this.launch = a.launch;
        this.lite = lite;
        this.dw = designW;
        this.dh = Math.round(designW * 9f / 16f);
        this.labelH = Math.round(70f * designW / 320f);
        final float k = designW / 320f;

        lift = Ui.uf(8f * k);
        nudgeX = Ui.uf(16f * k);
        nudgeY = Ui.uf(12f * k);
        parallax = Ui.uf(1.5f * k);
        glossShift = Ui.uf(18f * k);

        setClipChildren(false);
        setClipToPadding(false);
        setFocusable(true);
        setClickable(true);

        // --- soft shadow (one shared bitmap per size) ---
        shadow = new ImageView(c);
        shadow.setImageBitmap(shadowBitmap(dw, dh));
        shadow.setScaleType(ImageView.ScaleType.FIT_XY);
        shadow.setAlpha(0f);
        int sp = Ui.u(SHADOW_PAD * k);
        LayoutParams slp = new LayoutParams(Ui.u(dw) + 2 * sp, Ui.u(dh) + 2 * sp);
        slp.leftMargin = -sp;
        slp.topMargin = -sp;
        addView(shadow, slp);

        // --- card (rounded, clips its layers) ---
        card = new FrameLayout(c);
        final float radius = Ui.uf(28f * k);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
            }
        });
        card.setClipToOutline(true);
        card.setCameraDistance(Ui.uf(dw) * 10f); // flat-ish perspective: tilt without distortion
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
            // Bitmaps are rendered at 1.2x; show at design size so they stay sharp when scaled.
            int side = Math.round(a.icon.getWidth() / 1.2f * (dw / (float) a.designW));
            card.addView(icon, new LayoutParams(side, side, Gravity.CENTER));
        } else {
            icon = null;
        }

        // Soft diagonal light streak; slides with the tilt.
        gloss = new View(c);
        gloss.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00FFFFFF, 0x3CFFFFFF, 0x00FFFFFF}));
        gloss.setRotation(18f);
        gloss.setAlpha(0f);
        card.addView(gloss, new LayoutParams(Ui.u(150 * k), Ui.u(dh * 2), Gravity.CENTER));

        // --- label ---
        labelView = new TextView(c);
        labelView.setText(a.label);
        labelView.setTextColor(0xFFFFFFFF);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(designW >= 300 ? 30f : 25f));
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        labelView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labelView.setShadowLayer(Ui.uf(6f), 0f, Ui.uf(2f), 0x99000000);
        labelView.setAlpha(0f);
        LayoutParams llp = new LayoutParams(Ui.u(dw), Ui.u(labelH - 18f * k));
        llp.topMargin = Ui.u(dh) + Ui.u(26f * k);
        addView(labelView, llp);

        // --- springs ---
        Spring.Listener update = new Spring.Listener() {
            @Override
            public void onSpring(float value) {
                apply();
            }
        };
        focus = new Spring(380f, 0.62f, 0.002f, update);
        tiltX = new Spring(260f, 0.5f, 0.05f, update);
        tiltY = new Spring(260f, 0.5f, 0.05f, update);
        bump = new Spring(500f, 0.42f, 0.002f, update);
        press = new Spring(600f, 0.8f, 0.002f, update);
        grab = new Spring(420f, 0.7f, 0.002f, update);
        slide = new Spring(300f, 0.8f, 0.4f, update);

        apply();
    }

    // ---- sizes ----

    int tileWidthPx() {
        return Ui.u(dw);
    }

    int tileHeightPx() {
        return Ui.u(dh + labelH);
    }

    View cardView() {
        return card;
    }

    void setFocusCallback(FocusCallback cb) {
        focusCallback = cb;
    }

    void setLite(boolean lite) {
        this.lite = lite;
        apply();
    }

    void setLabelText(CharSequence s) {
        labelView.setText(s);
    }

    // ---- motion hooks ----

    /** Nudge the card toward (dx, dy) when focus can't move any further. */
    void bump(int dx, int dy) {
        bumpDx = dx;
        bumpDy = dy;
        bump.set(0f);
        bump.kick(40f);
        bump.animateTo(0f);
    }

    /** Picked-up look while reordering. */
    void setGrabbed(boolean grabbed) {
        grab.animateTo(grabbed ? 1f : 0f);
    }

    /** Start drawn dx px away from the layout position and glide home. */
    void slideFrom(float dx) {
        slide.set(dx);
        slide.animateTo(0f);
        apply();
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        if (focus == null) return; // called during construction
        if (gained) {
            focus.animateTo(1f);
            if (!lite) {
                // Lean toward where you came from, then settle.
                tiltX.set(-dirX * 7f);
                tiltY.set(dirY * 6f);
                tiltX.animateTo(0f);
                tiltY.animateTo(0f);
            }
            if (focusCallback != null) focusCallback.onTileFocused(this);
        } else {
            focus.animateTo(0f);
            tiltX.animateTo(0f);
            tiltY.animateTo(0f);
        }
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        if (press != null) press.animateTo(pressed ? 1f : 0f);
    }

    /** Push the current spring values onto the views. Cheap; called while moving. */
    private void apply() {
        float p = focus.value;
        float a = Ui.clamp01(p);
        float s = 1f + (lite ? 0.08f : 0.15f) * p + 0.08f * grab.value - 0.035f * press.value;
        float b = bump.value;

        setTranslationX(slide.value);
        card.setScaleX(s);
        card.setScaleY(s);
        card.setTranslationX(b * bumpDx * nudgeX);
        card.setTranslationY(-lift * (p + grab.value) + b * bumpDy * nudgeY);

        shadow.setAlpha(Ui.clamp01(a + 0.4f * grab.value) * (lite ? 0.45f : 0.62f));
        shadow.setScaleX(s);
        shadow.setScaleY(s);
        shadow.setTranslationY(Ui.uf(10f) * (p + grab.value));

        labelView.setAlpha(a);
        labelView.setTranslationY((1f - a) * -Ui.uf(8f));

        if (lite) {
            card.setRotationX(0f);
            card.setRotationY(0f);
            if (icon != null) {
                icon.setTranslationX(0f);
                icon.setTranslationY(0f);
            }
            gloss.setAlpha(0f);
        } else {
            float ry = tiltX.value - b * bumpDx * 7f;
            float rx = tiltY.value + b * bumpDy * 6f;
            card.setRotationY(ry);
            card.setRotationX(rx);
            if (icon != null) {
                icon.setTranslationX(-ry * parallax);
                icon.setTranslationY(rx * parallax);
            }
            gloss.setTranslationX(ry * glossShift);
            gloss.setAlpha(a);
        }

        // Focused / grabbed tile draws above its neighbours (z-order only; no outline, so no system shadow).
        setTranslationZ(p > 0.01f || grab.value > 0.01f ? 2f : 0f);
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
        p.setMaskFilter(new BlurMaskFilter(Ui.uf(24f * k), BlurMaskFilter.Blur.NORMAL));
        RectF r = new RectF(pad, pad + Ui.uf(14f * k), w - pad, h - pad + Ui.uf(10f * k));
        c.drawRoundRect(r, Ui.uf(28f * k), Ui.uf(28f * k), p);
        SHADOWS.put(dw, bmp);
        return bmp;
    }

    /** Free the shared shadow bitmaps (memory trim). They are rebuilt on demand. */
    static void releaseShared() {
        SHADOWS.clear();
    }
}
