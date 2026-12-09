package com.nsof.tvhistory;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Titles the owner has taken off the shelves. Nothing is deleted from the services, only hidden here. */
final class HideStore {

    private static final String PREFS = "hidden_items";
    private static final String KEY = "keys";

    private final SharedPreferences prefs;

    HideStore(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * A stable id for a row: title plus app. The provider's intent is not usable here — services
     * rewrite it (episode ids, timestamps), and a hidden row came back after such a refresh.
     */
    static String keyOf(Card.Item item) {
        String app = item.app == null ? "" : item.app;
        String title = item.title == null ? "" : item.title.trim().toLowerCase(java.util.Locale.ROOT);
        if (title.isEmpty() && item.intentUri != null) return item.intentUri;
        return title + "|" + app;
    }

    boolean isHidden(Card.Item item) {
        return keys().contains(keyOf(item));
    }

    void hide(Card.Item item) {
        Set<String> keys = keys();
        if (keys.add(keyOf(item))) prefs.edit().putStringSet(KEY, keys).apply();
    }

    int count() {
        return keys().size();
    }

    void clear() {
        prefs.edit().remove(KEY).apply();
    }

    private Set<String> keys() {
        return new HashSet<>(prefs.getStringSet(KEY, new HashSet<String>()));
    }
}
