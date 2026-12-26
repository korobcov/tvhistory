package com.nsof.tvhistory;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import java.util.Locale;

/** KinoPoisk integration: find a film/series deep-link via its search provider, cross-checking with JustWatch when ambiguous. */
final class Kinopoisk {

    interface Callback {
        void onResult(String deepLink);
    }

    private static final Uri SEARCH_URI =
            Uri.parse("content://ru.kinopoisk.tv.search.kinopoisk.tv/search_suggest_query");

    static void lookup(final Context ctx, final String title, final String year, final String original,
                       final String tmdbId, final boolean series, final Callback cb) {
        if (title == null || title.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String want = title.trim();
        final String wantNorm = normalizeTitle(want);
        final String wantOriginal = original == null ? "" : normalizeTitle(original);
        final boolean foreign = !wantOriginal.isEmpty() && !wantOriginal.equals(wantNorm);
        final boolean ambiguousRussian = !foreign && !wantNorm.contains(" ");
        if (ambiguousRussian && tmdbId != null && !tmdbId.isEmpty()) {
            JustWatch.lookup(ctx, want, tmdbId, series, new JustWatch.Callback() {
                @Override public void onResult(JustWatch.Result r) {
                    cb.onResult(r != null && r.kinopoisk != null ? "kpatv://film?filmId=" + r.kinopoisk : null);
                }
            });
            return;
        }
        final String qy = (year != null && !year.trim().isEmpty()) ? want + " " + year.trim() : want;
        Io.net(new Runnable() {
            @Override public void run() {
                final String deep = queryProvider(ctx, qy, wantNorm, wantOriginal, foreign, year);
                if (deep != null) {
                    Io.ui(new Runnable() {
                        @Override public void run() { cb.onResult(deep); }
                    });
                } else if (tmdbId != null && !tmdbId.isEmpty()) {
                    JustWatch.lookup(ctx, want, tmdbId, series, new JustWatch.Callback() {
                        @Override public void onResult(JustWatch.Result r) {
                            cb.onResult(r != null && r.kinopoisk != null ? "kpatv://film?filmId=" + r.kinopoisk : null);
                        }
                    });
                } else {
                    Io.ui(new Runnable() {
                        @Override public void run() { cb.onResult(null); }
                    });
                }
            }
        });
    }

    private static String queryProvider(Context ctx, String qy, String wantNorm,
                                        String wantOriginal, boolean foreign, String year) {
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(SEARCH_URI, null, " ?", new String[]{qy}, null);
            if (c == null) return null;
            int i1 = c.getColumnIndex("suggest_text_1");
            int i2 = c.getColumnIndex("suggest_text_2");
            int id = c.getColumnIndex("suggest_intent_data");
            int iYear = c.getColumnIndex("suggest_production_year");
            if (i1 < 0 || id < 0) return null;
            int wantYear = parseYear(year);
            String nearLink = null;
            String noYearLink = null;
            int noYearCount = 0;
            while (c.moveToNext()) {
                String t = c.getString(i1);
                String t2 = i2 >= 0 ? c.getString(i2) : null;
                String data = c.getString(id);
                String py = iYear >= 0 ? c.getString(iYear) : null;
                if (t == null || data == null || !data.startsWith("kpatv://")) continue;
                if (!normalizeTitle(t).equals(wantNorm)) continue;
                String gotOriginal = t2 == null ? "" : normalizeTitle(t2);
                boolean ok = foreign ? gotOriginal.equals(wantOriginal) : gotOriginal.isEmpty();
                if (!ok) continue;
                int gotYear = parseYear(py);
                if (wantYear > 0 && gotYear > 0) {
                    int diff = Math.abs(gotYear - wantYear);
                    if (diff == 0) return data;
                    if (diff == 1 && nearLink == null) nearLink = data;
                } else {
                    if (noYearLink == null) noYearLink = data;
                    noYearCount++;
                }
            }
            return nearLink != null ? nearLink : (noYearCount == 1 ? noYearLink : null);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }
    }

    static int parseYear(String s) {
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

    /** Lowercase and drop punctuation so "Бриджит Джонс: …" matches "Бриджит Джонс. …". */
    static String normalizeTitle(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private Kinopoisk() {}
}
