package com.taneutn.edgepanel;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public final class Ui {
    // Namu dark surfaces (Namu Panel / namuhome) + One UI / namuhome night blue accent
    // Values are (re)assigned by applyTheme() according to the current system night mode.
    public static int BG = 0xFF101415;
    public static int CARD = 0xFF1F2628;
    public static int CARD_2 = 0xFF2A3336;
    // Namu Panel blurred dark reference (#383C3F) mixed with 10% white -> #4C5053, glassy alpha
    public static int PANEL_CARD = 0xD94C5053;
    public static int ACCENT = 0xFF4C9BFF;
    public static int ACCENT_BLUE = 0xFF4C9BFF;
    public static int OK = 0xFF8FD6A5;
    public static int WARN = 0xFFFF8A66;
    public static int TEXT = 0xFFFFFFFF;
    public static int TEXT_SUB = 0xFFA9B5B6;
    public static int DIVIDER = 0xFF2C3638;
    public static int TRACK_OFF = 0xFF465356;
    public static final int[] HANDLE_COLORS = {
            0xFF4C9BFF, 0xFFD0380F, 0xFF8FD6A5, 0xFFD9902F, 0xFF8B7CF6, 0xFFE5E7EB
    };

    /** Apply a dark or light palette based on the system night mode. */
    public static void applyTheme(Context c) {
        boolean dark = (c.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if (dark) {
            BG = 0xFF101415;
            CARD = 0xFF1F2628;
            CARD_2 = 0xFF2A3336;
            PANEL_CARD = 0xD94C5053;
            ACCENT = 0xFF4C9BFF;
            ACCENT_BLUE = 0xFF4C9BFF;
            OK = 0xFF8FD6A5;
            WARN = 0xFFFF8A66;
            TEXT = 0xFFFFFFFF;
            TEXT_SUB = 0xFFA9B5B6;
            DIVIDER = 0xFF2C3638;
            TRACK_OFF = 0xFF465356;
        } else {
            BG = 0xFFF2F2F5;
            CARD = 0xFFFFFFFF;
            CARD_2 = 0xFFF0F0F4;
            PANEL_CARD = 0xD9FFFFFF;
            ACCENT = 0xFF2B7BFF;
            ACCENT_BLUE = 0xFF2B7BFF;
            OK = 0xFF2E8B57;
            WARN = 0xFFE06A3A;
            TEXT = 0xFF1C1C1E;
            TEXT_SUB = 0xFF5F6368;
            DIVIDER = 0xFFE0E0E5;
            TRACK_OFF = 0xFFD0D0D5;
        }
    }

    private Ui() {}

    public static float density(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    public static int dp(Context c, float v) {
        return Math.round(v * density(c));
    }

    public static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable roundedStroke(int color, float radiusDp, int strokeColor, float strokeDp, Context c) {
        GradientDrawable d = rounded(color, radiusDp, c);
        d.setStroke(dp(c, strokeDp), strokeColor);
        return d;
    }

    public static GradientDrawable circle(int color, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    public static RippleDrawable clickable(int color, float radiusDp, Context c) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(color, radiusDp, c), null);
    }

    /** Namu Home style springy press animation. */
    public static <T extends View> T springy(T v) {
        android.animation.StateListAnimator a = new android.animation.StateListAnimator();
        a.addState(new int[]{android.R.attr.state_pressed}, scaleAnim(v, 0.93f, 120, new android.view.animation.PathInterpolator(0.3f, 0.35f, 0.1f, 1f)));
        a.addState(new int[0], scaleAnim(v, 1f, 240, new android.view.animation.PathInterpolator(0.3f, 1.55f, 0.5f, 1f)));
        v.setStateListAnimator(a);
        return v;
    }

    private static android.animation.Animator scaleAnim(View v, float to, int ms, android.view.animation.Interpolator how) {
        android.animation.ObjectAnimator a = android.animation.ObjectAnimator.ofPropertyValuesHolder(v,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, to),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, to));
        a.setDuration(ms);
        a.setInterpolator(how);
        return a;
    }
    public static RippleDrawable clickableCircle(int color, Context c) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), circle(color, c), null);
    }

    public static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setIncludeFontPadding(false);
        return tv;
    }

    public static Switch makeSwitch(Context c) {
        Switch sw = new Switch(c);
        sw.setShowText(false);
        sw.setThumbTintList(new ColorStateList(
                new int[][]{ {android.R.attr.state_checked}, {-android.R.attr.state_checked} },
                new int[]{ Color.WHITE, TEXT_SUB }));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{ {android.R.attr.state_checked}, {-android.R.attr.state_checked} },
                new int[]{ ACCENT, TRACK_OFF }));
        return sw;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpMatch() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams lpWeight(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.6f)));
        v.setLayoutParams(lp);
        return v;
    }

    public static LinearLayout horizontal(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static TextView pillButton(Context c, String text, int bgColor, int textColor) {
        TextView tv = text(c, text, 13f, textColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(clickable(bgColor, 20f, c));
        tv.setPadding(dp(c, 16), dp(c, 9), dp(c, 16), dp(c, 9));
        return tv;
    }

    public static int blend(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }
}
