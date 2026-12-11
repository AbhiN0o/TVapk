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
 * Right-edge slide-over Apple TV Control Center:
 *  - Launch 3D Kinetic Time Sculptures (ClockClock / Pendulum Wave / Sisyphus Sand) + Finish
 *  - Direct HDMI / TV Input Switcher
 *  - Quick Wallpaper Next, Source Switch, Clock Stretch & Depth Clouds
 *  - Sleep Timer, Night Dimmer, All Apps Grid, RAM Cleaner & System Settings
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
        void onLaunchKineticSaver();
        void onCycleKineticMode();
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
                  boolean depthOn, String kineticLabel, List<TvInputs.Input> inputs,
                  NowPlayingService.Track track, final Callbacks cb) {
        super(c);

        View scrim = new View(c);
        scrim.setBackgroundColor(0x88000000);
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        drawer = new GlassPanel(c, backdrop, Ui.uf(42f));
        drawer.setTint(0x9A131A2E, 0xB40A0E1B);

        LinearLayout outer = new LinearLayout(c);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(Ui.u(32), Ui.u(34), Ui.u(32), Ui.u(28));

        TextView title = new TextView(c);
        title.setText("Control Center");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(42f));
        title.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        title.setPadding(Ui.u(24), 0, Ui.u(24), Ui.u(6));
        outer.addView(title);

        TextView sub = new TextView(c);
        sub.setText(statusLine);
        sub.setTextColor(0xB3C8DAFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(23f));
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sub.setPadding(Ui.u(24), 0, Ui.u(24), Ui.u(16));
        outer.addView(sub);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);

        if (track != null) {
            addSection(c, col, "Now Playing");
            addAction(c, col, (track.playing ? "Pause: " : "Play: ") + track.title, new Runnable() {
                @Override
                public void run() {
                    cb.onNowPlayingToggle();
                }
            });
            addAction(c, col, "Next Track", new Runnable() {
                @Override
                public void run() {
                    cb.onNowPlayingNext();
                }
            });
        }

        addSection(c, col, "3D Kinetic Time Sculptures");
        addAction(c, col, "Launch: " + kineticLabel, new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onLaunchKineticSaver();
                    }
                });
            }
        });
        addAction(c, col, "Switch Sculpture  (Next)", new Runnable() {
            @Override
            public void run() {
                close(new Runnable() {
                    @Override
                    public void run() {
                        cb.onCycleKineticMode();
                    }
                });
            }
        });

        if (inputs != null && !inputs.isEmpty()) {
            addSection(c, col, "TV Inputs (HDMI / AV)");
            for (final TvInputs.Input in : inputs) {
                addAction(c, col, "Switch to " + in.label, new Runnable() {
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

        addSection(c, col, "Wallpaper, Glass Clock & Mood");
        addAction(c, col, "Next Wallpaper: " + sceneLabel, new Runnable() {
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
        addAction(c, col, "Source: " + sourceLabel + "  (Switch)", new Runnable() {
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
        addAction(c, col, "Clock Height: " + stretchLabel, new Runnable() {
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
        addAction(c, col, "Depth Occlusion & Clouds: " + (depthOn ? "On" : "Off"), new Runnable() {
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
        addAction(c, col, "Night Dimmer: " + dimmerLabel, new Runnable() {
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
        addAction(c, col, "Sleep Timer: " + sleepLabel, new Runnable() {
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

        addSection(c, col, "Apps & System Tools");
        addAction(c, col, "Open Full All Apps Grid", new Runnable() {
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
        addAction(c, col, "Clean Background RAM", new Runnable() {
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
        addAction(c, col, "Launcher Settings", new Runnable() {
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
        addAction(c, col, "Wi-Fi & Network", new Runnable() {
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
        addAction(c, col, "Bluetooth & Remotes", new Runnable() {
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
        addAction(c, col, "Display & Sound Settings", new Runnable() {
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
        addAction(c, col, "Android TV Settings", new Runnable() {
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
        addAction(c, col, "ADB Top Shelf / Now Playing Status", new Runnable() {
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

        LayoutParams dlp = new LayoutParams(Ui.u(660), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.RIGHT);
        dlp.topMargin = Ui.u(36);
        dlp.bottomMargin = Ui.u(36);
        dlp.rightMargin = Ui.u(36);
        addView(drawer, dlp);
    }

    private void addSection(Context c, LinearLayout col, String text) {
        TextView h = new TextView(c);
        h.setText(text.toUpperCase());
        h.setTextColor(0x99A8C5FF);
        h.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(20f));
        h.setLetterSpacing(0.12f);
        h.setPadding(Ui.u(24), Ui.u(20), Ui.u(24), Ui.u(6));
        col.addView(h);
    }

    private void addAction(Context c, LinearLayout col, String label, final Runnable r) {
        MenuRow row = new MenuRow(c, label, 28f);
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
