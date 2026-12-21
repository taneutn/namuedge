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
import android.view.ViewConfiguration;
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
import java.util.List;

/** One UI 9 style Edge panel edit screen: app drawer on the left, live panel preview on the right. */
public class EditActivity extends Activity {

    /** Favorites in panel cell order; null entries are intentional empty cells. */
    private final List<String> workingFavorites = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PathInterpolator ease = new PathInterpolator(0.3f, 0.35f, 0.1f, 1f);
    private final float[] downRaw = new float[2];

    private FrameLayout root;
    private FrameLayout rightPanel;
    private LinearLayout leftList;
    private LinearLayout rightList;
    private final List<View> rightCells = new ArrayList<>();
    private EditText searchInput;
    private ImageView searchButton;
    private LinearLayout searchHost;
    private boolean searchOpen;
    private boolean dirty;

    private int gridCols = 5;
    private int rightCols = 2;
    private int touchSlopPx = 24;
    private int rightDragFrom = -1;
    private int rightDragTarget = -1;
    private View rightDragHover;
    private View rightDragSlot;
    private ImageView rightFloating;
    private boolean rightDragging;

    private static final int SLOT_EMPTY_BG_COLOR = 0x00000000;
    private static final int SLOT_EMPTY_STROKE = 0x3DFFFFFF;
    private static final int SLOT_DRAG_STROKE = 0x66FFFFFF;
    private static final int SLOT_HOVER_STROKE = 0xFF4C9BFF;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF000000);
        getWindow().setNavigationBarColor(0xFF000000);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        touchSlopPx = ViewConfiguration.get(this).getScaledTouchSlop();

        workingFavorites.clear();
        if (Prefs.isFavoritesSet(this)) {
            for (String pkg : Prefs.getFavoritesOrdered(this)) {
                workingFavorites.add(Prefs.FAVORITES_GAP.equals(pkg) ? null : pkg);
            }
        } else {
            for (AppRepository.AppEntry e : AppRepository.defaultFavorites(this)) workingFavorites.add(e.packageName);
        }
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
        header.addView(searchButton, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));

        TextView done = Ui.pillButton(this, "완료", Ui.ACCENT, Color.WHITE);
        Ui.springy(done);
        done.setOnClickListener(v -> finishWithSave());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = Ui.dp(this, 8);
        header.addView(done, dlp);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = Ui.dp(this, 8);
        left.addView(header, hlp);

        searchHost = Ui.vertical(this);
        searchHost.setVisibility(View.GONE);
        FrameLayout searchContainer = new FrameLayout(this);
        GradientDrawable searchBg = Ui.rounded(0x8C1C1E24, 25f, this);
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
        rightList.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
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

    // ---------------------------------------------------------------------
    // Rendering
    // ---------------------------------------------------------------------

    private void rebuild(String query) {
        leftList.removeAllViews();
        rightList.removeAllViews();
        rightCells.clear();

        // ----- Right: panel cells (including empty slots for free placement) -----
        rightCols = Math.max(1, Prefs.getAppColumns(this));
        int realCount = 0;
        for (String s : workingFavorites) if (s != null) realCount++;
        int minSlots = Math.max(rightCols * 3, realCount + 2);
        int slotCount = Math.max(workingFavorites.size(), minSlots);
        // round up to full rows
        slotCount = ((slotCount + rightCols - 1) / rightCols) * rightCols;

        int rIcon = Ui.dp(this, Prefs.getIconSizeDp(this) * 0.82f);
        for (int i = 0; i < slotCount; i += rightCols) {
            LinearLayout row = Ui.horizontal(this);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(this, 4);
            rightList.addView(row, rlp);
            for (int j = 0; j < rightCols; j++) {
                int idx = i + j;
                if (idx < slotCount) {
                    View cell;
                    AppRepository.AppEntry entry = null;
                    if (idx < workingFavorites.size() && workingFavorites.get(idx) != null) {
                        entry = findApp(workingFavorites.get(idx));
                    }
                    if (entry != null) cell = makeRightCell(entry, idx, rIcon);
                    else cell = makeEmptySlot(idx, rIcon);
                    row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    rightCells.add(cell);
                } else {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
            if (rightCols == 2 && i == 0 && realCount > 2) addDivider(rightList);
        }

        // ----- Left: available apps drawer -----
        List<AppRepository.AppEntry> avail = new ArrayList<>();
        for (AppRepository.AppEntry e : AppRepository.load(this)) {
            if (indexOfPkg(e.packageName) >= 0) continue;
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

    private int indexOfPkg(String pkg) {
        for (int i = 0; i < workingFavorites.size(); i++) {
            if (pkg.equals(workingFavorites.get(i))) return i;
        }
        return -1;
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

    private GradientDrawable emptySlotBg(int strokeColor, float strokeDp) {
        return Ui.roundedStroke(SLOT_EMPTY_BG_COLOR, 16f, strokeColor, strokeDp, this);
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
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            placeIntoFirstGap(entry.packageName);
            dirty = true;
            rebuild(searchInput.getText().toString().toLowerCase());
            if (!rightCells.isEmpty()) {
                View added = rightCells.get(rightCells.size() - 1);
                added.setScaleX(0.5f);
                added.setScaleY(0.5f);
                added.setAlpha(0f);
                added.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240)
                        .setInterpolator(new PathInterpolator(0.3f, 1.4f, 0.5f, 1f)).start();
            }
        });
        return cell;
    }

    private void placeIntoFirstGap(String pkg) {
        for (int i = 0; i < workingFavorites.size(); i++) {
            if (workingFavorites.get(i) == null) {
                workingFavorites.set(i, pkg);
                return;
            }
        }
        workingFavorites.add(pkg);
    }

    private void trimTrailingGaps() {
        while (!workingFavorites.isEmpty() && workingFavorites.get(workingFavorites.size() - 1) == null) {
            workingFavorites.remove(workingFavorites.size() - 1);
        }
    }

    // ---------------------------------------------------------------------
    // Right panel cells
    // ---------------------------------------------------------------------

    private View makeEmptySlot(int index, int iconSize) {
        FrameLayout slot = new FrameLayout(this);
        slot.setTag(index);
        LinearLayout wrapper = Ui.vertical(this);
        wrapper.setGravity(Gravity.CENTER);
        wrapper.setPadding(Ui.dp(this, 1), Ui.dp(this, 3), Ui.dp(this, 1), Ui.dp(this, 3));
        FrameLayout outline = new FrameLayout(this);
        outline.setBackground(emptySlotBg(SLOT_EMPTY_STROKE, 1f));
        wrapper.addView(outline, new LinearLayout.LayoutParams(iconSize, iconSize));
        // keep the same vertical size as an app cell (icon + label line)
        View spacer = new View(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(1, Ui.dp(this, 19));
        wrapper.addView(spacer, slp);
        slot.addView(wrapper, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        slot.setBackground(Ui.clickable(0x00000000, 18f, this));
        slot.setClickable(true);
        wrapper.setTag(outline);
        return slot;
    }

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
        badge.setOnClickListener(v -> removeAppAtIndex(index, item));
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
                    rightDragFrom = index;
                    rightDragTarget = index;
                    handler.removeCallbacksAndMessages(null);
                    downRaw[0] = ev.getRawX();
                    downRaw[1] = ev.getRawY();
                    final float[] down = {downRaw[0], downRaw[1]};
                    lp[0] = () -> startRightDrag(view, entry, down[0], down[1], dragging);
                    handler.postDelayed(lp[0], 420);
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (dragging[0]) {
                        float rx = ev.getRawX(), ry = ev.getRawY();
                        moveRightFloating(rx, ry);
                        updateRightDropTarget(rx, ry, view);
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

    private void removeAppAtIndex(int index, View cell) {
        if (index < 0 || index >= workingFavorites.size()) return;
        cell.animate().scaleX(0.3f).scaleY(0.3f).alpha(0f).setDuration(150).setInterpolator(ease)
                .withEndAction(() -> {
                    if (index < workingFavorites.size()) workingFavorites.set(index, null);
                    trimTrailingGaps();
                    dirty = true;
                    rebuild(searchInput.getText().toString().toLowerCase());
                }).start();
    }

    private void styleSlot(View cell, boolean hover) {
        View inner = findSlotInner(cell);
        if (inner != null) {
            boolean emptySlot = cell instanceof ViewGroup && ((ViewGroup) cell).getChildCount() > 0
                    && ((ViewGroup) cell).getChildAt(0) instanceof LinearLayout;
            float radiusDp = Math.max(9f, inner.getLayoutParams().width * 0.22f / getResources().getDisplayMetrics().density);
            if (hover || rightDragging || emptySlot) {
                GradientDrawable g = hover
                        ? Ui.rounded(0x334C9BFF, radiusDp, this)
                        : Ui.rounded(SLOT_EMPTY_BG_COLOR, radiusDp, this);
                if (hover) g.setStroke(Ui.dp(this, 2), SLOT_HOVER_STROKE);
                else g.setStroke(Ui.dp(this, rightDragging ? 1.5f : 1f), rightDragging ? SLOT_DRAG_STROKE : SLOT_EMPTY_STROKE);
                inner.setBackground(g);
            } else {
                inner.setBackground(null);
            }
            cell.setBackground(Ui.clickable(0x00000000, 18f, this));
        } else {
            GradientDrawable g = hover
                    ? Ui.rounded(0x334C9BFF, 18f, this)
                    : Ui.rounded(0x00000000, 18f, this);
            if (hover) g.setStroke(Ui.dp(this, 2), SLOT_HOVER_STROKE);
            else if (rightDragging) g.setStroke(Ui.dp(this, 1.5f), SLOT_DRAG_STROKE);
            if (hover || rightDragging) cell.setBackground(g);
            else cell.setBackground(Ui.clickable(0x00000000, 18f, this));
        }
    }

    private void showDragGuides() {
        rightDragging = true;
        for (View cell : rightCells) styleSlot(cell, cell == rightDragSlot);
    }

    private void clearDragGuides() {
        rightDragging = false;
        for (View cell : rightCells) styleSlot(cell, false);
    }
    private void startRightDrag(View view, AppRepository.AppEntry entry, float rx, float ry, boolean[] dragging) {
        dragging[0] = true;
        rightDragging = true;
        rightDragHover = view;
        view.setAlpha(0.22f);
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);

        // One UI style grid guidelines while dragging
        showDragGuides();

        int size = Ui.dp(this, Prefs.getIconSizeDp(this) * 1.05f);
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
        fl.animate().scaleX(1.0f).scaleY(1.0f).setDuration(160)
                .setInterpolator(new PathInterpolator(0.3f, 1.4f, 0.5f, 1f)).start();
    }

    private void moveRightFloating(float rx, float ry) {
        if (rightFloating == null) return;
        rightFloating.setX(rx - rightFloating.getWidth() / 2f);
        rightFloating.setY(ry - rightFloating.getHeight() / 2f);
    }

    private void highlightSlot(View cell) {
        if (rightDragSlot == cell) return;
        if (rightDragSlot != null) styleSlot(rightDragSlot, false);
        rightDragSlot = cell;
        if (cell != null) styleSlot(cell, true);
    }
    private View findSlotInner(View cell) {
        if (!(cell instanceof ViewGroup)) return null;
        ViewGroup vg = (ViewGroup) cell;
        if (vg.getChildCount() == 0) return null;
        View first = vg.getChildAt(0);
        if (first instanceof FrameLayout) return first;
        if (first instanceof LinearLayout) {
            LinearLayout wrap = (LinearLayout) first;
            if (wrap.getChildCount() > 0 && wrap.getChildAt(0) instanceof FrameLayout) return wrap.getChildAt(0);
        }
        return null;
    }
    private void updateRightDropTarget(float rx, float ry, View source) {
        for (View c : rightCells) {
            int[] loc = new int[2];
            c.getLocationOnScreen(loc);
            if (rx >= loc[0] && rx <= loc[0] + c.getWidth() && ry >= loc[1] && ry <= loc[1] + c.getHeight()) {
                Object tag = c.getTag();
                int tgt = tag instanceof Integer ? (Integer) tag : rightDragFrom;
                int from = rightDragFrom;
                if (from < 0 || tgt == from || tgt == rightDragTarget) break;
                if (from < workingFavorites.size() && workingFavorites.get(from) != null
                        && !Prefs.FAVORITES_GAP.equals(workingFavorites.get(from))
                        && tgt < workingFavorites.size() && workingFavorites.get(tgt) != null) {
                    // occupied slot: show a light marker only, swap on drop
                }
                rightDragTarget = tgt;
                source.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (rightDragHover != null && rightDragHover != source) {
                    rightDragHover.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                }
                rightDragHover = c;
                highlightSlot(c);
                break;
            }
        }
    }

    private void finishRightDrag(View source, int fromIndex, boolean commit) {
        if (source != null) source.setAlpha(1f);
        if (source != null && source.getParent() != null) source.getParent().requestDisallowInterceptTouchEvent(false);
        rightDragging = false;
        if (rightFloating != null) {
            root.removeView(rightFloating);
            rightFloating = null;
        }
        rightDragSlot = null;
        rightDragHover = null;
        int to = rightDragTarget;
        rightDragFrom = -1;
        rightDragTarget = -1;
        if (commit && to >= 0 && to != fromIndex) {
            placeAt(fromIndex, to);
        } else {
            clearDragGuides();
        }
    }

    /** Free placement: move/swap the app into the exact target cell. */
    private void placeAt(int from, int to) {
        if (from < 0 || to < 0 || from >= workingFavorites.size()) return;
        String moved = workingFavorites.get(from);
        if (moved == null) return;
        while (workingFavorites.size() <= to) workingFavorites.add(null);
        String target = workingFavorites.get(to);
        workingFavorites.set(to, moved);
        workingFavorites.set(from, target);
        trimTrailingGaps();
        dirty = true;
        rebuild(searchInput.getText().toString().toLowerCase());
        // One UI-like settle animation on the moved cell
        if (to < rightCells.size()) {
            View cell = rightCells.get(to);
            cell.setScaleX(0.86f);
            cell.setScaleY(0.86f);
            cell.animate().scaleX(1f).scaleY(1f).setDuration(200)
                    .setInterpolator(new PathInterpolator(0.3f, 1.4f, 0.5f, 1f)).start();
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

    private void finishWithSave() {
        trimTrailingGaps();
        Prefs.setFavoritesList(this, workingFavorites);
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
            trimTrailingGaps();
            Prefs.setFavoritesList(this, workingFavorites);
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
            p.setStrokeWidth(5f);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }
        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX() - b.width() * 0.06f;
            float cy = b.exactCenterY() - b.height() * 0.06f;
            float r = b.width() * 0.22f;
            c.drawCircle(cx, cy, r, p);
            c.drawLine(cx + r * 0.72f, cy + r * 0.72f, cx + r * 1.62f, cy + r * 1.62f, p);
        }
        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
