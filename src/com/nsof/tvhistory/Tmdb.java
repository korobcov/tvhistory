package com.nsof.tvhistory;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Map;

/** Posters and descriptions from TMDB, looked up by the title the TV provider gives us. */
final class Tmdb {

    static final String IMG = "https://image.tmdb.org/t/p/w342";
    private static final String API = "https://api.themoviedb.org/3";
    private static String key(android.content.Context ctx) { return new Prefs(ctx).tmdbKey(); }

    /** Answers TMDB gives for the configured key: 1 when it works, 0 when rejected. */
    static boolean checkKey(android.content.Context ctx) {
        String url = API + "/configuration?api_key=" + key(ctx);
        return Http.status(url, 8000, 10000) == 200;
    }

    private static final Map<String, JSONObject> CACHE =
            new LinkedHashMap<String, JSONObject>(64, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, JSONObject> e) {
                    return size() > 64;
                }
            };

    interface Callback { void onResult(JSONObject result); }
    interface ListCallback { void onResults(java.util.List<JSONObject> results); }
    interface TextCallback { void onResult(String text); }

    private Tmdb() {}

    /** Best match for a title: a movie or series object with poster_path, overview, year, vote_average. */
    /** Same search, but in a fixed language — used when a language has no translation. */
    static void findIn(final android.content.Context ctx, final String title, final boolean preferTv,
                       final String language, final android.os.Handler main, final Callback cb) {
        Io.net(new Runnable() {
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
        });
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

        Io.net(new Runnable() {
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
                    Io.ui(new Runnable() {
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
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(hitResult); }
                });
            }
        });
    }

    /**
     * Variants worth looking up. A single-word cut ("Луана" out of "Луана. Специальные эпизоды")
     * brings back an unrelated film of the same name, so a cut must keep at least two words.
     */
    /** Live search: several titles for a query, for the search screen (not the "best match" above). */
    static void searchList(final android.content.Context ctx, final String title, final ListCallback cb) {
        if (title == null || title.trim().isEmpty()) { cb.onResults(null); return; }
        Io.net(new Runnable() {
            @Override public void run() {
                java.util.List<JSONObject> found = null;
                for (String base : Proxy.apiBases(new Prefs(ctx))) {
                    java.util.List<JSONObject> hit = searchAt(ctx, base, title);
                    if (hit != null && !hit.isEmpty()) {
                        Proxy.markApi(base);
                        found = hit;
                        break;
                    }
                }
                // TMDB does not stem words: "петя и волк" misses the series
                // "Приключения Пети и Волка". When the exact query yields little, also try a
                // case-inflected form and merge the hits.
                if (found != null && found.size() < 4) {
                    String gen = genitive(title);
                    if (gen != null && !gen.equalsIgnoreCase(title)) {
                        for (String base : Proxy.apiBases(new Prefs(ctx))) {
                            java.util.List<JSONObject> hit = searchAt(ctx, base, gen);
                            if (hit != null && !hit.isEmpty()) {
                                found = merge(found, hit);
                                break;
                            }
                        }
                    }
                }
                final java.util.List<JSONObject> result = found;
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResults(result); }
                });
            }
        });
    }

    /** Exact lookup by TMDB id (used when opening a search hit so same-name titles never collide). */
    static void findById(final android.content.Context ctx, final String tmdbId,
                         final boolean series, final Callback cb) {
        if (tmdbId == null || tmdbId.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String id = tmdbId.trim();
        final String kind = series ? "tv" : "movie";
        final String lang = new Prefs(ctx).tmdbLanguage();
        final String cacheKey = "id:" + kind + ":" + id + ":" + lang;
        JSONObject hit = CACHE.get(cacheKey);
        if (hit != null) { cb.onResult(hit); return; }

        Io.net(new Runnable() {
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
                    final JSONObject ready = cachedHit;
                    Io.ui(new Runnable() {
                        @Override public void run() { cb.onResult(ready); }
                    });
                    return;
                }
                JSONObject found = null;
                for (String base : Proxy.apiBases(new Prefs(ctx))) {
                    found = fetchByIdAt(ctx, base, kind, id, lang);
                    if (found != null) {
                        Proxy.markApi(base);
                        CACHE.put(cacheKey, found);
                        DiskCache.writeMeta(ctx, cacheKey, found.toString());
                        break;
                    }
                }
                final JSONObject result = found;
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(result); }
                });
            }
        });
    }

    private static JSONObject fetchByIdAt(android.content.Context ctx, String base,
                                          String kind, String id, String language) {
        try {
            String url = base + "/" + kind + "/" + URLEncoder.encode(id, "UTF-8")
                    + "?api_key=" + key(ctx) + "&language=" + language;
            String body = Http.get(url, 8000, 10000, null);
            if (body == null) return null;
            JSONObject o = new JSONObject(body);
            o.put("media_type", kind);
            String date = o.optString("release_date", o.optString("first_air_date", ""));
            if (date != null && date.length() >= 4) o.put("year", date.substring(0, 4));
            return o;
        } catch (Exception e) {
            return null;
        }
    }

    /** Fetch the English title for an exact TMDB id (cached in meta cache), e.g. for anime/foreign Plex lookup. */
    static void englishTitle(final android.content.Context ctx, final String tmdbId,
                             final boolean series, final TextCallback cb) {
        if (tmdbId == null || tmdbId.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String id = tmdbId.trim();
        final String kind = series ? "tv" : "movie";
        final String cacheKey = "en_title:" + kind + ":" + id;
        Io.net(new Runnable() {
            @Override public void run() {
                String cached = DiskCache.readMeta(ctx, cacheKey, new Prefs(ctx).metaTtlMs());
                if (cached != null && !cached.trim().isEmpty()) {
                    final String hit = cached.trim();
                    Io.ui(new Runnable() {
                        @Override public void run() { cb.onResult(hit); }
                    });
                    return;
                }
                String title = null;
                for (String base : Proxy.apiBases(new Prefs(ctx))) {
                    title = fetchTitleById(ctx, base, kind, id, "en-US");
                    if (title != null && !title.isEmpty()) {
                        Proxy.markApi(base);
                        DiskCache.writeMeta(ctx, cacheKey, title);
                        break;
                    }
                }
                final String result = title;
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(result); }
                });
            }
        });
    }

    private static String fetchTitleById(android.content.Context ctx, String base,
                                         String kind, String id, String language) {
        try {
            String url = base + "/" + kind + "/" + URLEncoder.encode(id, "UTF-8")
                    + "?api_key=" + key(ctx) + "&language=" + language;
            String body = Http.get(url, 8000, 10000, null);
            if (body == null) return null;
            JSONObject o = new JSONObject(body);
            String t = text(o, "title");
            if (t == null) t = text(o, "name");
            return t;
        } catch (Exception e) {
            return null;
        }
    }

    private static java.util.List<JSONObject> searchAt(android.content.Context ctx, String base, String title) {
        try {
            String url = base + "/search/multi?api_key=" + key(ctx) + "&language=" + new Prefs(ctx).tmdbLanguage()
                    + "&include_adult=false&query=" + URLEncoder.encode(title, "UTF-8");
            String body = Http.get(url, 8000, 10000, null);
            if (body == null) return null;

            JSONArray results = new JSONObject(body).optJSONArray("results");
            if (results == null || results.length() == 0) return null;
            java.util.List<JSONObject> out = new java.util.ArrayList<>();
            for (int i = 0; i < results.length() && out.size() < 20; i++) {
                JSONObject o = results.optJSONObject(i);
                if (o == null) continue;
                if ("person".equals(o.optString("media_type"))) continue;
                String name = o.optString("title", o.optString("name", ""));
                if (name.trim().isEmpty()) continue;
                if (o.optString("poster_path", null) == null || o.optString("poster_path").isEmpty()) continue;
                String date = o.optString("release_date", o.optString("first_air_date", ""));
                if (date != null && date.length() >= 4) o.put("year", date.substring(0, 4));
                out.add(o);
            }
            return out.isEmpty() ? null : out;
        } catch (Exception e) {
            return null;
        }
    }

    /** Crude Russian oblique form of each word, so a nominative query also reaches titles that
     *  decline it (петя → пети, волк → волка). Used only as a fallback for thin results. */
    private static String genitive(String title) {
        if (title == null || title.trim().isEmpty()) return null;
        String[] words = title.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        boolean changed = false;
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (i > 0) sb.append(' ');
            if (w.length() < 2) { sb.append(w); continue; }
            char last = w.charAt(w.length() - 1);
            if ("аяеёоуыиюэАЯЕЁОУЫИЮЭ".indexOf(last) >= 0) {
                if (last == 'и' || last == 'И') { sb.append(w); }
                else { sb.append(w, 0, w.length() - 1).append('и'); changed = true; }
            } else {
                sb.append(w).append('а'); changed = true;
            }
        }
        return changed ? sb.toString() : null;
    }

    private static java.util.List<JSONObject> merge(java.util.List<JSONObject> a, java.util.List<JSONObject> b) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.List<JSONObject> out = new java.util.ArrayList<>();
        for (JSONObject o : a) if (seen.add(o.optString("media_type") + ":" + o.optInt("id"))) out.add(o);
        for (JSONObject o : b) if (seen.add(o.optString("media_type") + ":" + o.optInt("id"))) out.add(o);
        return out;
    }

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
        return path == null || path.isEmpty() ? null : "https://image.tmdb.org/t/p/original" + path;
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
        try {
            String scope = preferTv ? "/search/tv" : "/search/multi";
            String url = base + scope + "?api_key=" + key(ctx) + "&language=" + language
                    + "&include_adult=false&query="
                    + URLEncoder.encode(title, "UTF-8");
            String body = Http.get(url, 8000, 10000, null);
            android.util.Log.i("TVHISTORY", "tmdb " + (body != null ? 200 : -1) + " " + (preferTv ? "tv" : "multi") + " «" + title + "»");
            if (body == null) return null;

            JSONArray results = new JSONObject(body).optJSONArray("results");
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
        return s.toLowerCase(java.util.Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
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

    static String genres(JSONObject item, int maxCount) {
        if (item == null || maxCount <= 0) return "";
        java.util.List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        JSONArray ids = item.optJSONArray("genre_ids");
        if (ids != null) {
            for (int i = 0; i < ids.length() && out.size() < maxCount; i++) {
                String name = genreName(ids.optInt(i, -1));
                if (name != null && seen.add(name)) out.add(name);
            }
        }
        if (out.isEmpty()) {
            JSONArray objs = item.optJSONArray("genres");
            if (objs != null) {
                for (int i = 0; i < objs.length() && out.size() < maxCount; i++) {
                    JSONObject g = objs.optJSONObject(i);
                    if (g == null) continue;
                    String name = genreName(g.optInt("id", -1));
                    if (name == null) {
                        String raw = g.optString("name", "").trim();
                        if (!raw.isEmpty()) name = raw;
                    }
                    if (name != null && seen.add(name)) out.add(name);
                }
            }
        }
        if (out.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < out.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(out.get(i));
        }
        return sb.toString();
    }

    /** True for anime/donghua: Japanese or Chinese original language and the animation genre (16). */
    static boolean isAnime(JSONObject item) {
        if (item == null) return false;
        String lang = item.optString("original_language", "");
        if (!"ja".equals(lang) && !"zh".equals(lang)) return false;
        JSONArray ids = item.optJSONArray("genre_ids");
        if (ids != null) {
            for (int i = 0; i < ids.length(); i++) if (ids.optInt(i, -1) == 16) return true;
        }
        JSONArray objs = item.optJSONArray("genres");
        if (objs != null) {
            for (int i = 0; i < objs.length(); i++) {
                JSONObject g = objs.optJSONObject(i);
                if (g != null && g.optInt("id", -1) == 16) return true;
            }
        }
        return false;
    }

    private static String genreName(int id) {
        switch (id) {
            case 28: return T.of("Боевик");
            case 12: return T.of("Приключения");
            case 16: return T.of("Мультфильм");
            case 35: return T.of("Комедия");
            case 80: return T.of("Криминал");
            case 99: return T.of("Документальный");
            case 18: return T.of("Драма");
            case 10751: return T.of("Семейный");
            case 14: return T.of("Фэнтези");
            case 36: return T.of("Исторический");
            case 27: return T.of("Ужасы");
            case 10402: return T.of("Музыка");
            case 9648: return T.of("Детектив");
            case 10749: return T.of("Мелодрама");
            case 878: return T.of("Фантастика");
            case 10770: return T.of("Телефильм");
            case 53: return T.of("Триллер");
            case 10752: return T.of("Военный");
            case 37: return T.of("Вестерн");
            case 10759: return T.of("Боевик и приключения");
            case 10762: return T.of("Детский");
            case 10763: return T.of("Новости");
            case 10764: return T.of("Реалити-шоу");
            case 10765: return T.of("Фантастика и фэнтези");
            case 10766: return T.of("Мыльная опера");
            case 10767: return T.of("Ток-шоу");
            case 10768: return T.of("Война и политика");
            default: return null;
        }
    }

    static String baseApi() { return API; }
    static Uri none() { return null; }
}
