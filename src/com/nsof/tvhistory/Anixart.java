package com.nsof.tvhistory;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;
import java.util.Locale;

/** AniXart integration: find an anime by title via api.anixart.tv and build the release deep-link. */
final class Anixart {
    interface Callback { void onResult(String deepLink); }

    static void search(final Context ctx, final String title, final String original,
                       final String year, final Callback cb) {
        if (title == null || title.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String t = title.trim();
        final String o = original == null ? "" : original.trim();
        final int wantYear = parseYear(year);
        Io.net(new Runnable() {
            @Override public void run() {
                final String link = find(t, o, wantYear);
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(link); }
                });
            }
        });
    }

    /** Fetch full Russian description from api.anixart.tv (cached in DiskCache) when TMDB has none. */
    static void overview(final Context ctx, final String title, final String intentUri,
                         final String year, final Callback cb) {
        if ((title == null || title.trim().isEmpty()) && (intentUri == null || intentUri.isEmpty())) {
            cb.onResult(null);
            return;
        }
        final String t = title == null ? "" : title.trim();
        final int wantYear = parseYear(year);
        final int uriId = releaseIdFromUri(intentUri);
        final String cacheKey = "anixart_desc:" + (uriId > 0 ? String.valueOf(uriId) : (norm(stripYear(t)) + ":" + wantYear));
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
                final String desc = fetchOverview(t, uriId, wantYear);
                if (desc != null && !desc.isEmpty()) {
                    DiskCache.writeMeta(ctx, cacheKey, desc);
                }
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(desc); }
                });
            }
        });
    }

    private static String fetchOverview(String title, int uriId, int wantYear) {
        try {
            int id = uriId;
            String fallbackDesc = null;
            if (id <= 0 && !title.isEmpty()) {
                JSONArray content = searchReleases(title);
                if (content == null || content.length() == 0) {
                    int colon = title.indexOf(':');
                    if (colon > 4) content = searchReleases(title.substring(0, colon).trim());
                }
                if (content != null && content.length() > 0) {
                    JSONObject picked = pickRelease(content, title, "", wantYear, true);
                    if (picked != null) {
                        id = picked.optInt("id", 0);
                        fallbackDesc = picked.optString("description", "").trim();
                    }
                }
            }
            if (id > 0) {
                String full = fetchReleaseDescription(id);
                if (full != null && !full.isEmpty()) return full;
            }
            if (fallbackDesc != null && !fallbackDesc.isEmpty()) return fallbackDesc;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static int releaseIdFromUri(String uri) {
        if (uri == null || uri.isEmpty()) return 0;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:release/|releaseId=|release_id=)(\\d+)").matcher(uri);
        if (!m.find()) return 0;
        try { return Integer.parseInt(m.group(1)); } catch (Exception e) { return 0; }
    }

    private static String fetchReleaseDescription(int id) throws Exception {
        String body = Http.get("https://api.anixart.tv/release/" + id, 8000, 10000,
                Collections.singletonMap("User-Agent", "Mozilla/5.0"));
        if (body == null) return null;
        JSONObject root = new JSONObject(body);
        JSONObject rel = root.optJSONObject("release");
        if (rel == null) rel = root;
        String d = rel.optString("description", "").trim();
        return d.isEmpty() || "null".equals(d) ? null : d;
    }

    private static String find(String title, String original, int wantYear) {
        try {
            JSONArray content = searchReleases(title);
            if (content == null) return null;
            JSONObject picked = pickRelease(content, title, original, wantYear, false);
            if (picked != null) {
                int id = picked.optInt("id", 0);
                if (id > 0) return "https://anixart.tv/release/" + id;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static JSONObject pickRelease(JSONArray content, String title, String original,
                                          int wantYear, boolean allowPrefix) {
        String want = norm(stripYear(title));
        String wantOrig = norm(stripYear(original));
        JSONObject nearMatch = null;
        JSONObject noYearMatch = null;
        for (int i = 0; i < content.length(); i++) {
            JSONObject r = content.optJSONObject(i);
            if (r == null || r.optInt("id", 0) <= 0) continue;
            String ru = norm(stripYear(r.optString("title_ru", "")));
            String orig = norm(stripYear(r.optString("title_original", "")));
            boolean titleMatch = ru.equals(want)
                    || (!wantOrig.isEmpty() && orig.equals(wantOrig))
                    || (allowPrefix && !want.isEmpty() && !ru.isEmpty()
                    && (ru.startsWith(want) || want.startsWith(ru)));
            if (!titleMatch) continue;
            int gotYear = parseYear(r.optString("year", ""));
            if (wantYear > 0 && gotYear > 0) {
                int diff = Math.abs(gotYear - wantYear);
                if (diff == 0) return r;
                if (diff == 1 && nearMatch == null) nearMatch = r;
            } else if (noYearMatch == null) {
                noYearMatch = r;
            }
        }
        if (nearMatch != null) return nearMatch;
        if (noYearMatch != null) return noYearMatch;
        return allowPrefix && content.length() == 1 ? content.optJSONObject(0) : null;
    }

    private static JSONArray searchReleases(String query) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("query", query);
        String body = Http.postJson("https://api.anixart.tv/search/releases/0", payload.toString(),
                8000, 10000, Collections.singletonMap("User-Agent", "Mozilla/5.0"));
        if (body == null) return null;
        JSONObject root = new JSONObject(body);
        JSONArray a = root.optJSONArray("content");
        return a != null ? a : root.optJSONArray("releases");
    }

    private static String stripYear(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s*\\((?:19|20)\\d{2}\\)\\s*$", "").trim();
    }

    private static int parseYear(String s) {
        if (s == null) return 0;
        String t = s.trim();
        if (t.length() >= 4) t = t.substring(0, 4);
        try {
            int y = Integer.parseInt(t);
            return (y >= 1900 && y <= 2100) ? y : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
