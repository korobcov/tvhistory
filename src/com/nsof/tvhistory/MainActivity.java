package com.nsof.tvhistory;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** "Продолжить просмотр" and "Избранное" read from the TV provider's Watch Next and preview programs. */
public class MainActivity extends Activity {

    private static final String PERM = "android.permission.READ_TV_LISTINGS";
    private static final String WATCH_NEXT = "content://android.media.tv/watch_next_program";
    private static final String PREVIEW = "content://android.media.tv/preview_program";

    private LinearLayout root;
    private android.widget.ScrollView scroller;
    private View firstCard;
    private HideStore hideStore;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        hideStore = new HideStore(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(36), dp(28), dp(36), dp(28));
        scroller = new android.widget.ScrollView(this);
        scroller.setFocusable(false);
        scroller.setBackgroundColor(0xFF0E0E10);
        scroller.addView(root, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        setContentView(scroller);
    }

    @Override protected void onResume() {
        super.onResume();
        if (checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{PERM}, 1);
        }
        rebuild();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] g) {
        super.onRequestPermissionsResult(code, p, g);
        rebuild();
    }

    private void rebuild() {
        root.removeAllViews();
        firstCard = null;

        List<Card.Item> continueWatching = read(WATCH_NEXT, false, new String[]{
                "title", "package_name", "type", "poster_art_uri", "intent_uri", "watch_next_type",
                "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
                "season_display_number", "episode_display_number", "episode_title"});
        List<Card.Item> favourites = read(PREVIEW, true, new String[]{
                "title", "package_name", "type", "poster_art_uri", "thumbnail_uri", "intent_uri",
                "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
                "season_display_number", "episode_display_number", "episode_title"});

        if (continueWatching.isEmpty() && favourites.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("Пока нечего показывать.\n\nЗапустите фильм или серию в Кинопоиске или Plex — "
                    + "просмотр появится здесь, а приложения добавят своё в избранное.");
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            none.setTextColor(0xFF9C9CA6);
            none.setLineSpacing(dp(6), 1f);
            none.setPadding(dp(8), dp(40), dp(40), 0);
            root.addView(none);
            return;
        }
        addRow("Продолжить просмотр", continueWatching,
                "Пока пусто. Запустите фильм в Кинопоиске, Plex или Lampa — он появится здесь.");

        // One row per app: "Избранное · Кинопоиск", then "Избранное · Plex" and so on.
        java.util.TreeMap<String, List<Card.Item>> byApp =
                new java.util.TreeMap<>(java.text.Collator.getInstance(new java.util.Locale("ru", "RU")));
        for (Card.Item item : favourites) {
            String key = item.app == null ? "Другое" : item.app;
            List<Card.Item> bucket = byApp.get(key);
            if (bucket == null) {
                bucket = new ArrayList<>();
                byApp.put(key, bucket);
            }
            bucket.add(item);
        }
        if (byApp.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("Приложения пока ничего не добавили в избранное.");
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            none.setTextColor(0xFF7C7C85);
            none.setPadding(dp(8), 0, 0, dp(16));
            root.addView(none);
        }
        for (java.util.Map.Entry<String, List<Card.Item>> group : byApp.entrySet()) {
            addRow("Избранное · " + group.getKey(), group.getValue(), "Пусто.");
        }
        if (hideStore.count() > 0) {
            final TextView undo = new TextView(this);
            undo.setText("Скрыто: " + hideStore.count() + "  ·  вернуть всё");
            undo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            undo.setTextColor(0xFFE8E8EA);
            undo.setGravity(android.view.Gravity.CENTER);
            undo.setPadding(dp(26), dp(13), dp(26), dp(13));
            undo.setBackground(buttonFace(false));
            undo.setFocusable(true);
            undo.setClickable(true);
            undo.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    undo.setBackground(buttonFace(focused));
                    undo.setTextColor(focused ? 0xFF101014 : 0xFFE8E8EA);
                    undo.animate().scaleX(focused ? 1.06f : 1f).scaleY(focused ? 1.06f : 1f)
                            .setDuration(90).start();
                }
            });
            undo.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    hideStore.clear();
                    rebuild();
                }
            });
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            ulp.setMargins(dp(8), dp(24), 0, dp(8));
            undo.setLayoutParams(ulp);
            root.addView(undo);
        }

        final View focusTarget = firstCard;
        if (focusTarget != null) {
            focusTarget.post(new Runnable() {
                @Override public void run() { focusTarget.requestFocus(); }
            });
        }
    }

    /** Long press on a card: a small panel offering to take it off the shelves. */
    private void askHide(final Card.Item item) {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(24), dp(28), dp(22));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("Скрыть с полки?");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(0xFFF2F2F5);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText(item.title);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, dp(8), 0, dp(18));
        box.addView(sub);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        final View hide = dialogButton("Скрыть");
        hide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideStore.hide(item);
                dialog.dismiss();
                rebuild();
            }
        });
        row.addView(hide);

        View cancel = dialogButton("Отмена");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(14);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        row.addView(cancel);

        box.addView(row);
        dialog.setContentView(box);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(0));
            dialog.getWindow().setLayout(dp(520), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
        hide.requestFocus();
    }

    private View dialogButton(String label) {
        final TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(android.view.Gravity.CENTER);
        b.setPadding(dp(26), dp(13), dp(26), dp(13));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE8E8EA);
        b.setBackground(buttonFace(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(buttonFace(focused));
                b.setTextColor(focused ? 0xFF101014 : 0xFFE8E8EA);
            }
        });
        return b;
    }

    private android.graphics.drawable.GradientDrawable buttonFace(boolean focused) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(dp(10));
        if (focused) {
            d.setColor(0xFFF4F4F7);
            d.setStroke(dp(2), 0xFFFFFFFF);
        } else {
            d.setColor(0xFF2A2A31);
            d.setStroke(dp(2), 0xFF565660);
        }
        return d;
    }

    private void addRow(String title, List<Card.Item> items, String empty) {
        TextView head = new TextView(this);
        head.setText(title);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        head.setTextColor(0xFFB9B9C0);
        head.setPadding(dp(8), dp(18), 0, dp(12));
        root.addView(head);

        if (items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(empty);
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            none.setTextColor(0xFF7C7C85);
            none.setPadding(dp(8), 0, 0, dp(16));
            root.addView(none);
            return;
        }

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        for (Card.Item item : items) {
            final Card.Item entry = item;
            final Card card = new Card(this, entry, new View.OnClickListener() {
                @Override public void onClick(View v) { open(entry); }
            }, new Runnable() {
                @Override public void run() { askHide(entry); }
            });
            Tmdb.find(this, entry.title, entry.series, new Tmdb.Callback() {
                @Override public void onResult(org.json.JSONObject found) {
                    card.setPoster(Tmdb.posterUrl(found));
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Card.W, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(16);
            card.setLayoutParams(lp);
            line.addView(card);
            if (firstCard == null) firstCard = card;
        }
        scroll.addView(line);
        root.addView(scroll);
    }

    /** A card opens the title's page; only its button hands over to the service. */
    private void open(Card.Item item) {
        Intent detail = new Intent(this, DetailActivity.class);
        detail.putExtra("title", item.title);
        detail.putExtra("intent", item.intentUri);
        detail.putExtra("app", item.app);
        detail.putExtra("poster", item.poster);
        detail.putExtra("series", item.series);
        detail.putExtra("season", item.season);
        detail.putExtra("episode", item.episode);
        detail.putExtra("episodeTitle", item.episodeTitle);
        detail.putExtra("pkg", item.pkg);
        startActivity(detail);
    }

    /** Reads a table into items, newest first, no duplicates by title. */
    private List<Card.Item> read(String uri, boolean groupByApp, String[] cols) {
        List<Card.Item> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        ContentResolver cr = getContentResolver();
        Cursor c = null;
        try {
            c = cr.query(Uri.parse(uri), cols, null, null, null);
            if (c == null) return list;
            while (c.moveToNext()) {
                String pkg = str(c, "package_name");
                if (pkg != null && NOISE.contains(pkg)) continue;
                android.content.pm.ApplicationInfo ai = appInfo(pkg);
                if (ai == null) continue;
                String title = str(c, "title");
                String intent = str(c, "intent_uri");
                if (title == null && intent == null) continue;
                String key = title == null ? "id:" + intent : title.trim().toLowerCase();
                if (!seen.add(key)) continue;
                String art = str(c, "poster_art_uri");
                if (art == null) art = str(c, "thumbnail_uri");
                int type = (int) num(c, "type");
                long duration = num(c, "duration_millis");
                // A nine-minute entry is an episode, whatever the provider typed it as; that keeps a
                // "Луана" cartoon from being matched to the 1968 film of the same name.
                boolean series = type == 1 || type == 2 || type == 4
                        || (duration > 0 && duration < 45L * 60L * 1000L);
                Card.Item item = new Card.Item(title, art, intent,
                        num(c, "last_playback_position_millis"), duration,
                        label(ai), series,
                        (int) num(c, "season_display_number"), (int) num(c, "episode_display_number"),
                        str(c, "episode_title"), ai.packageName);
                if (groupByApp && isPromo(intent)) continue;
                item.engagement = num(c, "last_engagement_time_utc_millis");
                if (hideStore.isHidden(item)) continue;
                list.add(item);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        // Favourites are grouped by the app that published them, newest first inside a group.
        final java.text.Collator ru = java.text.Collator.getInstance(new java.util.Locale("ru", "RU"));
        Collections.sort(list, new java.util.Comparator<Card.Item>() {
            @Override public int compare(Card.Item a, Card.Item b) {
                if (groupByApp) {
                    String x = a.app == null ? "\uffff" : a.app;
                    String y = b.app == null ? "\uffff" : b.app;
                    int byApp = ru.compare(x, y);
                    if (byApp != 0) return byApp;
                }
                return Long.compare(b.engagement, a.engagement);
            }
        });
        return list;
    }

    /** Stock launchers and recommendation engines publish promo rows that are pure noise here. */
    private static final java.util.Set<String> NOISE = new java.util.HashSet<>(java.util.Arrays.asList(
            "com.google.android.tvlauncher",
            "com.google.android.tvrecommendations",
            "com.google.android.videos",
            "com.android.vending"));

    /**
     * Services mix adverts into their favourites: Kinopoisk marks them with ad_vendor/ad_type in the
     * deep link, and puts section banners ("Новый раздел…") on a non-film intent instead of a film id.
     */
    private static boolean isPromo(String intent) {
        if (intent == null) return false;
        if (intent.contains("ad_vendor=") || intent.contains("ad_type=")) return true;
        if (intent.contains("scheme=kpatv") || intent.startsWith("kpatv://")) {
            return !intent.contains("filmId=");
        }
        return false;
    }

    /** A row from an app that is uninstalled or disabled would only show a dead tile. */
    private android.content.pm.ApplicationInfo appInfo(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            return ai.enabled ? ai : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String label(android.content.pm.ApplicationInfo ai) {
        if (ai == null) return null;
        CharSequence cs = getPackageManager().getApplicationLabel(ai);
        return cs == null ? null : cs.toString();
    }

    private static String str(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? null : c.getString(i);
    }

    private static long num(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? 0L : c.getLong(i);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
