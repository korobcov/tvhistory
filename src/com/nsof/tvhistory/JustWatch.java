package com.nsof.tvhistory;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;

/** JustWatch lookup: by TMDB id and type, find Okko's and KinoPoisk's deep-links. */
final class JustWatch {
    static final class Result {
        String okko;      // okko://movie?uid=<uuid>&type=movie|serial&referrer=okkoweb
        String kinopoisk; // 32-hex contentId for kpatv://film?filmId=<id>
    }

    interface Callback { void onResult(Result r); }

    private static final String ENDPOINT = "https://apis.justwatch.com/graphql";
    // Same request the LAMPA plugin uses; server only accepts this exact shape.
    private static final String QUERY =
            "query($q:String!){popularTitles(country:RU,first:10,filter:{searchQuery:$q,packages:[\"okk\",\"kpk\"]})"
            + "{edges{node{objectType content(country:RU,language:\"ru\"){externalIds{imdbId tmdbId}}"
            + " offers(country:RU,platform:WEB){standardWebURL deeplinkURL(platform:ANDROID_TV) package{shortName}}}}}}";

    static void lookup(final Context ctx, final String title, final String tmdbId,
                       final boolean series, final Callback cb) {
        if (title == null || title.trim().isEmpty() || tmdbId == null || tmdbId.isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String t = title.trim();
        final String id = tmdbId.trim();
        Io.net(new Runnable() {
            @Override public void run() {
                final Result r = find(t, id, series);
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(r); }
                });
            }
        });
    }

    private static Result find(String title, String tmdbId, boolean series) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("query", QUERY);
            JSONObject vars = new JSONObject();
            vars.put("q", title);
            payload.put("variables", vars);
            String body = post(payload.toString());
            if (body.isEmpty()) return null;

            String wantType = series ? "SHOW" : "MOVIE";
            JSONObject root = new JSONObject(body);
            JSONArray edges = root.getJSONObject("data").getJSONObject("popularTitles").getJSONArray("edges");
            for (int i = 0; i < edges.length(); i++) {
                JSONObject node = edges.getJSONObject(i).getJSONObject("node");
                String objType = node.optString("objectType", "");
                if (!objType.isEmpty() && !wantType.equalsIgnoreCase(objType)) continue;
                JSONObject content = node.optJSONObject("content");
                if (content == null) continue;
                JSONObject ids = content.optJSONObject("externalIds");
                if (ids == null) continue;
                if (!tmdbId.equals(ids.optString("tmdbId", ""))) continue;

                Result r = new Result();
                JSONArray offers = node.optJSONArray("offers");
                if (offers != null) {
                    for (int j = 0; j < offers.length(); j++) {
                        JSONObject o = offers.getJSONObject(j);
                        JSONObject pkg = o.optJSONObject("package");
                        if (pkg == null) continue;
                        String sn = pkg.optString("shortName", "");
                        if ("okk".equals(sn) && r.okko == null) {
                            r.okko = okkoFrom(o.optString("deeplinkURL", ""));
                        } else if ("kpk".equals(sn) && r.kinopoisk == null) {
                            r.kinopoisk = kpFrom(o.optString("standardWebURL", ""));
                        }
                    }
                }
                if (r.okko != null || r.kinopoisk != null) return r;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** https://hd.kinopoisk.ru/film/<32-hex>[?...] → <32-hex> */
    private static String kpFrom(String web) {
        if (web == null) return null;
        int q = web.indexOf('?');
        String clean = q >= 0 ? web.substring(0, q) : web;
        if (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        int slash = clean.lastIndexOf('/');
        if (slash < 0) return null;
        String id = clean.substring(slash + 1);
        return id.matches("[0-9a-f]{32}") ? id : null;
    }

    /** intent://movie?uid=..&type=MOVIE#Intent;… → okko://movie?uid=..&type=movie&referrer=okkoweb */
    private static String okkoFrom(String deeplink) {
        if (deeplink == null || !deeplink.startsWith("intent://")) return null;
        int hash = deeplink.indexOf("#Intent");
        if (hash < 0) return null;
        String body = deeplink.substring("intent://".length(), hash);
        if (body.isEmpty()) return null;
        body = body.replace("&type=MOVIE", "&type=movie").replace("&type=SERIAL", "&type=serial");
        return "okko://" + body + "&referrer=okkoweb";
    }

    private static String post(String body) {
        String res = Http.postJson(ENDPOINT, body, 8000, 10000,
                Collections.singletonMap("User-Agent", "Mozilla/5.0"));
        return res == null ? "" : res;
    }
}
