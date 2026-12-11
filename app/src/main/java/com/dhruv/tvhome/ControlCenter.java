package com.dhruv.tvhome;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Flagship slide-over Apple TV Control Center with vector glyphs & Lato typography.
 */
final class ControlCenter extends Overlay {

    interface Callbacks {
        void onSwitchInput(TvInputs.Input input);
        void onCycleSleepTimer();
        void onCycleDimmer();
        void onNextWallpaper();
        void onCycleWallSource();
        void onCycleClockStretch();
        void onToggleDepthClouds();
        void onLaunchLivingArt();
        void onCycleLivingArtMode();
        void onOpenAllAppsGrid();
        void onFreeRam();
        void onNowPlayingToggle();
        void onNowPlayingNext();
        void onOpenWifi();
        void onOpenBluetooth();
        void onOpenDisplay();
        void onOpenLauncherSettings();
        void onOpenAndroidSettings();
        void onShowGrantHelp();
    }

    private final GlassPanel drawer;

    ControlCenter(Context c, Backdrop backdrop, String statusLine, String sleepLabel,
                  String dimmerLabel, String sourceLabel, String sceneLabel, String stretchLabel,
                  boolean depthOn, String artLabel, List<TvInputs.Input> inputs,
                  NowPlayingService.Track track, final Callbacks cb) {
        super(c);

        View scrim = new View(c);
        scrim.setBackgroundColor(0x88000000);
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        drawer = new GlassPanel(c, backdrop, Ui.uf(42f));
        drawer.setTint(0xA6101524, 0xC0090C16);

        LinearLayout outer = new LinearLayout(c);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(Ui.u(32), Ui.u(36), Ui.u(32), Ui.u(28));

        TextView title = new TextView(c);
        title.setText("Control Center");
        title.setTypeface(Fonts.light());
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(40f));
        title.setPadding(Ui.u(24), 0, Ui.u(24), Ui.u(6));
        outer.addView(title);

        TextView sub = new TextView(c);
        sub.setText(statusLine);
        sub.setTypeface(Fonts.regular());
        sub.setTextColor(0xA8C8DAFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(21f));
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sub.setPadding(Ui.u(24), 0, Ui.u(24), Ui.u(18));
        outer.addView(sub);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);

        if (track != null) {
            addSection(c, col, "Now Playing");
            addAction(c, col, Glyphs.PLAY, (track.playing ? "Pause: " : "Play: ") + track.title, new Runnable() {
                @Override
                public void run() {
                    cb.onNowPlayingToggle();
                }
            });
            addAction(c, col, Glyphs.NEXT, "Next Track", new Runnable() {
                @Override
                public void run() {
                    cb.onNowPlayingNext();
                }
            });
        }

        addSection(c, col, "3D Living Time Installations");
        addAction(c, col, Glyphs.SPARKLE, artLabel, new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onLaunchLivingArt();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.NEXT, "Switch Installation  (Next)", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onCycleLivingArtMode();
                    }
                });
            }
        });

        if (inputs != null && !inputs.isEmpty()) {
            addSection(c, col, "TV Inputs");
            for (final TvInputs.Input in : inputs) {
                addAction(c, col, Glyphs.HDMI, in.label, new Runnable() {
                    @Override
                    public void run() {
                        close(new Runnable() {
                            @Override
                            public void run() {
                                cb.onSwitchInput(in);
                            }
                        });
                    }
                });
            }
        }

        addSection(c, col, "Atmosphere & Glass Clock");
        addAction(c, col, Glyphs.PHOTO, "Next: " + sceneLabel, new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onNextWallpaper();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.LAYERS, "Source: " + sourceLabel, new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onCycleWallSource();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.CLOCK, "Clock Height: " + stretchLabel, new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onCycleClockStretch();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.LAYERS, "Depth Occlusion: " + (depthOn ? "On" : "Off"), new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onToggleDepthClouds();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.SUN, "Night Dimmer: " + dimmerLabel, new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onCycleDimmer();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.MOON, "Sleep Timer: " + sleepLabel, new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onCycleSleepTimer();
                    }
                });
            }
        });

        addSection(c, col, "Quick Access");
        addAction(c, col, Glyphs.WIFI, "Wi-Fi & Network", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onOpenWifi();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.APPS, "All Apps Library", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onOpenAllAppsGrid();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.BOLT, "Clean Background RAM", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onFreeRam();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.BLUETOOTH, "Bluetooth & Remotes", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onOpenBluetooth();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.DISPLAY, "Display & Sound", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onOpenDisplay();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.SLIDERS, "Launcher Settings", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onOpenLauncherSettings();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.GEAR, "Android TV Settings", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onOpenAndroidSettings();
                    }
                });
            }
        });
        addAction(c, col, Glyphs.INFO, "Permissions Status", new Runnable() {
            @Override
            public void run() {
                cb.onShowGrantHelp();
            }
        });

        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        drawer.addView(outer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LayoutParams dlp = new LayoutParams(Ui.u(640), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.RIGHT);
        dlp.topMargin = Ui.u(36);
        dlp.bottomMargin = Ui.u(36);
        dlp.rightMargin = Ui.u(36);
        addView(drawer, dlp);
    }

    private void addSection(Context c, LinearLayout col, String text) {
        TextView h = new TextView(c);
        h.setText(text.toUpperCase());
        h.setTypeface(Fonts.semibold());
        h.setTextColor(0x88A8C5FF);
        h.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(18f));
        h.setLetterSpacing(0.14f);
        h.setPadding(Ui.u(24), Ui.u(22), Ui.u(24), Ui.u(8));
        col.addView(h);
    }

    private void addAction(Context c, LinearLayout col, int glyph, String label, final Runnable r) {
        MenuRow row = new MenuRow(c, glyph, label, 26f);
        row.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                r.run();
            }
        });
        col.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(66)));
    }

    @Override
    protected View contentView() {
        return drawer;
    }

    @Override
    protected boolean isDrawer() {
        return true;
    }
}
