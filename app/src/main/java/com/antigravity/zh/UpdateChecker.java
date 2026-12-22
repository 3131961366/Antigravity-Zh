package com.antigravity.zh;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 从 GitHub 仓库最新 Release 读取版本号，与当前模块版本比较。
 * 接口：GET https://api.github.com/repos/wangyuting8213/Antigravity-Zh/releases/latest
 */
final class UpdateChecker {
    static final String REPO_URL = "https://github.com/wangyuting8213/Antigravity-Zh";
    static final String RELEASES_LATEST_URL = REPO_URL + "/releases/latest";
    private static final String API_URL =
            "https://api.github.com/repos/wangyuting8213/Antigravity-Zh/releases/latest";
    private static final int TIMEOUT_MS = 8000;

    interface Callback {
        void onResult(Result result);
    }

    static final class Result {
        boolean ok;
        boolean hasUpdate;
        String currentVersion = "";
        String latestTag = "";
        String latestVersion = "";
        String releaseUrl = RELEASES_LATEST_URL;
        String error = "";
    }

    private UpdateChecker() {}

    static String currentVersion(Context c) {
        try {
            PackageInfo info = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return info.versionName == null ? "0" : info.versionName;
        } catch (Throwable t) {
            return "0";
        }
    }

    static void check(final Context context, final Callback callback) {
        final Context app = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        final String current = currentVersion(app);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Result r = doCheck(current);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onResult(r);
                    }
                });
            }
        }, "UpdateChecker").start();
    }

    private static Result doCheck(String current) {
        // 优先走网页端 releases/latest 的 302 重定向（不消耗 GitHub API 配额，避免共享出口 IP 触发 403 限流）
        Throwable webError = null;
        try {
            return checkByWebRedirect(current);
        } catch (Throwable t) {
            webError = t;
        }
        // 回退：GitHub REST API
        try {
            return checkByApi(current);
        } catch (Throwable t) {
            Result r = new Result();
            r.currentVersion = current;
            r.ok = false;
            r.error = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            if (webError != null) r.error = r.error + " / web: " + webError.getMessage();
            return r;
        }
    }

    /** GET https://github.com/<owner>/<repo>/releases/latest 不跟随重定向，从 Location 解析 tag。 */
    private static Result checkByWebRedirect(String current) throws Exception {
        Result r = new Result();
        r.currentVersion = current;
        HttpURLConnection conn = null;
        try {
            URL url = new URL(RELEASES_LATEST_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "text/html");
            conn.setRequestProperty("Cache-Control", "no-cache");
            conn.setRequestProperty("User-Agent", "Antigravity-Zh/" + current);
            int code = conn.getResponseCode();
            String tag = "";
            String location = conn.getHeaderField("Location");
            if (location == null) location = "";
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                tag = parseTagFromUrl(location);
            } else if (code == 200) {
                // 某些网络环境会直接返回页面：从最终 URL 或正文中解析
                tag = parseTagFromUrl(conn.getURL().toString());
                if (tag.isEmpty()) {
                    InputStream in = conn.getInputStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    in.close();
                    tag = parseTagFromHtml(new String(out.toByteArray(), StandardCharsets.UTF_8));
                }
            } else {
                throw new IllegalStateException("HTTP " + code);
            }
            if (tag.isEmpty()) throw new IllegalStateException("未解析到版本标签");
            r.latestTag = tag;
            r.latestVersion = normalizeVersion(tag);
            r.releaseUrl = location.startsWith("http") ? location
                    : (REPO_URL + "/releases/tag/" + tag);
            r.hasUpdate = compareVersions(r.latestVersion, current) > 0;
            r.ok = true;
            return r;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String parseTagFromUrl(String url) {
        if (url == null) return "";
        int idx = url.indexOf("/releases/tag/");
        if (idx < 0) return "";
        String tag = url.substring(idx + "/releases/tag/".length());
        int q = tag.indexOf('?');
        if (q >= 0) tag = tag.substring(0, q);
        int h = tag.indexOf('#');
        if (h >= 0) tag = tag.substring(0, h);
        return tag.trim();
    }

    private static String parseTagFromHtml(String html) {
        if (html == null) return "";
        int idx = html.indexOf("/releases/tag/");
        if (idx < 0) return "";
        int start = idx + "/releases/tag/".length();
        int end = start;
        while (end < html.length()) {
            char c = html.charAt(end);
            if (c == '"' || c == '\'' || c == '<' || c == '?' || c == '#' || c == ' ') break;
            end++;
        }
        return html.substring(start, end).trim();
    }

    private static Result checkByApi(String current) throws Exception {
        Result r = new Result();
        r.currentVersion = current;
        HttpURLConnection conn = null;
        try {
            URL url = new URL(API_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "Antigravity-Zh/" + current);
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new IllegalStateException("HTTP " + code);
            }
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            JSONObject obj = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            String tag = obj.optString("tag_name", "").trim();
            String html = obj.optString("html_url", "").trim();
            r.latestTag = tag;
            r.latestVersion = normalizeVersion(tag);
            if (html.startsWith("http")) r.releaseUrl = html;
            r.hasUpdate = compareVersions(r.latestVersion, current) > 0;
            r.ok = true;
            return r;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    static String normalizeVersion(String v) {
        if (v == null) return "";
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        return s;
    }

    /** 比较版本号（支持 1.7 / 1.7.1 / 1.7.1.2，按数字段比较）；a &gt; b 返回正数。 */
    static int compareVersions(String a, String b) {
        int[] pa = parse(a);
        int[] pb = parse(b);
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int x = i < pa.length ? pa[i] : 0;
            int y = i < pb.length ? pb[i] : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    private static int[] parse(String v) {
        String s = normalizeVersion(v);
        if (s.isEmpty()) return new int[]{0};
        String[] parts = s.split("[^0-9]+");
        int[] nums = new int[parts.length];
        int count = 0;
        for (String p : parts) {
            if (p.isEmpty()) continue;
            int value = 0;
            try { value = Integer.parseInt(p); } catch (Throwable ignored) {}
            nums[count++] = value;
        }
        if (count == 0) return new int[]{0};
        int[] out = new int[count];
        System.arraycopy(nums, 0, out, 0, count);
        return out;
    }
}
