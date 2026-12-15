package com.cleanmyvr.launcher;

import android.webkit.CookieManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Tiny HTTP helpers (background threads only). */
final class Http {
    interface Progress { void update(long done, long total); }

    /** The page needs a human check (Cloudflare captcha). Open [url] in the in-app browser. */
    static final class ChallengeException extends Exception {
        final String url;
        ChallengeException(String url) {
            super("APKMirror asked for a captcha check");
            this.url = url;
        }
    }

    /** WebView's own user agent; APKMirror cookies are tied to it. Set once in MainActivity. */
    static volatile String webUserAgent;

    private static boolean isApkMirror(String url) {
        try {
            String h = new URL(url).getHost();
            return h != null && h.toLowerCase(Locale.ROOT).endsWith("apkmirror.com");
        } catch (Exception e) {
            return false;
        }
    }

    static boolean isChallengeBody(String body) {
        if (body == null) return false;
        String b = body.toLowerCase(Locale.ROOT);
        return b.contains("just a moment") || b.contains("enable javascript and cookies to continue")
                || b.contains("challenge-platform") || b.contains("cf-chl")
                || b.contains("attention required! | cloudflare");
    }

    private static boolean isChallengeHeader(HttpURLConnection c) {
        try {
            String m = c.getHeaderField("cf-mitigated");
            return m != null && m.toLowerCase(Locale.ROOT).contains("challenge");
        } catch (Exception e) {
            return false;
        }
    }

    private static void saveCookies(HttpURLConnection c, String url) {
        if (!isApkMirror(url)) return;
        try {
            CookieManager cm = CookieManager.getInstance();
            for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet())
                if ("set-cookie".equalsIgnoreCase(e.getKey()) && e.getValue() != null)
                    for (String v : e.getValue()) cm.setCookie(url, v);
        } catch (Throwable ignored) { }
    }

    static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[32 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return bo.toByteArray();
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15_000);
        c.setReadTimeout(30_000);
        c.setInstanceFollowRedirects(true);
        boolean am = isApkMirror(url);
        c.setRequestProperty("User-Agent", am && webUserAgent != null ? webUserAgent : "CleanMyVR-Launcher");
        c.setRequestProperty("Accept", "application/json");
        if (am) {
            try {
                // Cookies solved in the captcha browser (cf_clearance) apply to these requests.
                String ck = CookieManager.getInstance().getCookie(url);
                if (ck != null && !ck.isEmpty()) c.setRequestProperty("Cookie", ck);
            } catch (Throwable ignored) { }
        }
        return c;
    }

    static String getText(String url) throws IOException {
        HttpURLConnection c = open(url);
        try {
            int code = c.getResponseCode();
            if (code == 403 || code == 429) throw new IOException("Rate limited by the server, try again later");
            if (code != 200) throw new IOException("HTTP " + code + " for " + url);
            try (InputStream in = c.getInputStream()) { return new String(read(in), "UTF-8"); }
        } finally {
            c.disconnect();
        }
    }

    /** Reads a short error page to tell a Cloudflare captcha from a normal error. */
    private static String errorSnippet(HttpURLConnection c) {
        try (InputStream in = c.getErrorStream()) {
            if (in == null) return "";
            byte[] buf = new byte[16 * 1024];
            int n = in.read(buf);
            return n > 0 ? new String(buf, 0, n, "UTF-8") : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** A web page (HTML), e.g. APKMirror's release pages. */
    static String getPage(String url) throws Exception {
        HttpURLConnection c = open(url);
        c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        try {
            int code = c.getResponseCode();
            if (code != 200) {
                String body = errorSnippet(c);
                if (isChallengeBody(body) || isChallengeHeader(c)) throw new ChallengeException(url);
                if (code == 403 || code == 429) throw new IOException("Rate limited by the server, try again later");
                throw new IOException("HTTP " + code + " for " + url);
            }
            saveCookies(c, url);
            try (InputStream in = c.getInputStream()) { return new String(read(in), "UTF-8"); }
        } finally {
            c.disconnect();
        }
    }

    static JSONObject getObject(String url) throws Exception { return new JSONObject(getText(url)); }

    static JSONArray getArray(String url) throws Exception { return new JSONArray(getText(url)); }

    /** Download to a file, following redirects (GitHub release assets redirect to a CDN). */
    static void download(String url, File dest, Progress p) throws Exception {
        HttpURLConnection c = open(url);
        c.setRequestProperty("Accept", "application/octet-stream");
        try {
            int code = c.getResponseCode();
            if (code != 200) {
                String body = errorSnippet(c);
                if (isChallengeBody(body) || isChallengeHeader(c)) throw new ChallengeException(url);
                throw new IOException("Download failed (HTTP " + code + ")");
            }
            saveCookies(c, url);
            long total = c.getContentLengthLong(), done = 0, lastReport = 0;
            //noinspection ResultOfMethodCallIgnored
            dest.getParentFile().mkdirs();
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    done += n;
                    if (p != null && done - lastReport > 256 * 1024) {
                        lastReport = done;
                        p.update(done, total);
                    }
                }
            }
            if (p != null) p.update(done, total);
        } finally {
            c.disconnect();
        }
    }
}
