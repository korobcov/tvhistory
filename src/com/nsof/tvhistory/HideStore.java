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
    private static final String KEY_CONTINUE = "keys_continue";
    private static final String KEY_FAVOURITES = "keys_favourites";
    /** The single set older builds kept, before history and favourites were told apart. */
    private static final String KEY_LEGACY = "keys";

    private final SharedPreferences prefs;

    HideStore(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        migrateLegacy();
    }

    /** Older builds hid a title everywhere; it now goes to both lists, where it can be undone apart. */
    private void migrateLegacy() {
        Set<String> legacy = new HashSet<>(prefs.getStringSet(KEY_LEGACY, new HashSet<String>()));
        if (legacy.isEmpty()) return;
        Set<String> cont = keys(KEY_CONTINUE);
        Set<String> favs = keys(KEY_FAVOURITES);
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : legacy) {
            cont.add(key);
            favs.add(key);
            String label = prefs.getString("d:" + key, null);
            if (label != null) {
                edit.putString("d:" + KEY_CONTINUE + ":" + key, label);
                edit.putString("d:" + KEY_FAVOURITES + ":" + key, label);
            }
        }
        edit.putStringSet(KEY_CONTINUE, cont);
        edit.putStringSet(KEY_FAVOURITES, favs);
        edit.remove(KEY_LEGACY);
        edit.apply();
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

    private static String setOf(boolean fromContinue) {
        return fromContinue ? KEY_CONTINUE : KEY_FAVOURITES;
    }

    boolean isHidden(Card.Item item, boolean fromContinue) {
        return keys(setOf(fromContinue)).contains(keyOf(item));
    }

    void hide(Card.Item item, boolean fromContinue) {
        String key = keyOf(item);
        String set = setOf(fromContinue);
        Set<String> keys = keys(set);
        if (keys.add(key)) {
            prefs.edit().putStringSet(set, keys)
                    .putString("d:" + set + ":" + key, displayOf(item)).apply();
        }
    }

    /** The titles as they were on screen, so the settings list reads like the shelf did. */
    private static String displayOf(Card.Item item) {
        String title = item.title == null ? "" : item.title.trim();
        String app = item.app == null ? "" : item.app;
        return app.isEmpty() ? title : title + " · " + app;
    }

    int count(boolean fromContinue) {
        return keys(setOf(fromContinue)).size();
    }

    int countAll() {
        return count(true) + count(false);
    }

    /** Keys hidden in that list, sorted by the name shown to the viewer. */
    List<String> hiddenKeys(final boolean fromContinue) {
        List<String> list = new ArrayList<>(keys(setOf(fromContinue)));
        java.util.Collections.sort(list, new java.util.Comparator<String>() {
            @Override public int compare(String a, String b) {
                return label(a, fromContinue).compareToIgnoreCase(label(b, fromContinue));
            }
        });
        return list;
    }

    /** The name to show for a key; older entries only have the key, so the title is taken from it. */
    String label(String key, boolean fromContinue) {
        String set = setOf(fromContinue);
        String saved = prefs.getString("d:" + set + ":" + key, null);
        if (saved != null && !saved.isEmpty()) return saved;
        int cut = key.lastIndexOf('|');
        String title = cut > 0 ? key.substring(0, cut) : key;
        String app = cut > 0 ? key.substring(cut + 1) : "";
        if (title.isEmpty()) return app.isEmpty() ? key : app;
        title = title.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + title.substring(1);
        return app.isEmpty() ? title : title + " · " + app;
    }

    void unhide(String key, boolean fromContinue) {
        String set = setOf(fromContinue);
        Set<String> keys = keys(set);
        if (keys.remove(key)) prefs.edit().putStringSet(set, keys).remove("d:" + set + ":" + key).apply();
    }

    void clearAll() {
        prefs.edit().remove(KEY_CONTINUE).remove(KEY_FAVOURITES).apply();
    }

    void clear(boolean fromContinue) {
        String set = setOf(fromContinue);
        prefs.edit().remove(set).apply();
    }

    String sourceName(boolean fromContinue) {
        return fromContinue ? "continue" : "favourites";
    }

    private Set<String> keys(String name) {
        return new HashSet<>(prefs.getStringSet(name, new HashSet<String>()));
    }
}
