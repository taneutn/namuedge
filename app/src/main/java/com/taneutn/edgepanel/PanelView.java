package com.taneutn.edgepanel;

import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.TextUtils;
import android.widget.EditText;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.PathInterpolator;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class PanelView extends FrameLayout {

    public interface Callback {
        void onCloseRequested();
        void launchApp(AppRepository.AppEntry entry);
        void openIntent(Intent intent);
        void openMainSettings();
        void openEditor();
    }

    private static class Page {
        final String id;
        Page(String id) { this.id = id; }
    }

    private static class ToolItem {
        final String label;
        final int iconRes;
        final int color;
        final Intent intent;
        ToolItem(String label, int iconRes, int color, Intent intent) {
            this.label = label; this.iconRes = iconRes; this.color = color; this.intent = intent;
        }
    }

    private final Context ctx;
    private final Callback cb;
    private boolean rightSide;
    private final int panelWidthPx;

    private int gridColumns() {
        return Prefs.getAppColumns(ctx);
    }

    private final FrameLayout safeArea;
    private final FrameLayout card;
    private final FrameLayout contentHost;
    private final LinearLayout dotsRow;
    private final TextView settingsButton;
    private int cardEdgeMargin;
    private int cardVerticalMargin;
    private final List<Page> pages = new ArrayList<>();
    private int pageIndex;
    private String currentPageId;

    private boolean editMode;
    private boolean showAllApps;
    private final Set<String> workingFavorites = new LinkedHashSet<>();
    private FrameLayout editOverlay;
    private int editDragFrom = -1;
    private boolean navGesturesBlocked;
    private final List<View> panelDragCells = new ArrayList<>();
    private ImageView panelDragFloating;
    private View panelDragSlot;
    private final java.util.Map<View, FrameLayout> panelIconBoxes = new java.util.HashMap<>();
    private final float[] downRaw = new float[2];
    private View panelDragHover;
    private int panelDragTarget = -1;
    private View editDragHover;

    // Drag-to-reorder state
    private int dragFromIndex = -1;
    private View dragSourceView;
    private View dragHoverView;
    private ScrollView dragScrollView;
    private int dragScrollDirection;
    private Runnable dragScrollRunnable;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final MusicSessionHelper musicHelper;
    private MediaController currentController;
    private boolean musicPagePermission;
    private boolean musicPageHasController;
    private String lastMusicKey = "";
    private ProgressBar musicProgress;
    private TextView musicTimeCur, musicTimeDur;
    private TransportButton musicPlayPause;
    private Runnable musicTickRunnable;

    private float downX, downY;
    private boolean interceptingSwipe;
    private boolean downInsideCard;
    private boolean touchDownOutside;
    private int safeTopPx, safeBottomPx;
    private boolean insetsApplied;
    private static final String TAG_GRID_ROW = "namuedge-grid-row";
    private ValueAnimator panelAnimator;
    private float panelProgress = 0f;
    private LinearLayout.LayoutParams contentHostLp;

    public PanelView(Context context, boolean rightSide, Callback callback) {
        super(context);
        Ui.applyTheme(context);
        this.ctx = context;
        this.cb = callback;
        this.rightSide = rightSide;
        setBackgroundColor(Color.argb(0, 0, 0, 0));
        setClickable(true);

        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int cols = Prefs.getAppColumns(ctx);
        // Slimmer panel card: 30% smaller area than v1.0.3, then ~18% narrower (v1.0.5), then 30% narrower again,
        // then 10% wider again in v1.0.7
        float areaScale = (float) (Math.sqrt(0.70) * 0.82 * 0.70);
        float widthScale = areaScale * 1.10f;
        int desired = Math.round(Ui.dp(ctx, (cols == 2 ? 360 : 300) * widthScale));
        int minW = Math.round(Ui.dp(ctx, 300 * widthScale));
        panelWidthPx = Math.min(desired, Math.max(minW, Math.round(screenW * 0.58f * widthScale)));

        safeArea = new FrameLayout(ctx);
        addView(safeArea, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        card = new FrameLayout(ctx);
        GradientDrawable cardBg = Ui.rounded(Ui.PANEL_CARD, 28f, ctx);
        cardBg.setStroke(Ui.dp(ctx, 1), 0x33FFFFFF);
        card.setBackground(cardBg);
        card.setClipToOutline(true);
        card.setElevation(Ui.dp(ctx, 14));
        card.setClickable(true);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(panelWidthPx, LayoutParams.WRAP_CONTENT);
        cardEdgeMargin = Ui.dp(ctx, 8);
        cardVerticalMargin = Ui.dp(ctx, 18) + Math.round(screenH * 0.0815f);
        clp.setMargins(cardEdgeMargin, cardVerticalMargin, cardEdgeMargin, cardVerticalMargin);
        clp.gravity = Gravity.CENTER_VERTICAL | (rightSide ? Gravity.END : Gravity.START);
        safeArea.addView(card, clp);

        settingsButton = Ui.text(ctx, "⚙", 19f, 0xFFFFFFFF, false);
        settingsButton.setGravity(Gravity.CENTER);
        settingsButton.setBackground(Ui.clickableCircle(0x992A3336, ctx));
        settingsButton.setElevation(Ui.dp(ctx, 8));
        settingsButton.setContentDescription("namuedge 설정 열기");
        settingsButton.setOnClickListener(v -> cb.openMainSettings());
        positionSettingsButton();
        safeArea.addView(settingsButton, settingsButtonLayoutParams());

        LinearLayout cardContent = new LinearLayout(ctx);
        cardContent.setOrientation(LinearLayout.VERTICAL);
        cardContent.setPadding(0, Ui.dp(ctx, 12), 0, Ui.dp(ctx, 2));
        card.addView(cardContent, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        contentHost = new FrameLayout(ctx);
        contentHostLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(ctx, 200));
        cardContent.addView(contentHost, contentHostLp);

        dotsRow = new LinearLayout(ctx);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        dotsRow.setPadding(0, Ui.dp(ctx, 3), 0, Ui.dp(ctx, 6));
        cardContent.addView(dotsRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        setOnApplyWindowInsetsListener((v, insets) -> {
            int left, top, right, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = bars.left; top = bars.top; right = bars.right; bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft(); top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight(); bottom = insets.getSystemWindowInsetBottom();
            }
            safeArea.setPadding(left, top, right, bottom);
            boolean changed = !insetsApplied || top != safeTopPx || bottom != safeBottomPx;
            safeTopPx = top;
            safeBottomPx = bottom;
            insetsApplied = true;
            if (changed && currentPageId != null && !editMode
                    && ("apps".equals(currentPageId) || "tools".equals(currentPageId))) {
                post(() -> {
                    if (!editMode && currentPageId != null
                            && ("apps".equals(currentPageId) || "tools".equals(currentPageId))) {
                        buildCurrentPage();
                    }
                });
            }
            return insets;
        });

        musicHelper = new MusicSessionHelper(ctx, handler);
        musicHelper.setListener(new MusicSessionHelper.Listener() {
            @Override public void onSessionsChanged() {
                handler.post(() -> {
                    if ("music".equals(currentPageId) && !editMode) buildCurrentPage();
                });
            }
            @Override public void onMetadataChanged() {
                handler.post(() -> {
                    if ("music".equals(currentPageId) && !editMode) buildCurrentPage();
                });
            }
            @Override public void onPlaybackStateChanged() {
                handler.post(() -> {
                    if ("music".equals(currentPageId) && !editMode) {
                        currentController = musicHelper.getController();
                        updateMusicProgress();
                    }
                });
            }
        });

        buildPages();
        showPage(0, 0);
    }

    private FrameLayout.LayoutParams settingsButtonLayoutParams() {
        int size = Ui.dp(ctx, 42);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
        int gap = Ui.dp(ctx, 6);
        if (rightSide) {
            lp.gravity = Gravity.END | Gravity.BOTTOM;
            lp.rightMargin = cardEdgeMargin + panelWidthPx + gap;
        } else {
            lp.gravity = Gravity.START | Gravity.BOTTOM;
            lp.leftMargin = cardEdgeMargin + panelWidthPx + gap;
        }
        lp.bottomMargin = cardVerticalMargin + Ui.dp(ctx, 8);
        return lp;
    }

    private void positionSettingsButton() {
        if (settingsButton == null) return;
        settingsButton.setLayoutParams(settingsButtonLayoutParams());
    }

    public void setRightSide(boolean right) {
        if (rightSide == right) return;
        rightSide = right;
        FrameLayout.LayoutParams clp = (FrameLayout.LayoutParams) card.getLayoutParams();
        clp.gravity = Gravity.CENTER_VERTICAL | (right ? Gravity.END : Gravity.START);
        card.setLayoutParams(clp);
        positionSettingsButton();
    }

    public void refreshFromPrefs() {
        buildPages();
        editMode = false;
        currentPageId = null;
        showPage(Math.min(pageIndex, Math.max(0, pages.size() - 1)), 0);
    }

    private void buildPages() {
        pages.clear();
        if (Prefs.isPanelApps(ctx)) pages.add(new Page("apps"));
        if (Prefs.isPanelMusic(ctx)) pages.add(new Page("music"));
        if (Prefs.isPanelTools(ctx)) pages.add(new Page("tools"));
        if (pageIndex >= pages.size()) pageIndex = Math.max(0, pages.size() - 1);
        if (pageIndex < 0) pageIndex = 0;
    }

    private void showPage(int idx, int direction) {
        cancelMusicTick();
        if (pages.isEmpty()) {
            pageIndex = 0;
            currentPageId = null;
            editMode = false;
            showAllApps = false;
            buildEmptyPage();
            updateDots();
            return;
        }
        int n = pages.size();
        pageIndex = ((idx % n) + n) % n;
        currentPageId = pages.get(pageIndex).id;
        editMode = false;
        showAllApps = false;
        buildCurrentPage();
        updateDots();
        if (direction != 0) {
            contentHost.animate().cancel();
            contentHost.setTranslationX(direction * Ui.dp(ctx, 52));
            contentHost.setAlpha(0f);
            contentHost.animate().translationX(0f).alpha(1f).setDuration(190).start();
        }
    }

    private void updateDots() {
        dotsRow.removeAllViews();
        if (pages.size() <= 1) {
            dotsRow.setVisibility(pages.isEmpty() ? View.GONE : View.INVISIBLE);
            return;
        }
        dotsRow.setVisibility(View.VISIBLE);
        for (int i = 0; i < pages.size(); i++) {
            View dot = new View(ctx);
            int size = Ui.dp(ctx, i == pageIndex ? 7 : 5);
            dot.setBackground(Ui.circle(i == pageIndex ? 0xFFFFFFFF : 0x66FFFFFF, ctx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(Ui.dp(ctx, 4), 0, Ui.dp(ctx, 4), 0);
            lp.gravity = Gravity.CENTER_VERTICAL;
            dotsRow.addView(dot, lp);
        }
    }

    private ScrollView makeScroll() {
        ScrollView sv = new ScrollView(ctx);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setScrollbarFadingEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        sv.setSmoothScrollingEnabled(true);
        return sv;
    }

    private int systemDimenPx(String name, int fallbackPx) {
        int id = ctx.getResources().getIdentifier(name, "dimen", "android");
        return id > 0 ? ctx.getResources().getDimensionPixelSize(id) : fallbackPx;
    }

    public void setNavigationGestureBlocked(boolean blocked) {
        navGesturesBlocked = blocked;
        applyNavGestureExclusion();
    }

    private void applyNavGestureExclusion() {
        if (Build.VERSION.SDK_INT < 29) return;
        try {
            if (navGesturesBlocked) {
                int w = getWidth() > 0 ? getWidth() : ctx.getResources().getDisplayMetrics().widthPixels;
                int h = getHeight() > 0 ? getHeight() : ctx.getResources().getDisplayMetrics().heightPixels;
                setSystemGestureExclusionRects(java.util.Collections.singletonList(new Rect(0, 0, w, h)));
            } else {
                setSystemGestureExclusionRects(java.util.Collections.emptyList());
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        applyNavGestureExclusion();
    }

    private int gridIconSizePx() {
        int cols = Math.max(1, gridColumns());
        int icon = Ui.dp(ctx, Prefs.getIconSizeDp(ctx));
        if (cols > 2) {
            int cellW = (panelWidthPx - Ui.dp(ctx, 16)) / cols;
            icon = Math.min(icon, Math.max(Ui.dp(ctx, 16), cellW - Ui.dp(ctx, 6)));
        }
        return icon;
    }

    private void setContentHeightPx(int px) {
        if (contentHostLp == null) return;
        int h = Math.max(Ui.dp(ctx, 80), px);
        if (contentHostLp.height == h && contentHostLp.weight == 0f) return;
        contentHostLp.height = h;
        contentHostLp.weight = 0f;
        contentHost.setLayoutParams(contentHostLp);
        View parent = (View) card.getParent();
        if (parent != null) parent.requestLayout();
        card.requestLayout();
    }

    private int maxRowsContentHeight() {
        int rows = Prefs.getAppRows(ctx);
        return rows * gridRowHeightPx() + Ui.dp(ctx, 14) + Ui.dp(ctx, 24);
    }
    private int gridRowHeightPx() {
        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int topInset = insetsApplied ? safeTopPx : systemDimenPx("status_bar_height", Ui.dp(ctx, 24));
        int bottomInset = insetsApplied ? safeBottomPx : systemDimenPx("navigation_bar_height", Ui.dp(ctx, 24));
        int panelH = screenH - 2 * cardVerticalMargin - topInset - bottomInset;
        // Subtract card/content padding (12+2dp), dots row (3+7+6dp) and bottom action bar (34+2dp)
        int scrollH = panelH - Ui.dp(ctx, 14) - Ui.dp(ctx, 16) - Ui.dp(ctx, 36);
        // Fit exactly 7 rows in the viewport: column top padding (4dp) + dotted divider allowance (10+4dp)
        int rowH = Math.round((scrollH - Ui.dp(ctx, 18)) / (float) Prefs.getAppRows(ctx));
        return Math.max(Ui.dp(ctx, 36), rowH);
    }

    private void buildCurrentPage() {
        cancelMusicTick();
        contentHost.removeAllViews();
        setContentHeightPx(maxRowsContentHeight());
        currentController = null;
        musicProgress = null;
        musicTimeCur = null;
        musicTimeDur = null;
        musicPlayPause = null;
        if (currentPageId == null) {
            buildEmptyPage();
            return;
        }
        if ("apps".equals(currentPageId)) {
            if (editMode) buildEditPage(); else buildAppsPage();
        } else if ("music".equals(currentPageId)) {
            buildMusicPage();
        } else if ("tools".equals(currentPageId)) {
            buildToolsPage();
        }
    }

    private void buildEmptyPage() {
        LinearLayout col = Ui.vertical(ctx);
        col.setGravity(Gravity.CENTER);
        col.setPadding(Ui.dp(ctx, 28), Ui.dp(ctx, 40), Ui.dp(ctx, 28), Ui.dp(ctx, 40));
        TextView msg = Ui.text(ctx, "표시할 패널이 없습니다.\nnamuedge 설정에서 패널을 켜 주세요.", 15f, Ui.TEXT_SUB, false);
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(Ui.dp(ctx, 4), 1f);
        col.addView(msg);
        TextView btn = Ui.pillButton(ctx, "설정 열기", Ui.ACCENT, Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(ctx, 22);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        btn.setOnClickListener(v -> cb.openMainSettings());
        col.addView(btn, lp);
        contentHost.addView(col, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    // ---------------------------------------------------------------------
    // Apps page
    // ---------------------------------------------------------------------

    private void buildAppsPage() {
        LinearLayout root = Ui.vertical(ctx);
        ScrollView sv = makeScroll();
        attachGridDragScroll(sv);
        LinearLayout col = Ui.vertical(ctx);
        col.setPadding(Ui.dp(ctx, 8), Ui.dp(ctx, 4), Ui.dp(ctx, 8), Ui.dp(ctx, 6));
        sv.addView(col, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        List<AppRepository.AppEntry> apps;
        if (showAllApps) {
            apps = new ArrayList<>(AppRepository.load(ctx));
        } else {
            List<AppRepository.AppEntry> layout = AppRepository.getFavoritesLayout(ctx);
            int lastNonNull = -1;
            for (int i = 0; i < layout.size(); i++) if (layout.get(i) != null) lastNonNull = i;
            int effective = Math.max(layout.size(), lastNonNull + 1);
            int colsForRows = gridColumns();
            int usedRows = Math.max(1, (effective + colsForRows - 1) / colsForRows);
            usedRows = Math.min(usedRows, Prefs.getAppRows(ctx));
            int slotCount = usedRows * colsForRows;
            apps = new ArrayList<>(layout);
            while (apps.size() < slotCount) apps.add(null);
            if (apps.size() > slotCount) apps = new ArrayList<>(apps.subList(0, slotCount));
        }
        int appCount = 0;
        for (AppRepository.AppEntry e : apps) if (e != null) appCount++;
        if (appCount == 0) {
            setContentHeightPx(maxRowsContentHeight());
            TextView empty = Ui.text(ctx, "표시할 앱이 없습니다.\n아래 편집에서 앱을 추가하세요.", 14f, Ui.TEXT_SUB, false);
            empty.setGravity(Gravity.CENTER);
            empty.setLineSpacing(Ui.dp(ctx, 4), 1f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(ctx, 60);
            lp.bottomMargin = Ui.dp(ctx, 40);
            col.addView(empty, lp);
        } else {
            panelDragCells.clear();
            panelIconBoxes.clear();
            addAppGrid(col, apps);
            int colsNow = gridColumns();
            int rowsNeeded = Math.max(1, (apps.size() + colsNow - 1) / colsNow);
            int maxRows = Prefs.getAppRows(ctx);
            int showRows = Math.min(rowsNeeded, maxRows);
            int extra = (!showAllApps && appCount > 2) ? Ui.dp(ctx, 14) : 0;
            setContentHeightPx(showRows * gridRowHeightPx() + extra + Ui.dp(ctx, 20));
            fitRowsToViewport(sv, col, null, 0);
        }

        LinearLayout bar = Ui.horizontal(ctx);
        bar.setGravity(Gravity.CENTER);
        int actionSize = Ui.dp(ctx, 34);
        PanelIconButton allBtn = new PanelIconButton(ctx);
        allBtn.setMode(PanelIconButton.MODE_GRID);
        allBtn.setActive(showAllApps);
        allBtn.setContentDescription(showAllApps ? "즐겨찾기 보기" : "전체 앱 보기");
        allBtn.setOnClickListener(v -> {
            showAllApps = !showAllApps;
            buildCurrentPage();
        });
        PanelIconButton editBtn = new PanelIconButton(ctx);
        editBtn.setMode(PanelIconButton.MODE_EDIT);
        editBtn.setContentDescription("앱 편집");
        editBtn.setOnClickListener(v -> cb.openEditor());
        bar.addView(allBtn, new LinearLayout.LayoutParams(actionSize, actionSize));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(Ui.dp(ctx, 14), 1);
        bar.addView(new View(ctx), gap);
        bar.addView(editBtn, new LinearLayout.LayoutParams(actionSize, actionSize));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        barLp.gravity = Gravity.CENTER_HORIZONTAL;
        barLp.topMargin = Ui.dp(ctx, 2);
        barLp.bottomMargin = Ui.dp(ctx, 0);
        root.addView(bar, barLp);

        contentHost.addView(root, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void fitRowsToViewport(ScrollView sv, LinearLayout col, View header, int extraFixedPx) {
        int rowH = gridRowHeightPx();
        for (int i = 0; i < col.getChildCount(); i++) {
            View child = col.getChildAt(i);
            if (!TAG_GRID_ROW.equals(child.getTag())) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
            if (lp != null && lp.height != rowH) {
                lp.height = rowH;
                child.setLayoutParams(lp);
            }
        }
    }

    private void addDottedDivider(LinearLayout parent) {
        DottedLineView line = new DottedLineView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(ctx, 10));
        lp.leftMargin = Ui.dp(ctx, 4);
        lp.rightMargin = Ui.dp(ctx, 4);
        lp.bottomMargin = Ui.dp(ctx, 4);
        parent.addView(line, lp);
    }

    private void addAppGrid(LinearLayout parent, List<AppRepository.AppEntry> apps) {
        int cols = gridColumns();
        int rowH = gridRowHeightPx();
        boolean draggable = !showAllApps;
        if (cols == 1) {
            for (int i = 0; i < apps.size(); i++) {
                AppRepository.AppEntry e = apps.get(i);
                View row;
                if (e == null) {
                    row = new View(ctx);
                    if (draggable) {
                        row.setTag(i);
                        panelDragCells.add(row);
                    }
                } else {
                    row = makeAppListRow(e, i, draggable);
                }
                row.setTag(TAG_GRID_ROW);
                parent.addView(row,
                        new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, rowH));
                if (!showAllApps && apps.size() > 2 && i == 1) addDottedDivider(parent);
            }
            return;
        }
        for (int i = 0; i < apps.size(); i += cols) {
            LinearLayout row = Ui.horizontal(ctx);
            row.setTag(TAG_GRID_ROW);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, rowH);
            rlp.bottomMargin = 0;
            parent.addView(row, rlp);
            for (int j = 0; j < cols; j++) {
                int idx = i + j;
                AppRepository.AppEntry cellEntry = (idx < apps.size()) ? apps.get(idx) : null;
                if (cellEntry != null) {
                    row.addView(makeAppItem(cellEntry, idx, draggable),
                            new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
                } else if (draggable && idx < apps.size()) {
                    row.addView(makeEmptyPanelCell(idx),
                            new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
                } else {
                    row.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
            if (!showAllApps && apps.size() > 2 && i + cols == 2) addDottedDivider(parent);
        }
    }

    private View makeEmptyPanelCell(int index) {
        FrameLayout cell = new FrameLayout(ctx);
        cell.setTag(index);
        FrameLayout iconBox = new FrameLayout(ctx);
        int iconSize = gridIconSizePx();
        int rowH = gridRowHeightPx();
        iconSize = Math.min(iconSize, Math.max(Ui.dp(ctx, 22), rowH - Ui.dp(ctx, 26)));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(iconSize, iconSize);
        ilp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        ilp.topMargin = Ui.dp(ctx, 3);
        cell.addView(iconBox, ilp);
        panelIconBoxes.put(cell, iconBox);
        panelDragCells.add(cell);
        return cell;
    }
    private View makeAppListRow(AppRepository.AppEntry entry, int index, boolean draggable) {
        float iconDp = Prefs.getIconSizeDp(ctx);
        int listIcon = Ui.dp(ctx, iconDp * 0.9f);
        LinearLayout row = Ui.horizontal(ctx);
        row.setGravity(Gravity.CENTER);
        row.setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 2), Ui.dp(ctx, 4), Ui.dp(ctx, 2));
        row.setBackground(Ui.clickable(0x00000000, 16f, ctx));
        Ui.springy(row);
        row.setClickable(true);

        if (entry.icon != null) {
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImageDrawable(entry.icon);
            row.addView(icon, new LinearLayout.LayoutParams(listIcon, listIcon));
        } else {
            TextView fb = Ui.text(ctx, entry.label == null || entry.label.isEmpty() ? "?" : entry.label.substring(0, 1), 18f, Color.WHITE, true);
            fb.setGravity(Gravity.CENTER);
            fb.setBackground(Ui.rounded(Ui.ACCENT, 12f, ctx));
            row.addView(fb, new LinearLayout.LayoutParams(listIcon, listIcon));
        }

        row.setOnClickListener(v -> cb.launchApp(entry));
        if (draggable) attachPressDrag(row, index, entry);
        return row;
    }

    private View makeAppItem(AppRepository.AppEntry entry, int index, boolean draggable) {
        LinearLayout item = Ui.vertical(ctx);
        item.setGravity(Gravity.CENTER);
        item.setPadding(Ui.dp(ctx, 1), Ui.dp(ctx, 3), Ui.dp(ctx, 1), Ui.dp(ctx, 3));
        item.setBackground(Ui.clickable(0x00000000, 18f, ctx));
        Ui.springy(item);
        item.setClickable(true);

        int iconSize = gridIconSizePx();
        int rowH = gridRowHeightPx();
        iconSize = Math.min(iconSize, Math.max(Ui.dp(ctx, 22), rowH - Ui.dp(ctx, 26)));
        FrameLayout iconBox = new FrameLayout(ctx);
        panelIconBoxes.put(item, iconBox);
        if (entry.icon != null) {
            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageDrawable(entry.icon);
            iconBox.addView(iv, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            TextView fallback = Ui.text(ctx, entry.label == null || entry.label.isEmpty() ? "?" : entry.label.substring(0, 1),
                    21f, Color.WHITE, true);
            fallback.setGravity(Gravity.CENTER);
            fallback.setBackground(Ui.rounded(Ui.ACCENT, 15f, ctx));
            iconBox.addView(fallback, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        item.addView(iconBox, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = Ui.text(ctx, entry.label == null ? "" : entry.label, 11f, Ui.TEXT, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(ctx, 4);
        llp.leftMargin = Ui.dp(ctx, 1);
        llp.rightMargin = Ui.dp(ctx, 1);
        item.addView(label, llp);

        item.setOnClickListener(v -> cb.launchApp(entry));
        if (draggable) attachPressDrag(item, index, entry);
        return item;
    }

    // ---------------------------------------------------------------------
    // Long-press drag reorder
    // ---------------------------------------------------------------------

    private void stylePanelSlot(View cell, boolean hover) {
        FrameLayout iconBox = panelIconBoxes.get(cell);
        if (iconBox == null) return;
        float radiusDp = Math.max(9f, iconBox.getLayoutParams().width * 0.22f / ctx.getResources().getDisplayMetrics().density);
        if (hover) {
            GradientDrawable g = Ui.rounded(0x334C9BFF, radiusDp, ctx);
            g.setStroke(Ui.dp(ctx, 2), 0xFF4C9BFF);
            iconBox.setBackground(g);
        } else {
            GradientDrawable g = Ui.rounded(0x00000000, radiusDp, ctx);
            g.setStroke(Ui.dp(ctx, 1.5f), 0x66FFFFFF);
            iconBox.setBackground(g);
        }
    }

    private void showPanelGuides() {
        for (View cell : panelDragCells) stylePanelSlot(cell, cell == panelDragHover);
    }

    private void clearPanelGuides() {
        for (FrameLayout box : panelIconBoxes.values()) box.setBackground(null);
    }
    private void attachPressDrag(View v, int index, AppRepository.AppEntry entry) {
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final boolean[] dragging = {false};
        final Runnable[] lp = new Runnable[1];
        v.setOnTouchListener(new View.OnTouchListener() {
            private void moveFloating(float rx, float ry) {
                if (panelDragFloating == null) return;
                panelDragFloating.setX(rx - panelDragFloating.getWidth() / 2f);
                panelDragFloating.setY(ry - panelDragFloating.getHeight() / 2f);
            }
            private void startDrag(float rx, float ry) {
                dragging[0] = true;
                panelDragHover = v;
                v.setAlpha(0.25f);
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                int size = Ui.dp(ctx, 54);
                ImageView fl = new ImageView(ctx);
                if (entry.icon != null) fl.setImageDrawable(entry.icon);
                fl.setScaleType(ImageView.ScaleType.FIT_CENTER);
                fl.setElevation(Ui.dp(ctx, 18));
                fl.setAlpha(0.95f);
                fl.setLayoutParams(new FrameLayout.LayoutParams(size, size));
                addView(fl);
                panelDragFloating = fl;
                moveFloating(rx, ry);
                showPanelGuides();
            }
            private void clearFloating() {
                if (panelDragFloating != null) {
                    removeView(panelDragFloating);
                    panelDragFloating = null;
                }
                panelDragSlot = null;
                clearPanelGuides();
            }
            @Override public boolean onTouch(View view, MotionEvent ev) {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dragging[0] = false;
                        panelDragTarget = index;
                        h.removeCallbacksAndMessages(null);
                        final float[] down = {ev.getRawX(), ev.getRawY()};
                        downRaw[0] = down[0]; downRaw[1] = down[1];
                        lp[0] = () -> startDrag(down[0], down[1]);
                        h.postDelayed(lp[0], 450);
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        if (!dragging[0]) {
                            float mdx = ev.getRawX() - downRaw[0], mdy = ev.getRawY() - downRaw[1];
                            int slop = android.view.ViewConfiguration.get(ctx).getScaledTouchSlop();
                            if (mdx * mdx + mdy * mdy > slop * slop) h.removeCallbacksAndMessages(null);
                            return false;
                        }
                        if (dragging[0]) {
                            float rx = ev.getRawX(), ry = ev.getRawY();
                            moveFloating(rx, ry);
                            int target = index;
                            View hover = null;
                            for (View c : panelDragCells) {
                                int[] loc = new int[2];
                                c.getLocationOnScreen(loc);
                                if (rx >= loc[0] && rx <= loc[0] + c.getWidth() && ry >= loc[1] && ry <= loc[1] + c.getHeight()) {
                                    hover = c;
                                    Object tag = c.getTag();
                                    if (tag instanceof Integer) target = (Integer) tag;
                                    break;
                                }
                            }
                            if (hover != null && target != panelDragTarget) {
                                panelDragTarget = target;
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                                if (panelDragHover != null && panelDragHover != view) {
                                    panelDragHover.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                                }
                                panelDragHover = hover;
                                if (panelDragSlot != null && panelDragSlot != hover) {
                                    stylePanelSlot(panelDragSlot, false);
                                }
                                panelDragSlot = hover;
                                stylePanelSlot(hover, true);
                                animatePanelPreviewShift(index, target);
                            }
                            return true;
                        }
                        return false;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        h.removeCallbacksAndMessages(null);
                        if (dragging[0]) {
                            dragging[0] = false;
                            view.setAlpha(1f);
                            if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(false);
                            int from = index;
                            int to = panelDragTarget;
                            clearFloating();
                            resetPanelDragVisuals(view);
                            if (ev.getActionMasked() == MotionEvent.ACTION_UP && to >= 0 && to != from) {
                                reorderFavorites(from, to);
                            }
                            return true;
                        }
                        return false;
                }
                return false;
            }
        });
        v.setTag(index);
        panelDragCells.add(v);
    }
    private void animatePanelPreviewShift(int from, int to) {
        int cols = Math.max(1, gridColumns());
        for (View cell : panelDragCells) {
            Object tag = cell.getTag();
            if (!(tag instanceof Integer)) continue;
            int i = (Integer) tag;
            if (i == from) continue;
            int newIdx = i;
            if (from < to) {
                if (i > from && i <= to) newIdx = i - 1;
            } else if (from > to) {
                if (i >= to && i < from) newIdx = i + 1;
            }
            int oldR = i / cols, oldC = i % cols;
            int newR = newIdx / cols, newC = newIdx % cols;
            float dx = (newC - oldC) * cell.getWidth();
            float dy = (newR - oldR) * cell.getHeight();
            cell.animate().translationX(dx).translationY(dy).setDuration(180)
                    .setInterpolator(new android.view.animation.PathInterpolator(0.3f, 0.35f, 0.1f, 1f)).start();
        }
    }

    private void resetPanelDragVisuals(View source) {
        source.setAlpha(1f);
        if (panelDragHover != null && panelDragHover != source) {
            panelDragHover.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
        }
        for (View cell : panelDragCells) {
            cell.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).alpha(1f)
                    .setDuration(160)
                    .setInterpolator(new android.view.animation.PathInterpolator(0.3f, 0.35f, 0.1f, 1f)).start();
        }
        panelDragHover = null;
        panelDragSlot = null;
        panelDragTarget = -1;
        clearPanelGuides();
    }
    private void startAppDrag(View view, int index, AppRepository.AppEntry entry) {
        if (showAllApps || index < 0) return;
        dragFromIndex = index;
        dragSourceView = view;
        view.setAlpha(0.35f);
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        ClipData data = ClipData.newRawUri("namuedge-app", android.net.Uri.parse("content://com.taneutn.edgepanel.item/app"));
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(view);
        view.startDragAndDrop(data, shadow, null, 0);
    }

    private View.OnDragListener makeAppDropListener(int index, View cell) {
        return (v, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return dragFromIndex >= 0;
                case DragEvent.ACTION_DRAG_ENTERED:
                    if (dragFromIndex >= 0 && index != dragFromIndex) {
                        if (dragHoverView != null && dragHoverView != cell) {
                            dragHoverView.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                        }
                        dragHoverView = cell;
                        cell.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).start();
                    }
                    return true;
                case DragEvent.ACTION_DRAG_EXITED:
                    if (dragHoverView == cell) {
                        cell.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                        dragHoverView = null;
                    }
                    return true;
                case DragEvent.ACTION_DROP:
                    int from = dragFromIndex;
                    resetDragState();
                    if (from >= 0 && from != index) reorderFavorites(from, index);
                    return true;
                case DragEvent.ACTION_DRAG_ENDED:
                    resetDragState();
                    return true;
            }
            return true;
        };
    }

    private void attachGridDragScroll(ScrollView sv) {
        sv.setOnDragListener((v, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return dragFromIndex >= 0;
                case DragEvent.ACTION_DRAG_LOCATION:
                    if (dragFromIndex >= 0) {
                        int y = Math.round(event.getY());
                        int edge = Ui.dp(ctx, 56);
                        int h = v.getHeight();
                        int dir = 0;
                        if (y < edge) dir = -1;
                        else if (y > h - edge) dir = 1;
                        startDragAutoScroll((ScrollView) v, dir);
                    }
                    return true;
                case DragEvent.ACTION_DROP:
                case DragEvent.ACTION_DRAG_ENDED:
                    stopDragAutoScroll();
                    return true;
            }
            return true;
        });
    }

    private void startDragAutoScroll(ScrollView sv, int dir) {
        dragScrollView = sv;
        dragScrollDirection = dir;
        if (dir == 0) {
            stopDragAutoScroll();
            return;
        }
        if (dragScrollRunnable != null) return;
        dragScrollRunnable = new Runnable() {
            @Override public void run() {
                if (dragScrollDirection == 0 || dragScrollView == null) return;
                int step = Ui.dp(ctx, 14) * dragScrollDirection;
                dragScrollView.smoothScrollBy(0, step);
                handler.postDelayed(this, 50);
            }
        };
        handler.postDelayed(dragScrollRunnable, 50);
    }

    private void stopDragAutoScroll() {
        dragScrollDirection = 0;
        if (dragScrollRunnable != null) {
            handler.removeCallbacks(dragScrollRunnable);
            dragScrollRunnable = null;
        }
    }

    private void resetDragState() {
        stopDragAutoScroll();
        if (dragSourceView != null) {
            dragSourceView.setAlpha(1f);
            dragSourceView.setScaleX(1f);
            dragSourceView.setScaleY(1f);
        }
        if (dragHoverView != null) {
            dragHoverView.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
        }
        dragFromIndex = -1;
        dragSourceView = null;
        dragHoverView = null;
        dragScrollView = null;
    }

    private void reorderFavorites(int from, int to) {
        List<AppRepository.AppEntry> favs = new ArrayList<>(AppRepository.getFavoritesLayout(ctx));
        if (from < 0 || to < 0 || from >= favs.size()) return;
        AppRepository.AppEntry moved = favs.get(from);
        if (moved == null) return;
        while (favs.size() <= to) favs.add(null);
        AppRepository.AppEntry target = favs.get(to);
        favs.set(to, moved);
        favs.set(from, target);
        while (!favs.isEmpty() && favs.get(favs.size() - 1) == null && favs.size() - 1 > to) favs.remove(favs.size() - 1);
        List<String> ordered = new ArrayList<>();
        for (AppRepository.AppEntry e : favs) ordered.add(e == null ? null : e.packageName);
        Prefs.setFavoritesList(ctx, ordered);
        buildCurrentPage();
    }

    private void enterEditMode() {
        workingFavorites.clear();
        if (Prefs.isFavoritesSet(ctx)) {
            workingFavorites.addAll(Prefs.getFavoritesRaw(ctx));
        } else {
            for (AppRepository.AppEntry e : AppRepository.defaultFavorites(ctx)) {
                workingFavorites.add(e.packageName);
            }
        }
        editMode = true;
        setNavigationGestureBlocked(false);
        showEditOverlayImpl();
    }

    private void showEditOverlayImpl() {
        hideEditOverlay();
        editOverlay = new FrameLayout(ctx);
        editOverlay.setBackgroundColor(0xF2101116);

        LinearLayout root = Ui.horizontal(ctx);
        root.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 16), Ui.dp(ctx, 12), Ui.dp(ctx, 16));
        root.setGravity(Gravity.CENTER);

        LinearLayout leftCard = Ui.vertical(ctx);
        leftCard.setBackground(Ui.rounded(0x00000000, 20f, ctx));
        leftCard.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 10), Ui.dp(ctx, 10), Ui.dp(ctx, 10));

        LinearLayout headerRow = Ui.horizontal(ctx);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView leftTitle = Ui.text(ctx, "앱", 20f, Ui.TEXT, true);
        headerRow.addView(leftTitle, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView done = Ui.pillButton(ctx, "완료", Ui.ACCENT, Color.WHITE);
        done.setOnClickListener(v -> exitEditMode(true));
        headerRow.addView(done, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams hrlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hrlp.bottomMargin = Ui.dp(ctx, 10);
        leftCard.addView(headerRow, hrlp);

        // Search bar (One UI style: small -> expands with gradient glow on focus)
        FrameLayout searchContainer = new FrameLayout(ctx);
        GradientDrawable searchBg = Ui.rounded(0xFFF2F4F6, 18f, ctx);
        searchBg.setStroke(Ui.dp(ctx, 1), 0xFFBFC4CE);
        searchContainer.setBackground(searchBg);
        searchContainer.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 6), Ui.dp(ctx, 12), Ui.dp(ctx, 6));
        LinearLayout searchRow = Ui.horizontal(ctx);
        searchRow.setGravity(Gravity.START);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 36), 0.35f);
        scLp.bottomMargin = Ui.dp(ctx, 8);
        leftCard.addView(searchRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        searchRow.addView(searchContainer, scLp);
        searchRow.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 0.65f));

        EditText search = new EditText(ctx);
        search.setHint("앱 검색");
        search.setSingleLine(true);
        search.setBackground(null);
        search.setTextColor(0xFF101116);
        search.setHintTextColor(0xFF777985);
        search.setPadding(0, 0, 0, 0);
        searchContainer.addView(search, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        final int smallH = Ui.dp(ctx, 36);
        final int bigH = Ui.dp(ctx, 48);
        final ValueAnimator[] searchAnim = new ValueAnimator[1];
        search.setOnFocusChangeListener((v, hasFocus) -> {
            if (searchAnim[0] != null) searchAnim[0].cancel();
            ValueAnimator anim = ValueAnimator.ofFloat(hasFocus ? 0f : 1f, hasFocus ? 1f : 0f);
            searchAnim[0] = anim;
            anim.setDuration(260);
            anim.setInterpolator(new android.view.animation.DecelerateInterpolator());
            anim.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                int h = (int) (smallH + (bigH - smallH) * t);
                ViewGroup.LayoutParams lp = searchContainer.getLayoutParams();
                lp.height = h;
                searchContainer.setLayoutParams(lp);
                int stroke = (int) (1 + 2 * t);
                int strokeColor = lerpColor(0xFFBFC4CE, Ui.ACCENT, t);
                int bgColor = lerpColor(0xFFF2F4F6, 0xFFFFFFFF, t);
                searchBg.setStroke(Ui.dp(ctx, stroke), strokeColor);
                searchBg.setColor(bgColor);
                searchContainer.setElevation(Ui.dp(ctx, 2) * t);
            });
            anim.start();
        });

        ScrollView leftScroll = makeScroll();
        LinearLayout leftList = Ui.vertical(ctx);
        leftScroll.addView(leftList, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        leftCard.addView(leftScroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // grid columns based on left width
        int screenWdp = (int) (ctx.getResources().getDisplayMetrics().widthPixels / ctx.getResources().getDisplayMetrics().density);
        int panelWidthDp = (int) (panelWidthPx / ctx.getResources().getDisplayMetrics().density);
        int leftWidthDp = screenWdp - 36 - panelWidthDp;
        int iconDp = (int) Prefs.getIconSizeDp(ctx);
        int cols = Math.max(1, (leftWidthDp - 20) / (iconDp + 12));
        if (cols > 6) cols = 6;
        final int gridCols = cols;

        LinearLayout rightCard = Ui.vertical(ctx);
        GradientDrawable rightBg = Ui.rounded(Ui.PANEL_CARD, 28f, ctx);
        rightBg.setStroke(Ui.dp(ctx, 1), 0x33FFFFFF);
        rightCard.setBackground(rightBg);
        rightCard.setClipToOutline(true);
        rightCard.setPadding(Ui.dp(ctx, 8), Ui.dp(ctx, 12), Ui.dp(ctx, 8), Ui.dp(ctx, 6));
        rightCard.setElevation(Ui.dp(ctx, 14));

        ScrollView rightScroll = makeScroll();
        LinearLayout rightList = Ui.vertical(ctx);
        rightScroll.addView(rightList, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        rightCard.addView(rightScroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1.6f);
        leftLp.setMargins(Ui.dp(ctx, 4), 0, Ui.dp(ctx, 6), 0);
        root.addView(leftCard, leftLp);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(panelWidthPx, LayoutParams.MATCH_PARENT);
        rightLp.setMargins(Ui.dp(ctx, 6), Ui.dp(ctx, 8), Ui.dp(ctx, 4), Ui.dp(ctx, 8));
        root.addView(rightCard, rightLp);

        editOverlay.addView(root, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(editOverlay, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        final String[] query = {""};
        final Runnable[] rebuildHolder = new Runnable[1];
        Runnable rebuild = () -> {
            leftList.removeAllViews();
            rightList.removeAllViews();
            int rightCols = Math.max(1, Prefs.getAppColumns(ctx));
            List<AppRepository.AppEntry> selected = new ArrayList<>();
            for (String pkg : workingFavorites) {
                AppRepository.AppEntry entry = findApp(pkg);
                if (entry != null) selected.add(entry);
            }
            for (int i = 0; i < selected.size(); i += rightCols) {
                LinearLayout row = Ui.horizontal(ctx);
                row.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = Ui.dp(ctx, 6);
                rightList.addView(row, rlp);
                for (int j = 0; j < rightCols; j++) {
                    if (i + j < selected.size()) {
                        row.addView(makeEditPanelCell(selected.get(i + j), i + j, rebuildHolder[0]),
                                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                    } else {
                        row.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
                    }
                }
                if (rightCols == 2 && i == 0 && selected.size() > 2) addDottedDivider(rightList);
            }
            List<AppRepository.AppEntry> avail = new ArrayList<>();
            for (AppRepository.AppEntry entry : AppRepository.load(ctx)) {
                if (workingFavorites.contains(entry.packageName)) continue;
                if (!query[0].isEmpty() && (entry.label == null || !entry.label.toLowerCase().contains(query[0].toLowerCase()))) continue;
                avail.add(entry);
            }
            for (int i = 0; i < avail.size(); i += gridCols) {
                LinearLayout row = Ui.horizontal(ctx);
                row.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = Ui.dp(ctx, 6);
                leftList.addView(row, rlp);
                for (int j = 0; j < gridCols; j++) {
                    if (i + j < avail.size()) {
                        row.addView(makeEditGridCell(avail.get(i + j), true, rebuildHolder[0]),
                                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                    } else {
                        row.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
                    }
                }
            }
        };
        rebuildHolder[0] = rebuild;

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query[0] = s == null ? "" : s.toString();
                rebuild.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        rebuild.run();
    }
    private AppRepository.AppEntry findApp(String pkg) {
        for (AppRepository.AppEntry e : AppRepository.load(ctx)) {
            if (e.packageName.equals(pkg)) return e;
        }
        return null;
    }

    private View makeEditRow(AppRepository.AppEntry entry, boolean addMode, Runnable rebuild) {
        LinearLayout row = Ui.horizontal(ctx);
        row.setPadding(Ui.dp(ctx, 6), Ui.dp(ctx, 6), Ui.dp(ctx, 6), Ui.dp(ctx, 6));
        row.setBackground(Ui.clickable(0x00000000, 12f, ctx));
        row.setClickable(true);

        if (entry.icon != null) {
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImageDrawable(entry.icon);
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(ctx, 36), Ui.dp(ctx, 36)));
        } else {
            TextView fb = Ui.text(ctx, entry.label == null || entry.label.isEmpty() ? "?" : entry.label.substring(0, 1), 16f, Color.WHITE, true);
            fb.setGravity(Gravity.CENTER);
            fb.setBackground(Ui.rounded(Ui.ACCENT, 10f, ctx));
            row.addView(fb, new LinearLayout.LayoutParams(Ui.dp(ctx, 36), Ui.dp(ctx, 36)));
        }

        TextView label = Ui.text(ctx, entry.label == null ? "" : entry.label, 13f, Ui.TEXT, false);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        llp.leftMargin = Ui.dp(ctx, 8);
        row.addView(label, llp);

        TextView action = Ui.text(ctx, addMode ? "+" : "−", 20f, addMode ? Ui.ACCENT : 0xFFFF6B6B, true);
        action.setGravity(Gravity.CENTER);
        action.setPadding(Ui.dp(ctx, 8), 0, Ui.dp(ctx, 8), 0);
        action.setOnClickListener(v -> {
            if (addMode) workingFavorites.add(entry.packageName);
            else workingFavorites.remove(entry.packageName);
            rebuild.run();
        });
        row.addView(action, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        return row;
    }

    private View makeEditGridCell(AppRepository.AppEntry entry, boolean addMode, Runnable rebuild) {
        LinearLayout cell = Ui.vertical(ctx);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(Ui.dp(ctx, 2), Ui.dp(ctx, 4), Ui.dp(ctx, 2), Ui.dp(ctx, 4));
        cell.setBackground(Ui.clickable(0x00000000, 14f, ctx));
        cell.setClickable(true);

        int iconSize = gridIconSizePx();
        FrameLayout iconBox = new FrameLayout(ctx);
        if (entry.icon != null) {
            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageDrawable(entry.icon);
            iconBox.addView(iv, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            TextView fb = Ui.text(ctx, entry.label == null || entry.label.isEmpty() ? "?" : entry.label.substring(0, 1), 18f, Color.WHITE, true);
            fb.setGravity(Gravity.CENTER);
            fb.setBackground(Ui.rounded(Ui.ACCENT, 12f, ctx));
            iconBox.addView(fb, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        if (!addMode) {
            TextView badge = Ui.text(ctx, "−", 12f, Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.circle(0xFFE53935, ctx));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Ui.dp(ctx, 20), Ui.dp(ctx, 20));
            blp.gravity = Gravity.TOP | Gravity.START;
            badge.setOnClickListener(v -> {
                workingFavorites.remove(entry.packageName);
                rebuild.run();
            });
            iconBox.addView(badge, blp);
        }
        cell.addView(iconBox, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = Ui.text(ctx, entry.label == null ? "" : entry.label, 11f, Ui.TEXT, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(ctx, 4);
        cell.addView(label, llp);

        cell.setOnClickListener(v -> {
            if (addMode) workingFavorites.add(entry.packageName);
            else workingFavorites.remove(entry.packageName);
            rebuild.run();
        });
        return cell;
    }
    private View makeEditPanelCell(AppRepository.AppEntry entry, int index, Runnable rebuild) {
        LinearLayout item = Ui.vertical(ctx);
        item.setGravity(Gravity.CENTER);
        item.setPadding(Ui.dp(ctx, 1), Ui.dp(ctx, 3), Ui.dp(ctx, 1), Ui.dp(ctx, 3));
        item.setBackground(Ui.clickable(0x00000000, 18f, ctx));
        Ui.springy(item);
        item.setClickable(true);
        item.setLongClickable(true);

        int iconSize = gridIconSizePx();
        FrameLayout iconBox = new FrameLayout(ctx);
        if (entry.icon != null) {
            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageDrawable(entry.icon);
            iconBox.addView(iv, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            TextView fb = Ui.text(ctx, entry.label == null || entry.label.isEmpty() ? "?" : entry.label.substring(0, 1), 21f, Color.WHITE, true);
            fb.setGravity(Gravity.CENTER);
            fb.setBackground(Ui.rounded(Ui.ACCENT, 15f, ctx));
            iconBox.addView(fb, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        TextView badge = Ui.text(ctx, "−", 12f, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.circle(0xFFE53935, ctx));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Ui.dp(ctx, 20), Ui.dp(ctx, 20));
        blp.gravity = Gravity.TOP | Gravity.START;
        badge.setOnClickListener(v -> {
            workingFavorites.remove(entry.packageName);
            rebuild.run();
        });
        iconBox.addView(badge, blp);
        item.addView(iconBox, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = Ui.text(ctx, entry.label == null ? "" : entry.label, 11f, Ui.TEXT, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(ctx, 4);
        llp.leftMargin = Ui.dp(ctx, 1);
        llp.rightMargin = Ui.dp(ctx, 1);
        item.addView(label, llp);

        item.setOnClickListener(v -> {
            workingFavorites.remove(entry.packageName);
            rebuild.run();
        });
        item.setOnLongClickListener(v -> {
            editDragFrom = index;
            item.setAlpha(0.35f);
            item.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            ClipData data = ClipData.newRawUri("namuedge-edit", android.net.Uri.parse("content://com.taneutn.edgepanel.item/edit"));
            item.startDragAndDrop(data, new View.DragShadowBuilder(item), null, 0);
            return true;
        });
        item.setOnDragListener((v, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return editDragFrom >= 0;
                case DragEvent.ACTION_DRAG_ENTERED:
                    if (editDragFrom >= 0 && index != editDragFrom) {
                        editDragHover = item;
                        item.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).start();
                    }
                    return true;
                case DragEvent.ACTION_DRAG_EXITED:
                    item.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                    return true;
                case DragEvent.ACTION_DROP:
                    int from = editDragFrom;
                    resetEditDrag();
                    if (from >= 0 && from != index) reorderWorkingFavorites(from, index, rebuild);
                    return true;
                case DragEvent.ACTION_DRAG_ENDED:
                    resetEditDrag();
                    return true;
            }
            return true;
        });
        return item;
    }

    private void resetEditDrag() {
        editDragFrom = -1;
        if (editDragHover != null) {
            editDragHover.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            editDragHover = null;
        }
    }

    private void reorderWorkingFavorites(int from, int to, Runnable rebuild) {
        List<String> list = new ArrayList<>(workingFavorites);
        if (from < 0 || to < 0 || from >= list.size() || to >= list.size()) return;
        String moved = list.remove(from);
        list.add(to, moved);
        workingFavorites.clear();
        workingFavorites.addAll(list);
        rebuild.run();
    }
    private int lerpColor(int c1, int c2, float t) {
        int a1 = (c1 >> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = (int) (a1 + (a2 - a1) * t);
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void hideEditOverlay() {
        if (editOverlay != null && editOverlay.getParent() != null) {
            ((ViewGroup) editOverlay.getParent()).removeView(editOverlay);
        }
        editOverlay = null;
    }

    private void exitEditMode(boolean save) {
        if (save) Prefs.setFavorites(ctx, workingFavorites);
        editMode = false;
        hideEditOverlay();
        setNavigationGestureBlocked(true);
        buildCurrentPage();
    }

    private void buildEditPage() {
        LinearLayout root = Ui.vertical(ctx);

        LinearLayout header = Ui.horizontal(ctx);
        header.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 2), Ui.dp(ctx, 10), Ui.dp(ctx, 6));
        TextView title = Ui.text(ctx, "앱 편집", 18f, Ui.TEXT, true);
        header.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView done = Ui.text(ctx, "완료", 15f, Ui.ACCENT, true);
        done.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 6), Ui.dp(ctx, 4), Ui.dp(ctx, 6));
        done.setBackground(Ui.clickable(0x00000000, 16f, ctx));
        done.setOnClickListener(v -> {
            editMode = false;
            Prefs.setFavorites(ctx, workingFavorites);
            buildCurrentPage();
        });
        header.addView(done);

        TextView hint = Ui.text(ctx, "표시할 앱을 선택하세요", 12f, Ui.TEXT_SUB, false);
        hint.setPadding(Ui.dp(ctx, 14), 0, Ui.dp(ctx, 14), Ui.dp(ctx, 6));
        root.addView(header, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        root.addView(hint, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        ScrollView sv = makeScroll();
        LinearLayout list = Ui.vertical(ctx);
        list.setPadding(Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6), Ui.dp(ctx, 12));
        sv.addView(list, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        ColorStateList cbTint = new ColorStateList(
                new int[][]{ {android.R.attr.state_checked}, {-android.R.attr.state_checked} },
                new int[]{ Ui.ACCENT, Ui.TEXT_SUB });

        for (AppRepository.AppEntry e : AppRepository.load(ctx)) {
            LinearLayout row = Ui.horizontal(ctx);
            row.setPadding(Ui.dp(ctx, 8), Ui.dp(ctx, 6), Ui.dp(ctx, 8), Ui.dp(ctx, 6));
            row.setBackground(Ui.clickable(0x00000000, 14f, ctx));
            row.setClickable(true);

            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (e.icon != null) icon.setImageDrawable(e.icon);
            int s = Ui.dp(ctx, Prefs.getIconSizeDp(ctx) * 0.8f);
            row.addView(icon, new LinearLayout.LayoutParams(s, s));

            TextView label = Ui.text(ctx, e.label, 14f, Ui.TEXT, false);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            llp.leftMargin = Ui.dp(ctx, 10);
            row.addView(label, llp);

            CheckBox check = new CheckBox(ctx);
            check.setClickable(false);
            check.setFocusable(false);
            check.setButtonTintList(cbTint);
            check.setChecked(workingFavorites.contains(e.packageName));
            row.addView(check);

            row.setOnClickListener(v -> {
                if (workingFavorites.contains(e.packageName)) workingFavorites.remove(e.packageName);
                else workingFavorites.add(e.packageName);
                check.setChecked(workingFavorites.contains(e.packageName));
                Prefs.setFavorites(ctx, workingFavorites);
            });
            list.addView(row, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        root.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        contentHost.addView(root, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    // ---------------------------------------------------------------------
    // Music page
    // ---------------------------------------------------------------------

    private void buildMusicPage() {
        ScrollView sv = makeScroll();
        LinearLayout col = Ui.vertical(ctx);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 6), Ui.dp(ctx, 12), Ui.dp(ctx, 10));
        sv.addView(col, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        contentHost.addView(sv, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        boolean hasPerm = musicHelper.hasPermission();
        musicPagePermission = hasPerm;
        if (!hasPerm) {
            musicPageHasController = false;
            TextView icon = Ui.text(ctx, "🎵", 52f, Ui.TEXT, false);
            icon.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            ilp.topMargin = Ui.dp(ctx, 26);
            col.addView(icon, ilp);

            TextView title = Ui.text(ctx, "Music 패널", 21f, Ui.TEXT, true);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Ui.dp(ctx, 14);
            col.addView(title, tlp);

            TextView desc = Ui.text(ctx, "지금 재생 중인 음악을 표시하려면\n알림 접근 권한이 필요합니다.", 13.5f, Ui.TEXT_SUB, false);
            desc.setGravity(Gravity.CENTER);
            desc.setLineSpacing(Ui.dp(ctx, 4), 1f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            dlp.topMargin = Ui.dp(ctx, 12);
            col.addView(desc, dlp);

            TextView btn = Ui.pillButton(ctx, "알림 접근 권한 설정", Ui.ACCENT, Color.WHITE);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            blp.topMargin = Ui.dp(ctx, 22);
            btn.setOnClickListener(v -> cb.openIntent(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            col.addView(btn, blp);

            TextView after = Ui.text(ctx, "권한을 허용한 뒤 패널을 다시 열어 주세요.", 11.5f, Ui.TEXT_SUB, false);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            alp.topMargin = Ui.dp(ctx, 14);
            col.addView(after, alp);

            startMusicTick();
            return;
        }

        musicHelper.ensureStarted();
        MediaController mc = musicHelper.getController();
        musicPageHasController = mc != null;
        if (mc == null) {
            FrameLayout art = new FrameLayout(ctx);
            art.setBackground(Ui.rounded(0xFF2C373A, 22f, ctx));
            TextView note = Ui.text(ctx, "♪", 76f, 0x88FFFFFF, false);
            note.setGravity(Gravity.CENTER);
            art.addView(note, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            col.addView(art, new LinearLayout.LayoutParams(Ui.dp(ctx, 180), Ui.dp(ctx, 180)));

            TextView title = Ui.text(ctx, "재생 중인 음악이 없습니다", 19f, Ui.TEXT, true);
            title.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Ui.dp(ctx, 14);
            col.addView(title, tlp);

            TextView sub = Ui.text(ctx, "삼성 뮤직 등 음악 앱에서 재생을 시작해 보세요.", 13.5f, Ui.TEXT_SUB, false);
            sub.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            slp.topMargin = Ui.dp(ctx, 10);
            col.addView(sub, slp);

            startMusicTick();
            return;
        }

        currentController = mc;
        MediaMetadata md = null;
        PlaybackState ps = null;
        try { md = mc.getMetadata(); } catch (Exception ignored) {}
        try { ps = mc.getPlaybackState(); } catch (Exception ignored) {}

        String titleStr = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artistStr = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (artistStr == null && md != null) artistStr = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        Bitmap artBmp = null;
        if (md != null) {
            try { artBmp = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART); } catch (Exception ignored) {}
            if (artBmp == null) {
                try { artBmp = md.getBitmap(MediaMetadata.METADATA_KEY_ART); } catch (Exception ignored) {}
            }
        }
        lastMusicKey = (titleStr == null ? "" : titleStr) + "|" + (artistStr == null ? "" : artistStr);

        FrameLayout art = new FrameLayout(ctx);
        art.setBackground(Ui.rounded(0xFF2C373A, 22f, ctx));
        art.setClipToOutline(true);
        int artSize = Ui.dp(ctx, 184);
        if (artBmp != null) {
            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(artBmp);
            art.addView(iv, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            TextView note = Ui.text(ctx, "♪", 78f, 0x88FFFFFF, false);
            note.setGravity(Gravity.CENTER);
            art.addView(note, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        col.addView(art, new LinearLayout.LayoutParams(artSize, artSize));

        TextView titleView = Ui.text(ctx, titleStr == null || titleStr.isEmpty() ? "재생 중인 음악" : titleStr, 20f, Ui.TEXT, true);
        titleView.setGravity(Gravity.CENTER);
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(ctx, 14);
        col.addView(titleView, tlp);

        TextView artistView = Ui.text(ctx, artistStr == null ? "" : artistStr, 14f, Ui.TEXT_SUB, false);
        artistView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(ctx, 8);
        col.addView(artistView, alp);

        LinearLayout controls = Ui.horizontal(ctx);
        controls.setGravity(Gravity.CENTER);
        TransportButton prev = new TransportButton(ctx);
        prev.setMode(TransportButton.MODE_PREV);
        TransportButton play = new TransportButton(ctx);
        play.setMode(ps != null && ps.getState() == PlaybackState.STATE_PLAYING ? TransportButton.MODE_PAUSE : TransportButton.MODE_PLAY);
        TransportButton next = new TransportButton(ctx);
        next.setMode(TransportButton.MODE_NEXT);
        musicPlayPause = play;
        prev.setOnClickListener(v -> transportPrev());
        play.setOnClickListener(v -> transportPlayPause());
        next.setOnClickListener(v -> transportNext());
        int side = Ui.dp(ctx, 54), mid = Ui.dp(ctx, 66);
        controls.addView(prev, new LinearLayout.LayoutParams(side, side));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(mid, mid);
        mlp.setMargins(Ui.dp(ctx, 18), 0, Ui.dp(ctx, 18), 0);
        controls.addView(play, mlp);
        controls.addView(next, new LinearLayout.LayoutParams(side, side));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(ctx, 14);
        col.addView(controls, clp);

        ProgressBar progress = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.TRACK_OFF));
        progress.setPadding(0, 0, 0, 0);
        progress.setMinimumHeight(Ui.dp(ctx, 4));
        musicProgress = progress;
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(ctx, 6));
        plp.topMargin = Ui.dp(ctx, 16);
        col.addView(progress, plp);

        LinearLayout times = Ui.horizontal(ctx);
        musicTimeCur = Ui.text(ctx, "0:00", 11.5f, Ui.TEXT_SUB, false);
        musicTimeDur = Ui.text(ctx, "0:00", 11.5f, Ui.TEXT_SUB, false);
        times.addView(musicTimeCur, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        times.addView(musicTimeDur);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tl.topMargin = Ui.dp(ctx, 8);
        col.addView(times, tl);

        String pkg = null;
        try { pkg = mc.getPackageName(); } catch (Exception ignored) {}
        String source = AppRepository.appLabel(ctx, pkg);
        TextView pill = Ui.text(ctx, source, 13f, Ui.TEXT, true);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(Ui.rounded(Ui.CARD_2, 22f, ctx));
        pill.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 11), Ui.dp(ctx, 20), Ui.dp(ctx, 11));
        LinearLayout.LayoutParams splp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        splp.topMargin = Ui.dp(ctx, 16);
        col.addView(pill, splp);

        updateMusicProgress();
        startMusicTick();
    }

    private void transportPrev() {
        MediaController mc = musicHelper.getController();
        if (mc == null) return;
        try { mc.getTransportControls().skipToPrevious(); } catch (Exception ignored) {}
    }

    private void transportNext() {
        MediaController mc = musicHelper.getController();
        if (mc == null) return;
        try { mc.getTransportControls().skipToNext(); } catch (Exception ignored) {}
    }

    private void transportPlayPause() {
        MediaController mc = musicHelper.getController();
        if (mc == null) return;
        try {
            PlaybackState ps = mc.getPlaybackState();
            boolean playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
            if (playing) mc.getTransportControls().pause();
            else mc.getTransportControls().play();
        } catch (Exception ignored) {}
    }

    private void updateMusicProgress() {
        MediaController mc = musicHelper.getController();
        if (mc == null) return;
        currentController = mc;
        MediaMetadata md;
        PlaybackState ps;
        try { md = mc.getMetadata(); } catch (Exception e) { return; }
        try { ps = mc.getPlaybackState(); } catch (Exception e) { ps = null; }
        String title = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (artist == null && md != null) artist = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        String key = (title == null ? "" : title) + "|" + (artist == null ? "" : artist);
        if (!key.equals(lastMusicKey)) {
            buildCurrentPage();
            return;
        }
        if (musicPlayPause != null) {
            boolean playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
            musicPlayPause.setMode(playing ? TransportButton.MODE_PAUSE : TransportButton.MODE_PLAY);
        }
        long dur = md == null ? 0 : md.getLong(MediaMetadata.METADATA_KEY_DURATION);
        long pos = 0;
        if (ps != null) {
            pos = ps.getPosition();
            if (ps.getState() == PlaybackState.STATE_PLAYING && ps.getPlaybackSpeed() > 0f) {
                long delta = SystemClock.elapsedRealtime() - ps.getLastPositionUpdateTime();
                if (delta > 0) pos += (long) (delta * ps.getPlaybackSpeed());
            }
        }
        if (dur <= 0) {
            if (msc(musicProgress)) musicProgress.setProgress(0);
            if (musicTimeCur != null) musicTimeCur.setText("0:00");
            if (musicTimeDur != null) musicTimeDur.setText("0:00");
            return;
        }
        pos = Math.max(0, Math.min(dur, pos));
        if (musicProgress != null) musicProgress.setProgress((int) (pos * 1000L / dur));
        if (musicTimeCur != null) musicTimeCur.setText(formatTime(pos));
        if (musicTimeDur != null) musicTimeDur.setText(formatTime(dur));
    }

    private boolean msc(ProgressBar p) { return p != null; }

    private static String formatTime(long ms) {
        long total = Math.max(0, ms / 1000L);
        long m = total / 60, s = total % 60;
        return String.format(Locale.US, "%d:%02d", m, s);
    }

    private void startMusicTick() {
        cancelMusicTick();
        musicTickRunnable = new Runnable() {
            @Override public void run() {
                if (!"music".equals(currentPageId) || editMode) return;
                boolean perm = musicHelper.hasPermission();
                if (perm != musicPagePermission) {
                    buildCurrentPage();
                    return;
                }
                if (perm) {
                    musicHelper.ensureStarted();
                    MediaController mc = musicHelper.getController();
                    if ((mc != null) != musicPageHasController) {
                        buildCurrentPage();
                        return;
                    }
                    if (mc != null) updateMusicProgress();
                }
                handler.postDelayed(this, 700);
            }
        };
        handler.postDelayed(musicTickRunnable, 700);
    }

    private void cancelMusicTick() {
        if (musicTickRunnable != null) {
            handler.removeCallbacks(musicTickRunnable);
            musicTickRunnable = null;
        }
    }

    // ---------------------------------------------------------------------
    // Tools page
    // ---------------------------------------------------------------------

    private List<ToolItem> buildToolItems() {
        List<ToolItem> items = new ArrayList<>();
        items.add(new ToolItem("설정", R.drawable.ic_tool_settings, 0xFF4C9BFF, new Intent(Settings.ACTION_SETTINGS)));
        items.add(new ToolItem("Wi-Fi", R.drawable.ic_tool_wifi, 0xFF3AA6A0, new Intent(Settings.ACTION_WIFI_SETTINGS)));
        items.add(new ToolItem("블루투스", R.drawable.ic_tool_bluetooth, 0xFF0B72F0, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        items.add(new ToolItem("소리", R.drawable.ic_tool_sound, 0xFF8B7CF6, new Intent(Settings.ACTION_SOUND_SETTINGS)));
        items.add(new ToolItem("디스플레이", R.drawable.ic_tool_display, 0xFFD9902F, new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        items.add(new ToolItem("배터리", R.drawable.ic_tool_battery, 0xFF5FA88F, new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
        items.add(new ToolItem("앱", R.drawable.ic_tool_apps, 0xFFC8453F, new Intent(Settings.ACTION_APPLICATION_SETTINGS)));
        items.add(new ToolItem("홈", R.drawable.ic_tool_home, 0xFF5FA88F, new Intent(Settings.ACTION_HOME_SETTINGS)));
        return items;
    }

    private void buildToolsPage() {
        ScrollView sv = makeScroll();
        LinearLayout col = Ui.vertical(ctx);
        col.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 4), Ui.dp(ctx, 10), Ui.dp(ctx, 8));
        sv.addView(col, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        TextView heading = Ui.text(ctx, "도구", 16f, Ui.TEXT, true);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hlp.leftMargin = Ui.dp(ctx, 2);
        hlp.bottomMargin = Ui.dp(ctx, 8);
        col.addView(heading, hlp);

        List<ToolItem> items = buildToolItems();
        int cols = gridColumns();
        int toolRows = Math.max(1, Math.min(Prefs.getAppRows(ctx), (items.size() + cols - 1) / cols));
        setContentHeightPx(toolRows * gridRowHeightPx() + Ui.dp(ctx, 44));
        if (cols == 1) {
            int rowH = gridRowHeightPx();
            for (ToolItem item : items) {
                View row = makeToolListRow(item);
                row.setTag(TAG_GRID_ROW);
                col.addView(row, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, rowH));
            }
            fitRowsToViewport(sv, col, heading, 0);
        } else {
            for (int i = 0; i < items.size(); i += cols) {
                LinearLayout row = Ui.horizontal(ctx);
                row.setGravity(Gravity.TOP);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = Ui.dp(ctx, 8);
                col.addView(row, rlp);
                for (int j = 0; j < cols; j++) {
                    if (i + j < items.size()) {
                        row.addView(makeToolItem(items.get(i + j)), new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                    } else {
                        row.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
                    }
                }
            }
        }
        contentHost.addView(sv, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private View makeToolListRow(ToolItem item) {
        int listIcon = Ui.dp(ctx, Prefs.getIconSizeDp(ctx) * 0.85f);
        LinearLayout row = Ui.horizontal(ctx);
        row.setGravity(Gravity.CENTER);
        row.setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 2), Ui.dp(ctx, 4), Ui.dp(ctx, 2));
        row.setBackground(Ui.clickable(0x00000000, 16f, ctx));
        Ui.springy(row);
        row.setClickable(true);

        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(item.color, ctx));
        ImageView icon = new ImageView(ctx);
        icon.setImageResource(item.iconRes);
        icon.setColorFilter(Color.WHITE);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int pad = Ui.dp(ctx, 6);
        icon.setPadding(pad, pad, pad, pad);
        iconBox.addView(icon, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        row.addView(iconBox, new LinearLayout.LayoutParams(listIcon, listIcon));

        row.setOnClickListener(v -> {
            Intent i = new Intent(item.intent);
            cb.openIntent(i);
        });
        return row;
    }

    private View makeToolItem(ToolItem item) {
        LinearLayout cell = Ui.vertical(ctx);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(Ui.dp(ctx, 2), Ui.dp(ctx, 3), Ui.dp(ctx, 2), Ui.dp(ctx, 3));
        cell.setBackground(Ui.clickable(0x00000000, 18f, ctx));
        cell.setClickable(true);

        int size = gridIconSizePx();
        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(item.color, ctx));
        ImageView icon = new ImageView(ctx);
        icon.setImageResource(item.iconRes);
        icon.setColorFilter(Color.WHITE);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int pad = Ui.dp(ctx, size / 5);
        icon.setPadding(pad, pad, pad, pad);
        iconBox.addView(icon, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        cell.addView(iconBox, new LinearLayout.LayoutParams(size, size));

        TextView label = Ui.text(ctx, item.label, 11f, Ui.TEXT, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(ctx, 4);
        cell.addView(label, llp);

        cell.setOnClickListener(v -> {
            Intent i = new Intent(item.intent);
            cb.openIntent(i);
        });
        return cell;
    }

    // ---------------------------------------------------------------------
    // Animation and touch
    // ---------------------------------------------------------------------

    private float slideDistance() {
        return panelWidthPx + Ui.dp(ctx, 28);
    }

    private void cancelPanelAnimator() {
        if (panelAnimator != null) {
            panelAnimator.cancel();
            panelAnimator = null;
        }
    }

    public void setOpenProgress(float progress, boolean right) {
        float p = Math.max(0f, Math.min(1f, progress));
        panelProgress = p;
        float dist = slideDistance();
        card.setTranslationX((right ? 1f : -1f) * (1f - p) * dist);
        card.setAlpha(0.30f + 0.70f * p);
        float scale = 0.94f + 0.06f * p;
        card.setScaleX(scale);
        card.setScaleY(scale);
        if (settingsButton != null) {
            settingsButton.setAlpha(p);
            float gs = 0.72f + 0.28f * p;
            settingsButton.setScaleX(gs);
            settingsButton.setScaleY(gs);
            settingsButton.setVisibility(p > 0.01f ? View.VISIBLE : View.INVISIBLE);
        }
        int scrimAlpha = Math.round(0x48 * p);
        setBackgroundColor(Color.argb(scrimAlpha, 0, 0, 0));
    }

    // One UI-style emphasized decelerate open animation
    public void animateOpen(boolean right, float fromProgress) {
        cancelPanelAnimator();
        float from = Math.max(0f, Math.min(1f, fromProgress));
        panelAnimator = ValueAnimator.ofFloat(from, 1f);
        panelAnimator.setDuration(Math.max(190L, Math.round(360L * (1f - from) + 130L)));
        panelAnimator.setInterpolator(new PathInterpolator(0.16f, 1f, 0.3f, 1f));
        panelAnimator.addUpdateListener(a -> setOpenProgress((float) a.getAnimatedValue(), right));
        panelAnimator.start();
    }

    public void animateOut(boolean right, Runnable end) {
        cancelPanelAnimator();
        float from = Math.max(0.02f, panelProgress);
        panelAnimator = ValueAnimator.ofFloat(from, 0f);
        panelAnimator.setDuration(Math.max(150L, Math.round(240L * Math.max(0.5f, from))));
        panelAnimator.setInterpolator(new PathInterpolator(0.4f, 0f, 1f, 1f));
        panelAnimator.addUpdateListener(a -> setOpenProgress((float) a.getAnimatedValue(), right));
        panelAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean ended = false;
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (!ended) {
                    ended = true;
                    if (end != null) end.run();
                }
            }
        });
        panelAnimator.start();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            interceptingSwipe = false;
            Rect r = new Rect();
            card.getGlobalVisibleRect(r);
            downInsideCard = r.contains((int) ev.getRawX(), (int) ev.getRawY());
            return false;
        }
        if (!downInsideCard || editMode || pages.size() <= 1) return false;
        if (action == MotionEvent.ACTION_MOVE) {
            float dx = ev.getX() - downX;
            float dy = ev.getY() - downY;
            if (!interceptingSwipe && Math.abs(dx) > Ui.dp(ctx, 22) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                interceptingSwipe = true;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDownOutside = !downInsideCard;
                return true;
            case MotionEvent.ACTION_MOVE:
                return true;
            case MotionEvent.ACTION_UP:
                if (touchDownOutside) {
                    touchDownOutside = false;
                    cb.onCloseRequested();
                } else if (interceptingSwipe) {
                    float dx = ev.getX() - downX;
                    interceptingSwipe = false;
                    if (dx < -Ui.dp(ctx, 46)) showPage(pageIndex + 1, +1);
                    else if (dx > Ui.dp(ctx, 46)) showPage(pageIndex - 1, -1);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                interceptingSwipe = false;
                touchDownOutside = false;
                return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelMusicTick();
        cancelPanelAnimator();
        musicHelper.stop();
        contentHost.animate().cancel();
        card.animate().cancel();
    }
}
