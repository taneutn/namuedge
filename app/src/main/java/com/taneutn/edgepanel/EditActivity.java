package com.taneutn.edgepanel;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** One UI 9 style Edge panel edit screen: app drawer on the left, live panel preview on the right. */
public class EditActivity extends Activity {

    private final Set<String> workingFavorites = new LinkedHashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PathInterpolator ease = new PathInterpolator(0.3f, 0.35f, 0.1f, 1f);

    private FrameLayout root;
    private FrameLayout rightPanel;
    private LinearLayout leftList;
    private LinearLayout rightList;
    private final List<View> rightCells = new ArrayList<>();
    private LinearLayout searchHost;
    private View searchBar;
    private FrameLayout searchContainer;
    private EditText searchInput;
    private GradientDrawable searchBg;
    private ImageView searchButton;

    private int gridCols = 5;
    private int rightCols = 2;
    private int rightDragIndex = -1;
    private int rightDragTarget = -1;
    private View rightDragHover;
    private View rightDragSlot;
    private ImageView rightFloating;
    private boolean searchOpen;
    private final float[] downRaw = new float[2];
    private int touchSlopPx = 24;
    private boolean dirty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF000000);
        getWindow().setNavigationBarColor(0xFF000000);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        workingFavorites.clear();
        if (Prefs.isFavoritesSet(this)) {
            workingFavorites.addAll(Prefs.getFavoritesRaw(this));
        } else {
            for (AppRepository.AppEntry e : AppRepository.defaultFavorites(this)) {
                workingFavorites.add(e.packageName);
            }
        }
        touchSlopPx = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        setContentView(buildRoot());
        playEnterAnimation();
    }

    private void playEnterAnimation() {
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(200).setInterpolator(ease).start();
        if (rightPanel != null) {
            rightPanel.setTranslationX(Ui.dp(this, 40));
            rightPanel.setAlpha(0f);
            rightPanel.animate().translationX(0f).alpha(1f).setDuration(260)
                    .setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.1f, 1f)).start();
        }
    }

    private View buildRoot() {
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                root.setTag(new int[]{bars.left, bars.top, bars.right, bars.bottom});
                if (root.getChildCount() > 0) applyInsets(root.getChildAt(0));
            }
            return insets;
        });

        LinearLayout rowRoot = new LinearLayout(this);
        rowRoot.setOrientation(LinearLayout.HORIZONTAL);
        rowRoot.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        rowRoot.setGravity(Gravity.TOP);

        // ---------------- Left: app drawer ----------------
        LinearLayout left = Ui.vertical(this);
        left.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), 0);

        LinearLayout header = Ui.horizontal(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, "앱", 26f, Ui.TEXT, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        searchButton = new ImageView(this);
        searchButton.setContentDescription("검색");
        searchButton.setImageDrawable(new SearchGlyphDrawable(0xFFFFFFFF));
        searchButton.setScaleType(ImageView.ScaleType.CENTER);
        searchButton.setBackground(Ui.clickableCircle(0x00000000, this));
        Ui.springy(searchButton);
        searchButton.setOnClickListener(v -> toggleSearch());
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        header.addView(searchButton, sblp);

        TextView done = Ui.pillButton(this, "완료", Ui.ACCENT, Color.WHITE);
        Ui.springy(done);
        done.setOnClickListener(v -> finishWithSave());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = Ui.dp(this, 8);
        header.addView(done, dlp);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = Ui.dp(this, 8);
        left.addView(header, hlp);

        // Expanding One UI search bar (hidden until search icon is tapped)
        searchHost = Ui.vertical(this);
        searchHost.setVisibility(View.GONE);
        searchContainer = new FrameLayout(this);
        searchBg = Ui.rounded(0x8C1C1E24, 25f, this);
        searchBg.setStroke(Ui.dp(this, 1), 0x33FFFFFF);
        searchContainer.setBackground(searchBg);
        searchContainer.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        searchInput = new EditText(this);
        searchInput.setHint("앱 검색");
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setTextColor(0xFFFFFFFF);
        searchInput.setHintTextColor(0xFFB8B9C3);
        searchInput.setPadding(0, 0, 0, 0);
        searchContainer.addView(searchInput, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        sclp.bottomMargin = Ui.dp(this, 10);
        searchHost.addView(searchContainer, sclp);
        left.addView(searchHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                rebuild(s == null ? "" : s.toString().toLowerCase());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setVerticalScrollBarEnabled(false);
        leftScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        leftScroll.setClipToPadding(false);
        leftList = Ui.vertical(this);
        leftScroll.addView(leftList, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lslp.bottomMargin = Ui.dp(this, 14);
        left.addView(leftScroll, lslp);

        // ---------------- Right: live panel preview ----------------
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenWdp = (int) (screenW / getResources().getDisplayMetrics().density);
        int panelWidthDp = Math.max(168, Math.min(250, screenWdp * 33 / 100));
        int panelWidthPx = Ui.dp(this, panelWidthDp);
        int leftWidthDp = screenWdp - 28 - 8 - panelWidthDp - 12;
        int iconDp = (int) Prefs.getIconSizeDp(this);
        gridCols = Math.max(2, Math.min(5, (leftWidthDp - 8) / (iconDp + 18)));

        rightPanel = new FrameLayout(this);
        GradientDrawable rightBg = Ui.rounded(0xE62B2D2F, 28f, this);
        rightBg.setStroke(Ui.dp(this, 1), 0x26FFFFFF);
        rightPanel.setBackground(rightBg);
        rightPanel.setClipToOutline(true);
        rightPanel.setElevation(Ui.dp(this, 10));

        rightList = Ui.vertical(this);
        rightList.setPadding(Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 10));
        ScrollView rightScroll = new ScrollView(this);
        rightScroll.setVerticalScrollBarEnabled(false);
        rightScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rightScroll.addView(rightList, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rightPanel.addView(rightScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        leftLp.setMargins(0, 0, Ui.dp(this, 6), 0);
        rowRoot.addView(left, leftLp);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(panelWidthPx, ViewGroup.LayoutParams.MATCH_PARENT);
        rightLp.setMargins(Ui.dp(this, 6), Ui.dp(this, 14), 0, Ui.dp(this, 14));
        rowRoot.addView(rightPanel, rightLp);

        root.addView(rowRoot, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rebuild("");
        return root;
    }

    private void applyInsets(View v) {
        Object tag = root.getTag();
        if (!(tag instanceof int[])) return;
        int[] b = (int[]) tag;
        if (v instanceof LinearLayout) {
            ((LinearLayout) v).setPadding(Ui.dp(this, 14) + b[0], Ui.dp(this, 14) + b[1], Ui.dp(this, 14) + b[2], Ui.dp(this, 14) + b[3]);
        }
    }

    private void toggleSearch() {
        searchOpen = !searchOpen;
        if (searchOpen) {
            searchHost.setVisibility(View.VISIBLE);
            searchHost.setAlpha(0f);
            searchHost.animate().alpha(1f).setDuration(160).setInterpolator(ease).start();
            searchButton.animate().scaleX(0.85f).scaleY(0.85f).setDuration(120).start();
            searchInput.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        } else {
            searchInput.setText("");
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
            searchHost.animate().alpha(0f).setDuration(140).setInterpolator(ease)
                    .withEndAction(() -> searchHost.setVisibility(View.GONE)).start();
            searchButton.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
        }
    }

    private void rebuild(String query) {
        leftList.removeAllViews();
        rightList.removeAllViews();
        rightCells.clear();

        // ----- Right: selected apps in the current panel design -----
        rightCols = Math.max(1, Prefs.getAppColumns(this));
        List<AppRepository.AppEntry> selected = new ArrayList<>();
        for (String pkg : workingFavorites) {
            AppRepository.AppEntry e = findApp(pkg);
            if (e != null) selected.add(e);
        }
        int rIcon = Ui.dp(this, Prefs.getIconSizeDp(this) * 0.82f);
        for (int i = 0; i < selected.size(); i += rightCols) {
            LinearLayout row = Ui.horizontal(this);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(this, 4);
            rightList.addView(row, rlp);
            for (int j = 0; j < rightCols; j++) {
                if (i + j < selected.size()) {
                    View cell = makeRightCell(selected.get(i + j), i + j, rIcon);
                    row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    rightCells.add(cell);
                } else {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
            if (rightCols == 2 && i == 0 && selected.size() > 2) addDivider(rightList);
        }

        // ----- Left: available apps drawer -----
        List<AppRepository.AppEntry> avail = new ArrayList<>();
        for (AppRepository.AppEntry e : AppRepository.load(this)) {
            if (workingFavorites.contains(e.packageName)) continue;
            if (!query.isEmpty() && (e.label == null || !e.label.toLowerCase().contains(query))) continue;
            avail.add(e);
        }
        TextView allHeader = Ui.text(this, query.isEmpty() ? "모든 앱" : "검색 결과", 18f, Ui.TEXT, true);
        LinearLayout.LayoutParams ahlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ahlp.leftMargin = Ui.dp(this, 4);
        ahlp.topMargin = Ui.dp(this, 4);
        ahlp.bottomMargin = Ui.dp(this, 10);
        leftList.addView(allHeader, ahlp);

        int cellH = Ui.dp(this, Math.max(72, Math.min(96, Prefs.getIconSizeDp(this) + 56)));
        for (int i = 0; i < avail.size(); i += gridCols) {
            LinearLayout row = Ui.horizontal(this);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cellH);
            leftList.addView(row, rlp);
            for (int j = 0; j < gridCols; j++) {
                if (i + j < avail.size()) {
                    row.addView(makeLeftCell(avail.get(i + j)), new LinearLayout.LayoutParams(0, cellH, 1f));
                } else {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, cellH, 1f));
                }
            }
        }
    }

    private AppRepository.AppEntry findApp(String pkg) {
        for (AppRepository.AppEntry e : AppRepository.load(this)) {
            if (e.packageName.equals(pkg)) return e;
        }
        return null;
    }

    private void addDivider(LinearLayout parent) {
        DottedLineView line = new DottedLineView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 10));
        lp.leftMargin = Ui.dp(this, 2);
        lp.rightMargin = Ui.dp(this, 2);
        lp.bottomMargin = Ui.dp(this, 6);
        parent.addView(line, lp);
    }

    // ---------------------------------------------------------------------
    // Left drawer cell
    // ---------------------------------------------------------------------

    private View makeLeftCell(AppRepository.AppEntry entry) {
        LinearLayout cell = Ui.vertical(this);
        cell.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        cell.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 2));
        cell.setBackground(Ui.clickable(0x00000000, 16f, this));
        cell.setContentDescription(entry.label);
        Ui.springy(cell);

        int iconSize = Ui.dp(this, Prefs.getIconSizeDp(this));
        FrameLayout iconBox = new FrameLayout(this);
        addIcon(iconBox, entry);
        cell.addView(iconBox, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = Ui.text(this, entry.label == null ? "" : entry.label, 12f, 0xFFFFFFFF, false);
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setLineSpacing(Ui.dp(this, 1), 1f);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(this, 6);
        cell.addView(label, llp);

        cell.setOnClickListener(v -> {
            workingFavorites.add(entry.packageName);
            dirty = true;
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            rebuild(searchInput.getText().toString().toLowerCase());
            if (rightList.getChildCount() > 0) {
                int idx = Math.max(0, rightCells.size() - 1);
                if (idx < rightCells.size()) {
                    View added = rightCells.get(idx);
                    added.setScaleX(0.4f);
                    added.setScaleY(0.4f);
                    added.setAlpha(0f);
                    added.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240)
                            .setInterpolator(new PathInterpolator(0.3f, 1.4f, 0.5f, 1f)).start();
                }
            }
        });
        return cell;
    }

    // ---------------------------------------------------------------------
    // Right panel cell (drag reorder with floating icon)
    // ---------------------------------------------------------------------

    private View makeRightCell(AppRepository.AppEntry entry, int index, int iconSize) {
        LinearLayout item = Ui.vertical(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(Ui.dp(this, 1), Ui.dp(this, 3), Ui.dp(this, 1), Ui.dp(this, 3));
        item.setBackground(Ui.clickable(0x00000000, 18f, this));
        item.setClickable(true);
        item.setLongClickable(true);
        item.setTag(index);

        FrameLayout iconBox = new FrameLayout(this);
        addIcon(iconBox, entry);
        TextView badge = Ui.text(this, "−", 13f, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.circle(0xFFE53935, this));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Ui.dp(this, 19), Ui.dp(this, 19));
        blp.gravity = Gravity.TOP | Gravity.START;
        badge.setOnClickListener(v -> removeApp(entry, item));
        iconBox.addView(badge, blp);
        item.addView(iconBox, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = Ui.text(this, entry.label == null ? "" : entry.label, 11.5f, 0xFFFFFFFF, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(this, 4);
        item.addView(label, llp);

        final boolean[] dragging = {false};
        final Runnable[] lp = new Runnable[1];
        item.setOnTouchListener((view, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging[0] = false;
                    rightDragIndex = index;
                    rightDragTarget = index;
                    handler.removeCallbacksAndMessages(null);
                    final float[] down = {ev.getRawX(), ev.getRawY()};
                    downRaw[0] = down[0]; downRaw[1] = down[1];
                    lp[0] = () -> startRightDrag(view, entry, down[0], down[1], dragging);
                    handler.postDelayed(lp[0], 420);
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (dragging[0]) {
                        float rx = ev.getRawX(), ry = ev.getRawY();
                        moveRightFloating(rx, ry);
                        updateRightDropTarget(rx, ry, view, index);
                        return true;
                    }
                    float mdx = ev.getRawX() - downRaw[0], mdy = ev.getRawY() - downRaw[1];
                    if (mdx * mdx + mdy * mdy > touchSlopPx * touchSlopPx) {
                        handler.removeCallbacksAndMessages(null);
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacksAndMessages(null);
                    if (dragging[0]) {
                        dragging[0] = false;
                        finishRightDrag(view, index, ev.getActionMasked() == MotionEvent.ACTION_UP);
                        return true;
                    }
                    return false;
            }
            return false;
        });
        return item;
    }

    private void removeApp(AppRepository.AppEntry entry, View cell) {
        cell.animate().scaleX(0.3f).scaleY(0.3f).alpha(0f).setDuration(150).setInterpolator(ease)
                .withEndAction(() -> {
                    workingFavorites.remove(entry.packageName);
                    dirty = true;
                    rebuild(searchInput.getText().toString().toLowerCase());
                }).start();
    }

    private void startRightDrag(View view, AppRepository.AppEntry entry, float rx, float ry, boolean[] dragging) {
        dragging[0] = true;
        rightDragHover = view;
        view.setAlpha(0.22f);
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);

        int size = Ui.dp(this, Prefs.getIconSizeDp(this) * 0.95f);
        ImageView fl = new ImageView(this);
        if (entry.icon != null) fl.setImageDrawable(entry.icon);
        fl.setScaleType(ImageView.ScaleType.FIT_CENTER);
        fl.setElevation(Ui.dp(this, 16));
        fl.setLayoutParams(new FrameLayout.LayoutParams(size, size));
        root.addView(fl);
        rightFloating = fl;
        fl.setX(rx - size / 2f);
        fl.setY(ry - size / 2f);
        fl.setScaleX(0.8f);
        fl.setScaleY(0.8f);
        fl.animate().scaleX(1.08f).scaleY(1.08f).setDuration(160)
                .setInterpolator(new PathInterpolator(0.3f, 1.4f, 0.5f, 1f)).start();
    }

    private void moveRightFloating(float rx, float ry) {
        if (rightFloating == null) return;
        rightFloating.setX(rx - rightFloating.getWidth() / 2f);
        rightFloating.setY(ry - rightFloating.getHeight() / 2f);
    }

    private void updateRightDropTarget(float rx, float ry, View source, int fromIndex) {
        for (View c : rightCells) {
            int[] loc = new int[2];
            c.getLocationOnScreen(loc);
            if (rx >= loc[0] && rx <= loc[0] + c.getWidth() && ry >= loc[1] && ry <= loc[1] + c.getHeight()) {
                Object tag = c.getTag();
                int tgt = tag instanceof Integer ? (Integer) tag : fromIndex;
                if (tgt != rightDragTarget) {
                    rightDragTarget = tgt;
                    source.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (rightDragHover != null && rightDragHover != source) {
                        rightDragHover.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                    }
                    rightDragHover = c;
                    if (rightDragSlot != null && rightDragSlot != c) {
                        rightDragSlot.setBackground(Ui.clickable(0x00000000, 18f, this));
                    }
                    rightDragSlot = c;
                    c.setBackground(Ui.roundedStroke(0x334C9BFF, 18f, 0xFF4C9BFF, 2f, this));
                    animateRightPreviewShift(fromIndex, rightDragTarget);
                }
                break;
            }
        }
    }

    private void finishRightDrag(View source, int fromIndex, boolean commit) {
        if (source != null) source.setAlpha(1f);
        if (source != null && source.getParent() != null) source.getParent().requestDisallowInterceptTouchEvent(false);
        if (rightFloating != null) {
            root.removeView(rightFloating);
            rightFloating = null;
        }
        if (rightDragSlot != null) {
            rightDragSlot.setBackground(Ui.clickable(0x00000000, 18f, this));
            rightDragSlot = null;
        }
        for (View c : rightCells) {
            c.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).alpha(1f).setDuration(200)
                    .setInterpolator(ease).start();
        }
        int to = rightDragTarget;
        rightDragHover = null;
        rightDragIndex = -1;
        rightDragTarget = -1;
        if (commit && to >= 0 && to != fromIndex) {
            reorder(fromIndex, to);
        }
    }

    private void animateRightPreviewShift(int from, int to) {
        int cols = Math.max(1, rightCols);
        for (View cell : rightCells) {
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
            cell.animate().translationX(dx).translationY(dy).setDuration(200)
                    .setInterpolator(ease).start();
        }
    }

    private void addIcon(FrameLayout box, AppRepository.AppEntry entry) {
        if (entry.icon != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageDrawable(entry.icon);
            box.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView fb = Ui.text(this, entry.label == null || entry.label.isEmpty() ? "?" : entry.label.substring(0, 1), 18f, Color.WHITE, true);
            fb.setGravity(Gravity.CENTER);
            fb.setBackground(Ui.rounded(Ui.ACCENT, 12f, this));
            box.addView(fb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    private void reorder(int from, int to) {
        List<String> list = new ArrayList<>(workingFavorites);
        if (from < 0 || to < 0 || from >= list.size() || to >= list.size()) return;
        String moved = list.remove(from);
        list.add(to, moved);
        workingFavorites.clear();
        workingFavorites.addAll(list);
        dirty = true;
        rebuild(searchInput.getText().toString().toLowerCase());
    }

    private void finishWithSave() {
        Prefs.setFavorites(this, workingFavorites);
        dirty = false;
        finish();
    }

    @Override
    public void onBackPressed() {
        if (searchOpen) {
            toggleSearch();
            return;
        }
        finishWithSave();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (dirty) {
            Prefs.setFavorites(this, workingFavorites);
            dirty = false;
        }
        finish();
    }

    /** Simple magnifier glyph without needing a vector drawable. */
    private static class SearchGlyphDrawable extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        SearchGlyphDrawable(int color) {
            p.setColor(color);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(SuiStroke());
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }
        private static float SuiStroke() { return 5f; }
        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX() - b.width() * 0.06f;
            float cy = b.exactCenterY() - b.height() * 0.06f;
            float r = b.width() * 0.22f;
            c.drawCircle(cx, cy, r, p);
            float sx = cx + r * 0.72f, sy = cy + r * 0.72f;
            float ex = cx + r * 1.62f, ey = cy + r * 1.62f;
            c.drawLine(sx, sy, ex, ey, p);
        }
        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
