package com.taneutn.edgepanel;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class Prefs {
    private static final String NAME = "edge_panel_prefs";

    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_PANEL_APPS = "panel_apps";
    public static final String KEY_PANEL_MUSIC = "panel_music";
    public static final String KEY_PANEL_TOOLS = "panel_tools";
    public static final String KEY_APP_COLUMNS = "app_columns";
    public static final String KEY_APP_ROWS = "app_rows";
    public static final String KEY_ICON_SIZE = "icon_size_dp";
    public static final String KEY_SIDE = "handle_side";
    public static final String KEY_HANDLE_Y = "handle_y";
    public static final String KEY_HANDLE_COLOR = "handle_color";
    public static final String KEY_HANDLE_TRANSPARENCY = "handle_transparency";
    public static final String KEY_HANDLE_WIDTH = "handle_width_dp";
    public static final String KEY_HANDLE_BORDER_COLOR = "handle_border_color";
    public static final String KEY_HANDLE_BORDER_WIDTH = "handle_border_width_dp";
    public static final String KEY_HANDLE_CORNER_RADIUS = "handle_corner_radius_dp";
    public static final String KEY_HANDLE_OUTER_CORNER = "handle_outer_corner_dp";
    public static final String KEY_HANDLE_INNER_CORNER = "handle_inner_corner_dp";
    public static final String KEY_HANDLE_SIZE = "handle_size";
    public static final String KEY_GESTURE_PRIORITY = "gesture_priority";
    public static final String KEY_SCREEN_MODE = "screen_mode";
    public static final String KEY_LANDSCAPE = "landscape_enabled";
    public static final String KEY_LONGPRESS_AI = "longpress_ai";
    public static final String KEY_FAVORITES = "favorite_packages";
    public static final String FAVORITES_GAP = "__gap__";
    public static final String KEY_FAVORITES_SET = "favorite_packages_set";

    public static final int DEFAULT_HANDLE_COLOR = 0xFF4C9BFF;
    public static final String SIDE_RIGHT = "right";
    public static final String SIDE_LEFT = "left";
    public static final String SCREEN_MAIN_COVER = "main_cover";
    public static final String SCREEN_MAIN = "main";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static SharedPreferences shared(Context c) {
        return sp(c);
    }

    public static boolean isEnabled(Context c) { return sp(c).getBoolean(KEY_ENABLED, true); }
    public static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean(KEY_ENABLED, v).apply(); }

    public static boolean isPanelApps(Context c) { return sp(c).getBoolean(KEY_PANEL_APPS, true); }
    public static boolean isPanelMusic(Context c) { return sp(c).getBoolean(KEY_PANEL_MUSIC, true); }
    public static boolean isPanelTools(Context c) { return sp(c).getBoolean(KEY_PANEL_TOOLS, true); }
    public static void setPanels(Context c, boolean apps, boolean music, boolean tools) {
        sp(c).edit().putBoolean(KEY_PANEL_APPS, apps)
                .putBoolean(KEY_PANEL_MUSIC, music)
                .putBoolean(KEY_PANEL_TOOLS, tools).apply();
    }

    public static int getAppColumns(Context c) {
        return Math.max(1, Math.min(7, sp(c).getInt(KEY_APP_COLUMNS, 2)));
    }
    public static void setAppColumns(Context c, int cols) {
        sp(c).edit().putInt(KEY_APP_COLUMNS, Math.max(1, Math.min(7, cols))).apply();
    }
    public static String getAppColumnsLabel(Context c) {
        int cols = getAppColumns(c);
        return cols == 2 ? "2열 (기본)" : cols + "열";
    }
    public static int getAppRows(Context c) {
        return Math.max(3, Math.min(10, sp(c).getInt(KEY_APP_ROWS, 7)));
    }
    public static void setAppRows(Context c, int rows) {
        sp(c).edit().putInt(KEY_APP_ROWS, Math.max(3, Math.min(10, rows))).apply();
    }
    public static String getAppRowsLabel(Context c) {
        return getAppRows(c) + "행";
    }

    public static float getIconSizeDp(Context c) {
        return clamp(sp(c).getFloat(KEY_ICON_SIZE, 46f), 28f, 72f);
    }
    public static void setIconSizeDp(Context c, float v) {
        sp(c).edit().putFloat(KEY_ICON_SIZE, clamp(v, 28f, 72f)).apply();
    }
    public static String getIconSizeLabel(Context c) {
        return Math.round(getIconSizeDp(c)) + " dp";
    }

    public static boolean isRightSide(Context c) { return SIDE_RIGHT.equals(sp(c).getString(KEY_SIDE, SIDE_RIGHT)); }
    public static void setRightSide(Context c, boolean right) {
        sp(c).edit().putString(KEY_SIDE, right ? SIDE_RIGHT : SIDE_LEFT).apply();
    }

    public static float getHandleY(Context c) { return clamp(sp(c).getFloat(KEY_HANDLE_Y, 0.5f), 0.05f, 0.95f); }
    public static void setHandleY(Context c, float v) { sp(c).edit().putFloat(KEY_HANDLE_Y, clamp(v, 0.05f, 0.95f)).apply(); }

    public static int getHandleColor(Context c) { return sp(c).getInt(KEY_HANDLE_COLOR, DEFAULT_HANDLE_COLOR) | 0xFF000000; }
    public static void setHandleColor(Context c, int color) {
        sp(c).edit().putInt(KEY_HANDLE_COLOR, color & 0x00FFFFFF).apply();
    }

    public static int getHandleTransparency(Context c) { return Math.max(0, Math.min(90, sp(c).getInt(KEY_HANDLE_TRANSPARENCY, 15))); }
    public static void setHandleTransparency(Context c, int v) {
        sp(c).edit().putInt(KEY_HANDLE_TRANSPARENCY, Math.max(0, Math.min(90, v))).apply();
    }

    public static float getHandleWidthDp(Context c) { return clamp(sp(c).getFloat(KEY_HANDLE_WIDTH, 8f), 2f, 64f); }
    public static void setHandleWidthDp(Context c, float v) { sp(c).edit().putFloat(KEY_HANDLE_WIDTH, clamp(v, 2f, 64f)).apply(); }

    public static float getHandleCornerRadiusDp(Context c) {
        return clamp(sp(c).getFloat(KEY_HANDLE_CORNER_RADIUS, 4f), 0f, 32f);
    }
    public static void setHandleCornerRadiusDp(Context c, float v) {
        sp(c).edit().putFloat(KEY_HANDLE_CORNER_RADIUS, clamp(v, 0f, 32f)).apply();
    }

    public static float getHandleOuterCornerDp(Context c) {
        if (sp(c).contains(KEY_HANDLE_OUTER_CORNER))
            return clamp(sp(c).getFloat(KEY_HANDLE_OUTER_CORNER, 4f), 0f, 32f);
        return getHandleCornerRadiusDp(c);
    }
    public static void setHandleOuterCornerDp(Context c, float v) {
        sp(c).edit().putFloat(KEY_HANDLE_OUTER_CORNER, clamp(v, 0f, 32f)).apply();
    }

    public static float getHandleInnerCornerDp(Context c) {
        if (sp(c).contains(KEY_HANDLE_INNER_CORNER))
            return clamp(sp(c).getFloat(KEY_HANDLE_INNER_CORNER, 4f), 0f, 32f);
        return getHandleCornerRadiusDp(c);
    }
    public static void setHandleInnerCornerDp(Context c, float v) {
        sp(c).edit().putFloat(KEY_HANDLE_INNER_CORNER, clamp(v, 0f, 32f)).apply();
    }

    public static final int DEFAULT_BORDER_COLOR = 0xFFFFFFFF;
    public static int getHandleBorderColor(Context c) {
        return sp(c).getInt(KEY_HANDLE_BORDER_COLOR, DEFAULT_BORDER_COLOR) | 0xFF000000;
    }
    public static void setHandleBorderColor(Context c, int color) {
        sp(c).edit().putInt(KEY_HANDLE_BORDER_COLOR, color & 0x00FFFFFF).apply();
    }
    public static float getHandleBorderWidthDp(Context c) {
        return clamp(sp(c).getFloat(KEY_HANDLE_BORDER_WIDTH, 0f), 0f, 6f);
    }
    public static void setHandleBorderWidthDp(Context c, float v) {
        sp(c).edit().putFloat(KEY_HANDLE_BORDER_WIDTH, clamp(v, 0f, 6f)).apply();
    }

    public static float getHandleSize(Context c) { return clamp(sp(c).getFloat(KEY_HANDLE_SIZE, 1.0f), 0.5f, 6.0f); }
    public static void setHandleSize(Context c, float v) { sp(c).edit().putFloat(KEY_HANDLE_SIZE, clamp(v, 0.5f, 6.0f)).apply(); }

    public static boolean isGesturePriority(Context c) { return sp(c).getBoolean(KEY_GESTURE_PRIORITY, true); }
    public static void setGesturePriority(Context c, boolean v) { sp(c).edit().putBoolean(KEY_GESTURE_PRIORITY, v).apply(); }

    public static String getScreenMode(Context c) { return sp(c).getString(KEY_SCREEN_MODE, SCREEN_MAIN_COVER); }
    public static void setScreenMode(Context c, String mode) { sp(c).edit().putString(KEY_SCREEN_MODE, mode).apply(); }

    public static boolean isLandscapeEnabled(Context c) { return sp(c).getBoolean(KEY_LANDSCAPE, true); }
    public static void setLandscapeEnabled(Context c, boolean v) { sp(c).edit().putBoolean(KEY_LANDSCAPE, v).apply(); }

    public static boolean isLongPressAi(Context c) { return sp(c).getBoolean(KEY_LONGPRESS_AI, true); }
    public static void setLongPressAi(Context c, boolean v) { sp(c).edit().putBoolean(KEY_LONGPRESS_AI, v).apply(); }

    public static boolean isFavoritesSet(Context c) { return sp(c).getBoolean(KEY_FAVORITES_SET, false); }
    public static Set<String> getFavoritesRaw(Context c) {
        String s = sp(c).getString(KEY_FAVORITES, "");
        Set<String> out = new java.util.LinkedHashSet<>();
        if (s != null && !s.isEmpty()) {
            for (String p : s.split(",")) {
                if (!p.trim().isEmpty()) out.add(p.trim());
            }
        }
        return out;
    }
    public static java.util.List<String> getFavoritesOrdered(Context c) {
        String s = sp(c).getString(KEY_FAVORITES, "");
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        if (s != null && !s.isEmpty()) {
            for (String p : s.split(",")) {
                String t = p.trim();
                if (!t.isEmpty()) out.add(t);
            }
        }
        return out;
    }
    public static void setFavoritesList(Context c, java.util.List<String> list) {
        StringBuilder sb = new StringBuilder();
        if (list != null) {
            for (String p : list) {
                if (sb.length() > 0) sb.append(',');
                sb.append(p == null || p.isEmpty() ? FAVORITES_GAP : p.trim());
            }
        }
        sp(c).edit().putString(KEY_FAVORITES, sb.toString()).putBoolean(KEY_FAVORITES_SET, true).apply();
    }
    public static void setFavorites(Context c, Set<String> packages) {
        StringBuilder sb = new StringBuilder();
        for (String p : packages) {
            if (sb.length() > 0) sb.append(',');
            sb.append(p);
        }
        sp(c).edit().putString(KEY_FAVORITES, sb.toString()).putBoolean(KEY_FAVORITES_SET, true).apply();
    }

    public static String getPanelSummary(Context c) {
        java.util.ArrayList<String> names = new java.util.ArrayList<>();
        if (isPanelApps(c)) names.add("앱");
        if (isPanelMusic(c)) names.add("Music");
        if (isPanelTools(c)) names.add("도구");
        if (names.isEmpty()) return "없음";
        if (names.size() == 1) return names.get(0);
        if (names.size() == 2) return names.get(0) + ", " + names.get(1);
        return names.get(0) + ", " + names.get(1) + " 외 " + (names.size() - 2) + "개";
    }

    public static String getScreenModeLabel(Context c) {
        return SCREEN_MAIN.equals(getScreenMode(c)) ? "메인 화면만" : "메인 및 커버 화면";
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
