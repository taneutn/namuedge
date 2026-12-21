package com.taneutn.edgepanel;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.IBinder;
import android.os.SystemClock;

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
        List<AppEntry> layout = getFavoritesLayout(ctx);
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry e : layout) if (e != null) out.add(e);
        return out;
    }

    /** Favorites in panel cell order. null entries are intentional empty cells. */
    public static List<AppEntry> getFavoritesLayout(Context ctx) {
        if (!Prefs.isFavoritesSet(ctx)) return new ArrayList<>(defaultFavorites(ctx));
        List<String> order = Prefs.getFavoritesOrdered(ctx);
        List<AppEntry> all = load(ctx);
        List<AppEntry> out = new ArrayList<>();
        for (String pkg : order) {
            if (pkg == null || pkg.isEmpty() || Prefs.FAVORITES_GAP.equals(pkg)) {
                out.add(null);
                continue;
            }
            boolean found = false;
            for (AppEntry e : all) {
                if (e.packageName.equals(pkg)) {
                    out.add(e);
                    found = true;
                    break;
                }
            }
            if (!found) out.add(null);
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
        return launchCircleToSearchWithReason(ctx) != null;
    }

    /** Exempt this process from hidden API restrictions so system-service reflection works (MiCTS approach). */
    private static void bypassHiddenApi() {
        try {
            java.lang.reflect.Method forName = Class.class.getDeclaredMethod("forName", String.class);
            java.lang.reflect.Method getDeclaredMethod = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
            Class<?> vmRuntimeClass = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
            java.lang.reflect.Method getRuntime = (java.lang.reflect.Method) getDeclaredMethod.invoke(vmRuntimeClass, "getRuntime", null);
            java.lang.reflect.Method setHiddenApiExemptions = (java.lang.reflect.Method) getDeclaredMethod.invoke(vmRuntimeClass, "setHiddenApiExemptions", new Class[]{String[].class});
            Object vmRuntime = getRuntime.invoke(null);
            setHiddenApiExemptions.invoke(vmRuntime, new Object[]{new String[]{"L"}});
        } catch (Throwable ignored) {}
    }

    /**
     * Trigger Google's Circle to Search through the system voice-interaction service (omni entry point),
     * the same rootless mechanism used by MiCTS. Requires the Google app to be the default assistant.
     */
    public static boolean triggerOmniCircleToSearch() {
        try {
            bypassHiddenApi();
            Bundle bundle = new Bundle();
            bundle.putLong("invocation_time_ms", SystemClock.elapsedRealtime());
            bundle.putInt("omni.entry_point", 1);
            bundle.putBoolean("micts_trigger", true);
            Class<?> serviceManager = Class.forName("android.os.ServiceManager");
            java.lang.reflect.Method getService = serviceManager.getMethod("getService", String.class);
            IBinder vis = (IBinder) getService.invoke(null, "voiceinteraction");
            if (vis == null) return false;
            Class<?> iVimsClass = Class.forName("com.android.internal.app.IVoiceInteractionManagerService");
            Class<?> stub = Class.forName("com.android.internal.app.IVoiceInteractionManagerService$Stub");
            Object vims = stub.getMethod("asInterface", IBinder.class).invoke(null, vis);
            if (vims == null) return false;
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                java.lang.reflect.Method m = iVimsClass.getMethod("showSessionFromSession",
                        IBinder.class, Bundle.class, int.class, String.class);
                Object r = m.invoke(vims, null, bundle, 7, "hyperOS_home");
                return Boolean.TRUE.equals(r);
            } else {
                java.lang.reflect.Method m = iVimsClass.getMethod("showSessionFromSession",
                        IBinder.class, Bundle.class, int.class);
                Object r = m.invoke(vims, null, bundle, 7);
                return Boolean.TRUE.equals(r);
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String launchCircleToSearchWithReason(Context ctx) {
        // 0) Google Circle to Search via system voice-interaction (MiCTS omni trigger)
        if (triggerOmniCircleToSearch()) return "omni(VIMS)";

        // 1) Manufacturer / known Circle to Search or AI select packages
        String pkg = launchAiSelectWithReason(ctx);
        if (pkg != null) return pkg;

        // 2) Google Circle to Search / Lens specific surfaces
        String[][] googleTargets = {
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.omnient.screenshot.ScreenshotActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.omnient.OmnientActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.omnient.lens.OmnientLensActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.assistant.surfaces.voice.VoiceActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.googleapp.search.srp.GoogleSearchActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.omnient.entrypoint.OmnientEntrypointActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.lens.LensExportedActivity"},
                {"com.google.android.googlequicksearchbox", "com.google.android.apps.search.lens.LensActivity"},
                {"com.google.android.apps.search.lens", "com.google.android.apps.search.lens.MainActivity"}
        };
        for (String[] t : googleTargets) {
            try {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.setComponent(new ComponentName(t[0], t[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                ctx.startActivity(i);
                return t[0] + "/" + t[1].substring(t[1].lastIndexOf('.') + 1);
            } catch (Exception ignored) {}
        }

        // 2.5) Google-package assistant hook
        try {
            Intent ga = new Intent(Intent.ACTION_ASSIST);
            ga.setPackage("com.google.android.googlequicksearchbox");
            ga.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(ga);
            return "google.assist";
        } catch (Exception ignored) {}

        // 3) System assistant hook
        Intent[] system = {
                new Intent(Intent.ACTION_SEARCH_LONG_PRESS),
                new Intent(Intent.ACTION_ASSIST),
                new Intent(Intent.ACTION_VOICE_COMMAND)
        };
        for (Intent f : system) {
            try {
                Intent i = new Intent(f);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                ctx.startActivity(i);
                return f.getAction();
            } catch (Exception ignored) {}
        }

        return null;
    }

    public static boolean launchAiSelect(Context ctx) {
        return launchAiSelectWithReason(ctx) != null;
    }

    public static String launchAiSelectWithReason(Context ctx) {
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
                "com.zui.uiengine",
                "com.lenovo.screenshot",
                "com.zui.screenshot",
                "com.lenovo.menu_assistant"
        };
        for (String pkg : packages) {
            try {
                Intent launch = pm.getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(launch);
                    return pkg;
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
                if (launch(ctx, e)) return e.packageName;
            }
        }
        return null;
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
