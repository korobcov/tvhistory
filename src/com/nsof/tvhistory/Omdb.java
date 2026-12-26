package com.nsof.tvhistory;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.URLEncoder;

/**
 * IMDb, Rotten Tomatoes and Metacritic ratings from OMDb. Answers are kept in the app's files
 * directory, not the cache: a rating changes rarely, and the cache may be wiped by the system
 * between launches.
 */
final class Omdb {

    interface Callback {
        void onResult(String ratings);
    }

    private static final String HOST = "https://www.omdbapi.com/";

    private Omdb() {}

    static boolean enabled(Context ctx) {
        return !new Prefs(ctx).omdbKey().isEmpty();
    }

    /** "imdb=7.9|rt=92%|meta=74", or null when nothing was found. */
    static void ratings(final Context ctx, final String title, final String year,
                        final boolean series, final Callback cb) {
        final String key = new Prefs(ctx).omdbKey();
        if (key.isEmpty() || title == null || title.isEmpty()) {
            cb.onResult(null);
            return;
        }
        final File cache = cacheFile(ctx, title, year);
        String cached = read(cache);
        if (cached != null) {
            // A file in an older format has no "=" pairs; treat it as missing and ask again.
            boolean valid = cached.isEmpty() || cached.indexOf('=') > 0;
            if (valid) {
                cb.onResult(cached.isEmpty() ? null : cached);
                return;
            }
        }
        Io.net(new Runnable() {
            @Override public void run() {
                final String line = fetch(key, title, year, series, new Prefs(ctx));
                write(cache, line == null ? "" : line);
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(line); }
                });
            }
        });
    }

    private static String fetch(String key, String title, String year, boolean series, Prefs prefs) {
        String found = fetchOnce(key, title, year, series, prefs);
        // A series' first-air year and the one OMDb stores may differ; the title alone still finds it.
        if (found == null && year != null && year.length() >= 4) {
            found = fetchOnce(key, title, null, series, prefs);
        }
        return found;
    }

    private static String fetchOnce(String key, String title, String year, boolean series, Prefs prefs) {
        try {
            String url = HOST + "?apikey=" + URLEncoder.encode(key, "UTF-8")
                    + "&t=" + URLEncoder.encode(title, "UTF-8")
                    + (year != null && year.length() >= 4 ? "&y=" + URLEncoder.encode(year.substring(0, 4), "UTF-8") : "")
                    + "&type=" + (series ? "series" : "movie");
            String body = Http.get(url, 8000, 8000, null);
            if (body == null) return null;
            return parse(new JSONObject(body), prefs);
        } catch (Exception e) {
            return null;
        }
    }

    private static String parse(JSONObject o, Prefs prefs) {
        if (o == null || !"True".equals(o.optString("Response"))) return null;
        StringBuilder out = new StringBuilder();
        JSONArray ratings = o.optJSONArray("Ratings");
        if (ratings != null) {
            for (int i = 0; i < ratings.length(); i++) {
                JSONObject r = ratings.optJSONObject(i);
                if (r == null) continue;
                String source = r.optString("Source", "");
                String value = r.optString("Value", "");
                if (value.isEmpty()) continue;
                String label;
                if (source.startsWith("Internet Movie")) {
                    if (!prefs.showImdb()) continue;
                    label = "imdb";
                } else if (source.startsWith("Rotten")) {
                    if (!prefs.showRt()) continue;
                    label = "rt";
                } else if (source.startsWith("Metacritic")) {
                    if (!prefs.showMeta()) continue;
                    label = "meta";
                } else continue;
                if (value.endsWith("/10")) value = value.substring(0, value.length() - 3);
                else if (value.endsWith("/100")) value = value.substring(0, value.length() - 4);
                if (out.length() > 0) out.append('|');
                out.append(label).append('=').append(value);
            }
        }
        String meta = o.optString("Metascore", "");
        if (prefs.showMeta() && !meta.isEmpty() && !meta.equals("N/A") && out.indexOf("meta=") < 0) {
            if (out.length() > 0) out.append('|');
            out.append("meta=").append(meta);
        }
        return out.length() == 0 ? null : out.toString();
    }

    private static File cacheFile(Context ctx, String title, String year) {
        String name = title.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-")
                + "-" + (year == null ? "" : year.substring(0, Math.min(4, year.length())));
        return new File(new File(ctx.getFilesDir(), "ratings"), name + ".txt");
    }

    private static String read(File file) {
        if (!file.isFile()) return null;
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            byte[] buf = new byte[(int) file.length()];
            int n = in.read(buf);
            return new String(buf, 0, Math.max(0, n), "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    private static void write(File file, String text) {
        File dir = file.getParentFile();
        if (dir != null && !dir.isDirectory()) dir.mkdirs();
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file);
            out.write(text.getBytes("UTF-8"));
        } catch (Exception ignored) {
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
        }
    }
}
