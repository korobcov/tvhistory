package com.nsof.tvhistory;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Shared reader for Android TV Watch Next and Preview programs across home screen, search and settings. */
final class ProgramStore {

    static final String WATCH_NEXT = "content://android.media.tv/watch_next_program";
    static final String PREVIEW = "content://android.media.tv/preview_program";

    static final String[] WATCH_NEXT_COLS = {
            "title", "package_name", "type", "poster_art_uri", "thumbnail_uri", "intent_uri", "watch_next_type",
            "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
            "season_display_number", "episode_display_number", "episode_title"
    };

    static final String[] PREVIEW_COLS = {
            "title", "package_name", "type", "poster_art_uri", "thumbnail_uri", "intent_uri",
            "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
            "season_display_number", "episode_display_number", "episode_title"
    };

    static final Set<String> NOISE = new HashSet<>(Arrays.asList(
            "com.google.android.tvlauncher",
            "com.google.android.tvrecommendations",
            "com.google.android.videos",
            "com.android.vending"));

    interface Filter {
        boolean keep(Card.Item item);
    }

    static List<Card.Item> read(Context ctx, String uri, String[] cols, boolean dedupeByTitle,
                                boolean filterKpPromo, HideStore hideStore, boolean fromContinue,
                                Map<String, ApplicationInfo> appCache) {
        List<Card.Item> list = new ArrayList<>();
        Set<String> seen = dedupeByTitle ? new HashSet<String>() : null;
        PackageManager pm = ctx.getPackageManager();
        Map<String, ApplicationInfo> cache = appCache != null ? appCache : new HashMap<String, ApplicationInfo>();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(Uri.parse(uri), cols, null, null, null);
            if (c == null) return list;
            while (c.moveToNext()) {
                String pkg = str(c, "package_name");
                if (pkg != null && NOISE.contains(pkg)) continue;
                ApplicationInfo ai = appInfo(pm, pkg, cache);
                if (pkg != null && !pkg.isEmpty() && ai == null) continue;
                String title = str(c, "title");
                String channel = null;
                if (title != null && ai != null && ai.packageName != null
                        && ai.packageName.contains("youtube")) {
                    channel = Youtube.channelFromTitle(title);
                    title = Youtube.stripChannel(title);
                }
                String intent = str(c, "intent_uri");
                if (title == null && intent == null) continue;
                if (seen != null) {
                    String key = title == null ? "id:" + intent : title.trim().toLowerCase(Locale.ROOT);
                    if (!seen.add(key)) continue;
                }
                String art = str(c, "poster_art_uri");
                if (art == null) art = str(c, "thumbnail_uri");
                int type = (int) num(c, "type");
                long duration = num(c, "duration_millis");
                boolean series = type == 1 || type == 2 || type == 4
                        || (duration > 0 && duration < 45L * 60L * 1000L);
                Card.Item item = new Card.Item(title, art, intent,
                        num(c, "last_playback_position_millis"), duration,
                        ai == null ? T.of("Другое") : appLabel(pm, ai), series,
                        (int) num(c, "season_display_number"), (int) num(c, "episode_display_number"),
                        str(c, "episode_title"), pkg);
                item.channel = channel;
                if (filterKpPromo && isPromo(intent)) continue;
                item.engagement = num(c, "last_engagement_time_utc_millis");
                if (hideStore != null && hideStore.isHidden(item, fromContinue)) continue;
                list.add(item);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return list;
    }

    static boolean isPromo(String intent) {
        if (intent == null) return false;
        if (intent.contains("ad_vendor=") || intent.contains("ad_type=")) return true;
        if (intent.contains("scheme=kpatv") || intent.startsWith("kpatv://")) {
            return !intent.contains("filmId=");
        }
        return false;
    }

    static int countRows(Context ctx, String uri) {
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(Uri.parse(uri),
                    new String[]{"package_name"}, null, null, null);
            return c == null ? -1 : c.getCount();
        } catch (Exception e) {
            return -1;
        } finally {
            if (c != null) c.close();
        }
    }

    static ApplicationInfo appInfo(PackageManager pm, String pkg, Map<String, ApplicationInfo> cache) {
        if (pkg == null || pkg.isEmpty()) return null;
        if (cache != null && cache.containsKey(pkg)) return cache.get(pkg);
        ApplicationInfo ai;
        try {
            ai = pm.getApplicationInfo(pkg, 0);
            if (!ai.enabled) ai = null;
        } catch (Exception e) {
            ai = null;
        }
        if (cache != null) cache.put(pkg, ai);
        return ai;
    }

    static String appLabel(PackageManager pm, ApplicationInfo ai) {
        if (ai == null) return null;
        CharSequence cs = pm.getApplicationLabel(ai);
        return cs == null ? null : cs.toString();
    }

    static String str(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? null : c.getString(i);
    }

    static long num(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? 0L : c.getLong(i);
    }

    private ProgramStore() {}
}
