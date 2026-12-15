package com.cleanmyvr.launcher;

import android.content.pm.PackageManager;
import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Runs commands as the ADB shell through Shizuku, an app that lends other apps the shell's rights.
 * Everything the launcher does has a normal way that needs no Shizuku (an intent, the accessibility service,
 * Android's installer). Shizuku only makes those ways faster and exact, so the launcher works with or without
 * it: each caller asks available() first and keeps its old code for when it says no.
 *
 * Needs the Shizuku API (libs/shizuku-api.jar), its provider (libs/shizuku-provider.jar) and the provider
 * element in AndroidManifest.xml. Uses API 12.2.0 because 13.x removed newProcess(), which is what runs a
 * command; Shizuku's server still has it (transaction 7 in moe.shizuku.server.IShizukuService).
 */
final class Shell {
    /** Shizuku's package. The TV/VR fork the launcher's notes point to uses the same name as the original. */
    static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final long CHECK_MS = 3000;
    private static long checkedAt;
    private static boolean ready;

    private Shell() { }

    /** The Shizuku service is running (any app can ask; no permission needed for this). */
    static boolean running() {
        try { return rikka.shizuku.Shizuku.pingBinder(); } catch (Throwable t) { return false; }
    }

    /**
     * Shizuku is running and this launcher is allowed to use it. Cached for a few seconds: the answer is
     * asked for on every Meta button press.
     */
    static boolean available() {
        long now = SystemClock.elapsedRealtime();
        if (now - checkedAt < CHECK_MS) return ready;
        checkedAt = now;
        try {
            boolean alive = rikka.shizuku.Shizuku.pingBinder();
            int perm = alive ? rikka.shizuku.Shizuku.checkSelfPermission() : -1;
            ready = alive && perm == PackageManager.PERMISSION_GRANTED;
            android.util.Log.i("CleanMyVrLauncher", "Shizuku: binder=" + alive + " permission=" + perm
                    + (ready ? " (shell commands on)" : ""));
        } catch (Throwable t) {
            android.util.Log.i("CleanMyVrLauncher", "Shizuku: not usable (" + t + ")");
            ready = false;
        }
        return ready;
    }

    /** Ask again at the next check (Shizuku just started or stopped, or the answer has changed). */
    static void forget() { checkedAt = 0; }

    /**
     * Shizuku hands its binder to the app a moment after the process starts, so the first check in onCreate
     * says no. Listen for it (and for it going away) and ask again next time.
     */
    static void watchBinder() {
        try {
            rikka.shizuku.Shizuku.addBinderReceivedListenerSticky(Shell::forget);
            rikka.shizuku.Shizuku.addBinderDeadListener(Shell::forget);
        } catch (Throwable ignored) { }
    }

    /** Shizuku runs, but this launcher isn't allowed yet: its own dialog can ask. */
    static boolean needsPermission() { return running() && !available(); }

    /** Shizuku shows its own "allow" dialog; the answer arrives in onRequestPermissionsResult(requestCode). */
    static void requestPermission(int requestCode) {
        try { rikka.shizuku.Shizuku.requestPermission(requestCode); } catch (Throwable ignored) { }
        forget();
    }

    /**
     * Run one shell command through Shizuku. Returns what it printed (normal output and errors together),
     * or null when Shizuku isn't there: the caller then uses its normal way.
     */
    static String exec(String command) {
        if (!available()) return null;
        java.lang.Process p = null;
        try {
            // Through sh, so pipes and redirection work; 2>&1 keeps one stream to read.
            p = rikka.shizuku.Shizuku.newProcess(new String[]{"sh", "-c", command + " 2>&1"}, null, null);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            try (InputStream in = p.getInputStream()) {
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) buf.write(b, 0, n);
            }
            p.waitFor();
            return buf.toString("UTF-8");
        } catch (Throwable t) {
            android.util.Log.w("CleanMyVrLauncher", "Shizuku couldn't run: " + command + " (" + t + ")");
            return null;
        } finally {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) { }
        }
    }

    /** The command ran and didn't print an error. */
    static boolean ok(String command) {
        String out = exec(command);
        return out != null && !out.contains("Error") && !out.contains("Exception") && !out.contains("Failure");
    }

    /** The profile (Android user) in use, or null when Shizuku can't tell. */
    static String currentUser() {
        String out = exec("am get-current-user");
        if (out == null) return null;
        String digits = out.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? null : digits;
    }
}
