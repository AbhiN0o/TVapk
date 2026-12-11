package com.dhruv.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;

import java.util.List;

/**
 * Passive notification listener that lets Home read active MediaSession metadata
 * (Spotify, YouTube Music, Plex, etc.) without any background polling.
 *
 * Enable once via ADB:
 *   adb shell cmd notification allow_listener com.dhruv.home/com.dhruv.tvhome.NowPlayingService
 */
public class NowPlayingService extends NotificationListenerService {

    static final class Track {
        final String title;
        final String artist;
        final boolean playing;
        final MediaController controller;

        Track(String title, String artist, boolean playing, MediaController controller) {
            this.title = title;
            this.artist = artist;
            this.playing = playing;
            this.controller = controller;
        }

        String displayLabel() {
            String sym = playing ? "♫ " : "⏸ ";
            if (artist != null && !artist.isEmpty()) return sym + title + " · " + artist;
            return sym + title;
        }
    }

    interface Listener {
        void onNowPlayingChanged(Track track);
    }

    private static volatile boolean connected;
    private static volatile Listener listener;
    private static volatile Track currentTrack;

    static boolean isConnected() {
        return connected;
    }

    static void setListener(Listener l) {
        listener = l;
    }

    static Track queryActive(Context c) {
        try {
            MediaSessionManager mgr = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (mgr == null) return null;
            ComponentName cn = new ComponentName(c, NowPlayingService.class);
            List<MediaController> list = mgr.getActiveSessions(cn);
            if (list == null || list.isEmpty()) return null;
            MediaController best = null;
            for (MediaController mc : list) {
                PlaybackState st = mc.getPlaybackState();
                if (st != null && st.getState() == PlaybackState.STATE_PLAYING) {
                    best = mc;
                    break;
                }
                if (best == null && mc.getMetadata() != null) best = mc;
            }
            if (best == null) return null;
            MediaMetadata md = best.getMetadata();
            if (md == null) return null;
            String title = md.getString(MediaMetadata.METADATA_KEY_TITLE);
            if (title == null || title.trim().isEmpty()) return null;
            String artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
            PlaybackState st = best.getPlaybackState();
            boolean playing = st != null && st.getState() == PlaybackState.STATE_PLAYING;
            currentTrack = new Track(title.trim(), artist == null ? "" : artist.trim(), playing, best);
            return currentTrack;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static void togglePlayPause(Context c) {
        Track t = queryActive(c);
        if (t == null || t.controller == null) return;
        try {
            if (t.playing) t.controller.getTransportControls().pause();
            else t.controller.getTransportControls().play();
        } catch (Throwable ignored) {
        }
    }

    static void skipNext(Context c) {
        Track t = queryActive(c);
        if (t == null || t.controller == null) return;
        try {
            t.controller.getTransportControls().skipToNext();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        connected = true;
        Track t = queryActive(this);
        Listener l = listener;
        if (l != null) l.onNowPlayingChanged(t);
    }

    @Override
    public void onListenerDisconnected() {
        connected = false;
        currentTrack = null;
        Listener l = listener;
        if (l != null) l.onNowPlayingChanged(null);
        super.onListenerDisconnected();
    }
}
