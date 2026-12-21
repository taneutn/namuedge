package com.taneutn.edgepanel;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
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
    private TextView columnsSummary;
    private TextView rowsSummary;
    private TextView iconSizeSummary;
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
        Ui.applyTheme(this);
        if (Build.VERSION.SDK_INT >= 35) {
            // Keep the activity visually edge-to-edge like One UI.
        }
        Window win = getWindow();
        win.setStatusBarColor(Color.TRANSPARENT);
        win.setNavigationBarColor(Ui.BG);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(scroll, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout content = Ui.vertical(this);
        int padH = Ui.dp(this, 20);
        content.setPadding(padH, Ui.dp(this, 20), padH, Ui.dp(this, 36));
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
            content.setPadding(padH + l, Ui.dp(this, 20) + t, padH + r, Ui.dp(this, 36) + b);
            return insets;
        });

        // Header
        TextView title = Ui.text(this, "namuedge", 34f, Ui.TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 8);
        tlp.topMargin = Ui.dp(this, 24);
        tlp.bottomMargin = Ui.dp(this, 8);
        content.addView(title, tlp);

        TextView subtitle = Ui.text(this, "One UI 9 스타일 독립 엣지 패널", 14f, Ui.TEXT_SUB, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(this, 8);
        slp.bottomMargin = Ui.dp(this, 28);
        content.addView(subtitle, slp);

        // Master switch card
        LinearLayout masterCard = Ui.vertical(this);
        masterCard.setBackground(Ui.rounded(Ui.CARD, 26f, this));
        masterCard.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 12));
        LinearLayout masterRow = Ui.horizontal(this);
        TextView masterTitle = Ui.text(this, "사용 여부", 17f, Ui.TEXT, true);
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
        settingsCard.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));

        TextView[] out = new TextView[1];
        LinearLayout rowPanels = makeClickableRow("패널 페이지 관리", Prefs.getPanelSummary(this), v -> showPanelsDialog(), out);
        panelsSummary = out[0];
        settingsCard.addView(rowPanels);
        settingsCard.addView(Ui.divider(this));

        LinearLayout rowColumns = makeClickableRow("패널 열 수 (최대 7)", Prefs.getAppColumnsLabel(this), v -> showColumnsDialog(), out);
        columnsSummary = out[0];
        settingsCard.addView(rowColumns);
        settingsCard.addView(Ui.divider(this));

        LinearLayout rowRows = makeClickableRow("패널 행 수 (3~10)", Prefs.getAppRowsLabel(this), v -> showRowsDialog(), out);
        rowsSummary = out[0];
        settingsCard.addView(rowRows);
        settingsCard.addView(Ui.divider(this));

        LinearLayout rowIconSize = makeClickableRow("아이콘 크기", Prefs.getIconSizeLabel(this), v -> showIconSizeDialog(), out);
        iconSizeSummary = out[0];
        settingsCard.addView(rowIconSize);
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
        LinearLayout rowAi = makeSwitchRow("길게 눌러 서클앤서치 실행",
                "핸들을 길게 누르면 서클앤서치/기본 어시스턴트 또는 제조사 스마트 셀렉트를 실행합니다.", aiSwitch);
        settingsCard.addView(rowAi);
        settingsCard.addView(Ui.divider(this));

        TextView[] outAi = new TextView[1];
        LinearLayout rowAiTest = makeClickableRow("서클앤서치 진단/테스트", "진단 정보와 실행 결과 보기", v -> showCircleToSearchDiagnostics(), outAi);
        settingsCard.addView(rowAiTest);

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
        infoCard.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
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
        if (columnsSummary != null) columnsSummary.setText(Prefs.getAppColumnsLabel(this));
        if (rowsSummary != null) rowsSummary.setText(Prefs.getAppRowsLabel(this));
        if (iconSizeSummary != null) iconSizeSummary.setText(Prefs.getIconSizeLabel(this));
        if (screenSummary != null) screenSummary.setText(Prefs.getScreenModeLabel(this));
        refreshPreview();
        refreshStatus();
    }

    private void refreshPreview() {
        if (previewView != null) {
            previewView.setState(Prefs.isRightSide(this), Prefs.getHandleColor(this),
                    Prefs.getHandleTransparency(this), Prefs.getHandleWidthDp(this),
                    Prefs.getHandleBorderColor(this), Prefs.getHandleBorderWidthDp(this),
                    Prefs.getHandleOuterCornerDp(this), Prefs.getHandleInnerCornerDp(this), Prefs.getHandleSize(this));
        }
    }

    private void refreshStatus() {
        boolean overlay = Settings.canDrawOverlays(this);
        if (overlayStatus != null) {
            overlayStatus.setText(overlay ? "허용됨" : "권한 필요 · 눌러서 설정");
            overlayStatus.setTextColor(overlay ? Ui.OK : Ui.WARN);
        }
        boolean listener = false;
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            ComponentName cn = new ComponentName(this, EdgeNotificationListener.class);
            listener = nm != null && nm.isNotificationListenerAccessGranted(cn);
        } catch (Exception ignored) {}
        if (listenerStatus != null) {
            listenerStatus.setText(listener ? "허용됨" : "권한 필요 · 눌러서 설정");
            listenerStatus.setTextColor(listener ? Ui.OK : Ui.WARN);
        }
        boolean notifGranted = Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        if (notifStatus != null) {
            notifStatus.setText(notifGranted ? "허용됨" : "권한 필요 · 눌러서 설정");
            notifStatus.setTextColor(notifGranted ? Ui.OK : Ui.WARN);
        }
        boolean running = EdgePanelService.isRunning();
        if (serviceStatus != null) {
            if (!Prefs.isEnabled(this)) {
                serviceStatus.setText("중지됨 (사용 안 함)");
                serviceStatus.setTextColor(Ui.TEXT_SUB);
            } else if (!overlay) {
                serviceStatus.setText("중지됨 (오버레이 권한 필요)");
                serviceStatus.setTextColor(Ui.WARN);
            } else if (running) {
                serviceStatus.setText("실행 중 · 눌러서 다시 시작");
                serviceStatus.setTextColor(Ui.OK);
            } else {
                serviceStatus.setText("시작 대기 · 눌러서 시작");
                serviceStatus.setTextColor(Ui.WARN);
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
        lp.bottomMargin = Ui.dp(this, 16);
        parent.addView(card, lp);
    }

    private LinearLayout makeClickableRow(String title, String summary, View.OnClickListener listener, TextView[] summaryOut) {
        LinearLayout row = Ui.vertical(this);
        row.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        row.setBackground(Ui.clickable(0x00000000, 16f, this));
        Ui.springy(row);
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
        row.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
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
        return new AlertDialog.Builder(this, R.style.NamuDialog);
    }

    private void tintDialogButtons(AlertDialog d) {
        try {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Ui.ACCENT);
            d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Ui.TEXT_SUB);
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(Ui.ACCENT);
        } catch (Exception ignored) {}
    }

    /** One UI style bottom sheet: slides up from the bottom with a drag handle. */
    private void showBottomSheet(String title, View content) {
        final Dialog d = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(0x88000000);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(Ui.rounded(Ui.CARD, 24f, this));
        sheet.setElevation(Ui.dp(this, 16));

        View handle = new View(this);
        handle.setBackground(Ui.rounded(Ui.TEXT_SUB, 2f, this));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = Ui.dp(this, 10);
        hlp.bottomMargin = Ui.dp(this, 6);
        sheet.addView(handle, hlp);

        TextView tv = Ui.text(this, title, 18f, Ui.TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 20);
        tlp.rightMargin = Ui.dp(this, 20);
        tlp.bottomMargin = Ui.dp(this, 8);
        sheet.addView(tv, tlp);

        content.setLayoutParams(new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        sheet.addView(content);

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        container.addView(sheet, sheetLp);

        container.setOnClickListener(v -> d.dismiss());
        sheet.setOnClickListener(v -> { /* consume */ });

        d.setContentView(container);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setLayout(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        d.setOnShowListener(x -> {
            sheet.setTranslationY(Ui.dp(this, 600));
            sheet.animate().translationY(0f).setDuration(280)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        });
        d.show();
    }

    private void showPanelsDialog() {
        final String[] labels = {"앱", "Music", "도구"};
        final String[] descs = {
                "즐겨찾기 및 전체 앱 그리드",
                "재생 중인 음악 컨트롤",
                "설정·Wi‑Fi·블루투스 등 바로가기"
        };

        LinearLayout box = Ui.vertical(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 6), p, Ui.dp(this, 4));

        TextView hint = Ui.text(this, "켜 둔 페이지는 패널에 표시됩니다. 삭제한 페이지는 언제든 다시 추가할 수 있습니다.",
                12.5f, Ui.TEXT_SUB, false);
        hint.setLineSpacing(Ui.dp(this, 2), 1f);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = Ui.dp(this, 8);
        box.addView(hint, hlp);

        AlertDialog[] holder = new AlertDialog[1];

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean enabled = idx == 0 ? Prefs.isPanelApps(this)
                    : idx == 1 ? Prefs.isPanelMusic(this) : Prefs.isPanelTools(this);

            LinearLayout row = Ui.horizontal(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));

            LinearLayout texts = Ui.vertical(this);
            texts.addView(Ui.text(this, labels[i], 15.5f, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            TextView d = Ui.text(this, descs[i], 12f, Ui.TEXT_SUB, false);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            dlp.topMargin = Ui.dp(this, 2);
            texts.addView(d, dlp);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            tlp.rightMargin = Ui.dp(this, 10);
            row.addView(texts, tlp);

            TextView action = Ui.pillButton(this, enabled ? "삭제" : "추가", enabled ? Ui.CARD_2 : Ui.ACCENT, Ui.TEXT);
            action.setTextColor(enabled ? Ui.WARN : Color.WHITE);
            action.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
            action.setOnClickListener(v -> {
                boolean apps = Prefs.isPanelApps(this);
                boolean music = Prefs.isPanelMusic(this);
                boolean tools = Prefs.isPanelTools(this);
                boolean next = !(idx == 0 ? apps : idx == 1 ? music : tools);
                if (idx == 0) apps = next;
                else if (idx == 1) music = next;
                else tools = next;
                Prefs.setPanels(this, apps, music, tools);
                if (panelsSummary != null) panelsSummary.setText(Prefs.getPanelSummary(this));
                if (holder[0] != null) holder[0].dismiss();
                showPanelsDialog();
            });
            row.addView(action);
            box.addView(row, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            if (i < labels.length - 1) box.addView(Ui.divider(this));
        }

        AlertDialog d = dialogBuilder()
                .setTitle("패널 페이지 관리")
                .setView(box)
                .setNegativeButton("닫기", null)
                .create();
        holder[0] = d;
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void showIconSizeDialog() {
        LinearLayout box = Ui.vertical(this);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 4));

        final TextView valueView = Ui.text(this, Prefs.getIconSizeLabel(this), 13f, Ui.ACCENT, true);
        box.addView(valueHeader("아이콘 크기", valueView));

        SeekBar bar = accentSeekBar(440, Math.round((Prefs.getIconSizeDp(this) - 28f) * 10f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 4);
        box.addView(bar, slp);

        TextView hint = Ui.text(this, "앱·도구 페이지의 아이콘 크기를 조절합니다. (28 ~ 72 dp)",
                12.5f, Ui.TEXT_SUB, false);
        hint.setLineSpacing(Ui.dp(this, 2), 1f);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 6);
        box.addView(hint, hlp);

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                float dp = 28f + progress / 10f;
                Prefs.setIconSizeDp(MainActivity.this, dp);
                valueView.setText(Math.round(dp) + " dp");
                if (iconSizeSummary != null) iconSizeSummary.setText(Prefs.getIconSizeLabel(MainActivity.this));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        AlertDialog d = dialogBuilder()
                .setTitle("아이콘 크기")
                .setView(box)
                .setPositiveButton("완료", null)
                .create();
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void showColumnsDialog() {
        final String[] labels = new String[7];
        for (int i = 0; i < 7; i++) labels[i] = (i + 1) + "열";
        int selected = Prefs.getAppColumns(this) - 1;
        AlertDialog d = dialogBuilder()
                .setTitle("패널 열 수")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    Prefs.setAppColumns(this, which + 1);
                    if (columnsSummary != null) columnsSummary.setText(Prefs.getAppColumnsLabel(this));
                    dialog.dismiss();
                })
                .setNegativeButton("닫기", null)
                .create();
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void showRowsDialog() {
        final String[] labels = new String[8];
        for (int i = 0; i < 8; i++) labels[i] = (i + 3) + "행";
        int selected = Prefs.getAppRows(this) - 3;
        AlertDialog d = dialogBuilder()
                .setTitle("패널 행 수")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    Prefs.setAppRows(this, which + 3);
                    if (rowsSummary != null) rowsSummary.setText(Prefs.getAppRowsLabel(this));
                    dialog.dismiss();
                })
                .setNegativeButton("닫기", null)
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

    private SeekBar accentSeekBar(int max, int progress) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setProgress(progress);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        return bar;
    }

    private LinearLayout valueHeader(String title, TextView valueView) {
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.text(this, title, 13f, Ui.TEXT_SUB, true), new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row.addView(valueView);
        return row;
    }

    private void showHandleDialog() {
        final boolean[] right = { Prefs.isRightSide(this) };
        final int[] color = { Prefs.getHandleColor(this) & 0x00FFFFFF };
        final int[] borderColor = { Prefs.getHandleBorderColor(this) & 0x00FFFFFF };

        LinearLayout box = Ui.vertical(this);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 4));

        box.addView(Ui.text(this, "핸들 위치", 13f, Ui.TEXT_SUB, true));
        LinearLayout sideRow = Ui.horizontal(this);
        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        srlp.topMargin = Ui.dp(this, 10);
        srlp.bottomMargin = Ui.dp(this, 8);
        TextView btnRight = Ui.pillButton(this, "오른쪽", Ui.CARD_2, Ui.TEXT);
        TextView btnLeft = Ui.pillButton(this, "왼쪽", Ui.CARD_2, Ui.TEXT);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        sideRow.addView(btnRight, half);
        LinearLayout.LayoutParams gapLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        gapLp.leftMargin = Ui.dp(this, 8);
        sideRow.addView(btnLeft, gapLp);
        box.addView(sideRow, srlp);

        final Runnable[] updateSideUi = new Runnable[1];
        updateSideUi[0] = () -> {
            btnRight.setBackground(Ui.clickable(right[0] ? Ui.ACCENT : Ui.CARD_2, 20f, this));
            btnLeft.setBackground(Ui.clickable(right[0] ? Ui.CARD_2 : Ui.ACCENT, 20f, this));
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

        // Color presets + custom picker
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
                boolean sel = (Ui.HANDLE_COLORS[i] & 0x00FFFFFF) == (color[0] & 0x00FFFFFF);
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
            int sz = Ui.dp(this, 32);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            sw.setOnClickListener(v -> {
                color[0] = Ui.HANDLE_COLORS[ci] & 0x00FFFFFF;
                Prefs.setHandleColor(MainActivity.this, color[0]);
                updateColors[0].run();
                refreshPreview();
            });
            colorRow.addView(sw, lp);
        }
        updateColors[0].run();

        TextView customColorBtn = Ui.pillButton(this, "색상 직접 지정", Ui.CARD_2, Ui.TEXT);
        LinearLayout.LayoutParams cclp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        cclp.gravity = Gravity.CENTER_HORIZONTAL;
        cclp.topMargin = Ui.dp(this, 10);
        cclp.bottomMargin = Ui.dp(this, 6);
        customColorBtn.setOnClickListener(v -> showCustomColorDialog(color[0], newColor -> {
            color[0] = newColor & 0x00FFFFFF;
            Prefs.setHandleColor(MainActivity.this, color[0]);
            updateColors[0].run();
            refreshPreview();
        }));
        box.addView(customColorBtn, cclp);

        // Transparency (0 = solid, 90 = very transparent)
        box.addView(valueHeader("투명도 (높을수록 더 투명)", Ui.text(this, Prefs.getHandleTransparency(this) + "%", 13f, Ui.ACCENT, true)));
        final TextView transparencyValue = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar transparencyBar = accentSeekBar(90, Prefs.getHandleTransparency(this));
        transparencyBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    Prefs.setHandleTransparency(MainActivity.this, progress);
                    transparencyValue.setText(progress + "%");
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        trlp.topMargin = Ui.dp(this, 2);
        box.addView(transparencyBar, trlp);

        // Vertical position
        box.addView(Ui.text(this, "세로 위치", 13f, Ui.TEXT_SUB, true));
        SeekBar posBar = accentSeekBar(90, Math.round((Prefs.getHandleY(this) - 0.05f) * 100f));
        posBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) Prefs.setHandleY(MainActivity.this, 0.05f + progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(this, 2);
        box.addView(posBar, plp);

        // Length (extended up to 4x the previous maximum: 32dp ~ 384dp)
        box.addView(valueHeader("핸들 세로 길이",
                Ui.text(this, Math.round(64f * Prefs.getHandleSize(this)) + " dp", 13f, Ui.ACCENT, true)));
        final TextView lengthValue = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar sizeBar = accentSeekBar(550, Math.round((Prefs.getHandleSize(this) - 0.5f) * 100f));
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float factor = 0.5f + progress / 100f;
                    Prefs.setHandleSize(MainActivity.this, factor);
                    lengthValue.setText(Math.round(64f * factor) + " dp");
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 2);
        box.addView(sizeBar, slp);

        // Thickness (extended up to 4x the previous maximum: 2dp ~ 64dp)
        box.addView(valueHeader("핸들 가로 두께", Ui.text(this, String.format(java.util.Locale.US, "%.1f dp", Prefs.getHandleWidthDp(this)), 13f, Ui.ACCENT, true)));
        final TextView widthValue = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar widthBar = accentSeekBar(620, Math.round((Prefs.getHandleWidthDp(this) - 2f) * 10f));
        widthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float dp = 2f + progress / 10f;
                    Prefs.setHandleWidthDp(MainActivity.this, dp);
                    widthValue.setText(String.format(java.util.Locale.US, "%.1f dp", dp));
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        wlp.topMargin = Ui.dp(this, 2);
        box.addView(widthBar, wlp);

        // Corner radius (wall side / outer)
        box.addView(valueHeader("핸들 모서리 둥글기 (벽쪽)",
                Ui.text(this, String.format(java.util.Locale.US, "%.1f dp", Prefs.getHandleOuterCornerDp(this)), 13f, Ui.ACCENT, true)));
        final TextView outerCornerValue = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar outerCornerBar = accentSeekBar(320, Math.round(Prefs.getHandleOuterCornerDp(this) * 10f));
        outerCornerBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float dp = progress / 10f;
                    Prefs.setHandleOuterCornerDp(MainActivity.this, dp);
                    outerCornerValue.setText(String.format(java.util.Locale.US, "%.1f dp", dp));
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams oclp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        oclp.topMargin = Ui.dp(this, 2);
        box.addView(outerCornerBar, oclp);

        // Corner radius (display side / inner)
        box.addView(valueHeader("핸들 모서리 둥글기 (디스플레이쪽)",
                Ui.text(this, String.format(java.util.Locale.US, "%.1f dp", Prefs.getHandleInnerCornerDp(this)), 13f, Ui.ACCENT, true)));
        final TextView innerCornerValue = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar innerCornerBar = accentSeekBar(320, Math.round(Prefs.getHandleInnerCornerDp(this) * 10f));
        innerCornerBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float dp = progress / 10f;
                    Prefs.setHandleInnerCornerDp(MainActivity.this, dp);
                    innerCornerValue.setText(String.format(java.util.Locale.US, "%.1f dp", dp));
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams iclp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        iclp.topMargin = Ui.dp(this, 2);
        iclp.bottomMargin = Ui.dp(this, 8);
        box.addView(innerCornerBar, iclp);

        // Border color
        LinearLayout borderColorRow = Ui.horizontal(this);
        borderColorRow.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        borderColorRow.addView(Ui.text(this, "핸들 테두리 색상", 13f, Ui.TEXT_SUB, true),
                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        final View borderSwatch = new View(this);
        borderSwatch.setBackground(Ui.circle(0xFF000000 | borderColor[0], this));
        borderColorRow.addView(borderSwatch, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView borderColorBtn = Ui.pillButton(this, "색상 지정", Ui.CARD_2, Ui.TEXT);
        LinearLayout.LayoutParams bcblp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        bcblp.leftMargin = Ui.dp(this, 10);
        borderColorRow.addView(borderColorBtn, bcblp);
        borderColorBtn.setOnClickListener(v -> showCustomColorDialog(borderColor[0], newColor -> {
            borderColor[0] = newColor & 0x00FFFFFF;
            Prefs.setHandleBorderColor(MainActivity.this, borderColor[0]);
            borderSwatch.setBackground(Ui.circle(0xFF000000 | borderColor[0], MainActivity.this));
            refreshPreview();
        }));
        box.addView(borderColorRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Border thickness
        box.addView(valueHeader("핸들 테두리 두께", Ui.text(this, String.format(java.util.Locale.US, "%.1f dp", Prefs.getHandleBorderWidthDp(this)), 13f, Ui.ACCENT, true)));
        final TextView borderWidthValue = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar borderWidthBar = accentSeekBar(60, Math.round(Prefs.getHandleBorderWidthDp(this) * 10f));
        borderWidthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float dp = progress / 10f;
                    Prefs.setHandleBorderWidthDp(MainActivity.this, dp);
                    borderWidthValue.setText(String.format(java.util.Locale.US, "%.1f dp", dp));
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams bwrLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        bwrLp.topMargin = Ui.dp(this, 2);
        bwrLp.bottomMargin = Ui.dp(this, 8);
        box.addView(borderWidthBar, bwrLp);

        // Gesture priority
        box.addView(Ui.divider(this));
        LinearLayout gestureTop = Ui.horizontal(this);
        LinearLayout.LayoutParams gtlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        gtlp.topMargin = Ui.dp(this, 12);
        gestureTop.addView(Ui.text(this, "핸들 영역 제스처 우선권", 15f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        Switch gestureSwitch = Ui.makeSwitch(this);
        gestureSwitch.setChecked(Prefs.isGesturePriority(this));
        gestureSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Prefs.setGesturePriority(MainActivity.this, isChecked);
            refreshPreview();
        });
        gestureTop.addView(gestureSwitch);
        box.addView(gestureTop, gtlp);

        TextView gestureDesc = Ui.text(this,
                "핸들 영역을 시스템 뒤로가기·사이드 제스처에서 제외하도록 요청해 핸들 터치가 우선되게 합니다. 일부 ZUI/제조사 자체 사이드바 제스처는 시스템 설정에서 함께 조정이 필요할 수 있습니다.",
                11.5f, Ui.TEXT_SUB, false);
        gestureDesc.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams gdlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        gdlp.topMargin = Ui.dp(this, 6);
        gdlp.bottomMargin = Ui.dp(this, 6);
        box.addView(gestureDesc, gdlp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(box, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        showBottomSheet("핸들 위치 및 스타일", scroll);
    }

    private void showCustomColorDialog(int initialColor, java.util.function.IntConsumer onChanged) {
        final int original = initialColor & 0x00FFFFFF;
        float[] hsv = new float[3];
        Color.colorToHSV(original | 0xFF000000, hsv);
        final int[] hsvInt = {
                Math.round(hsv[0]),
                Math.round(hsv[1] * 100f),
                Math.round(hsv[2] * 100f)
        };
        final int[] current = { original };

        LinearLayout box = Ui.vertical(this);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 4));

        View swatch = new View(this);
        swatch.setBackground(Ui.rounded(0xFF000000 | original, 22f, this));
        LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76));
        swlp.gravity = Gravity.CENTER_HORIZONTAL;
        swlp.bottomMargin = Ui.dp(this, 8);
        box.addView(swatch, swlp);

        TextView hexView = Ui.text(this, String.format(java.util.Locale.US, "#%06X", original), 14f, Ui.TEXT, true);
        hexView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hxlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hxlp.bottomMargin = Ui.dp(this, 8);
        box.addView(hexView, hxlp);

        final Runnable[] apply = new Runnable[1];
        apply[0] = () -> {
            current[0] = Color.HSVToColor(new float[]{ hsvInt[0], hsvInt[1] / 100f, hsvInt[2] / 100f }) & 0x00FFFFFF;
            swatch.setBackground(Ui.rounded(0xFF000000 | current[0], 22f, this));
            hexView.setText(String.format(java.util.Locale.US, "#%06X", current[0]));
            onChanged.accept(current[0]);
        };

        box.addView(valueHeader("색상 (Hue)", Ui.text(this, hsvInt[0] + "°", 13f, Ui.ACCENT, true)));
        final TextView hueVal = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar hueBar = accentSeekBar(360, hsvInt[0]);
        hueBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    hsvInt[0] = progress;
                    hueVal.setText(progress + "°");
                    apply[0].run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(hueBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        box.addView(valueHeader("채도", Ui.text(this, hsvInt[1] + "%", 13f, Ui.ACCENT, true)));
        final TextView satVal = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar satBar = accentSeekBar(100, hsvInt[1]);
        satBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    hsvInt[1] = progress;
                    satVal.setText(progress + "%");
                    apply[0].run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(satBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        box.addView(valueHeader("밝기", Ui.text(this, hsvInt[2] + "%", 13f, Ui.ACCENT, true)));
        final TextView valVal = (TextView) ((LinearLayout) box.getChildAt(box.getChildCount() - 1)).getChildAt(1);
        SeekBar valBar = accentSeekBar(100, hsvInt[2]);
        valBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    hsvInt[2] = progress;
                    valVal.setText(progress + "%");
                    apply[0].run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(valBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        AlertDialog d = dialogBuilder()
                .setTitle("색상 직접 지정")
                .setView(box)
                .setNegativeButton("취소", (dialog, which) -> {
                    current[0] = original;
                    onChanged.accept(original);
                })
                .setPositiveButton("완료", null)
                .create();
        d.setOnCancelListener(dialog -> onChanged.accept(original));
        d.setOnShowListener(x -> tintDialogButtons(d));
        d.show();
    }

    private void downloadAndInstallUpdate(UpdateChecker.ReleaseInfo info) {
        if (info == null || info.apkUrl == null || info.apkUrl.isEmpty()) {
            UpdateChecker.openDownload(this, info);
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            try {
                Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
                startActivity(s);
            } catch (Exception ignored) {}
            Toast.makeText(this, "앱 설치 권한을 허용한 뒤 다시 업데이트를 눌러 주세요.", Toast.LENGTH_LONG).show();
            return;
        }
        ProgressDialog pd = new ProgressDialog(this);
        pd.setTitle("업데이트 다운로드");
        pd.setMessage("APK를 내려받는 중...");
        pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        pd.setMax(100);
        pd.setCancelable(false);
        pd.show();
        final String url = info.apkUrl;
        new Thread(() -> {
            File dir = ApkFileProvider.updateDir(MainActivity.this);
            File file = new File(dir, "namuedge-update.apk");
            if (file.exists()) file.delete();
            HttpURLConnection conn = null;
            try {
                URL u = new URL(url);
                conn = (HttpURLConnection) u.openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                conn.setRequestProperty("User-Agent", "EdgePanel-App");
                int total = conn.getContentLength();
                if (total > 0) runOnUiThread(() -> pd.setMax(total));
                try (InputStream in = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(file)) {
                    byte[] buf = new byte[8192];
                    int n;
                    int downloaded = 0;
                    while ((n = in.read(buf)) != -1) {
                        fos.write(buf, 0, n);
                        downloaded += n;
                        final int d = downloaded;
                        runOnUiThread(() -> pd.setProgress(d));
                    }
                }
                final File f = file;
                runOnUiThread(() -> {
                    pd.dismiss();
                    installDownloadedApk(f);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    pd.dismiss();
                    Toast.makeText(MainActivity.this, "다운로드 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    UpdateChecker.openDownload(MainActivity.this, info);
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }, "edgepanel-update-download").start();
    }

    private void installDownloadedApk(File file) {
        try {
            Uri uri = ApkFileProvider.uriForFile(this, file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "설치 화면을 열 수 없습니다.", Toast.LENGTH_LONG).show();
            UpdateChecker.openDownload(this, null);
        }
    }

    private void showCircleToSearchDiagnostics() {
        final String[] lastResult = {"(not run)"};
        final TextView tv = Ui.text(this, "", 12.5f, Ui.TEXT, false);
        tv.setLineSpacing(Ui.dp(this, 2), 1f);
        tv.setTextIsSelectable(true);
        final Runnable refresh = () -> tv.setText(AppRepository.buildCircleToSearchDiagnostics(this, lastResult[0]));
        lastResult[0] = "(not run)";
        refresh.run();
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        scroll.addView(tv);
        AlertDialog d = dialogBuilder()
                .setTitle("서클앤서치 진단")
                .setView(scroll)
                .setPositiveButton("지금 실행", null)
                .setNegativeButton("닫기", null)
                .create();
        d.setOnShowListener(x -> {
            tintDialogButtons(d);
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                lastResult[0] = "실행 중...";
                refresh.run();
                new Thread(() -> {
                    final String r = AppRepository.launchCircleToSearchWithReason(MainActivity.this);
                    lastResult[0] = r == null ? "null (실행 실패)" : r;
                    android.util.Log.i("NamuCTS", "manual diagnostic result: " + lastResult[0]);
                    runOnUiThread(() -> {
                        refresh.run();
                        Toast.makeText(MainActivity.this, "결과: " + lastResult[0], Toast.LENGTH_LONG).show();
                    });
                }, "namu-cts-diag").start();
            });
        });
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
                    updateSummary.setTextColor(Ui.OK);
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
                            downloadAndInstallUpdate(info);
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
                .setMessage("namuedge " + UpdateChecker.currentVersion(this) + "\n\nOne UI 9 스타일의 독립 엣지 패널입니다.\nZUI / 일반 Android에서 루팅 없이 동작합니다.\n\n· 화면 가장자리 핸들\n· 앱 / Music / 도구 패널\n· 핸들 위치·길이·두께·색상·투명도 설정\n· 핸들 영역 제스처 우선권\n· 길게 눌러 AI 셀렉트 실행")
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
