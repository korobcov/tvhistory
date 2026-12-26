package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The picture behind the launcher: user-selected local wallpaper or a cached themed online
 * background (Bing Photo of the Day, TMDB Cinema backdrops, or Wallhaven 1080p themes).
 */
final class Wallpaper {

    interface Callback {
        void onReady(Bitmap bmp);
    }

    private static final long ONLINE_TTL_MS = 6 * 60 * 60 * 1000L;
    private static final int MAX_W = 1920;
    private static final int MAX_H = 1080;
    private static final String UA = "Lura/0.8 (https://github.com/korobcov/lura)";
    private static final AtomicInteger TOKEN = new AtomicInteger();

    private Wallpaper() {}

    static File file(Context ctx) {
        File f = new File(new File(ctx.getFilesDir(), "wallpaper"), "bg.img");
        return f.isFile() ? f : null;
    }

    static boolean has(Context ctx) {
        return file(ctx) != null;
    }

    static File defaultFile(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        String theme = prefs.defaultBgTheme();
        if (Prefs.BG_NONE.equals(theme)) return null;
        File f = new File(new File(ctx.getFilesDir(), "wallpaper"), "default_" + theme + ".jpg");
        return f.isFile() && f.length() > 0 ? f : null;
    }

    static File activeFile(Context ctx) {
        File local = file(ctx);
        return local != null ? local : defaultFile(ctx);
    }

    static void apply(final android.app.Activity host, final android.widget.ImageView wallpaperView,
                      final android.view.View wallpaperScrim, final Prefs prefs) {
        if (wallpaperView == null) return;
        loadActive(host, new Callback() {
            @Override public void onReady(Bitmap bmp) {
                if (wallpaperView == null || host.isFinishing()) return;
                if (bmp == null) {
                    wallpaperView.setImageDrawable(null);
                    if (wallpaperScrim != null) wallpaperScrim.setVisibility(android.view.View.GONE);
                    return;
                }
                wallpaperView.setImageBitmap(bmp);
                if (wallpaperScrim != null) {
                    String dim = prefs.backdropDim();
                    int color = Prefs.DIM_LOW.equals(dim) ? 0x730E0E10
                            : Prefs.DIM_HIGH.equals(dim) ? 0xD90E0E10 : 0xB30E0E10;
                    wallpaperScrim.setBackgroundColor(color);
                    wallpaperScrim.setVisibility(android.view.View.VISIBLE);
                }
            }
        });
    }

    static void loadActive(final Context ctx, final Callback cb) {
        final int mine = TOKEN.incrementAndGet();
        Io.net(new Runnable() {
            @Override public void run() {
                File local = file(ctx);
                if (local != null) {
                    post(Io.MAIN, cb, mine, decodeFile(local));
                    return;
                }
                Prefs prefs = new Prefs(ctx);
                String theme = prefs.defaultBgTheme();
                if (Prefs.BG_NONE.equals(theme)) {
                    post(Io.MAIN, cb, mine, null);
                    return;
                }
                File cached = defaultFile(ctx);
                if (cached != null) {
                    post(Io.MAIN, cb, mine, decodeFile(cached));
                }
                boolean fresh = cached != null && !prefs.defaultBgForceRefresh()
                        && (System.currentTimeMillis() - cached.lastModified() < ONLINE_TTL_MS);
                if (fresh) return;

                Bitmap fetched = fetchThemeBitmap(ctx, prefs, theme);
                if (fetched != null) {
                    saveOnline(ctx, theme, fetched);
                    prefs.defaultBgForceRefresh(false);
                    post(Io.MAIN, cb, mine, fetched);
                } else if (cached == null) {
                    post(Io.MAIN, cb, mine, null);
                }
            }
        });
    }

    static boolean refreshOnlineSync(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        String theme = prefs.defaultBgTheme();
        if (Prefs.BG_NONE.equals(theme)) return false;
        Bitmap fetched = fetchThemeBitmap(ctx, prefs, theme);
        if (fetched == null) return false;
        saveOnline(ctx, theme, fetched);
        prefs.defaultBgForceRefresh(false);
        return true;
    }

    private static void post(Handler ui, final Callback cb, final int mine, final Bitmap bmp) {
        if (cb == null) return;
        ui.post(new Runnable() {
            @Override public void run() {
                if (TOKEN.get() == mine) cb.onReady(bmp);
            }
        });
    }

    /** Copies the picked picture in; the previous one is replaced. */
    static boolean save(Context ctx, InputStream in) {
        File dir = new File(ctx.getFilesDir(), "wallpaper");
        if (!dir.isDirectory() && !dir.mkdirs()) return false;
        File target = new File(dir, "bg.img");
        File tmp = new File(dir, "bg.tmp");
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            out.close();
            out = null;
            if (!tmp.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                return false;
            }
            return true;
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
            try { in.close(); } catch (Exception ignored) {}
        }
    }

    static void clear(Context ctx) {
        File f = file(ctx);
        if (f != null) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    static InputStream open(File f) throws Exception {
        return new FileInputStream(f);
    }

    private static void saveOnline(Context ctx, String theme, Bitmap bmp) {
        File dir = new File(ctx.getFilesDir(), "wallpaper");
        if (!dir.isDirectory() && !dir.mkdirs()) return;
        File target = new File(dir, "default_" + theme + ".jpg");
        File tmp = new File(dir, "default_" + theme + ".tmp");
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.flush();
            out.close();
            out = null;
            if (!tmp.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        } catch (Exception ignored) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
        }
    }

    private static Bitmap fetchThemeBitmap(Context ctx, Prefs prefs, String theme) {
        String url;
        if (Prefs.BG_CINEMA.equals(theme)) {
            return fetchCinema(ctx, prefs);
        } else if (Prefs.BG_BING.equals(theme)) {
            url = fetchBingUrl();
        } else {
            url = fetchWallhavenUrl(queryFor(theme));
        }
        return url == null ? null : downloadBitmap(url);
    }

    private static String queryFor(String theme) {
        if (Prefs.BG_NATURE.equals(theme)) return "nature";
        if (Prefs.BG_SPACE.equals(theme)) return "space";
        if (Prefs.BG_CITY.equals(theme)) return "cityscape";
        if (Prefs.BG_MOUNTAINS.equals(theme)) return "mountains";
        if (Prefs.BG_OCEAN.equals(theme)) return "ocean";
        if (Prefs.BG_MINIMAL.equals(theme)) return "minimalism";
        return "landscape";
    }

    private static String fetchBingUrl() {
        try {
            JSONObject root = getJson("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=ru-RU");
            JSONArray imgs = root == null ? null : root.optJSONArray("images");
            if (imgs == null || imgs.length() == 0) return null;
            JSONObject pick = imgs.getJSONObject(new Random().nextInt(imgs.length()));
            String base = pick.optString("urlbase", "");
            if (!base.isEmpty()) return "https://www.bing.com" + base + "_1920x1080.jpg";
            String u = pick.optString("url", "");
            return u.isEmpty() ? null : ("https://www.bing.com" + u);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String fetchWallhavenUrl(String query) {
        try {
            String url = "https://wallhaven.cc/api/v1/search?q=" + query
                    + "&categories=100&purity=100&atleast=1920x1080&ratios=16x9&sorting=toplist&page=1";
            JSONObject root = getJson(url);
            JSONArray data = root == null ? null : root.optJSONArray("data");
            if (data == null || data.length() == 0) return null;
            int limit = Math.min(data.length(), 16);
            JSONObject pick = data.getJSONObject(new Random().nextInt(limit));
            String path = pick.optString("path", "");
            return path.isEmpty() ? null : path;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Bitmap fetchCinema(Context ctx, Prefs prefs) {
        String key = prefs.tmdbKey();
        if (key.isEmpty()) key = TmdbKey.KEY;
        if (key == null || key.trim().isEmpty()) return null;
        for (String apiBase : Proxy.apiBases(prefs)) {
            try {
                String url = apiBase + "/trending/all/day?api_key=" + key.trim() + "&language=" + T.code();
                JSONObject root = getJson(url);
                JSONArray results = root == null ? null : root.optJSONArray("results");
                if (results == null || results.length() == 0) continue;
                int start = new Random().nextInt(results.length());
                String path = null;
                for (int i = 0; i < results.length(); i++) {
                    JSONObject item = results.getJSONObject((start + i) % results.length());
                    String bg = item.optString("backdrop_path", "");
                    if (!bg.isEmpty() && !"null".equals(bg)) {
                        path = bg;
                        break;
                    }
                }
                if (path == null) continue;
                for (String imgBase : Proxy.imageBases(prefs)) {
                    Bitmap bmp = downloadBitmap(imgBase + "/t/p/w1280" + path);
                    if (bmp != null) return bmp;
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static JSONObject getJson(String url) {
        try {
            String body = Http.get(url, 6000, 8000, java.util.Collections.singletonMap("User-Agent", UA));
            return body == null ? null : new JSONObject(body);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Bitmap downloadBitmap(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", UA);
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > 12 * 1024 * 1024) return null;
                bos.write(buf, 0, n);
            }
            in.close();
            return decodeBytes(bos.toByteArray());
        } catch (Exception ignored) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static Bitmap decodeFile(File f) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            opts.inSampleSize = sampleSize(opts.outWidth, opts.outHeight);
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap decodeBytes(byte[] data) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            opts.inSampleSize = sampleSize(opts.outWidth, opts.outHeight);
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int sampleSize(int w, int h) {
        int inSample = 1;
        while (w / inSample > MAX_W * 2 || h / inSample > MAX_H * 2) inSample *= 2;
        return inSample;
    }
}
