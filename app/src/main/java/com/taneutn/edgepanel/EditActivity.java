package com.taneutn.edgepanel;

import android.app.Activity;
import android.content.Context;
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
import android.view.animation.DecelerateInterpolator;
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

public class EditActivity extends Activity {

    private final Set<String> workingFavorites = new LinkedHashSet<>();
    private LinearLayout leftList;
    private LinearLayout rightList;
    private final List<View> rightCells = new ArrayList<>();
    private int rightDragIndex = -1;
    private int rightDragTarget = -1;
    private View rightDragHover;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int gridCols = 4;
    private int rightCols = 2;
    private FrameLayout rootView;
    private ImageView rightFloating;
    private View rightSlot;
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
        setContentView(buildRoot());
    }

    private View buildRoot() {
        FrameLayout root = new FrameLayout(this);
        rootView = root;
        root.setBackgroundColor(0xFF000000);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            }
            return insets;
        });

        LinearLayout rowRoot = Ui.horizontal(this);
        rowRoot.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        rowRoot.setGravity(Gravity.CENTER);

        // Left: app drawer
        LinearLayout left = Ui.vertical(this);
        left.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));

        LinearLayout header = Ui.horizontal(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, "앱", 24f, Ui.TEXT, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView done = Ui.pillButton(this, "완료", Ui.ACCENT, Color.WHITE);
        Ui.springy(done);
        done.setOnClickListener(v -> finishWithSave());
        header.addView(done, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = Ui.dp(this, 10);
        left.addView(header, hlp);

        FrameLayout searchContainer = new FrameLayout(this);
        GradientDrawable searchBg = Ui.rounded(0x8C1C1E24, 25f, this);
        searchBg.setStroke(Ui.dp(this, 1), 0x33FFFFFF);
        searchContainer.setBackground(searchBg);
        searchContainer.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        EditText search = new EditText(this);
        search.setHint("앱 검색");
        search.setSingleLine(true);
        search.setBackground(null);
        search.setTextColor(0xFFFFFFFF);
        search.setHintTextColor(0xFFB8B9C3);
        search.setPadding(0, 0, 0, 0);
        searchContainer.addView(search, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final int searchSmall = Ui.dp(this, 220);
        final int searchWide = Ui.dp(this, 286);
        search.setOnFocusChangeListener((v, hasFocus) -> {
            int from = searchContainer.getLayoutParams().width;
            int to = hasFocus ? searchWide : searchSmall;
            android.animation.ValueAnimator va = android.animation.ValueAnimator.ofInt(from, to);
            va.setDuration(260);
            va.setInterpolator(new DecelerateInterpolator());
            va.addUpdateListener(a -> {
                searchContainer.getLayoutParams().width = (int) a.getAnimatedValue();
                searchContainer.requestLayout();
            });
            va.start();
            searchBg.setStroke(Ui.dp(this, hasFocus ? 2 : 1), hasFocus ? Ui.ACCENT : 0x33FFFFFF);
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(searchSmall, Ui.dp(this, 50));
        slp.bottomMargin = Ui.dp(this, 10);
        left.addView(searchContainer, slp);

        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setVerticalScrollBarEnabled(false);
        leftScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        leftList = Ui.vertical(this);
        leftScroll.addView(leftList, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        left.addView(leftScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Right: panel design
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenWdp = (int) (screenW / getResources().getDisplayMetrics().density);
        int panelWidthDp = Math.max(170, Math.min(260, screenWdp * 34 / 100));
        int panelWidthPx = Ui.dp(this, panelWidthDp);
        int leftWidthDp = screenWdp - 24 - 10 - panelWidthDp - 20 - 6;
        int iconDp = (int) Prefs.getIconSizeDp(this);
        gridCols = Math.max(1, (leftWidthDp - 20) / (iconDp + 22));
        if (gridCols > 5) gridCols = 5;

        LinearLayout right = Ui.vertical(this);
        GradientDrawable rightBg = Ui.rounded(0xE62A2C2E, 28f, this);
        rightBg.setStroke(Ui.dp(this, 1), 0x22FFFFFF);
        right.setBackground(rightBg);
        right.setClipToOutline(true);
        right.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 6));
        right.setElevation(Ui.dp(this, 14));

        ScrollView rightScroll = new ScrollView(this);
        rightScroll.setVerticalScrollBarEnabled(false);
        rightScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rightList = Ui.vertical(this);
        rightScroll.addView(rightList, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        right.addView(rightScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        leftLp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 6), 0);
        rowRoot.addView(left, leftLp);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(panelWidthPx, ViewGroup.LayoutParams.MATCH_PARENT);
        rightLp.setMargins(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        rowRoot.addView(right, rightLp);

        root.addView(rowRoot, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                rebuild(s == null ? "" : s.toString().toLowerCase());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        rebuild("");
        return root;
    }

    private void rebuild(String query) {
        leftList.removeAllViews();
        rightList.removeAllViews();
        rightCells.clear();

        rightCols = Math.max(1, Prefs.getAppColumns(this));
        List<AppRepository.AppEntry> selected = new ArrayList<>();
        for (String pkg : workingFavorites) {
            AppRepository.AppEntry e = findApp(pkg);
            if (e != null) selected.add(e);
        }
        for (int i = 0; i < selected.size(); i += rightCols) {
            LinearLayout row = Ui.horizontal(this);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(this, 6);
            rightList.addView(row, rlp);
            for (int j = 0; j < rightCols; j++) {
                if (i + j < selected.size()) {
                    View cell = makeRightCell(selected.get(i + j), i + j);
                    row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    rightCells.add(cell);
                } else {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
            if (rightCols == 2 && i == 0 && selected.size() > 2) addDivider(rightList);
        }

        List<AppRepository.AppEntry> avail = new ArrayList<>();
        for (AppRepository.AppEntry e : AppRepository.load(this)) {
            if (workingFavorites.contains(e.packageName)) continue;
            if (!query.isEmpty() && (e.label == null || !e.label.toLowerCase().contains(query))) continue;
            avail.add(e);
        }
        TextView allHeader = Ui.text(this, "모든 앱", 18f, Ui.TEXT, true);
        LinearLayout.LayoutParams ahlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ahlp.topMargin = Ui.dp(this, 8);
        ahlp.bottomMargin = Ui.dp(this, 12);
        ahlp.leftMargin = Ui.dp(this, 4);
        leftList.addView(allHeader, ahlp);
        for (int i = 0; i < avail.size(); i += gridCols) {
            LinearLayout row = Ui.horizontal(this);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(this, 6);
            int cellH = Ui.dp(this, Prefs.getIconSizeDp(this) + 54);
            rlp.height = cellH;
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
        lp.leftMargin = Ui.dp(this, 4);
        lp.rightMargin = Ui.dp(this, 4);
        lp.bottomMargin = Ui.dp(this, 6);
        parent.addView(line, lp);
    }

    private View makeLeftCell(AppRepository.AppEntry entry) {
        LinearLayout cell = Ui.vertical(this);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4));
        cell.setBackground(Ui.clickable(0x00000000, 14f, this));
        Ui.springy(cell);
        int iconSize = Ui.dp(this, Prefs.getIconSizeDp(this));
        FrameLayout iconBox = new FrameLayout(this);
        addIcon(iconBox, entry, iconSize);
        cell.addView(iconBox, new LinearLayout.LayoutParams(iconSize, iconSize));
        TextView label = Ui.text(this, entry.label == null ? "" : entry.label, 12.5f, Ui.TEXT, false);
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), 0);
        cell.addView(label, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.setOnClickListener(v -> {
            workingFavorites.add(entry.packageName);
            dirty = true;
            rebuild("");
        });
        return cell;
    }

    private View makeRightCell(AppRepository.AppEntry entry, int index) {
        LinearLayout item = Ui.vertical(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(Ui.dp(this, 1), Ui.dp(this, 3), Ui.dp(this, 1), Ui.dp(this, 3));
        item.setBackground(Ui.clickable(0x00000000, 18f, this));
        Ui.springy(item);
        item.setTag(index);
        int iconSize = Ui.dp(this, Prefs.getIconSizeDp(this));
        FrameLayout iconBox = new FrameLayout(this);
        addIcon(iconBox, entry, iconSize);
        TextView badge = Ui.text(this, "−", 12f, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.circle(0xFFE53935, this));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20));
        blp.gravity = Gravity.TOP | Gravity.START;
        badge.setOnClickListener(v -> {
            workingFavorites.remove(entry.packageName);
            dirty = true;
            rebuild("");
        });
        iconBox.addView(badge, blp);
        item.addView(iconBox, new LinearLayout.LayoutParams(iconSize, iconSize));
        TextView label = Ui.text(this, entry.label == null ? "" : entry.label, 12.5f, Ui.TEXT, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(this, 5);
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
                    lp[0] = () -> {
                        dragging[0] = true;
                        rightDragHover = view;
                        view.setAlpha(0.25f);
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);
                        ImageView fl = new ImageView(EditActivity.this);
                        if (entry.icon != null) fl.setImageDrawable(entry.icon);
                        fl.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        int fs = Ui.dp(EditActivity.this, 54);
                        fl.setElevation(Ui.dp(EditActivity.this, 18));
                        fl.setLayoutParams(new FrameLayout.LayoutParams(fs, fs));
                        rootView.addView(fl);
                        rightFloating = fl;
                        fl.setX(down[0] - fs / 2f);
                        fl.setY(down[1] - fs / 2f);
                    };
                    handler.postDelayed(lp[0], 450);
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (dragging[0]) {
                        float rx = ev.getRawX(), ry = ev.getRawY();
                        if (rightFloating != null) {
                            rightFloating.setX(rx - rightFloating.getWidth() / 2f);
                            rightFloating.setY(ry - rightFloating.getHeight() / 2f);
                        }
                        for (View c : rightCells) {
                            int[] loc = new int[2];
                            c.getLocationOnScreen(loc);
                            if (rx >= loc[0] && rx <= loc[0] + c.getWidth() && ry >= loc[1] && ry <= loc[1] + c.getHeight()) {
                                Object tag = c.getTag();
                                int tgt = tag instanceof Integer ? (Integer) tag : index;
                                if (tgt != rightDragTarget) {
                                    rightDragTarget = tgt;
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                                    if (rightDragHover != null && rightDragHover != view) rightDragHover.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                                    rightDragHover = c;
                                    if (rightSlot != null && rightSlot != c) rightSlot.setBackground(Ui.clickable(0x00000000, 18f, EditActivity.this));
                                    rightSlot = c;
                                    c.setBackground(Ui.roundedStroke(0x334C9BFF, 18f, 0xFF4C9BFF, 2f, EditActivity.this));
                                    animateRightPreviewShift(index, rightDragTarget);
                                }
                                break;
                            }
                        }
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacksAndMessages(null);
                    if (dragging[0]) {
                        dragging[0] = false;
                        view.setAlpha(1f);
                        if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(false);
                        if (rightFloating != null) {
                            rootView.removeView(rightFloating);
                            rightFloating = null;
                        }
                        if (rightSlot != null) {
                            rightSlot.setBackground(Ui.clickable(0x00000000, 18f, EditActivity.this));
                            rightSlot = null;
                        }
                        for (View c2 : rightCells) {
                            c2.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).alpha(1f).setDuration(160)
                                    .setInterpolator(new android.view.animation.PathInterpolator(0.3f, 0.35f, 0.1f, 1f)).start();
                        }
                        rightDragHover = null;
                        if (ev.getActionMasked() == MotionEvent.ACTION_UP && rightDragTarget >= 0 && rightDragTarget != index) {
                            reorder(index, rightDragTarget);
                        }
                        rightDragIndex = -1;
                        rightDragTarget = -1;
                        return true;
                    }
                    return false;
            }
            return false;
        });
        return item;
    }

    private void addIcon(FrameLayout box, AppRepository.AppEntry entry, int size) {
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
            cell.animate().translationX(dx).translationY(dy).setDuration(180)
                    .setInterpolator(new android.view.animation.PathInterpolator(0.3f, 0.35f, 0.1f, 1f)).start();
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
        rebuild("");
    }

    private void finishWithSave() {
        Prefs.setFavorites(this, workingFavorites);
        dirty = false;
        finish();
    }

    @Override
    public void onBackPressed() {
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
}
