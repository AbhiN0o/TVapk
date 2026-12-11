package com.dhruv.tvhome;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * SF-Symbols-inspired precision Canvas vector icon set (consistent optical stroke,
 * rounded caps & joins, zero bitmap scaling artifacts, crisp at 720p/1080p/4K).
 */
final class Glyphs {

    static final int NONE = 0;
    static final int WIFI = 1;
    static final int SPARKLE = 2;
    static final int SLIDERS = 3;
    static final int GEAR = 4;
    static final int HDMI = 5;
    static final int MOON = 6;
    static final int SUN = 7;
    static final int PHOTO = 8;
    static final int LAYERS = 9;
    static final int CLOCK = 10;
    static final int BOLT = 11;
    static final int BLUETOOTH = 12;
    static final int DISPLAY = 13;
    static final int APPS = 14;
    static final int MUSIC = 15;
    static final int OPEN = 16;
    static final int MOVE = 17;
    static final int STAR = 18;
    static final int RENAME = 19;
    static final int HIDE = 20;
    static final int INFO = 21;
    static final int POWER = 22;
    static final int PLAY = 23;
    static final int NEXT = 24;
    static final int ETHERNET = 25;
    static final int CUSTOMIZE = 26;
    static final int TAG = 27;

    private static final ThreadLocal<Paint> STROKE_TL = new ThreadLocal<Paint>() {
        @Override
        protected Paint initialValue() {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            return p;
        }
    };

    private static final ThreadLocal<Paint> FILL_TL = new ThreadLocal<Paint>() {
        @Override
        protected Paint initialValue() {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.FILL);
            return p;
        }
    };

    private static final ThreadLocal<Path> PATH_TL = new ThreadLocal<Path>() {
        @Override
        protected Path initialValue() {
            return new Path();
        }
    };

    private static final ThreadLocal<RectF> RECT_TL = new ThreadLocal<RectF>() {
        @Override
        protected RectF initialValue() {
            return new RectF();
        }
    };

    private Glyphs() {
    }

    /** Draw a glyph centered at (cx, cy) inside a box of `size` px. `level` (0..3) is used for WIFI. */
    static void draw(Canvas c, int glyph, float cx, float cy, float size, int color, int level) {
        if (glyph == NONE || size <= 1f) return;
        Paint st = STROKE_TL.get();
        Paint fl = FILL_TL.get();
        Path path = PATH_TL.get();
        RectF r = RECT_TL.get();

        float u = size / 24f; // 24x24 optical SF-Symbol grid
        st.setColor(color);
        st.setStrokeWidth(Math.max(1.6f, 2.0f * u));
        fl.setColor(color);

        c.save();
        c.translate(cx - size * 0.5f, cy - size * 0.5f);

        switch (glyph) {
            case WIFI: {
                int dim = Color.argb(Math.max(45, Color.alpha(color) / 4),
                        Color.red(color), Color.green(color), Color.blue(color));
                // Base dot
                fl.setColor(level > 0 ? color : dim);
                c.drawCircle(12f * u, 18.6f * u, 1.55f * u, fl);

                // Arc 1 (inner)
                st.setColor(level >= 1 ? color : dim);
                r.set(7.5f * u, 13.5f * u, 16.5f * u, 22.5f * u);
                c.drawArc(r, -135f, 90f, false, st);

                // Arc 2 (mid)
                st.setColor(level >= 2 ? color : dim);
                r.set(4.2f * u, 10.2f * u, 19.8f * u, 25.8f * u);
                c.drawArc(r, -135f, 90f, false, st);

                // Arc 3 (outer)
                st.setColor(level >= 3 ? color : dim);
                r.set(1.0f * u, 7.0f * u, 23.0f * u, 29.0f * u);
                c.drawArc(r, -135f, 90f, false, st);

                // Offline slash when level == 0
                if (level <= 0) {
                    st.setColor(color);
                    c.drawLine(4.5f * u, 4.5f * u, 19.5f * u, 19.5f * u, st);
                }
                break;
            }
            case ETHERNET: {
                r.set(4f * u, 4f * u, 20f * u, 18f * u);
                c.drawRoundRect(r, 2.5f * u, 2.5f * u, st);
                c.drawLine(8.5f * u, 18f * u, 8.5f * u, 21f * u, st);
                c.drawLine(15.5f * u, 18f * u, 15.5f * u, 21f * u, st);
                c.drawLine(8.5f * u, 8.5f * u, 8.5f * u, 12.5f * u, st);
                c.drawLine(12f * u, 8.5f * u, 12f * u, 12.5f * u, st);
                c.drawLine(15.5f * u, 8.5f * u, 15.5f * u, 12.5f * u, st);
                break;
            }
            case SPARKLE: {
                // Sleek 4-point celestial star + tiny companion orbit sparkle
                path.reset();
                path.moveTo(12f * u, 2.5f * u);
                path.quadTo(12.6f * u, 11.4f * u, 21.5f * u, 12f * u);
                path.quadTo(12.6f * u, 12.6f * u, 12f * u, 21.5f * u);
                path.quadTo(11.4f * u, 12.6f * u, 2.5f * u, 12f * u);
                path.quadTo(11.4f * u, 11.4f * u, 12f * u, 2.5f * u);
                path.close();
                c.drawPath(path, fl);
                c.drawCircle(18.8f * u, 5.2f * u, 1.3f * u, fl);
                break;
            }
            case SLIDERS: {
                // Classic Apple Control Center two horizontal pill toggles
                r.set(3f * u, 5.2f * u, 21f * u, 10.6f * u);
                c.drawRoundRect(r, 2.7f * u, 2.7f * u, st);
                c.drawCircle(17.5f * u, 7.9f * u, 1.55f * u, fl);

                r.set(3f * u, 13.4f * u, 21f * u, 18.8f * u);
                c.drawRoundRect(r, 2.7f * u, 2.7f * u, st);
                c.drawCircle(6.5f * u, 16.1f * u, 1.55f * u, fl);
                break;
            }
            case GEAR: {
                c.drawCircle(12f * u, 12f * u, 3.6f * u, st);
                c.drawCircle(12f * u, 12f * u, 7.1f * u, st);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45.0);
                    float x0 = 12f * u + (float) Math.cos(a) * 7.2f * u;
                    float y0 = 12f * u + (float) Math.sin(a) * 7.2f * u;
                    float x1 = 12f * u + (float) Math.cos(a) * 9.8f * u;
                    float y1 = 12f * u + (float) Math.sin(a) * 9.8f * u;
                    c.drawLine(x0, y0, x1, y1, st);
                }
                break;
            }
            case HDMI: {
                r.set(3f * u, 5f * u, 21f * u, 17f * u);
                c.drawRoundRect(r, 2.6f * u, 2.6f * u, st);
                c.drawLine(8f * u, 20.5f * u, 16f * u, 20.5f * u, st);
                c.drawLine(12f * u, 17f * u, 12f * u, 20.5f * u, st);
                // Input arrow entering screen
                c.drawLine(8f * u, 11f * u, 15.5f * u, 11f * u, st);
                c.drawLine(13f * u, 8.6f * u, 15.5f * u, 11f * u, st);
                c.drawLine(13f * u, 13.4f * u, 15.5f * u, 11f * u, st);
                break;
            }
            case MOON: {
                path.reset();
                r.set(4.5f * u, 4.5f * u, 19.5f * u, 19.5f * u);
                path.addArc(r, 35f, 220f);
                path.quadTo(11f * u, 13f * u, 17.8f * u, 16.2f * u);
                c.drawPath(path, st);
                break;
            }
            case SUN: {
                c.drawCircle(12f * u, 12f * u, 4.2f * u, st);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45.0);
                    c.drawLine(
                            12f * u + (float) Math.cos(a) * 7.2f * u, 12f * u + (float) Math.sin(a) * 7.2f * u,
                            12f * u + (float) Math.cos(a) * 9.8f * u, 12f * u + (float) Math.sin(a) * 9.8f * u, st);
                }
                break;
            }
            case PHOTO: {
                r.set(3.5f * u, 5f * u, 20.5f * u, 19f * u);
                c.drawRoundRect(r, 2.5f * u, 2.5f * u, st);
                c.drawCircle(8.5f * u, 9.5f * u, 1.4f * u, fl);
                path.reset();
                path.moveTo(4.5f * u, 17.5f * u);
                path.lineTo(10f * u, 12.2f * u);
                path.lineTo(13.5f * u, 15.5f * u);
                path.lineTo(16.5f * u, 12.8f * u);
                path.lineTo(19.5f * u, 17.5f * u);
                c.drawPath(path, st);
                break;
            }
            case LAYERS: {
                path.reset();
                path.moveTo(12f * u, 4f * u);
                path.lineTo(20.5f * u, 8.8f * u);
                path.lineTo(12f * u, 13.6f * u);
                path.lineTo(3.5f * u, 8.8f * u);
                path.close();
                c.drawPath(path, st);
                c.drawLine(3.5f * u, 13.2f * u, 12f * u, 18f * u, st);
                c.drawLine(12f * u, 18f * u, 20.5f * u, 13.2f * u, st);
                break;
            }
            case CLOCK: {
                c.drawCircle(12f * u, 12f * u, 8.5f * u, st);
                c.drawLine(12f * u, 7.2f * u, 12f * u, 12f * u, st);
                c.drawLine(12f * u, 12f * u, 15.8f * u, 14.2f * u, st);
                break;
            }
            case BOLT: {
                path.reset();
                path.moveTo(13.5f * u, 3f * u);
                path.lineTo(6.5f * u, 13f * u);
                path.lineTo(12f * u, 13f * u);
                path.lineTo(10.5f * u, 21f * u);
                path.lineTo(17.5f * u, 11f * u);
                path.lineTo(12f * u, 11f * u);
                path.close();
                c.drawPath(path, st);
                break;
            }
            case BLUETOOTH: {
                path.reset();
                path.moveTo(7.5f * u, 8f * u);
                path.lineTo(16.5f * u, 16f * u);
                path.lineTo(12f * u, 20.5f * u);
                path.lineTo(12f * u, 3.5f * u);
                path.lineTo(16.5f * u, 8f * u);
                path.lineTo(7.5f * u, 16f * u);
                c.drawPath(path, st);
                break;
            }
            case DISPLAY: {
                r.set(3f * u, 4.5f * u, 21f * u, 16.5f * u);
                c.drawRoundRect(r, 2.4f * u, 2.4f * u, st);
                c.drawLine(9f * u, 20f * u, 15f * u, 20f * u, st);
                c.drawLine(12f * u, 16.5f * u, 12f * u, 20f * u, st);
                break;
            }
            case APPS: {
                float b = 6.2f * u;
                float cr = 1.6f * u;
                r.set(4.5f * u, 4.5f * u, 4.5f * u + b, 4.5f * u + b);
                c.drawRoundRect(r, cr, cr, st);
                r.set(13.3f * u, 4.5f * u, 13.3f * u + b, 4.5f * u + b);
                c.drawRoundRect(r, cr, cr, st);
                r.set(4.5f * u, 13.3f * u, 4.5f * u + b, 13.3f * u + b);
                c.drawRoundRect(r, cr, cr, st);
                r.set(13.3f * u, 13.3f * u, 13.3f * u + b, 13.3f * u + b);
                c.drawRoundRect(r, cr, cr, st);
                break;
            }
            case MUSIC: {
                c.drawCircle(8f * u, 17.5f * u, 2.4f * u, st);
                c.drawCircle(17f * u, 15.5f * u, 2.4f * u, st);
                c.drawLine(10.4f * u, 17.5f * u, 10.4f * u, 6.5f * u, st);
                c.drawLine(19.4f * u, 15.5f * u, 19.4f * u, 4.5f * u, st);
                c.drawLine(10.4f * u, 6.5f * u, 19.4f * u, 4.5f * u, st);
                break;
            }
            case OPEN: {
                r.set(4.5f * u, 6.5f * u, 17.5f * u, 19.5f * u);
                c.drawRoundRect(r, 2.2f * u, 2.2f * u, st);
                c.drawLine(13f * u, 11f * u, 20f * u, 4f * u, st);
                c.drawLine(15f * u, 4f * u, 20f * u, 4f * u, st);
                c.drawLine(20f * u, 4f * u, 20f * u, 9f * u, st);
                break;
            }
            case MOVE: {
                c.drawLine(4.5f * u, 12f * u, 19.5f * u, 12f * u, st);
                c.drawLine(7.5f * u, 9f * u, 4.5f * u, 12f * u, st);
                c.drawLine(7.5f * u, 15f * u, 4.5f * u, 12f * u, st);
                c.drawLine(16.5f * u, 9f * u, 19.5f * u, 12f * u, st);
                c.drawLine(16.5f * u, 15f * u, 19.5f * u, 12f * u, st);
                break;
            }
            case STAR: {
                path.reset();
                for (int i = 0; i < 10; i++) {
                    double a = Math.toRadians(i * 36.0 - 90.0);
                    float rad = (i % 2 == 0 ? 8.5f : 3.8f) * u;
                    float px = 12f * u + (float) Math.cos(a) * rad;
                    float py = 12f * u + (float) Math.sin(a) * rad;
                    if (i == 0) path.moveTo(px, py);
                    else path.lineTo(px, py);
                }
                path.close();
                c.drawPath(path, st);
                break;
            }
            case RENAME: {
                path.reset();
                path.moveTo(5f * u, 19f * u);
                path.lineTo(6.5f * u, 14f * u);
                path.lineTo(15.5f * u, 5f * u);
                path.lineTo(19f * u, 8.5f * u);
                path.lineTo(10f * u, 17.5f * u);
                path.close();
                c.drawPath(path, st);
                break;
            }
            case HIDE: {
                path.reset();
                path.moveTo(3f * u, 12f * u);
                path.quadTo(12f * u, 4.5f * u, 21f * u, 12f * u);
                path.quadTo(12f * u, 19.5f * u, 3f * u, 12f * u);
                c.drawPath(path, st);
                c.drawCircle(12f * u, 12f * u, 2.5f * u, st);
                c.drawLine(5f * u, 5f * u, 19f * u, 19f * u, st);
                break;
            }
            case INFO: {
                c.drawCircle(12f * u, 12f * u, 8.5f * u, st);
                c.drawCircle(12f * u, 8.2f * u, 1.1f * u, fl);
                c.drawLine(12f * u, 11.5f * u, 12f * u, 16.2f * u, st);
                break;
            }
            case POWER: {
                r.set(5.2f * u, 5.2f * u, 18.8f * u, 18.8f * u);
                c.drawArc(r, -55f, 290f, false, st);
                c.drawLine(12f * u, 3.8f * u, 12f * u, 11.2f * u, st);
                break;
            }
            case PLAY: {
                path.reset();
                path.moveTo(8f * u, 6f * u);
                path.lineTo(18.5f * u, 12f * u);
                path.lineTo(8f * u, 18f * u);
                path.close();
                c.drawPath(path, st);
                break;
            }
            case NEXT: {
                path.reset();
                path.moveTo(6f * u, 6.5f * u);
                path.lineTo(14.5f * u, 12f * u);
                path.lineTo(6f * u, 17.5f * u);
                path.close();
                c.drawPath(path, st);
                c.drawLine(17.5f * u, 6.5f * u, 17.5f * u, 17.5f * u, st);
                break;
            }
            case CUSTOMIZE: {
                // Sleek studio magic-wand + sparkle icon for dedicated Launcher Settings orb!
                c.drawLine(4.5f * u, 19.5f * u, 15.2f * u, 8.8f * u, st);
                c.drawLine(12.2f * u, 8.8f * u, 15.2f * u, 11.8f * u, st);
                // Top-right 4-point star burst
                c.drawLine(17.5f * u, 3.2f * u, 17.5f * u, 7.6f * u, st);
                c.drawLine(15.3f * u, 5.4f * u, 19.7f * u, 5.4f * u, st);
                c.drawCircle(11.5f * u, 4.6f * u, 1.1f * u, fl);
                c.drawCircle(19.6f * u, 11.4f * u, 1.1f * u, fl);
                break;
            }
            case TAG: {
                r.set(3.5f * u, 7f * u, 20.5f * u, 17f * u);
                c.drawRoundRect(r, 2.5f * u, 2.5f * u, st);
                c.drawLine(7.5f * u, 12f * u, 16.5f * u, 12f * u, st);
                break;
            }
            default:

                break;
        }

        c.restore();
    }
}
