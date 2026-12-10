package com.nsof.tvhistory;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
        String key = keyOf(item);
        Set<String> keys = keys();
        if (keys.add(key)) {
            prefs.edit().putStringSet(KEY, keys).putString("d:" + key, displayOf(item)).apply();
        }
    }

    /** The titles as they were on screen, so the settings list reads like the shelf did. */
    private static String displayOf(Card.Item item) {
        String title = item.title == null ? "" : item.title.trim();
        String app = item.app == null ? "" : item.app;
        return app.isEmpty() ? title : title + " · " + app;
    }

    /** Keys of everything hidden, sorted by the name shown to the viewer. */
    List<String> hiddenKeys() {
        List<String> list = new ArrayList<>(keys());
        java.util.Collections.sort(list, new java.util.Comparator<String>() {
            @Override public int compare(String a, String b) { return label(a).compareToIgnoreCase(label(b)); }
        });
        return list;
    }

    /** The name to show for a key; older entries only have the key, so the title is taken from it. */
    String label(String key) {
        String saved = prefs.getString("d:" + key, null);
        if (saved != null && !saved.isEmpty()) return saved;
        int cut = key.lastIndexOf('|');
        String title = cut > 0 ? key.substring(0, cut) : key;
        String app = cut > 0 ? key.substring(cut + 1) : "";
        if (title.isEmpty()) return app.isEmpty() ? key : app;
        title = title.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + title.substring(1);
        return app.isEmpty() ? title : title + " · " + app;
    }

    void unhide(String key) {
        Set<String> keys = keys();
        if (keys.remove(key)) prefs.edit().putStringSet(KEY, keys).remove("d:" + key).apply();
    }

    int count() {
        return keys().size();
    }

    void clear() {
        prefs.edit().clear().apply();
    }

    private Set<String> keys() {
        return new HashSet<>(prefs.getStringSet(KEY, new HashSet<String>()));
    }
}
