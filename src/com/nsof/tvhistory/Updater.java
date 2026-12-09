package com.nsof.tvhistory;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Checks GitHub releases for a newer APK, downloads it and hands it to the system installer. */
final class Updater {

    private static final String RELEASES =
            "https://api.github.com/repos/korobcov/tvhistory/releases?per_page=30";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static final class Release {
        String version = "";
        String notes = "";
        String apkUrl = "";
    }

    interface Callback {
        /** null when already up to date; the releases together describe what is new. */
        void onResult(Release release, String notes);
    }

    private Updater() {}

    static String installedVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName == null ? "0" : pi.versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    static void check(final Context ctx, final Callback cb) {
        final String installed = installedVersion(ctx);
        new Thread(new Runnable() {
            @Override public void run() {
                Release best = null;
                final StringBuilder notes = new StringBuilder();
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(RELEASES).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(10000);
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    int code = c.getResponseCode();
                    if (code == 200) {
                        StringBuilder body = new StringBuilder();
                        BufferedReader r = new BufferedReader(
                                new InputStreamReader(c.getInputStream(), "UTF-8"));
                        String line;
                        while ((line = r.readLine()) != null) body.append(line);
                        r.close();
                        JSONArray list = new JSONArray(body.toString());
                        List<Release> newer = new ArrayList<>();
                        for (int i = 0; i < list.length(); i++) {
                            JSONObject o = list.optJSONObject(i);
                            if (o == null || o.optBoolean("draft") || o.optBoolean("prerelease")) continue;
                            Release rel = new Release();
                            rel.version = o.optString("tag_name", "").replaceFirst("^v", "");
                            rel.notes = plain(o.optString("body", ""));
                            JSONArray assets = o.optJSONArray("assets");
                            if (assets != null) {
                                for (int a = 0; a < assets.length(); a++) {
                                    JSONObject asset = assets.optJSONObject(a);
                                    if (asset == null) continue;
                                    String name = asset.optString("name", "");
                                    if (name.endsWith(".apk")) {
                                        rel.apkUrl = asset.optString("browser_download_url", "");
                                        break;
                                    }
                                }
                            }
                            if (!rel.version.isEmpty() && rel.apkUrl != null && !rel.apkUrl.isEmpty()
                                    && compare(rel.version, installed) > 0) {
                                newer.add(rel);
                            }
                        }
                        // The list arrives newest first; every release above the installed one is new.
                        for (int i = newer.size() - 1; i >= 0; i--) {
                            Release rel = newer.get(i);
                            if (rel.notes.isEmpty()) continue;
                            if (notes.length() > 0) notes.append("\n\n");
                            notes.append(rel.version).append('\n').append(rel.notes);
                        }
                        if (!newer.isEmpty()) best = newer.get(0);
                    }
                } catch (Exception ignored) {
                }
                final Release found = best;
                final String text = notes.toString();
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.onResult(found, text); }
                });
            }
        }, "update-check").start();
    }

    interface DownloadCallback {
        void onProgress(String status);
        void onDone(File apk);
        void onError(String message);
    }

    static void download(final Context ctx, final Release release, final DownloadCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection c = null;
                try {
                    MAIN.post(new Runnable() {
                        @Override public void run() { cb.onProgress(T.of("Скачиваю обновление…")); }
                    });
                    c = (HttpURLConnection) new URL(release.apkUrl).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(30000);
                    c.setInstanceFollowRedirects(true);
                    File out = new File(ctx.getCacheDir(), "update-" + release.version + ".apk");
                    InputStream in = c.getInputStream();
                    FileOutputStream fos = new FileOutputStream(out);
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.close();
                    in.close();
                    final File apk = out;
                    MAIN.post(new Runnable() {
                        @Override public void run() { cb.onDone(apk); }
                    });
                } catch (Exception e) {
                    final String message = e.getMessage() == null ? e.toString() : e.getMessage();
                    MAIN.post(new Runnable() {
                        @Override public void run() { cb.onError(message); }
                    });
                } finally {
                    if (c != null) c.disconnect();
                }
            }
        }, "update-download").start();
    }

    /** Allowed to hand an APK to the installer? Since Android 8 this is a per-app toggle. */
    static boolean canInstall(Context ctx) {
        if (android.os.Build.VERSION.SDK_INT < 26) return true;
        return ctx.getPackageManager().canRequestPackageInstalls();
    }

    /** Opens the system screen where the app is allowed to install updates. */
    static void requestInstallPermission(Context ctx) {
        if (android.os.Build.VERSION.SDK_INT < 26) return;
        Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + ctx.getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }

    /** Asks the system installer to take over; it shows its own confirmation. */
    @SuppressWarnings("deprecation")
    static void install(Context ctx, File apk) {
        Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + apk.getName());
        // ACTION_INSTALL_PACKAGE goes straight to the installer; plain VIEW may offer a chooser.
        Intent i = new Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri);
        i.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }

    private static int compare(String a, String b) {
        String[] x = a.split("[.-]");
        String[] y = b.split("[.-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int xi = i < x.length ? number(x[i]) : 0;
            int yi = i < y.length ? number(y[i]) : 0;
            if (xi != yi) return xi > yi ? 1 : -1;
        }
        return 0;
    }

    private static int number(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9].*$", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    /** Release bodies are markdown; on a TV they read better as plain text. */
    static String plain(String markdown) {
        if (markdown == null) return "";
        String text = markdown
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("\\*\\*(.+?)\\*\\*", "$1")
                .replaceAll("(?m)^\\s*-\\s+", "• ")
                .replaceAll("`", "")
                .replaceAll("\\r", "");
        return text.trim();
    }
}
