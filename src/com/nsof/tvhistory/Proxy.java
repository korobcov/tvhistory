package com.nsof.tvhistory;

import java.util.ArrayList;
import java.util.List;

/**
 * TMDB is not reachable everywhere: in some networks the provider blocks it. Lampa solves this by
 * pointing the same requests at mirrors — the API at apitmdb.<domain>/3, the images at imagetmdb.com
 * and its country mirrors. The app tries the real host first and falls back to those, keeping the
 * first one that answers.
 */
final class Proxy {

    static final String MODE_AUTO = "auto", MODE_OFF = "off", MODE_ON = "on";

    private static final String[] API_BASES = {
            "https://api.themoviedb.org/3",
            "https://api.tmdb.org/3",
            "https://apitmdb.cub.red/3",
            "https://lampa.byskaz.ru/tmdb/api/3",
    };

    private static final String[] IMAGE_BASES = {
            "https://image.tmdb.org",
            "https://imagetmdb.com",
            "https://nl.imagetmdb.com",
            "https://de.imagetmdb.com",
            "https://pl.imagetmdb.com",
            "https://lampa.byskaz.ru/tmdb/img",
    };

    /** The base that answered last time, tried first from now on (and remembered across launches). */
    private static String goodApi;
    private static String goodImage;
    private static Prefs prefsRef;

    private Proxy() {}

    static String mode(Prefs prefs) {
        return prefs.tmdbProxy();
    }

    /** Bases to try for an API call, in order. */
    static List<String> apiBases(Prefs prefs) {
        return order(prefs, goodApi, API_BASES, prefs.tmdbApiProxy());
    }

    /** Bases to try for a picture, in order. */
    static List<String> imageBases(Prefs prefs) {
        return order(prefs, goodImage, IMAGE_BASES, prefs.tmdbImageProxy());
    }

    private static List<String> order(Prefs prefs, String good, String[] built, String custom) {
        prefsRef = prefs;
        List<String> out = new ArrayList<>();
        String mode = mode(prefs);
        if (MODE_OFF.equals(mode)) {
            out.add(built[0]);
            return out;
        }
        if (custom != null && !custom.isEmpty()) out.add(trimEnd(custom));
        // The one that worked last time goes first: fewer timeouts on a bad network.
        String remembered = prefs.goodApiBase();
        if (good != null && !good.isEmpty() && !out.contains(good)) out.add(good);
        else if (remembered != null && !remembered.isEmpty() && !out.contains(remembered)) {
            out.add(remembered);
        }
        if (MODE_ON.equals(mode)) {
            // Proxy only: skip the real host entirely.
            for (int i = 1; i < built.length; i++) if (!out.contains(built[i])) out.add(built[i]);
            if (out.isEmpty()) out.add(built[0]);
            return out;
        }
        for (String base : built) if (!out.contains(base)) out.add(base);
        return out;
    }

    static void markApi(String base) {
        if (base == null) return;
        goodApi = base;
        if (prefsRef != null && !base.equals(prefsRef.goodApiBase())) prefsRef.goodApiBase(base);
    }

    static void markImage(String base) {
        if (base == null) return;
        goodImage = base;
        if (prefsRef != null && !base.equals(prefsRef.goodImageBase())) prefsRef.goodImageBase(base);
    }

    /** Which source answered last: shown in the settings so a blocked host is easy to spot. */
    static String currentApi(Prefs prefs) {
        if (goodApi != null) return goodApi;
        return prefs.goodApiBase();
    }

    static String currentImage(Prefs prefs) {
        if (goodImage != null) return goodImage;
        return prefs.goodImageBase();
    }

    /** "https://image.tmdb.org/t/p/w342/x.jpg" over a mirror base. */
    static String rebase(String url, String from, String to) {
        if (url == null) return null;
        if (url.startsWith(from)) return trimEnd(to) + url.substring(from.length());
        return url;
    }

    static String trimEnd(String s) {
        if (s == null) return "";
        String out = s.trim();
        while (out.endsWith("/")) out = out.substring(0, out.length() - 1);
        return out;
    }
}
