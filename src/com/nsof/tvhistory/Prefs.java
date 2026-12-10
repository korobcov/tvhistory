package com.nsof.tvhistory;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** Everything the settings screen can change. One place, so the rest of the app only asks for values. */
final class Prefs {

    static final String SMALL = "small", MEDIUM = "medium", LARGE = "large";
    static final String SORT_NAME = "name", SORT_COUNT = "count", SORT_RECENT = "recent";
    static final String SORT_MANUAL = "manual";
    static final String LANG_SYSTEM = "system", LANG_RU = "ru", LANG_EN = "en", LANG_AR = "ar";

    private static final String FILE = "settings";

    final SharedPreferences sp;

    Prefs(Context ctx) {
        sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // — display —

    String posterSize() { return sp.getString("poster_size", MEDIUM); }

    void posterSize(String v) { sp.edit().putString("poster_size", v).apply(); }

    boolean showAppLabel() { return sp.getBoolean("show_app", true); }

    void showAppLabel(boolean v) { sp.edit().putBoolean("show_app", v).apply(); }

    boolean showEpisode() { return sp.getBoolean("show_episode", true); }

    void showEpisode(boolean v) { sp.edit().putBoolean("show_episode", v).apply(); }

    /** Shelves switched off by id: "continue" or "app:<package>". */
    java.util.Set<String> hiddenShelves() {
        java.util.Set<String> out = new java.util.HashSet<>();
        String raw = sp.getString("hidden_shelves", "");
        for (String line : raw.split("\n")) {
            if (!line.trim().isEmpty()) out.add(line.trim());
        }
        return out;
    }

    boolean shelfHidden(String id) { return hiddenShelves().contains(id); }

    void shelfHidden(String id, boolean hidden) {
        java.util.Set<String> set = hiddenShelves();
        if (hidden) set.add(id); else set.remove(id);
        StringBuilder sb = new StringBuilder();
        for (String s : set) sb.append(s).append('\n');
        sp.edit().putString("hidden_shelves", sb.toString()).apply();
    }

    boolean showContinue() { return sp.getBoolean("show_continue", true); }

    void showContinue(boolean v) { sp.edit().putBoolean("show_continue", v).apply(); }

    boolean showFavourites() { return sp.getBoolean("show_favourites", true); }

    void showFavourites(boolean v) { sp.edit().putBoolean("show_favourites", v).apply(); }

    boolean hideKinopoiskAds() { return sp.getBoolean("hide_kp_ads", true); }

    void hideKinopoiskAds(boolean v) { sp.edit().putBoolean("hide_kp_ads", v).apply(); }

    boolean checkUpdates() { return sp.getBoolean("check_updates", true); }

    void checkUpdates(boolean v) { sp.edit().putBoolean("check_updates", v).apply(); }

    String offeredVersion() { return sp.getString("offered_version", ""); }

    void offeredVersion(String v) { sp.edit().putString("offered_version", v).apply(); }

    String uiLang() { return sp.getString("ui_lang", LANG_SYSTEM); }

    void uiLang(String v) { sp.edit().putString("ui_lang", v).apply(); }

    String theme() { return sp.getString("theme", "teal"); }

    void theme(String v) { sp.edit().putString("theme", v).apply(); }

    // — shelves —

    String shelfSort() { return sp.getString("shelf_sort", SORT_NAME); }

    void shelfSort(String v) { sp.edit().putString("shelf_sort", v).apply(); }

    boolean continueFirst() { return sp.getBoolean("continue_first", true); }

    void continueFirst(boolean v) { sp.edit().putBoolean("continue_first", v).apply(); }

    String itemSort() { return sp.getString("item_sort", SORT_RECENT); }

    // — manual order, as the owner arranged it with the remote —

    /** Shelf ids in the order they were placed, saved on every change. */
    java.util.List<String> shelfOrder() {
        return split(sp.getString("shelf_order_ids", ""));
    }

    void shelfOrder(java.util.List<String> order) {
        sp.edit().putString("shelf_order_ids", join(order)).apply();
    }

    /** Old, title-based order: only read once, to carry an existing arrangement over to ids. */
    java.util.List<String> legacyShelfOrder() {
        return split(sp.getString("shelf_order", ""));
    }

    /** Item keys inside one shelf, in the placed order. */
    java.util.List<String> itemOrder(String shelf) {
        return split(sp.getString("item_order_" + shelf, ""));
    }

    void itemOrder(String shelf, java.util.List<String> order) {
        sp.edit().putString("item_order_" + shelf, join(order)).apply();
    }

    private static java.util.List<String> split(String raw) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String part : raw.split("\n")) if (!part.isEmpty()) out.add(part);
        return out;
    }

    private static String join(java.util.List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.indexOf('\n') >= 0) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(p);
        }
        return sb.toString();
    }

    void itemSort(String v) { sp.edit().putString("item_sort", v).apply(); }

    // — presses —

    boolean clickOpensService() { return sp.getBoolean("click_service", false); }

    void clickOpensService(boolean v) { sp.edit().putBoolean("click_service", v).apply(); }

    boolean longPressHide() { return sp.getBoolean("long_hide", true); }

    void longPressHide(boolean v) { sp.edit().putBoolean("long_hide", v).apply(); }

    // — tmdb and cache —

    /** The key typed on the TV; empty means the one compiled in at build time. */
    String tmdbKey() {
        String own = sp.getString("tmdb_key", "").trim();
        return own.isEmpty() ? TmdbKey.KEY : own;
    }

    boolean hasOwnKey() { return !sp.getString("tmdb_key", "").trim().isEmpty(); }

    void tmdbKey(String v) { sp.edit().putString("tmdb_key", v == null ? "" : v.trim()).apply(); }

    /** OMDb key for IMDb / Rotten Tomatoes / Metacritic ratings; empty turns them off. */
    String omdbKey() { return sp.getString("omdb_key", "").trim(); }

    void omdbKey(String v) { sp.edit().putString("omdb_key", v == null ? "" : v.trim()).apply(); }

    // — which ratings to show —

    // — apps on the shelf —

    java.util.List<String> appOrder() {
        return new java.util.ArrayList<>(java.util.Arrays.asList(
                sp.getString("app_order", "").split("\n")));
    }

    void appOrder(java.util.List<String> order) {
        StringBuilder sb = new StringBuilder();
        for (String pkg : order) {
            if (pkg == null || pkg.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(pkg);
        }
        sp.edit().putString("app_order", sb.toString()).apply();
    }

    java.util.Set<String> appHidden() {
        return new java.util.HashSet<>(sp.getStringSet("app_hidden", new java.util.HashSet<String>()));
    }

    void appHide(String pkg, boolean hidden) {
        java.util.Set<String> set = appHidden();
        if (hidden ? set.add(pkg) : set.remove(pkg)) {
            sp.edit().putStringSet("app_hidden", set).apply();
        }
    }

    // — weather —

    String geoCity() { return sp.getString("geo_city", ""); }
    String geoLat() { return sp.getString("geo_lat", ""); }
    String geoLon() { return sp.getString("geo_lon", ""); }

    void geoPlace(String city, String lat, String lon) {
        sp.edit().putString("geo_city", city == null ? "" : city)
                .putString("geo_lat", lat == null ? "" : lat)
                .putString("geo_lon", lon == null ? "" : lon).apply();
    }

    boolean showTmdb() { return sp.getBoolean("rating_tmdb", true); }
    void showTmdb(boolean v) { sp.edit().putBoolean("rating_tmdb", v).apply(); }
    boolean showImdb() { return sp.getBoolean("rating_imdb", true); }
    void showImdb(boolean v) { sp.edit().putBoolean("rating_imdb", v).apply(); }
    boolean showRt() { return sp.getBoolean("rating_rt", true); }
    void showRt(boolean v) { sp.edit().putBoolean("rating_rt", v).apply(); }
    boolean showMeta() { return sp.getBoolean("rating_meta", true); }
    void showMeta(boolean v) { sp.edit().putBoolean("rating_meta", v).apply(); }

    /** auto (real host, then mirrors), on (mirrors only) or off (real host only). */
    String tmdbProxy() { return sp.getString("tmdb_proxy", Proxy.MODE_AUTO); }

    void tmdbProxy(String v) { sp.edit().putString("tmdb_proxy", v).apply(); }

    String goodApiBase() { return sp.getString("tmdb_api_base", ""); }

    void goodApiBase(String v) { sp.edit().putString("tmdb_api_base", v).apply(); }

    String goodImageBase() { return sp.getString("tmdb_image_base", ""); }

    void goodImageBase(String v) { sp.edit().putString("tmdb_image_base", v).apply(); }

    String tmdbApiProxy() { return sp.getString("tmdb_api_proxy", ""); }

    void tmdbApiProxy(String v) { sp.edit().putString("tmdb_api_proxy", v).apply(); }

    String tmdbImageProxy() { return sp.getString("tmdb_image_proxy", ""); }

    void tmdbImageProxy(String v) { sp.edit().putString("tmdb_image_proxy", v).apply(); }

    String langSetting() { return sp.getString("tmdb_lang", LANG_SYSTEM); }

    void langSetting(String v) { sp.edit().putString("tmdb_lang", v).apply(); }

    /** What TMDB should answer in: the chosen language, or — by default — the interface language. */
    String tmdbLanguage() {
        String set = langSetting();
        if (LANG_SYSTEM.equals(set)) set = T.code();
        if (LANG_RU.equals(set)) return "ru-RU";
        if (LANG_EN.equals(set)) return "en-US";
        if (LANG_AR.equals(set)) return "ar-SA";
        String sys = Locale.getDefault().getLanguage();
        return "ru".equals(sys) ? "ru-RU" : "en-US";
    }

    /** Two letters, for keys that must not be shared between languages. */
    String tmdbLangCode() { return tmdbLanguage().substring(0, 2); }

    int metaTtlDays() { return sp.getInt("meta_ttl_days", 14); }

    void metaTtlDays(int v) { sp.edit().putInt("meta_ttl_days", v).apply(); }

    long metaTtlMs() {
        int days = metaTtlDays();
        return days <= 0 ? Long.MAX_VALUE : days * 24L * 60L * 60L * 1000L;
    }

    int imageCacheMb() { return sp.getInt("cache_mb", 256); }

    void imageCacheMb(int v) { sp.edit().putInt("cache_mb", v).apply(); }
}
