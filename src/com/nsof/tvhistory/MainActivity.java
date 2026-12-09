package com.nsof.tvhistory;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The shelves: Continue watching and one Favourites shelf per app. Cards open a title page, a held OK
 * opens a small menu (move / hide), and moving rearranges shelves and cards with the arrow keys.
 */
public class MainActivity extends Activity {

    private static final String PERM = "android.permission.READ_TV_LISTINGS";
    private static final String WATCH_NEXT = "content://android.media.tv/watch_next_program";
    private static final String PREVIEW = "content://android.media.tv/preview_program";

    private Prefs prefs;
    private HideStore hideStore;
    private ScrollView scroller;
    private LinearLayout root;
    private View firstCard;

    private boolean moveMode;
    private int focusShelf = -1, focusCard = -1;
    private View focusAfterRebuild;

    private final List<Shelf> shelves = new ArrayList<>();

    private static final class Shelf {
        final String title, key;
        final List<Card.Item> items;
        final boolean continueShelf;

        Shelf(String title, String key, List<Card.Item> items, boolean continueShelf) {
            this.title = title;
            this.key = key;
            this.items = items;
            this.continueShelf = continueShelf;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        hideStore = new HideStore(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(36), dp(20), dp(36), dp(28));

        scroller = new ScrollView(this);
        scroller.setBackgroundColor(0xFF0E0E10);
        scroller.setFocusable(false);
        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(scroller);
    }

    @Override protected void onPause() {
        super.onPause();
        // Leaving the screen finishes rearranging; every step was already saved.
        moveMode = false;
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

    // — building —

    private void rebuild() {
        loadRows();
        renderShelves();
    }

    /** Reads the provider and builds the shelf list; ordering included, views untouched. */
    private void loadRows() {
        shelves.clear();

        List<Card.Item> cont = read(WATCH_NEXT, false, new String[]{
                "title", "package_name", "type", "poster_art_uri", "intent_uri", "watch_next_type",
                "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
                "season_display_number", "episode_display_number", "episode_title"});
        List<Card.Item> favs = read(PREVIEW, true, new String[]{
                "title", "package_name", "type", "poster_art_uri", "thumbnail_uri", "intent_uri",
                "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
                "season_display_number", "episode_display_number", "episode_title"});

        if (prefs.showContinue()) {
            shelves.add(new Shelf("Продолжить просмотр", "", cont, true));
        }
        if (prefs.showFavourites()) {
            TreeMap<String, List<Card.Item>> byApp =
                    new TreeMap<>(java.text.Collator.getInstance(new java.util.Locale("ru", "RU")));
            for (Card.Item item : favs) {
                String key = item.app == null ? "Другое" : item.app;
                List<Card.Item> bucket = byApp.get(key);
                if (bucket == null) {
                    bucket = new ArrayList<>();
                    byApp.put(key, bucket);
                }
                bucket.add(item);
            }
            for (Map.Entry<String, List<Card.Item>> e : byApp.entrySet()) {
                shelves.add(new Shelf("Избранное · " + e.getKey(), e.getKey(), e.getValue(), false));
            }
        }

        orderShelves();
        for (Shelf s : shelves) orderItems(s);
    }

    /** Draws what is already in {@link #shelves}; used by rebuild and by the move mode. */
    private void renderShelves() {
        root.removeAllViews();
        firstCard = null;
        focusAfterRebuild = null;
        addGearRow();

        if (shelves.isEmpty() || allEmpty()) {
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

        if (moveMode) {
            TextView hint = new TextView(this);
            hint.setText("Расстановка:  ↑↓ — полка,  ←→ — карточка,  ОК — готово");
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            hint.setTextColor(0xFF5CD6C0);
            hint.setPadding(dp(8), dp(4), 0, dp(10));
            root.addView(hint);
        }

        for (int i = 0; i < shelves.size(); i++) {
            addShelfRow(shelves.get(i), i);
        }

        if (hideStore.count() > 0) {
            final TextView undo = new TextView(this);
            undo.setText("Скрыто: " + hideStore.count() + "  ·  вернуть всё");
            undo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            undo.setTextColor(0xFFE8E8EA);
            undo.setGravity(Gravity.CENTER);
            undo.setPadding(dp(26), dp(13), dp(26), dp(13));
            undo.setBackground(face(false));
            undo.setFocusable(true);
            undo.setClickable(true);
            undo.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    undo.setBackground(face(focused));
                    undo.setTextColor(focused ? 0xFF101014 : 0xFFE8E8EA);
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
            ulp.setMargins(dp(8), dp(22), 0, dp(8));
            undo.setLayoutParams(ulp);
            root.addView(undo);
        }

        View focusTarget = moveMode && focusAfterRebuild != null ? focusAfterRebuild : firstCard;
        if (focusTarget != null) {
            final View f = focusTarget;
            f.post(new Runnable() {
                @Override public void run() { f.requestFocus(); }
            });
        }
    }

    private boolean allEmpty() {
        for (Shelf s : shelves) if (!s.items.isEmpty()) return false;
        return true;
    }

    private void addGearRow() {
        TextView gear = new TextView(this);
        gear.setText("Настройки");
        gear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        gear.setTextColor(0xFF9C9CA6);
        gear.setPadding(dp(14), dp(8), dp(14), dp(8));
        gear.setFocusable(true);
        gear.setClickable(true);
        gear.setBackground(face(false));
        gear.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });
        gear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.addView(gear);
        root.addView(row);
    }

    private void addShelfRow(final Shelf shelf, final int shelfIndex) {
        TextView head = new TextView(this);
        head.setText(shelf.title);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        head.setTextColor(0xFFB9B9C0);
        head.setPadding(dp(8), dp(16), 0, dp(10));
        root.addView(head);

        if (shelf.items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("Пока пусто. Запустите фильм — он появится здесь.");
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            none.setTextColor(0xFF7C7C85);
            none.setPadding(dp(8), 0, 0, dp(12));
            root.addView(none);
            return;
        }

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);

        for (int i = 0; i < shelf.items.size(); i++) {
            final Card.Item item = shelf.items.get(i);
            final int cardIndex = i;
            final Card card = new Card(this, item, new View.OnClickListener() {
                @Override public void onClick(View v) { open(item); }
            }, new Runnable() {
                @Override public void run() { askMenu(item, shelf, shelfIndex, cardIndex); }
            }, prefs);
            card.setTag(shelfIndex);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    Card.widthFor(prefs), LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(16);
            card.setLayoutParams(lp);
            line.addView(card);

            if (firstCard == null) firstCard = card;
            if (shelfIndex == focusShelf && cardIndex == focusCard) focusAfterRebuild = card;

            if (item.tmdbPoster != null) {
                if (!item.tmdbPoster.isEmpty()) card.setPoster(item.tmdbPoster);
            } else {
                final String title = item.title;
                final boolean series = item.series;
                Tmdb.find(this, title, series, new Tmdb.Callback() {
                    @Override public void onResult(org.json.JSONObject found) {
                        String url = Tmdb.posterUrl(found);
                        item.tmdbPoster = url == null ? "" : url;
                        if (url != null) card.setPoster(url);
                    }
                });
            }
        }

        scroll.addView(line);
        root.addView(scroll);
    }

    // — order —

    private void orderShelves() {
        String mode = prefs.shelfSort();
        if (Prefs.SORT_MANUAL.equals(mode)) {
            List<String> order = prefs.shelfOrder();
            final Map<String, Integer> rank = new LinkedHashMap<>();
            for (int i = 0; i < order.size(); i++) rank.put(order.get(i), i);
            Collections.sort(shelves, new java.util.Comparator<Shelf>() {
                @Override public int compare(Shelf a, Shelf b) {
                    Integer ra = rank.get(a.title), rb = rank.get(b.title);
                    if (ra == null && rb == null) return 0;
                    if (ra == null) return 1;
                    if (rb == null) return -1;
                    return Integer.compare(ra, rb);
                }
            });
            return;
        }
        if (Prefs.SORT_COUNT.equals(mode)) {
            Collections.sort(shelves, new java.util.Comparator<Shelf>() {
                @Override public int compare(Shelf a, Shelf b) {
                    return Integer.compare(b.items.size(), a.items.size());
                }
            });
        } else if (Prefs.SORT_RECENT.equals(mode)) {
            Collections.sort(shelves, new java.util.Comparator<Shelf>() {
                @Override public int compare(Shelf a, Shelf b) {
                    return Long.compare(newest(b.items), newest(a.items));
                }
            });
        } else {
            final java.text.Collator ru = java.text.Collator.getInstance(new java.util.Locale("ru", "RU"));
            Collections.sort(shelves, new java.util.Comparator<Shelf>() {
                @Override public int compare(Shelf a, Shelf b) {
                    if (a.continueShelf != b.continueShelf) return a.continueShelf ? -1 : 1;
                    return ru.compare(a.title, b.title);
                }
            });
        }
        // "Continue watching" at the requested end
        for (int i = 0; i < shelves.size(); i++) {
            if (shelves.get(i).continueShelf) {
                Shelf s = shelves.remove(i);
                if (prefs.continueFirst()) shelves.add(0, s);
                else shelves.add(s);
                break;
            }
        }
    }

    private void orderItems(Shelf shelf) {
        if (Prefs.SORT_MANUAL.equals(prefs.itemSort())) {
            final List<String> order = prefs.itemOrder(shelf.key);
            if (!order.isEmpty()) {
                Collections.sort(shelf.items, new java.util.Comparator<Card.Item>() {
                    @Override public int compare(Card.Item a, Card.Item b) {
                        int ia = order.indexOf(HideStore.keyOf(a));
                        int ib = order.indexOf(HideStore.keyOf(b));
                        if (ia < 0 && ib < 0) return 0;
                        if (ia < 0) return 1;
                        if (ib < 0) return -1;
                        return Integer.compare(ia, ib);
                    }
                });
            }
            return;
        }
        if (Prefs.SORT_NAME.equals(prefs.itemSort())) {
            final java.text.Collator ru = java.text.Collator.getInstance(new java.util.Locale("ru", "RU"));
            Collections.sort(shelf.items, new java.util.Comparator<Card.Item>() {
                @Override public int compare(Card.Item a, Card.Item b) { return ru.compare(a.title, b.title); }
            });
        } else {
            Collections.sort(shelf.items, new java.util.Comparator<Card.Item>() {
                @Override public int compare(Card.Item a, Card.Item b) {
                    return Long.compare(b.engagement, a.engagement);
                }
            });
        }
    }

    private static long newest(List<Card.Item> items) {
        long max = 0;
        for (Card.Item i : items) max = Math.max(max, i.engagement);
        return max;
    }

    // — move mode —

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (!moveMode && e.getAction() == KeyEvent.ACTION_DOWN
                && e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT && atRowStart()) {
            enterMoveMode(focusShelf, 0);
            return true;
        }
        if (moveMode) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                switch (e.getKeyCode()) {
                    case KeyEvent.KEYCODE_DPAD_UP:    moveShelf(-1); return true;
                    case KeyEvent.KEYCODE_DPAD_DOWN:  moveShelf(1);  return true;
                    case KeyEvent.KEYCODE_DPAD_LEFT:  moveCard(-1);  return true;
                    case KeyEvent.KEYCODE_DPAD_RIGHT: moveCard(1);   return true;
                    case KeyEvent.KEYCODE_DPAD_CENTER:
                    case KeyEvent.KEYCODE_ENTER:
                    case KeyEvent.KEYCODE_BACK:
                        exitMoveMode();
                        return true;
                    default:
                        break;
                }
            }
            return super.dispatchKeyEvent(e);
        }
        return super.dispatchKeyEvent(e);
    }

    /** True when the focused card is the first one in its row — there is nothing further left. */
    private boolean atRowStart() {
        View focused = getCurrentFocus();
        if (focused == null || !(focused instanceof Card)) return false;
        if (!(focused.getParent() instanceof LinearLayout)) return false;
        LinearLayout line = (LinearLayout) focused.getParent();
        if (line.indexOfChild(focused) != 0) return false;
        if (!(focused.getTag() instanceof Integer)) return false;
        focusShelf = (Integer) focused.getTag();
        focusCard = 0;
        return true;
    }

    private void enterMoveMode(int shelfIndex, int cardIndex) {
        moveMode = true;
        focusShelf = shelfIndex;
        focusCard = cardIndex;
        rebuild();
        // The hint must be seen: without it the mode looks like broken navigation.
        if (scroller != null) {
            scroller.post(new Runnable() {
                @Override public void run() { scroller.smoothScrollTo(0, 0); }
            });
        }
    }

    private void exitMoveMode() {
        moveMode = false;
        prefs.shelfSort(Prefs.SORT_MANUAL);
        prefs.itemSort(Prefs.SORT_MANUAL);
        rebuild();
    }

    private void moveShelf(int delta) {
        View focused = getCurrentFocus();
        if (focused != null && focused.getTag() instanceof Integer) {
            focusShelf = (Integer) focused.getTag();
            if (focused.getParent() instanceof LinearLayout) {
                focusCard = ((LinearLayout) focused.getParent()).indexOfChild(focused);
            }
        }
        int i = focusShelf;
        int j = i + delta;
        if (i < 0 || j < 0 || j >= shelves.size()) return;
        Collections.swap(shelves, i, j);
        List<String> order = new ArrayList<>();
        for (Shelf s : shelves) order.add(s.title);
        prefs.shelfOrder(order);
        prefs.shelfSort(Prefs.SORT_MANUAL);   // the arrangement is what the viewer just made
        focusShelf = j;
        focusCard = Math.min(focusCard, shelves.get(j).items.size() - 1);
        renderShelves();
    }

    private void moveCard(int delta) {
        // Always act on what is focused right now: the stored indices go stale after any rebuild.
        View focused = getCurrentFocus();
        if (focused == null || !(focused.getParent() instanceof LinearLayout)) return;
        LinearLayout line = (LinearLayout) focused.getParent();
        int cardIndex = line.indexOfChild(focused);
        int shelfIndex = focused.getTag() instanceof Integer ? (Integer) focused.getTag() : -1;
        if (shelfIndex < 0 || shelfIndex >= shelves.size() || cardIndex < 0) return;
        focusShelf = shelfIndex;
        focusCard = cardIndex;

        Shelf shelf = shelves.get(focusShelf);
        int i = focusCard;
        int j = i + delta;
        if (i < 0 || j < 0 || j >= shelf.items.size()) return;
        Collections.swap(shelf.items, i, j);
        List<String> order = new ArrayList<>();
        for (Card.Item it : shelf.items) order.add(HideStore.keyOf(it));
        prefs.itemOrder(shelf.key, order);
        prefs.itemSort(Prefs.SORT_MANUAL);
        focusCard = j;
        renderShelves();
    }

    // — data —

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
                ApplicationInfo ai = appInfo(pkg);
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
                boolean series = type == 1 || type == 2 || type == 4
                        || (duration > 0 && duration < 45L * 60L * 1000L);
                Card.Item item = new Card.Item(title, art, intent,
                        num(c, "last_playback_position_millis"), duration,
                        label(ai), series,
                        (int) num(c, "season_display_number"), (int) num(c, "episode_display_number"),
                        str(c, "episode_title"), ai.packageName);
                if (groupByApp && prefs.hideKinopoiskAds() && isPromo(intent)) continue;
                item.engagement = num(c, "last_engagement_time_utc_millis");
                if (hideStore.isHidden(item)) continue;
                list.add(item);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return list;
    }

    private static boolean isPromo(String intent) {
        if (intent == null) return false;
        if (intent.contains("ad_vendor=") || intent.contains("ad_type=")) return true;
        if (intent.contains("scheme=kpatv") || intent.startsWith("kpatv://")) {
            return !intent.contains("filmId=");
        }
        return false;
    }

    private static final Set<String> NOISE = new HashSet<>(java.util.Arrays.asList(
            "com.google.android.tvlauncher",
            "com.google.android.tvrecommendations",
            "com.google.android.videos",
            "com.android.vending"));

    private final Map<String, ApplicationInfo> appCache = new LinkedHashMap<>();

    private ApplicationInfo appInfo(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        if (appCache.containsKey(pkg)) return appCache.get(pkg);
        ApplicationInfo ai;
        try {
            ai = getPackageManager().getApplicationInfo(pkg, 0);
            if (!ai.enabled) ai = null;
        } catch (Exception e) {
            ai = null;
        }
        appCache.put(pkg, ai);
        return ai;
    }

    private String label(ApplicationInfo ai) {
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
        if (prefs.clickOpensService()) detail.putExtra("openNow", true);
        startActivity(detail);
    }

    // — menus —

    private void askMenu(final Card.Item item, final Shelf shelf, final int shelfIndex, final int cardIndex) {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(24), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView title = new TextView(this);
        title.setText(item.title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(0xFFF2F2F5);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText(shelf.title);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, dp(6), 0, dp(16));
        box.addView(sub);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        View hide = dialogButton("Скрыть");
        hide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideStore.hide(item);
                dialog.dismiss();
                rebuild();
            }
        });
        row.addView(hide);

        View cancel = dialogButton("Отмена");
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(12);
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        row.addView(cancel);

        box.addView(row);
        dialog.setContentView(box);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dialog.getWindow().setLayout(dp(760), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
        hide.requestFocus();
    }

    private View dialogButton(String label) {
        final TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(24), dp(13), dp(24), dp(13));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE8E8EA);
        b.setBackground(face(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(face(focused));
                b.setTextColor(focused ? 0xFF101014 : 0xFFE8E8EA);
                b.animate().scaleX(focused ? 1.05f : 1f).scaleY(focused ? 1.05f : 1f).setDuration(90).start();
            }
        });
        return b;
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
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

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
