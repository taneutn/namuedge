package com.taneutn.edgepanel;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class UpdateChecker {

    public static final String GITHUB_REPO = "taneutn/edge-panel";

    public static class ReleaseInfo {
        public String tag = "";
        public String version = "";
        public String notes = "";
        public String apkUrl = "";
        public String htmlUrl = "";
    }

    public interface Callback {
        void onResult(ReleaseInfo info, String error);
    }

    private UpdateChecker() {}

    public static String currentVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName == null ? "1.0.0" : pi.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    public static void check(final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://api.github.com/repos/" + GITHUB_REPO + "/releases/latest");
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "EdgePanel-App");
                int code = conn.getResponseCode();
                if (code == 404) {
                    main.post(() -> cb.onResult(null, "아직 공개된 릴리스가 없습니다."));
                    return;
                }
                if (code < 200 || code >= 300) {
                    main.post(() -> cb.onResult(null, "업데이트 서버 응답 오류 (" + code + ")"));
                    return;
                }
                StringBuilder sb = new StringBuilder();
                try (InputStream is = conn.getInputStream();
                     BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                }
                JSONObject obj = new JSONObject(sb.toString());
                ReleaseInfo info = new ReleaseInfo();
                info.tag = obj.optString("tag_name", "");
                info.version = info.tag.startsWith("v") || info.tag.startsWith("V") ? info.tag.substring(1) : info.tag;
                info.notes = obj.optString("body", "");
                info.htmlUrl = obj.optString("html_url", "");
                JSONArray assets = obj.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a == null) continue;
                        String name = a.optString("name", "");
                        if (name.toLowerCase().endsWith(".apk")) {
                            info.apkUrl = a.optString("browser_download_url", "");
                            break;
                        }
                    }
                }
                main.post(() -> cb.onResult(info, null));
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                main.post(() -> cb.onResult(null, msg));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }, "edgepanel-update-check").start();
    }

    public static boolean isNewer(String latest, String current) {
        if (latest == null || current == null) return false;
        int[] l = parse(latest);
        int[] c = parse(current);
        int n = Math.max(l.length, c.length);
        for (int i = 0; i < n; i++) {
            int lv = i < l.length ? l[i] : 0;
            int cv = i < c.length ? c[i] : 0;
            if (lv > cv) return true;
            if (lv < cv) return false;
        }
        return false;
    }

    private static int[] parse(String v) {
        String clean = v.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) clean = clean.substring(1);
        String[] parts = clean.split("[^0-9]+");
        int count = 0;
        for (String p : parts) if (!p.isEmpty()) count++;
        int[] out = new int[Math.max(1, count)];
        int idx = 0;
        for (String p : parts) {
            if (p.isEmpty()) continue;
            try { out[idx++] = Integer.parseInt(p); } catch (Exception e) { out[idx++] = 0; }
        }
        return out;
    }

    public static void openDownload(Context ctx, ReleaseInfo info) {
        String url = info != null && info.apkUrl != null && !info.apkUrl.isEmpty() ? info.apkUrl
                : (info != null ? info.htmlUrl : "");
        if (url == null || url.isEmpty()) return;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception ignored) {}
    }
}
