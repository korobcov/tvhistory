package com.nsof.tvhistory;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Posters and descriptions from TMDB, looked up by the title the TV provider gives us. */
final class Tmdb {

    static final String IMG = "https://image.tmdb.org/t/p/w342";
    private static final String API = "https://api.themoviedb.org/3";
    private static String key(android.content.Context ctx) { return new Prefs(ctx).tmdbKey(); }

    /** Answers TMDB gives for the configured key: 1 when it works, 0 when rejected. */
    static boolean checkKey(android.content.Context ctx) {
        java.net.HttpURLConnection c = null;
        try {
            String url = API + "/configuration?api_key=" + key(ctx);
            c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            return c.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, JSONObject> CACHE =
            new LinkedHashMap<String, JSONObject>(64, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, JSONObject> e) {
                    return size() > 64;
                }
            };

    interface Callback { void onResult(JSONObject result); }

    private Tmdb() {}

    /** Best match for a title: a movie or series object with poster_path, overview, year, vote_average. */
    /** Same search, but in a fixed language — used when a language has no translation. */
    static void findIn(final android.content.Context ctx, final String title, final boolean preferTv,
                       final String language, final android.os.Handler main, final Callback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject found = null;
                for (String attempt : attempts(title)) {
                    found = queryIn(ctx, attempt, preferTv, language);
                    if (found != null) break;
                }
                final JSONObject hit = found;
                main.post(new Runnable() {
                    @Override public void run() { cb.onResult(hit); }
                });
            }
        }, "tmdb-fallback").start();
    }

    static boolean hasArabic(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x0600 && c <= 0x06FF) return true;
        }
        return false;
    }

    static void find(final android.content.Context ctx, final String title, final boolean preferTv,
                     final Callback cb) {
        if (title == null || title.isEmpty()) { cb.onResult(null); return; }
        final String cacheKey = (preferTv ? "tv|" : "multi|")
                + new Prefs(ctx).tmdbLanguage() + "|" + title;

        // A memory hit is safe on the calling thread; everything else — including the disk read —
        // happens on the pool: a shelf of a hundred cards must not touch the disk on the UI thread.
        JSONObject hit = CACHE.get(cacheKey);
        if (hit != null) { cb.onResult(hit); return; }

        POOL.execute(new Runnable() {
            @Override public void run() {
                JSONObject cachedHit = null;
                String cached = DiskCache.readMeta(ctx, cacheKey, new Prefs(ctx).metaTtlMs());
                if (cached != null) {
                    try {
                        cachedHit = new JSONObject(cached);
                        CACHE.put(cacheKey, cachedHit);
                    } catch (Exception ignored) {
                    }
                }
                if (cachedHit != null) {
                    final JSONObject fromDisk = cachedHit;
                    MAIN.post(new Runnable() {
                        @Override public void run() { cb.onResult(fromDisk); }
                    });
                    return;
                }
                JSONObject found = null;
                for (String attempt : attempts(title)) {
                    found = query(ctx, attempt, preferTv);
                    if (found != null) break;
                }
                final JSONObject hitResult = found;
                if (hitResult != null) {
                    CACHE.put(cacheKey, hitResult);
                    DiskCache.writeMeta(ctx, cacheKey, hitResult.toString());
                }
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.onResult(hitResult); }
                });
            }
        });
    }

    /**
     * Variants worth looking up. A single-word cut ("Луана" out of "Луана. Специальные эпизоды")
     * brings back an unrelated film of the same name, so a cut must keep at least two words.
     */
    private static java.util.List<String> attempts(String title) {
        java.util.List<String> out = new java.util.ArrayList<>();
        out.add(title);
        int cut = title.lastIndexOf(". ");
        if (cut > 0) {
            String head = title.substring(0, cut).trim();
            if (head.split(" ").length >= 2) out.add(head);
        }
        int colon = title.indexOf(':');
        if (colon > 1) out.add(title.substring(0, colon).trim());
        return out;
    }

    /** The wide still used as the page background. */
    static String backdropUrl(JSONObject item) {
        if (item == null) return null;
        String path = item.optString("backdrop_path", null);
        return path == null || path.isEmpty() ? null : "https://image.tmdb.org/t/p/w1280" + path;
    }

    static String posterUrl(JSONObject item) {
        if (item == null) return null;
        String path = item.optString("poster_path", null);
        return path == null || path.isEmpty() ? null : IMG + path;
    }

    private static JSONObject query(android.content.Context ctx, String title, boolean preferTv) {
        return queryIn(ctx, title, preferTv, new Prefs(ctx).tmdbLanguage());
    }

    private static JSONObject queryIn(android.content.Context ctx, String title, boolean preferTv,
                                      String language) {
        // The real host first, then the mirrors Lampa uses: TMDB is blocked in some networks.
        for (String base : Proxy.apiBases(new Prefs(ctx))) {
            JSONObject hit = queryAt(ctx, base, title, preferTv, language);
            if (hit != null) {
                Proxy.markApi(base);
                return hit;
            }
        }
        return null;
    }

    private static JSONObject queryAt(android.content.Context ctx, String base, String title,
                                      boolean preferTv, String language) {
        HttpURLConnection c = null;
        try {
            String scope = preferTv ? "/search/tv" : "/search/multi";
            String url = base + scope + "?api_key=" + key(ctx) + "&language=" + language
                    + "&include_adult=false&query="
                    + URLEncoder.encode(title, "UTF-8");
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            int code = c.getResponseCode();
            android.util.Log.i("TVHISTORY", "tmdb " + code + " " + (preferTv ? "tv" : "multi") + " «" + title + "»");
            StringBuilder body = new StringBuilder();
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) body.append(line);
            r.close();

            JSONArray results = new JSONObject(body.toString()).optJSONArray("results");
            if (results == null || results.length() == 0) return null;

            JSONObject best = null;
            JSONObject firstWithPoster = null;
            double bestScore = -1;
            for (int i = 0; i < results.length(); i++) {
                JSONObject o = results.optJSONObject(i);
                if (o == null) continue;
                String type = o.optString("media_type");
                if ("person".equals(type)) continue;
                String name = o.optString("title", o.optString("name", ""));
                // The query comes from the provider and may be in another language than the answer,
                // so the original title counts too — otherwise a Russian query finds nothing in
                // an English response and the card keeps its untranslated name.
                String original = o.optString("original_title",
                        o.optString("original_name", ""));
                double score = Math.max(similarity(title, name), similarity(title, original));
                boolean hasPoster = o.optString("poster_path", null) != null;
                if (!hasPoster) score -= 0.3;
                if (hasPoster && firstWithPoster == null) firstWithPoster = o;
                if (score > bestScore) { bestScore = score; best = o; }
            }
            if (best == null || bestScore < 0.45) {
                // The query comes from the provider in one language and the answer in another, so a
                // Cyrillic name can never look similar to an English one. TMDB has already ranked
                // the results for that query, so its first plausible hit is the best guess.
                if (firstWithPoster != null && hasCyrillic(title)) best = firstWithPoster;
                else return null;
            }

            String date = best.optString("release_date", best.optString("first_air_date", ""));
            if (date != null && date.length() >= 4) best.put("year", date.substring(0, 4));
            best.put("media_type", best.optString("media_type", preferTv ? "tv" : "movie"));
            return best;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Crude title similarity: normalised shared-token ratio, enough to reject wrong matches. */
    private static double similarity(String a, String b) {
        String x = normalise(a), y = normalise(b);
        if (x.equals(y)) return 1.0;
        if (x.contains(y) || y.contains(x)) return 0.8;
        String[] p = x.split(" "), q = y.split(" ");
        int same = 0;
        for (String w1 : p) for (String w2 : q) if (w1.equals(w2) && w1.length() > 2) { same++; break; }
        return p.length == 0 ? 0 : (double) same / Math.max(p.length, q.length);
    }

    private static boolean hasCyrillic(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x0400 && c <= 0x04FF) return true;
        }
        return false;
    }

    private static String normalise(String s) {
        return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
    }

    /** The title TMDB answered with, in the language that was requested. */
    static String localizedTitle(JSONObject item) {
        if (item == null) return null;
        return text(item, "name") != null ? text(item, "name") : text(item, "title");
    }

    static String text(JSONObject item, String name) {
        if (item == null) return null;
        String v = item.optString(name, null);
        return v == null || v.isEmpty() ? null : v;
    }

    static double rating(JSONObject item) {
        return item == null ? 0 : item.optDouble("vote_average", 0);
    }

    static String year(JSONObject item) {
        return item == null ? null : item.optString("year", null);
    }

    static String kind(JSONObject item) {
        if (item == null) return null;
        return T.of("tv".equals(item.optString("media_type")) ? "сериал" : "фильм");
    }

    static String baseApi() { return API; }
    static Uri none() { return null; }
}
