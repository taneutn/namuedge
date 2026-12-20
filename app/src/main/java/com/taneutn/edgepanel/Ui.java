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
    public static final int BG = 0xFF09090B;
    public static final int CARD = 0xFF1B1B1E;
    public static final int CARD_2 = 0xFF252529;
    public static final int ACCENT = 0xFF5C9BFF;
    public static final int TEXT = 0xFFF3F3F5;
    public static final int TEXT_SUB = 0xFF9C9CA3;
    public static final int DIVIDER = 0xFF2C2C31;
    public static final int[] HANDLE_COLORS = {
            0xFF5C9BFF, 0xFFF472B6, 0xFF4ADE80, 0xFFFBBF24, 0xFFA78BFA, 0xFFE5E7EB
    };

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
                new int[]{ Color.WHITE, 0xFFB8B8C0 }));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{ {android.R.attr.state_checked}, {-android.R.attr.state_checked} },
                new int[]{ ACCENT, 0xFF3B3B42 }));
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
