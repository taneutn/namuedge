package com.taneutn.edgepanel;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class AppRepository {

    public static class AppEntry {
        public String packageName;
        public String activityName;
        public String label;
        public Drawable icon;
    }

    private static List<AppEntry> cache;

    private AppRepository() {}

    public static synchronized void invalidate() {
        cache = null;
    }

    public static synchronized List<AppEntry> load(Context ctx) {
        if (cache != null) return cache;
        PackageManager pm = ctx.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris;
        try {
            ris = pm.queryIntentActivities(intent, 0);
        } catch (Exception e) {
            ris = new ArrayList<>();
        }
        List<AppEntry> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String self = ctx.getPackageName();
        for (ResolveInfo ri : ris) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null || ai.packageName == null) continue;
            String pkg = ai.packageName;
            if (pkg.equals(self)) continue;
            if (!seen.add(pkg)) continue;
            AppEntry e = new AppEntry();
            e.packageName = pkg;
            e.activityName = ai.name;
            try {
                e.label = String.valueOf(ri.loadLabel(pm));
            } catch (Exception ex) {
                e.label = pkg;
            }
            try {
                e.icon = ri.loadIcon(pm);
            } catch (Exception ex) {
                e.icon = null;
            }
            list.add(e);
        }
        Collections.sort(list, (a, b) -> {
            String la = a.label == null ? "" : a.label;
            String lb = b.label == null ? "" : b.label;
            return la.compareToIgnoreCase(lb);
        });
        cache = list;
        return list;
    }

    public static List<AppEntry> defaultFavorites(Context ctx) {
        List<AppEntry> all = load(ctx);
        List<String> preferred = Arrays.asList(
                "com.android.settings",
                "com.sec.android.app.launcher",
                "com.sec.android.app.sbrowser",
                "com.android.chrome",
                "com.sec.android.gallery3d",
                "com.google.android.apps.photos",
                "com.sec.android.app.myfiles",
                "com.google.android.documentsui",
                "com.sec.android.app.camera",
                "com.sec.android.app.popupcalculator",
                "com.sec.android.app.SecCalendar",
                "com.samsung.android.calendar",
                "com.sec.android.app.clockpackage",
                "com.samsung.android.app.notes",
                "com.google.android.youtube",
                "com.google.android.gm",
                "com.google.android.apps.maps",
                "com.google.android.apps.bard",
                "com.android.vending",
                "com.samsung.android.app.smartcapture",
                "com.samsung.android.smartcapture"
        );
        List<AppEntry> result = new ArrayList<>();
        Set<String> added = new HashSet<>();
        for (String pkg : preferred) {
            for (AppEntry e : all) {
                if (e.packageName.equals(pkg) && added.add(pkg)) {
                    result.add(e);
                    break;
                }
            }
            if (result.size() >= 16) break;
        }
        for (AppEntry e : all) {
            if (result.size() >= 16) break;
            if (added.add(e.packageName)) result.add(e);
        }
        return result;
    }

    public static List<AppEntry> getFavorites(Context ctx) {
        if (!Prefs.isFavoritesSet(ctx)) return defaultFavorites(ctx);
        List<String> order = Prefs.getFavoritesOrdered(ctx);
        List<AppEntry> all = load(ctx);
        List<AppEntry> out = new ArrayList<>();
        for (String pkg : order) {
            for (AppEntry e : all) {
                if (e.packageName.equals(pkg)) {
                    out.add(e);
                    break;
                }
            }
        }
        return out;
    }

    public static AppEntry findByPackage(Context ctx, String pkg) {
        for (AppEntry e : load(ctx)) {
            if (e.packageName.equals(pkg)) return e;
        }
        return null;
    }

    public static boolean launch(Context ctx, AppEntry e) {
        if (e == null) return false;
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(new ComponentName(e.packageName, e.activityName));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(i);
            return true;
        } catch (Exception ex) {
            try {
                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(e.packageName);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(launch);
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    public static boolean launchPackage(Context ctx, String pkg) {
        if (pkg == null) return false;
        AppEntry e = findByPackage(ctx, pkg);
        if (e != null) return launch(ctx, e);
        try {
            Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(launch);
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static boolean launchCircleToSearch(Context ctx) {
        // 1) System assistant hook (most likely to trigger Circle to Search when configured)
        Intent[] system = {
                new Intent(Intent.ACTION_ASSIST),
                new Intent(Intent.ACTION_VOICE_COMMAND),
                new Intent(Intent.ACTION_SEARCH_LONG_PRESS)
        };
        for (Intent f : system) {
            try {
                Intent i = new Intent(f);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                ctx.startActivity(i);
                return true;
            } catch (Exception ignored) {}
        }

        // 2) Manufacturer / known AI select or Circle to Search packages
        if (launchAiSelect(ctx)) return true;

        // 3) Google assistant / Lens surfaces
        String[][] googleTargets = {
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.omnient.screenshot.ScreenshotActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.lens.LensExportedActivity"},
                {"com.google.android.apps.search.lens", "com.google.android.apps.search.lens.MainActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.assistant.assistant.MainActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.googlequicksearchbox.SearchActivity"}
        };
        for (String[] t : googleTargets) {
            try {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.setComponent(new ComponentName(t[0], t[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                ctx.startActivity(i);
                return true;
            } catch (Exception ignored) {}
        }

        // 4) Fallback voice/search actions
        try {
            Intent i = new Intent("com.google.android.googlequicksearchbox.action.VOICE_SEARCH");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(i);
            return true;
        } catch (Exception ignored) {}

        return false;
    }

    public static boolean launchAiSelect(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        String[] packages = {
                "com.samsung.android.app.smartselect",
                "com.samsung.android.smartcapture",
                "com.samsung.android.app.smartcapture",
                "com.samsung.android.app.intelligence",
                "com.samsung.android.visionintelligence",
                "com.samsung.android.app.aieditor",
                "com.zui.smartselect",
                "com.lenovo.smartselect",
                "com.lenovo.ai",
                "com.lenovo.vision",
                "com.lenovo.lsf.device",
                "com.zui.uiengine"
        };
        for (String pkg : packages) {
            try {
                Intent launch = pm.getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(launch);
                    return true;
                }
            } catch (Exception ignored) {}
        }
        for (AppEntry e : load(ctx)) {
            String label = e.label == null ? "" : e.label.toLowerCase(Locale.ROOT);
            String pkg = e.packageName.toLowerCase(Locale.ROOT);
            if (label.contains("circle to search") || label.contains("서클 투 서치") || label.contains("서클 검색")
                    || label.contains("ai select") || label.contains("ai 셀렉트") || label.contains("스마트 셀렉트")
                    || label.contains("smart select") || pkg.contains("smartselect") || pkg.contains("aiselect")
                    || pkg.contains("circle")) {
                if (launch(ctx, e)) return true;
            }
        }
        return false;
    }

    public static String appLabel(Context ctx, String pkg) {
        if (pkg == null) return "";
        try {
            PackageManager pm = ctx.getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            return pkg;
        }
    }
}
