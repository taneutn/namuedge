package com.taneutn.edgepanel;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private Switch masterSwitch;
    private Switch landscapeSwitch;
    private Switch aiSwitch;
    private TextView panelsSummary;
    private TextView screenSummary;
    private HandlePreviewView previewView;
    private TextView overlayStatus;
    private TextView listenerStatus;
    private TextView notifStatus;
    private TextView serviceStatus;
    private TextView updateSummary;
    private boolean autoUpdateChecked;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 35) {
            // Keep the activity visually edge-to-edge like One UI.
        }
        Window win = getWindow();
        win.setStatusBarColor(Color.TRANSPARENT);
        win.setNavigationBarColor(Color.BLACK);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(scroll, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout content = Ui.vertical(this);
        int padH = Ui.dp(this, 18);
        content.setPadding(padH, Ui.dp(this, 14), padH, Ui.dp(this, 36));
        scroll.addView(content, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                l = bars.left; t = bars.top; r = bars.right; b = bars.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            content.setPadding(padH + l, Ui.dp(this, 14) + t, padH + r, Ui.dp(this, 36) + b);
            return insets;
        });

        // Header
        TextView title = Ui.text(this, "namuedge", 30f, Ui.TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 6);
        tlp.topMargin = Ui.dp(this, 8);
        tlp.bottomMargin = Ui.dp(this, 20);
        content.addView(title, tlp);

        // Master switch card
        LinearLayout masterCard = Ui.vertical(this);
        masterCard.setBackground(Ui.rounded(Ui.CARD, 26f, this));
        masterCard.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout masterRow = Ui.horizontal(this);
        TextView masterTitle = Ui.text(this, "사용 중", 17f, Ui.ACCENT, true);
        masterRow.addView(masterTitle, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        masterSwitch = Ui.makeSwitch(this);
        masterRow.addView(masterSwitch);
        masterCard.addView(masterRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addCard(content, masterCard);

        masterSwitch.setChecked(Prefs.isEnabled(this));
        masterSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Prefs.setEnabled(MainActivity.this, isChecked);
            applyServiceState();
            refreshStatus();
        });

        // Preview card
        FrameLayout previewCard = new FrameLayout(this);
        previewCard.setBackground(Ui.rounded(Ui.CARD, 26f, this));
        previewView = new HandlePreviewView(this);
        previewView.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        previewCard.addView(previewView, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(this, 196)));
        addCard(content, previewCard);
        refreshPreview();

        // Settings card
        LinearLayout settingsCard = Ui.vertical(this);
        settingsCard.setBackground(Ui.rounded(Ui.CARD, 26f, this));
        settingsCard.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 4));

        TextView[] out = new TextView[1];
        LinearLayout rowPanels = makeClickableRow("패널", Prefs.getPanelSummary(this), v -> showPanelsDialog(), out);
        panelsSummary = out[0];
        settingsCard.addView(rowPanels);
        settingsCard.addView(Ui.divider(this));

        LinearLayout rowHandle = makeClickableRow("핸들 위치 및 스타일", null, v -> showHandleDialog(), out);
        settingsCard.addView(rowHandle);
        settingsCard.addView(Ui.divider(this));

        LinearLayout rowScreen = makeClickableRow("표시할 화면", Prefs.getScreenModeLabel(this), v -> showScreenModeDialog(), out);
        screenSummary = out[0];
        settingsCard.addView(rowScreen);
        settingsCard.addView(Ui.divider(this));

        landscapeSwitch = Ui.makeSwitch(this);
        landscapeSwitch.setChecked(Prefs.isLandscapeEnabled(this));
        LinearLayout rowLandscape = makeSwitchRow("가로 모드에서 사용 (커버 화면)",
                "앱 패널만 사용할 수 있으며, 다른 패널은 사용할 수 없습니다.", landscapeSwitch);
        settingsCard.addView(rowLandscape);
        settingsCard.addView(Ui.divider(this));

        aiSwitch = Ui.makeSwitch(this);
        aiSwitch.setChecked(Prefs.isLongPressAi(this));
        LinearLayout rowAi = makeSwitchRow("길게 눌러 AI 셀렉트 실행", null, aiSwitch);
        settingsCard.addView(rowAi);

        addCard(content, settingsCard);

        landscapeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Prefs.setLandscapeEnabled(MainActivity.this, isChecked);
            applyServiceState();
            refreshStatus();
        });
        aiSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Prefs.setLongPressAi(MainActivity.this, isChecked);
        });

        // Permission/status card
        LinearLayout permCard = Ui.vertical(this);
        permCard.setBackground(Ui.rounded(Ui.CARD, 26f, this));
        permCard.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));

        TextView statusHeader = Ui.text(this, "권한 및 상태", 13f, Ui.TEXT_SUB, true);
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        shlp.topMargin = Ui.dp(this, 8);
        shlp.bottomMargin = Ui.dp(this, 2);
        permCard.addView(statusHeader, shlp);

        LinearLayout rowOverlay = makeClickableRow("다른 앱 위에 표시", "확인 중", v -> openOverlaySettings(), out);
        overlayStatus = out[0];
        permCard.addView(rowOverlay);
        permCard.addView(Ui.divider(this));

        LinearLayout rowListener = makeClickableRow("알림 접근 (Music 패널)", "확인 중", v -> openNotificationListenerSettings(), out);
        listenerStatus = out[0];
        permCard.addView(rowListener);
        permCard.addView(Ui.divider(this));

        LinearLayout rowNotif = makeClickableRow("알림 권한", "확인 중", v -> requestNotificationPermissionOrSettings(), out);
        notifStatus = out[0];
        permCard.addView(rowNotif);
        permCard.addView(Ui.divider(this));

        LinearLayout rowService = makeClickableRow("엣지 패널 서비스", "확인 중", v -> applyServiceState(), out);
        serviceStatus = out[0];
        permCard.addView(rowService);

        addCard(content, permCard);

        // Info card
        LinearLayout infoCard = Ui.vertical(this);
        infoCard.setBackground(Ui.rounded(Ui.CARD, 26f, this));
        infoCard.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 4));
        infoCard.addView(makeClickableRow("업데이트 확인",
                "현재 v" + UpdateChecker.currentVersion(this) + " · 눌러서 확인", v -> checkForUpdates(true), out));
        updateSummary = out[0];
        infoCard.addView(Ui.divider(this));
        infoCard.addView(makeClickableRow("namuedge 정보", null, v -> showInfoDialog(), out));
        infoCard.addView(Ui.divider(this));
        infoCard.addView(makeClickableRow("문의하기", null, v -> showInquiryDialog(), out));
        addCard(content, infoCard);

        TextView footer = Ui.text(this, "namuedge · ZUI / One UI 9 스타일 독립 엣지 패널 · 루팅 불필요", 11.5f, Ui.TEXT_SUB, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(this, 10);
        content.addView(footer, flp);

        setContentView(root);
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAllUi();
        applyServiceState();
        if (!autoUpdateChecked) {
            autoUpdateChecked = true;
            checkForUpdates(false);
        }
        getWindow().getDecorView().postDelayed(() -> {
            if (!isFinishing()) {
                refreshAllUi();
                applyServiceState();
            }
        }, 600);
    }

    private void refreshAllUi() {
        if (masterSwitch != null) {
            masterSwitch.setOnCheckedChangeListener(null);
            masterSwitch.setChecked(Prefs.isEnabled(this));
            masterSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
                Prefs.setEnabled(MainActivity.this, isChecked);
                applyServiceState();
                refreshStatus();
            });
        }
        if (landscapeSwitch != null) {
            landscapeSwitch.setOnCheckedChangeListener(null);
            landscapeSwitch.setChecked(Prefs.isLandscapeEnabled(this));
            landscapeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
                Prefs.setLandscapeEnabled(MainActivity.this, isChecked);
                applyServiceState();
                refreshStatus();
            });
        }
        if (aiSwitch != null) {
            aiSwitch.setOnCheckedChangeListener(null);
            aiSwitch.setChecked(Prefs.isLongPressAi(this));
            aiSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> Prefs.setLongPressAi(MainActivity.this, isChecked));
        }
        if (panelsSummary != null) panelsSummary.setText(Prefs.getPanelSummary(this));
        if (screenSummary != null) screenSummary.setText(Prefs.getScreenModeLabel(this));
        refreshPreview();
        refreshStatus();
    }

    private void refreshPreview() {
        if (previewView != null) {
            previewView.setState(Prefs.isRightSide(this), Prefs.getHandleColor(this));
        }
    }

    private void refreshStatus() {
        boolean overlay = Settings.canDrawOverlays(this);
        if (overlayStatus != null) {
            overlayStatus.setText(overlay ? "허용됨" : "권한 필요 · 눌러서 설정");
            overlayStatus.setTextColor(overlay ? 0xFF63D68B : 0xFFFFB454);
        }
        boolean listener = false;
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            ComponentName cn = new ComponentName(this, EdgeNotificationListener.class);
            listener = nm != null && nm.isNotificationListenerAccessGranted(cn);
        } catch (Exception ignored) {}
        if (listenerStatus != null) {
            listenerStatus.setText(listener ? "허용됨" : "권한 필요 · 눌러서 설정");
            listenerStatus.setTextColor(listener ? 0xFF63D68B : 0xFFFFB454);
        }
        boolean notifGranted = Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        if (notifStatus != null) {
            notifStatus.setText(notifGranted ? "허용됨" : "권한 필요 · 눌러서 설정");
            notifStatus.setTextColor(notifGranted ? 0xFF63D68B : 0xFFFFB454);
        }
        boolean running = EdgePanelService.isRunning();
        if (serviceStatus != null) {
            if (!Prefs.isEnabled(this)) {
                serviceStatus.setText("중지됨 (사용 안 함)");
                serviceStatus.setTextColor(Ui.TEXT_SUB);
            } else if (!overlay) {
                serviceStatus.setText("중지됨 (오버레이 권한 필요)");
                serviceStatus.setTextColor(0xFFFFB454);
            } else if (running) {
                serviceStatus.setText("실행 중 · 눌러서 다시 시작");
                serviceStatus.setTextColor(0xFF63D68B);
            } else {
                serviceStatus.setText("시작 대기 · 눌러서 시작");
                serviceStatus.setTextColor(0xFFFFB454);
            }
        }
    }

    private void applyServiceState() {
        boolean want = Prefs.isEnabled(this) && Settings.canDrawOverlays(this);
        Intent svc = new Intent(this, EdgePanelService.class);
        if (want) {
            try {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
                else startService(svc);
            } catch (Exception ignored) {}
        } else {
            try { stopService(svc); } catch (Exception ignored) {}
        }
        if (serviceStatus != null) {
            getWindow().getDecorView().postDelayed(this::refreshStatus, 350);
        }
    }

    private LinearLayout card() {
        LinearLayout c = Ui.vertical(this);
        c.setBackground(Ui.rounded(Ui.CARD, 26f, this));
        return c;
    }

    private void addCard(LinearLayout parent, View card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 14);
        parent.addView(card, lp);
    }

    private LinearLayout makeClickableRow(String title, String summary, View.OnClickListener listener, TextView[] summaryOut) {
        LinearLayout row = Ui.vertical(this);
        row.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        row.setBackground(Ui.clickable(0x00000000, 16f, this));
        row.setClickable(true);
        TextView t = Ui.text(this, title, 16f, Ui.TEXT, true);
        row.addView(t, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        TextView s = null;
        if (summary != null) {
            s = Ui.text(this, summary, 13f, Ui.ACCENT, false);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            slp.topMargin = Ui.dp(this, 6);
            row.addView(s, slp);
        }
        if (summaryOut != null && summaryOut.length > 0) {
            if (s == null) {
                s = new TextView(this);
            }
            summaryOut[0] = s;
        }
        row.setOnClickListener(listener);
        return row;
    }

    private LinearLayout makeSwitchRow(String title, String description, Switch sw) {
        LinearLayout row = Ui.horizontal(this);
        row.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        LinearLayout left = Ui.vertical(this);
        TextView t = Ui.text(this, title, 16f, Ui.TEXT, true);
        left.addView(t, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        if (description != null) {
            TextView d = Ui.text(this, description, 12.5f, Ui.TEXT_SUB, false);
            d.setLineSpacing(Ui.dp(this, 3), 1f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            dlp.topMargin = Ui.dp(this, 6);
            dlp.rightMargin = Ui.dp(this, 10);
            left.addView(d, dlp);
        }
        row.addView(left, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row.addView(sw);
        return row;
    }

    // ---------------------------------------------------------------------
    // Dialogs
    // ---------------------------------------------------------------------

    private AlertDialog.Builder dialogBuilder() {
        return new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
    }

    private void tintDialogButtons(AlertDialog d) {
        try {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Ui.ACCENT);
            d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(0xFFB8B8C0);
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(Ui.ACCENT);
        } catch (Exception ignored) {}
    }

    private void showPanelsDialog() {
        final String[] labels = {"앱", "Music", "도구"};
        final boolean[] checked = { Prefs.isPanelApps(this), Prefs.isPanelMusic(this), Prefs.isPanelTools(this) };
        AlertDialog d = dialogBuilder()
                .setTitle("패널")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton("취소", null)
                .setPositiveButton("확인", (dialog, which) -> {
                    Prefs.setPanels(this, checked[0], checked[1], checked[2]);
                    if (panelsSummary != null) panelsSummary.setText(Prefs.getPanelSummary(this));
                })
                .create();
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void showScreenModeDialog() {
        final String[] labels = {"메인 및 커버 화면", "메인 화면만"};
        int selected = Prefs.SCREEN_MAIN.equals(Prefs.getScreenMode(this)) ? 1 : 0;
        AlertDialog d = dialogBuilder()
                .setTitle("표시할 화면")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    Prefs.setScreenMode(this, which == 1 ? Prefs.SCREEN_MAIN : Prefs.SCREEN_MAIN_COVER);
                    if (screenSummary != null) screenSummary.setText(Prefs.getScreenModeLabel(this));
                    dialog.dismiss();
                })
                .setNegativeButton("닫기", null)
                .create();
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void showHandleDialog() {
        final boolean[] right = { Prefs.isRightSide(this) };
        final int[] color = { Prefs.getHandleColor(this) };

        LinearLayout box = Ui.vertical(this);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 4));

        box.addView(Ui.text(this, "핸들 위치", 13f, Ui.TEXT_SUB, true));
        LinearLayout sideRow = Ui.horizontal(this);
        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        srlp.topMargin = Ui.dp(this, 10);
        srlp.bottomMargin = Ui.dp(this, 8);
        TextView btnRight = Ui.pillButton(this, "오른쪽", 0xFF2A2A2F, Ui.TEXT);
        TextView btnLeft = Ui.pillButton(this, "왼쪽", 0xFF2A2A2F, Ui.TEXT);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        sideRow.addView(btnRight, half);
        LinearLayout.LayoutParams gapLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        gapLp.leftMargin = Ui.dp(this, 8);
        sideRow.addView(btnLeft, gapLp);
        box.addView(sideRow, srlp);

        final Runnable[] updateSideUi = new Runnable[1];
        updateSideUi[0] = () -> {
            btnRight.setBackground(Ui.clickable(right[0] ? Ui.ACCENT : 0xFF2A2A2F, 20f, this));
            btnLeft.setBackground(Ui.clickable(right[0] ? 0xFF2A2A2F : Ui.ACCENT, 20f, this));
            btnRight.setTextColor(right[0] ? Color.WHITE : Ui.TEXT);
            btnLeft.setTextColor(right[0] ? Ui.TEXT : Color.WHITE);
        };
        updateSideUi[0].run();
        btnRight.setOnClickListener(v -> {
            right[0] = true;
            Prefs.setRightSide(this, true);
            updateSideUi[0].run();
            refreshPreview();
        });
        btnLeft.setOnClickListener(v -> {
            right[0] = false;
            Prefs.setRightSide(this, false);
            updateSideUi[0].run();
            refreshPreview();
        });

        box.addView(Ui.text(this, "세로 위치", 13f, Ui.TEXT_SUB, true));
        SeekBar posBar = new SeekBar(this);
        posBar.setMax(90);
        posBar.setProgress(Math.round((Prefs.getHandleY(this) - 0.05f) * 100f));
        posBar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        posBar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        posBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    Prefs.setHandleY(MainActivity.this, 0.05f + progress / 100f);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(this, 4);
        box.addView(posBar, plp);

        box.addView(Ui.text(this, "핸들 크기", 13f, Ui.TEXT_SUB, true));
        SeekBar sizeBar = new SeekBar(this);
        sizeBar.setMax(100);
        sizeBar.setProgress(Math.round((Prefs.getHandleSize(this) - 0.75f) / 0.75f * 100f));
        sizeBar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        sizeBar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    Prefs.setHandleSize(MainActivity.this, 0.75f + progress * 0.0075f);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 4);
        slp.bottomMargin = Ui.dp(this, 8);
        box.addView(sizeBar, slp);

        box.addView(Ui.text(this, "핸들 색상", 13f, Ui.TEXT_SUB, true));
        LinearLayout colorRow = Ui.horizontal(this);
        colorRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        crlp.topMargin = Ui.dp(this, 10);
        box.addView(colorRow, crlp);

        final View[] swatches = new View[Ui.HANDLE_COLORS.length];
        final Runnable[] updateColors = new Runnable[1];
        updateColors[0] = () -> {
            for (int i = 0; i < swatches.length; i++) {
                boolean sel = Ui.HANDLE_COLORS[i] == color[0];
                GradientDrawable g = Ui.circle(Ui.HANDLE_COLORS[i], this);
                if (sel) g.setStroke(Ui.dp(this, 2.5f), Color.WHITE);
                swatches[i].setBackground(new android.graphics.drawable.RippleDrawable(
                        ColorStateList.valueOf(0x44FFFFFF), g, null));
            }
        };
        for (int i = 0; i < Ui.HANDLE_COLORS.length; i++) {
            final int ci = i;
            View sw = new View(this);
            swatches[i] = sw;
            int sz = Ui.dp(this, 34);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.setMargins(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
            sw.setOnClickListener(v -> {
                color[0] = Ui.HANDLE_COLORS[ci];
                Prefs.setHandleColor(MainActivity.this, color[0]);
                updateColors[0].run();
                refreshPreview();
            });
            colorRow.addView(sw, lp);
        }
        updateColors[0].run();

        AlertDialog d = dialogBuilder()
                .setTitle("핸들 위치 및 스타일")
                .setView(box)
                .setPositiveButton("완료", null)
                .create();
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void checkForUpdates(boolean manual) {
        String current = UpdateChecker.currentVersion(this);
        if (updateSummary != null) {
            updateSummary.setText("현재 v" + current + " · 확인 중...");
            updateSummary.setTextColor(Ui.ACCENT);
        }
        UpdateChecker.check((info, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != null) {
                if (updateSummary != null) {
                    updateSummary.setText("현재 v" + current + " · 확인 실패");
                    updateSummary.setTextColor(Ui.TEXT_SUB);
                }
                if (manual) {
                    AlertDialog d = dialogBuilder()
                            .setTitle("업데이트 확인")
                            .setMessage("업데이트 정보를 가져오지 못했습니다.\n" + error)
                            .setPositiveButton("확인", null)
                            .create();
                    d.setOnShowListener(x -> tintDialogButtons(d));
                    d.show();
                }
                return;
            }
            boolean newer = info != null && UpdateChecker.isNewer(info.version, current);
            if (updateSummary != null) {
                if (newer) {
                    updateSummary.setText("새 버전 v" + info.version + " 있음 · 눌러서 업데이트");
                    updateSummary.setTextColor(0xFF63D68B);
                } else {
                    updateSummary.setText("현재 v" + current + " · 최신 버전");
                    updateSummary.setTextColor(Ui.ACCENT);
                }
            }
            if (newer) {
                String notes = info.notes == null ? "" : info.notes.trim();
                if (notes.length() > 700) notes = notes.substring(0, 700) + "…";
                String msg = "현재 버전: v" + current + "\n최신 버전: v" + info.version + "\n\n"
                        + (notes.isEmpty() ? "새 버전이 공개되었습니다." : notes)
                        + "\n\n다운로드 후 기존 앱 위에 설치하면 업데이트됩니다.";
                AlertDialog d = dialogBuilder()
                        .setTitle("업데이트 가능")
                        .setMessage(msg)
                        .setNegativeButton("나중에", null)
                        .setPositiveButton("업데이트", (dialog, which) -> {
                            UpdateChecker.openDownload(MainActivity.this, info);
                            Toast.makeText(MainActivity.this, "브라우저에서 APK를 내려받아 설치하세요.", Toast.LENGTH_LONG).show();
                        })
                        .create();
                d.setOnShowListener(x -> tintDialogButtons(d));
                d.show();
            } else if (manual) {
                AlertDialog d = dialogBuilder()
                        .setTitle("업데이트 확인")
                        .setMessage("현재 최신 버전입니다. (v" + current + ")")
                        .setPositiveButton("확인", null)
                        .create();
                d.setOnShowListener(x -> tintDialogButtons(d));
                d.show();
            }
        });
    }

    private void showInfoDialog() {
        AlertDialog d = dialogBuilder()
                .setTitle("namuedge 정보")
                .setMessage("namuedge 1.0.0\n\nOne UI 9 스타일의 독립 엣지 패널입니다.\nZUI / 일반 Android에서 루팅 없이 동작합니다.\n\n· 화면 가장자리 핸들\n· 앱 / Music / 도구 패널\n· 핸들 위치·크기·색상 설정\n· 길게 눌러 AI 셀렉트 실행")
                .setPositiveButton("확인", null)
                .create();
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void showInquiryDialog() {
        AlertDialog d = dialogBuilder()
                .setTitle("문의하기")
                .setMessage("이 앱은 개인 사용을 위해 제작된 독립 엣지 패널입니다.\n삼성 / 기기 제조사와는 무관합니다.\n\n문제가 있으면 사용 중인 기기 모델과 ZUI 버전을 함께 알려 주세요.")
                .setPositiveButton("확인", null)
                .create();
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    // ---------------------------------------------------------------------
    // Permission helpers
    // ---------------------------------------------------------------------

    private void openOverlaySettings() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Exception ignored) {}
        }
    }

    private void openNotificationListenerSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(this, "알림 접근 설정을 열 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void requestNotificationPermissionOrSettings() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1001);
        } else {
            try {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(i);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshStatus();
    }
}
