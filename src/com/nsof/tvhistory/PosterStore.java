package com.nsof.tvhistory;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Remembers which TMDB poster belongs to a row. Without it every launch painted the service's still
 * first and swapped it for the poster a moment later — that swap is what made the screen blink.
 */
final class PosterStore {

    private static final String FILE = "posters";
    private static final int MAX_ENTRIES = 4000;

    private final SharedPreferences sp;

    PosterStore(Context ctx) {
        sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Empty string means "asked, nothing found" — so we do not ask again on every launch. */
    String get(String key) {
        return sp.getString(key, null);
    }

    /** English title, used when a language (Arabic) has no translation of its own. */
    String getEnglish(String key) {
        return sp.getString(key + "#e", null);
    }

    void putEnglish(String key, String title) {
        sp.edit().putString(key + "#e", title == null ? "" : title).apply();
    }

    /** The title TMDB gave for that row, in the language it was asked for. */
    String getTitle(String key) {
        return sp.getString(key + "#t", null);
    }

    void put(String key, String url, String title) {
        // A failure is not an answer: leave it uncached so the next launch tries again.
        if (title == null || title.isEmpty() || url == null || url.isEmpty()) return;
        sp.edit().putString(key + "#t", title).apply();
        put(key, url);
    }

    void put(String key, String url) {
        if (sp.getInt("count", 0) > MAX_ENTRIES) sp.edit().clear().putInt("count", 0).apply();
        sp.edit().putString(key, url == null ? "" : url)
                .putInt("count", sp.getInt("count", 0) + 1).apply();
    }

    boolean known(String key) {
        return sp.contains(key);
    }
}
