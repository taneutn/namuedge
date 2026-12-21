package com.taneutn.edgepanel;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.Collections;

public class EdgePanelService extends Service {

    private static final String CHANNEL_ID = "edge_panel_service";
    private static final int NOTIF_ID = 1001;
    private static volatile boolean running = false;

    public static boolean isRunning() { return running; }

    private WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private HandleView handleView;
    private WindowManager.LayoutParams handleParams;
    private int handleHeightPx;
    private int handleWidthPx;
    private boolean handleRight;

    private PanelView panelView;
    private boolean panelRight;
    private boolean panelClosing;

    private int screenW, screenH;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override
                public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
                    if (Prefs.KEY_FAVORITES.equals(key) || Prefs.KEY_FAVORITES_SET.equals(key)) return;
                    handler.post(() -> applyPrefsChanged(key));
                }
            };

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        Prefs.shared(this).registerOnSharedPreferenceChangeListener(prefListener);

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotificationChannel();
        Notification notif = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }
        updateScreenBounds();
        syncOverlayState();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            Prefs.setEnabled(this, false);
            stopSelf();
            return START_NOT_STICKY;
        }
        syncOverlayState();
        return START_STICKY;
    }

    private void createNotificationChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "namuedge 서비스", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("namuedge 엣지 패널 핸들과 오버레이를 유지합니다.");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_edge)
                .setColor(Ui.ACCENT)
                .setContentTitle("namuedge")
                .setContentText("엣지 패널이 실행 중입니다")
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .build();
    }

    private void applyPrefsChanged(String key) {
        if (!Prefs.isEnabled(this)) {
            stopSelf();
            return;
        }
        updateScreenBounds();
        syncOverlayState();
        if (panelView != null) {
            if (Prefs.KEY_SIDE.equals(key)) {
                panelRight = Prefs.isRightSide(this);
                panelView.setRightSide(panelRight);
            }
            if (Prefs.KEY_PANEL_APPS.equals(key) || Prefs.KEY_PANEL_MUSIC.equals(key)
                    || Prefs.KEY_PANEL_TOOLS.equals(key) || Prefs.KEY_APP_COLUMNS.equals(key)
                    || Prefs.KEY_ICON_SIZE.equals(key)) {
                panelView.refreshFromPrefs();
            }
        }
    }

    private void updateScreenBounds() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Rect b = wm.getCurrentWindowMetrics().getBounds();
                screenW = b.width();
                screenH = b.height();
            } else {
                DisplayMetrics dm = new DisplayMetrics();
                wm.getDefaultDisplay().getRealMetrics(dm);
                screenW = dm.widthPixels;
                screenH = dm.heightPixels;
            }
        } catch (Exception e) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            screenW = dm.widthPixels;
            screenH = dm.heightPixels;
        }
    }

    private boolean isLandscape() {
        int o = getResources().getConfiguration().orientation;
        return o == Configuration.ORIENTATION_LANDSCAPE;
    }

    private boolean shouldShowHandle() {
        if (!Prefs.isEnabled(this) || !Settings.canDrawOverlays(this)) return false;
        if (isLandscape() && !Prefs.isLandscapeEnabled(this)) return false;
        return true;
    }

    private void syncOverlayState() {
        if (!Prefs.isEnabled(this) || !Settings.canDrawOverlays(this)) {
            removeHandle();
            closePanel();
            return;
        }
        if (!shouldShowHandle()) {
            removeHandle();
            if (isLandscape() && !Prefs.isLandscapeEnabled(this)) closePanel();
            return;
        }
        addOrUpdateHandle();
        if (panelView != null) {
            boolean right = Prefs.isRightSide(this);
            if (panelRight != right) {
                panelRight = right;
                panelView.setRightSide(right);
            }
        }
    }

    private void addOrUpdateHandle() {
        boolean right = Prefs.isRightSide(this);
        int color = Prefs.getHandleColor(this);
        int transparency = Prefs.getHandleTransparency(this);
        float widthDp = Prefs.getHandleWidthDp(this);
        int borderColor = Prefs.getHandleBorderColor(this);
        float borderWidthDp = Prefs.getHandleBorderWidthDp(this);
        float outerCornerDp = Prefs.getHandleOuterCornerDp(this);
        float innerCornerDp = Prefs.getHandleInnerCornerDp(this);
        int handleW = Math.max(Ui.dp(this, 36), Ui.dp(this, widthDp) + Ui.dp(this, 18)) + Ui.dp(this, 24);
        int restHidden = Math.max(0, Math.round(Ui.dp(this, widthDp) * 0.62f));
        int baseH = Ui.dp(this, 64);
        int handleH = Math.max(Ui.dp(this, 32), Math.round(baseH * Prefs.getHandleSize(this)));

        if (handleView != null && handleParams != null && handleHeightPx == handleH
                && handleRight == right && handleWidthPx == handleW) {
            handleView.setState(right, color, transparency, widthDp, borderColor, borderWidthDp, outerCornerDp, innerCornerDp);
            handleView.setRestHidden(restHidden);
            handleParams.x = right ? screenW - handleW + restHidden : -restHidden;
            int minY = Ui.dp(this, 28);
            int maxY = Math.max(minY, screenH - handleH - Ui.dp(this, 28));
            int y = Math.round((screenH - handleH) * Prefs.getHandleY(this));
            y = Math.max(minY, Math.min(maxY, y));
            handleParams.y = y;
            handleView.setWindowY(y);
            try { wm.updateViewLayout(handleView, handleParams); } catch (Exception ignored) {}
            applyGesturePriority(handleView);
            return;
        }

        removeHandle();
        HandleView hv = new HandleView(this);
        hv.setState(right, color, transparency, widthDp, borderColor, borderWidthDp, outerCornerDp, innerCornerDp);
        hv.setRestHidden(restHidden);
        hv.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> applyGesturePriority(v));
        hv.setListener(new HandleView.Listener() {
            @Override public void onHandleSwipeStart() { showPanel(); }
            @Override public void onHandleSwipeProgress(float progress) {
                if (panelView != null) panelView.setOpenProgress(progress, panelRight);
                if (handleView != null) handleView.setHandlePanelProgress(progress);
            }
            @Override public void onHandleSwipeEnd(float progress, boolean cancelled) {
                if (panelView == null) return;
                if (!cancelled && progress >= 0.25f) {
                    panelView.animateOpen(panelRight, progress);
                    if (handleView != null) handleView.animateHandlePanelState(true);
                } else {
                    closePanel();
                }
            }
            @Override public int onHandleDragTo(int proposedWindowY) {
                if (handleView == null || handleParams == null) return proposedWindowY;
                int minY = Ui.dp(EdgePanelService.this, 28);
                int maxY = Math.max(minY, screenH - handleParams.height - Ui.dp(EdgePanelService.this, 28));
                int y = Math.max(minY, Math.min(maxY, proposedWindowY));
                handleParams.y = y;
                try { wm.updateViewLayout(handleView, handleParams); } catch (Exception ignored) {}
                handleView.setWindowY(y);
                return y;
            }
            @Override public void onHandleDragFinished() {
                if (handleParams != null) {
                    float frac = (float) handleParams.y / Math.max(1, screenH - handleParams.height);
                    Prefs.setHandleY(EdgePanelService.this, frac);
                }
            }
            @Override public void onHandleLongPress() {
                if (!Prefs.isLongPressAi(EdgePanelService.this)) return;
                final long t0 = android.os.SystemClock.uptimeMillis();
                android.util.Log.i("NamuCTS", "onHandleLongPress: removing overlays at t=0");
                removePanelImmediate();
                removeHandle();
                handler.post(() -> {
                    android.util.Log.i("NamuCTS", "overlays removed, invoking CTS after "
                            + (android.os.SystemClock.uptimeMillis() - t0) + "ms");
                    new Thread(() -> {
                        final String reason = AppRepository.launchCircleToSearchWithReason(EdgePanelService.this);
                        android.util.Log.i("NamuCTS", "CTS trigger finished: " + reason + " (total "
                                + (android.os.SystemClock.uptimeMillis() - t0) + "ms)");
                        handler.post(() -> {
                            if (reason == null) {
                                Toast.makeText(EdgePanelService.this, "서클앤서치 실행 실패. 설정 → 서클앤서치 진단/테스트에서 원인을 확인하세요.", Toast.LENGTH_LONG).show();
                            }
                            handler.postDelayed(() -> {
                                if (running) addOrUpdateHandle();
                            }, 800);
                        });
                    }, "namu-cts-trigger").start();
                });
            }
        });

        int minY = Ui.dp(this, 28);
        int maxY = Math.max(minY, screenH - handleH - Ui.dp(this, 28));
        int y = Math.round((screenH - handleH) * Prefs.getHandleY(this));
        y = Math.max(minY, Math.min(maxY, y));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                handleW, handleH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = right ? screenW - handleW + restHidden : -restHidden;
        lp.y = y;
        hv.setWindowY(y);
        try {
            wm.addView(hv, lp);
        } catch (Exception e) {
            return;
        }
        handleView = hv;
        handleParams = lp;
        handleHeightPx = handleH;
        handleWidthPx = handleW;
        handleRight = right;
        applyGesturePriority(hv);
    }

    private void applyGesturePriority(View view) {
        if (view == null || Build.VERSION.SDK_INT < 29) return;
        try {
            if (Prefs.isGesturePriority(this)) {
                int w = Math.max(1, view.getWidth());
                int h = Math.max(1, view.getHeight());
                view.setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, w, h)));
            } else {
                view.setSystemGestureExclusionRects(Collections.emptyList());
            }
        } catch (Exception ignored) {}
    }

    private void removeHandle() {
        if (handleView != null) {
            try { wm.removeView(handleView); } catch (Exception ignored) {}
        }
        handleView = null;
        handleParams = null;
        handleHeightPx = 0;
        handleWidthPx = 0;
    }

    private void showPanel() {
        if (panelView != null || panelClosing) return;
        if (!Prefs.isEnabled(this) || !Settings.canDrawOverlays(this)) return;
        panelRight = Prefs.isRightSide(this);
        Context themed = new ContextThemeWrapper(this, android.R.style.Theme_Material_NoActionBar);
        PanelView pv = new PanelView(themed, panelRight, new PanelView.Callback() {
            @Override public void onCloseRequested() { closePanel(); }
            @Override public void launchApp(AppRepository.AppEntry entry) {
                boolean ok = AppRepository.launch(EdgePanelService.this, entry);
                if (!ok) Toast.makeText(EdgePanelService.this, "앱을 열 수 없습니다.", Toast.LENGTH_SHORT).show();
                closePanel();
            }
            @Override public void openIntent(Intent intent) {
                try {
                    Intent i = new Intent(intent);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(EdgePanelService.this, "화면을 열 수 없습니다.", Toast.LENGTH_SHORT).show();
                }
                closePanel();
            }
            @Override public void openEditor() {
                try {
                    Intent i = new Intent(EdgePanelService.this, EditActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(i);
                } catch (Exception ignored) {}
                closePanel();
            }
            @Override public void openMainSettings() {
                try {
                    Intent i = new Intent(EdgePanelService.this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(i);
                } catch (Exception ignored) {}
                closePanel();
            }
        });

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 0;
        lp.y = 0;
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                lp.setBlurBehindRadius(Math.max(1, Ui.dp(this, 18)));
            } catch (Exception ignored) {}
        }
        try {
            wm.addView(pv, lp);
        } catch (Exception e) {
            Toast.makeText(this, "엣지 패널을 표시할 수 없습니다.", Toast.LENGTH_SHORT).show();
            return;
        }
        panelView = pv;
        pv.setOpenProgress(0f, panelRight);
        pv.setNavigationGestureBlocked(true);
        try {
            pv.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
        } catch (Exception ignored) {}
    }

    private void closePanel() {
        if (panelView == null) return;
        final PanelView pv = panelView;
        panelView = null;
        panelClosing = true;
        boolean right = panelRight;
        if (handleView != null) handleView.animateHandlePanelState(false);
        pv.animateOut(right, () -> {
            panelClosing = false;
            try {
                if (pv.getParent() != null) wm.removeView(pv);
            } catch (Exception ignored) {}
        });
    }

    private void removePanelImmediate() {
        if (panelView != null) {
            try { if (panelView.getParent() != null) wm.removeView(panelView); } catch (Exception ignored) {}
            panelView = null;
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        handler.post(() -> {
            updateScreenBounds();
            syncOverlayState();
            if (panelView != null) {
                panelRight = Prefs.isRightSide(this);
                panelView.setRightSide(panelRight);
            }
        });
    }

    @Override
    public void onDestroy() {
        running = false;
        try { Prefs.shared(this).unregisterOnSharedPreferenceChangeListener(prefListener); } catch (Exception ignored) {}
        handler.removeCallbacksAndMessages(null);
        removeHandle();
        removePanelImmediate();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
