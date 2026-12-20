package com.taneutn.edgepanel;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;

import java.util.List;

public class MusicSessionHelper {

    public interface Listener {
        void onSessionsChanged();
        void onMetadataChanged();
        void onPlaybackStateChanged();
    }

    private final Context ctx;
    private final Handler handler;
    private final MediaSessionManager manager;
    private final ComponentName component;
    private Listener listener;
    private boolean registered;
    private MediaController controller;
    private MediaController.Callback callback;

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsListener =
            new MediaSessionManager.OnActiveSessionsChangedListener() {
                @Override
                public void onActiveSessionsChanged(List<MediaController> controllers) {
                    bindBestController();
                    Listener l = listener;
                    if (l != null) l.onSessionsChanged();
                }
            };

    public MusicSessionHelper(Context ctx, Handler handler) {
        this.ctx = ctx.getApplicationContext();
        this.handler = handler;
        this.manager = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
        this.component = new ComponentName(ctx.getApplicationContext(), EdgeNotificationListener.class);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public boolean hasPermission() {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.isNotificationListenerAccessGranted(component);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean ensureStarted() {
        if (!hasPermission() || manager == null) return false;
        if (!registered) {
            try {
                manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler);
                registered = true;
            } catch (Exception e) {
                return false;
            }
        }
        if (controller == null) bindBestController();
        return true;
    }

    private void bindBestController() {
        if (manager == null || !hasPermission()) return;
        List<MediaController> list;
        try {
            list = manager.getActiveSessions(component);
        } catch (Exception e) {
            return;
        }
        MediaController best = null;
        if (list != null) {
            for (MediaController mc : list) {
                int state = 0;
                try { state = mc.getPlaybackState() == null ? 0 : mc.getPlaybackState().getState(); } catch (Exception ignored) {}
                if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
                        || state == PlaybackState.STATE_CONNECTING || state == PlaybackState.STATE_FAST_FORWARDING
                        || state == PlaybackState.STATE_REWINDING) {
                    best = mc;
                    break;
                }
            }
            if (best == null && !list.isEmpty()) best = list.get(0);
        }
        if (best == null) {
            unbindController();
            return;
        }
        if (controller != null && controller.getSessionToken().equals(best.getSessionToken())) {
            return;
        }
        unbindController();
        try {
            controller = new MediaController(ctx, best.getSessionToken());
            callback = new MediaController.Callback() {
                @Override public void onMetadataChanged(MediaMetadata metadata) {
                    Listener l = listener;
                    if (l != null) l.onMetadataChanged();
                }
                @Override public void onPlaybackStateChanged(PlaybackState state) {
                    Listener l = listener;
                    if (l != null) l.onPlaybackStateChanged();
                }
                @Override public void onSessionDestroyed() {
                    Listener l = listener;
                    if (l != null) l.onSessionsChanged();
                }
            };
            controller.registerCallback(callback, handler);
        } catch (Exception e) {
            controller = null;
            callback = null;
        }
    }

    private void unbindController() {
        if (controller != null && callback != null) {
            try { controller.unregisterCallback(callback); } catch (Exception ignored) {}
        }
        controller = null;
        callback = null;
    }

    public MediaController getController() {
        return controller;
    }

    public void refresh() {
        if (hasPermission()) {
            ensureStarted();
            bindBestController();
        } else {
            unbindController();
        }
    }

    public void stop() {
        if (manager != null && registered) {
            try { manager.removeOnActiveSessionsChangedListener(sessionsListener); } catch (Exception ignored) {}
        }
        registered = false;
        unbindController();
        listener = null;
    }
}
