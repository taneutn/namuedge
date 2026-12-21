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

    private static final String CTS_TAG = "NamuCTS";

    public static boolean launchCircleToSearch(Context ctx) {
        return launchCircleToSearchWithReason(ctx) != null;
    }

    private static boolean hiddenApiExempted = false;

    private static String hiddenApiBypassError = "(not tried)";

    /** Exempt this process from hidden API restrictions so system-service reflection works (MiCTS approach). */
    private static boolean bypassHiddenApi() {
        if (hiddenApiExempted) return true;
        // 1) LSPosed HiddenApiBypass (Unsafe based, supports Android 9-17; stable against meta-reflection blocks)
        try {
            boolean ok = org.lsposed.hiddenapibypass.HiddenApiBypass.setHiddenApiExemptions("L");
            android.util.Log.i(CTS_TAG, "HiddenApiBypass.setHiddenApiExemptions -> " + ok);
            if (ok) {
                hiddenApiExempted = true;
                hiddenApiBypassError = "(none)";
                return true;
            }
            hiddenApiBypassError = "setHiddenApiExemptions returned false";
        } catch (Throwable t) {
            hiddenApiBypassError = t.toString();
            android.util.Log.e(CTS_TAG, "HiddenApiBypass failed", t);
        }
        // 2) Legacy double-reflection VMRuntime fallback
        try {
            java.lang.reflect.Method forName = Class.class.getDeclaredMethod("forName", String.class);
            java.lang.reflect.Method getDeclaredMethod = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
            Class<?> vmRuntimeClass = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
            java.lang.reflect.Method getRuntime = (java.lang.reflect.Method) getDeclaredMethod.invoke(vmRuntimeClass, "getRuntime", null);
            java.lang.reflect.Method setHiddenApiExemptions = (java.lang.reflect.Method) getDeclaredMethod.invoke(vmRuntimeClass, "setHiddenApiExemptions", new Class[]{String[].class});
            Object vmRuntime = getRuntime.invoke(null);
            setHiddenApiExemptions.invoke(vmRuntime, new Object[]{new String[]{"L"}});
            hiddenApiExempted = true;
            hiddenApiBypassError = "legacy VMRuntime fallback used";
            android.util.Log.i(CTS_TAG, "hidden API exemptions applied (legacy VMRuntime)");
            return true;
        } catch (Throwable t) {
            android.util.Log.e(CTS_TAG, "legacy hidden API exemption failed", t);
            return false;
        }
    }

    private static String describeMethods(Class<?> cls) {
        StringBuilder sb = new StringBuilder();
        try {
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (java.lang.reflect.Method m : cls.getMethods()) {
                if (!m.getName().contains("showSessionFromSession")) continue;
                String d = signatureOf(m);
                if (seen.add(d)) sb.append(d).append('\n');
            }
            try {
                for (java.lang.reflect.Executable e : org.lsposed.hiddenapibypass.HiddenApiBypass.getDeclaredMethods(cls)) {
                    if (!e.getName().contains("showSessionFromSession")) continue;
                    String d = signatureOf(e);
                    if (seen.add(d)) sb.append(d).append(" [via HiddenApiBypass]\n");
                }
            } catch (Throwable t) {
                sb.append("HiddenApiBypass list error: ").append(t).append('\n');
            }
            if (sb.length() == 0) sb.append("(no showSessionFromSession method visible)\n");
        } catch (Throwable t) {
            sb.append("method list error: ").append(t).append('\n');
        }
        return sb.toString();
    }

    private static String signatureOf(java.lang.reflect.Executable m) {
        StringBuilder sb = new StringBuilder();
        sb.append(m.getName()).append('(');
        Class<?>[] pt = m.getParameterTypes();
        for (int i = 0; i < pt.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(pt[i].getSimpleName());
        }
        sb.append(')');
        if (m instanceof java.lang.reflect.Method) sb.append(" : ").append(((java.lang.reflect.Method) m).getReturnType().getSimpleName());
        return sb.toString();
    }

    /**
     * Trigger Google's Circle to Search through the system voice-interaction service (omni entry point),
     * the same rootless mechanism used by MiCTS. Requires the Google app to be the default assistant.
     */
    public static boolean triggerOmniCircleToSearch() {
        long t0 = SystemClock.elapsedRealtime();
        try {
            boolean bypassOk = bypassHiddenApi();
            if (!bypassOk) android.util.Log.w(CTS_TAG, "continuing without confirmed hidden API exemption");
            Bundle bundle = new Bundle();
            bundle.putLong("invocation_time_ms", SystemClock.elapsedRealtime());
            bundle.putInt("omni.entry_point", 1);
            bundle.putBoolean("micts_trigger", true);
            Class<?> serviceManager = Class.forName("android.os.ServiceManager");
            IBinder vis = null;
            try {
                java.lang.reflect.Method getService = serviceManager.getMethod("getService", String.class);
                vis = (IBinder) getService.invoke(null, "voiceinteraction");
            } catch (Throwable reflErr) {
                android.util.Log.w(CTS_TAG, "ServiceManager.getService reflection failed, using HiddenApiBypass", reflErr);
                vis = (IBinder) org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(serviceManager, null, "getService", "voiceinteraction");
            }
            if (vis == null) {
                android.util.Log.w(CTS_TAG, "ServiceManager.getService(voiceinteraction) returned null");
                return false;
            }
            Class<?> iVimsClass = Class.forName("com.android.internal.app.IVoiceInteractionManagerService");
            Class<?> stub = Class.forName("com.android.internal.app.IVoiceInteractionManagerService$Stub");
            Object vims;
            try {
                vims = stub.getMethod("asInterface", IBinder.class).invoke(null, vis);
            } catch (Throwable reflErr) {
                android.util.Log.w(CTS_TAG, "Stub.asInterface reflection failed, using HiddenApiBypass", reflErr);
                vims = org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(stub, null, "asInterface", vis);
            }
            if (vims == null) {
                android.util.Log.w(CTS_TAG, "IVoiceInteractionManagerService.asInterface returned null");
                return false;
            }
            java.lang.reflect.Method chosen = null;
            for (java.lang.reflect.Method m : iVimsClass.getMethods()) {
                if (!m.getName().equals("showSessionFromSession")) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 4 && pt[0] == IBinder.class && pt[1] == Bundle.class
                        && pt[2] == int.class && pt[3] == String.class) {
                    chosen = m;
                    break;
                }
                if (pt.length == 3 && pt[0] == IBinder.class && pt[1] == Bundle.class
                        && pt[2] == int.class) {
                    chosen = m;
                }
            }
            Object r = null;
            if (chosen != null) {
                if (chosen.getParameterTypes().length == 4) {
                    r = chosen.invoke(vims, null, bundle, 7, "hyperOS_home");
                } else {
                    r = chosen.invoke(vims, null, bundle, 7);
                }
                android.util.Log.i(CTS_TAG, "showSessionFromSession via reflection " + chosen + " returned " + r);
            } else {
                android.util.Log.w(CTS_TAG, "showSessionFromSession not visible via reflection; trying HiddenApiBypass.invoke. Methods:\n" + describeMethods(iVimsClass));
                String[] argSets = new String[]{"4", "3"};
                for (String set : argSets) {
                    try {
                        if ("4".equals(set)) {
                            r = org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(iVimsClass, vims,
                                    "showSessionFromSession", null, bundle, 7, "hyperOS_home");
                        } else {
                            r = org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(iVimsClass, vims,
                                    "showSessionFromSession", null, bundle, 7);
                        }
                        android.util.Log.i(CTS_TAG, "showSessionFromSession via HiddenApiBypass(" + set + "-arg) returned " + r);
                        break;
                    } catch (NoSuchMethodException nsme) {
                        android.util.Log.w(CTS_TAG, "HiddenApiBypass invoke " + set + "-arg: no such method");
                    }
                }
            }
            boolean ok = Boolean.TRUE.equals(r);
            android.util.Log.i(CTS_TAG, "showSessionFromSession result=" + r + " ok=" + ok
                    + " (sdk=" + android.os.Build.VERSION.SDK_INT + ", " + (SystemClock.elapsedRealtime() - t0) + "ms)");
            return ok;
        } catch (java.lang.reflect.InvocationTargetException ite) {
            Throwable cause = ite.getCause() != null ? ite.getCause() : ite;
            android.util.Log.e(CTS_TAG, "showSessionFromSession threw " + cause, cause);
            return false;
        } catch (Throwable t) {
            android.util.Log.e(CTS_TAG, "triggerOmniCircleToSearch failed", t);
            return false;
        }
    }

    private static String secureSetting(Context ctx, String key) {
        try {
            String v = android.provider.Settings.Secure.getString(ctx.getContentResolver(), key);
            return v == null ? "(null)" : v;
        } catch (Throwable t) {
            return "(error: " + t + ")";
        }
    }

    /** Builds a human-readable diagnostic report for Circle to Search on this device. */
    public static String buildCircleToSearchDiagnostics(Context ctx, String lastResult) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append("SDK: ").append(android.os.Build.VERSION.SDK_INT).append(" (")
                    .append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL).append(")\n");
            String gv = "?";
            try {
                android.content.pm.PackageInfo pi = ctx.getPackageManager().getPackageInfo("com.google.android.googlequicksearchbox", 0);
                gv = pi.versionName + " (" + pi.getLongVersionCode() + ")";
            } catch (Throwable t) { gv = "not found"; }
            sb.append("Google app: ").append(gv).append('\n');
            String assistantRole = "(skipped)";
            try {
                android.app.role.RoleManager rm = (android.app.role.RoleManager) ctx.getSystemService(Context.ROLE_SERVICE);
                if (rm != null) assistantRole = "isRoleHeld(caller)=" + rm.isRoleHeld(android.app.role.RoleManager.ROLE_ASSISTANT);
            } catch (Throwable t) { assistantRole = "(error " + t + ")"; }
            sb.append("ASSISTANT role (caller check): ").append(assistantRole).append('\n');
            sb.append("secure assistant: ").append(secureSetting(ctx, "assistant")).append('\n');
            sb.append("secure voice_interaction_service: ").append(secureSetting(ctx, "voice_interaction_service")).append('\n');
            boolean visNull = true;
            String methods = "(not inspected)";
            try {
                bypassHiddenApi();
                Class<?> sm = Class.forName("android.os.ServiceManager");
                IBinder vis = (IBinder) sm.getMethod("getService", String.class).invoke(null, "voiceinteraction");
                visNull = vis == null;
                Class<?> iVimsClass = Class.forName("com.android.internal.app.IVoiceInteractionManagerService");
                methods = describeMethods(iVimsClass);
            } catch (Throwable t) {
                methods = "inspect error: " + t;
            }
            sb.append("voiceinteraction binder: ").append(visNull ? "null" : "ok").append('\n');
            sb.append("hiddenApiExempted: ").append(hiddenApiExempted).append('\n');
            sb.append("showSessionFromSession methods:\n").append(methods);
            sb.append("last trigger result: ").append(lastResult == null ? "(not run)" : lastResult).append('\n');
            sb.append("\n※ Google 앱이 기본 디지털 어시스턴트여야 하며, logcat 태그 NamuCTS에서 상세 오류를 확인할 수 있습니다.");
        } catch (Throwable t) {
            sb.append("diagnostics error: ").append(t);
        }
        return sb.toString();
    }

    public static String launchCircleToSearchWithReason(Context ctx) {
        // 0) Google Circle to Search via system voice-interaction (MiCTS omni trigger), retry while VIS binds
        for (int attempt = 1; attempt <= 4; attempt++) {
            if (triggerOmniCircleToSearch()) return "omni(VIMS)";
            if (attempt < 4) {
                try { Thread.sleep(150); } catch (InterruptedException ignored) {}
            }
        }
        android.util.Log.w(CTS_TAG, "omni(VIMS) trigger failed after retries, falling back to intents");

        // 1) Manufacturer / known Circle to Search or AI select packages
        String pkg = launchAiSelectWithReason(ctx);
        if (pkg != null) { android.util.Log.i(CTS_TAG, "fallback launchAiSelect: " + pkg); return pkg; }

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
                String r = t[0] + "/" + t[1].substring(t[1].lastIndexOf('.') + 1);
                android.util.Log.i(CTS_TAG, "fallback activity: " + r);
                return r;
            } catch (Exception e) {
                android.util.Log.d(CTS_TAG, "target not launchable: " + t[0] + "/" + t[1] + " : " + e);
            }
        }

        // 2.5) Google-package assistant hook
        try {
            Intent ga = new Intent(Intent.ACTION_ASSIST);
            ga.setPackage("com.google.android.googlequicksearchbox");
            ga.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(ga);
            android.util.Log.i(CTS_TAG, "fallback google.assist");
            return "google.assist";
        } catch (Exception e) {
            android.util.Log.w(CTS_TAG, "google.assist failed: " + e);
        }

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
                android.util.Log.i(CTS_TAG, "fallback intent: " + f.getAction());
                return f.getAction();
            } catch (Exception e) {
                android.util.Log.w(CTS_TAG, "intent failed " + f.getAction() + " : " + e);
            }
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
