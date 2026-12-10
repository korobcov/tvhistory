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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The shelves: Continue watching and one Favourites shelf per app. A card opens its title page, a held
 * OK hides it, and the arrows next to a shelf title put the shelves in whatever order the viewer wants.
 */
public class MainActivity extends Activity {

    private static final String PERM = "android.permission.READ_TV_LISTINGS";
    private static final String WATCH_NEXT = "content://android.media.tv/watch_next_program";
    private static final String PREVIEW = "content://android.media.tv/preview_program";
    private static final String CONTINUE_ID = "continue";

    private Prefs prefs;
    private HideStore hideStore;
    private PosterStore posterStore;
    private ScrollView scroller;
    private LinearLayout root;
    private View firstCard;

    /** id of the shelf being rearranged, null when nothing is being moved. */
    private String reorderingId;

    private final List<Shelf> shelves = new ArrayList<>();
    private final Map<String, View> sortButtons = new HashMap<>();
    private final Map<String, View> blocks = new HashMap<>();
    private final Map<String, List<View>> shelfCards = new HashMap<>();
    private View gearView;
    /** Where the focus must land after a rebuild: the card that was opened, or the gear button. */
    private String returnShelfId;
    private int returnIndex = -1;
    private boolean returnToGear;
    private final Map<String, ApplicationInfo> appCache = new LinkedHashMap<>();

    private View focusAfterRebuild;

    /** A shelf: stable id for storage, the title the viewer reads, and its cards. */
    private static final class Shelf {
        final String id;
        final String title;
        final List<Card.Item> items;
        final boolean continueShelf;

        Shelf(String id, String title, List<Card.Item> items, boolean continueShelf) {
            this.id = id;
            this.title = title;
            this.items = items;
            this.continueShelf = continueShelf;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);
        hideStore = new HideStore(this);
        posterStore = new PosterStore(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(24), dp(48), dp(36));
        root.setClipChildren(false);       // a focused card grows, the frame must not be cut
        root.setClipToPadding(false);

        scroller = new ScrollView(this);
        scroller.setBackgroundColor(0xFF0E0E10);
        scroller.setFocusable(false);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);
        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(scroller);
    }

    @Override protected void onPause() {
        super.onPause();
        reorderingId = null;   // every step was saved already
    }

    @Override protected void onResume() {
        super.onResume();
        T.init(prefs);   // the interface language may have been changed in the settings panel
        if (checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{PERM}, 1);
        }
        rebuild();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] g) {
        super.onRequestPermissionsResult(code, p, g);
        rebuild();
    }

    // — model —

    private void rebuild() {
        loadRows();
        renderShelves(null, 0);
        getWindow().getDecorView().postDelayed(new Runnable() {
            @Override public void run() {
                if (prefs.checkUpdates()) checkUpdates(false);
            }
        }, 2500);
    }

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
            shelves.add(new Shelf(CONTINUE_ID, T.of("Продолжить просмотр"), cont, true));
        }
        if (prefs.showFavourites()) {
            // grouped by package, so the shelf id stays the same even if the label is worded differently
            TreeMap<String, List<Card.Item>> byPkg =
                    new TreeMap<>(java.text.Collator.getInstance(new java.util.Locale("ru", "RU")));
            Map<String, String> labels = new HashMap<>();
            for (Card.Item item : favs) {
                String pkg = item.pkg == null ? (item.app == null ? "other" : item.app) : item.pkg;
                List<Card.Item> bucket = byPkg.get(pkg);
                if (bucket == null) {
                    bucket = new ArrayList<>();
                    byPkg.put(pkg, bucket);
                }
                bucket.add(item);
                if (!labels.containsKey(pkg)) labels.put(pkg, item.app == null ? pkg : item.app);
            }
            for (Map.Entry<String, List<Card.Item>> e : byPkg.entrySet()) {
                String pkg = e.getKey();
                shelves.add(new Shelf("app:" + pkg, T.of("Избранное · ") + labels.get(pkg), e.getValue(), false));
            }
        }

        // Shelves the viewer switched off in the settings.
        java.util.Iterator<Shelf> it = shelves.iterator();
        while (it.hasNext()) {
            if (prefs.shelfHidden(it.next().id)) it.remove();
        }

        orderShelves();
        for (Shelf s : shelves) orderItems(s);
    }

    private void orderShelves() {
        String mode = prefs.shelfSort();

        if (Prefs.SORT_MANUAL.equals(mode)) {
            final List<String> order = prefs.shelfOrder();
            if (order.isEmpty()) {
                // carry an arrangement made before shelves had ids
                applyLegacyOrder();
                return;
            }
            final Map<String, Integer> rank = new LinkedHashMap<>();
            for (int i = 0; i < order.size(); i++) rank.put(order.get(i), i);
            Collections.sort(shelves, new java.util.Comparator<Shelf>() {
                @Override public int compare(Shelf a, Shelf b) {
                    Integer ra = rank.get(a.id), rb = rank.get(b.id);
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
        for (int i = 0; i < shelves.size(); i++) {
            if (shelves.get(i).continueShelf) {
                Shelf s = shelves.remove(i);
                if (prefs.continueFirst()) shelves.add(0, s);
                else shelves.add(s);
                break;
            }
        }
    }

    private void applyLegacyOrder() {
        List<String> legacy = prefs.legacyShelfOrder();
        if (legacy.isEmpty()) return;
        final List<String> titles = legacy;
        Collections.sort(shelves, new java.util.Comparator<Shelf>() {
            @Override public int compare(Shelf a, Shelf b) {
                int ia = titles.indexOf(a.title), ib = titles.indexOf(b.title);
                if (ia < 0 && ib < 0) return 0;
                if (ia < 0) return 1;
                if (ib < 0) return -1;
                return Integer.compare(ia, ib);
            }
        });
        saveOrder();
    }

    private void saveOrder() {
        List<String> ids = new ArrayList<>();
        for (Shelf s : shelves) ids.add(s.id);
        prefs.shelfOrder(ids);
        prefs.shelfSort(Prefs.SORT_MANUAL);
    }

    private void orderItems(Shelf shelf) {
        if (Prefs.SORT_MANUAL.equals(prefs.itemSort())) {
            final List<String> order = prefs.itemOrder(shelfTitleKey(shelf));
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

    /** Item order is stored per shelf; the old storage used the shelf label, so keep that key. */
    private String shelfTitleKey(Shelf shelf) {
        return shelf.continueShelf ? "" : shelf.title.replace(T.of("Избранное · "), "");
    }

    private static long newest(List<Card.Item> items) {
        long max = 0;
        for (Card.Item i : items) max = Math.max(max, i.engagement);
        return max;
    }

    // — rendering —

    private void renderShelves(String animateId, int shiftPx) {
        int oldTop = -1;
        if (animateId != null && blocks.containsKey(animateId)) oldTop = blocks.get(animateId).getTop();

        root.removeAllViews();
        sortButtons.clear();
        blocks.clear();
        shelfCards.clear();
        firstCard = null;
        focusAfterRebuild = null;

        addGearRow();

        if (shelves.isEmpty() || allEmpty()) {
            TextView none = new TextView(this);
            none.setText(T.of("Пока нечего показывать.\n\nЗапустите фильм или серию в Кинопоиске или Plex — ")
                    + T.of("просмотр появится здесь, а приложения добавят своё в избранное."));
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            none.setTextColor(0xFF9C9CA6);
            none.setLineSpacing(dp(6), 1f);
            none.setPadding(dp(8), dp(40), dp(40), 0);
            root.addView(none);
            return;
        }

        for (int i = 0; i < shelves.size(); i++) addShelfBlock(shelves.get(i), i);

        if (hideStore.count() > 0) {
            final TextView undo = new TextView(this);
            undo.setText(T.hiddenCount(hideStore.count()));
            undo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            undo.setTextColor(0xFFE6E1E6);
            undo.setGravity(Gravity.CENTER);
            undo.setPadding(dp(26), dp(13), dp(26), dp(13));
            undo.setBackground(face(false));
            undo.setFocusable(true);
            undo.setClickable(true);
            undo.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    undo.setBackground(face(focused));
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

        // The moved shelf slides into its new place.
        if (animateId != null && oldTop >= 0 && blocks.containsKey(animateId)) {
            final View block = blocks.get(animateId);
            final int delta = oldTop - block.getTop();
            if (delta != 0) {
                block.setTranslationY(delta);
                block.animate().translationY(0f).setDuration(180).start();
            }
        }

        View target = focusAfterRebuild;
        if (target == null && returnToGear) {
            target = gearView;
            returnToGear = false;
        }
        if (target == null && returnShelfId != null) {
            target = cardAt(returnShelfId, returnIndex);
            returnShelfId = null;
            returnIndex = -1;
        }
        if (target == null && reorderingId != null) target = sortButtons.get(reorderingId);
        if (target == null) target = firstCard;
        if (target != null) {
            final View f = target;
            f.post(new Runnable() {
                @Override public void run() {
                    // ScrollView brings a focused child into view by itself; asking twice made it jump.
                    f.requestFocus();
                }
            });
        }
    }

    private void addShelfBlock(final Shelf shelf, int index) {
        final boolean active = shelf.id.equals(reorderingId);

        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setClipChildren(false);
        block.setClipToPadding(false);
        if (active) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFF1D2B2A);
            bg.setCornerRadius(dp(12));
            bg.setStroke(dp(2), 0xFF5CD6C0);
            block.setBackground(bg);
        }

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView sort = new TextView(this);
        sort.setText("↑\n↓");
        sort.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sort.setLineSpacing(0f, 0.85f);
        sort.setGravity(Gravity.CENTER);
        sort.setPadding(dp(12), dp(6), dp(12), dp(6));
        sort.setMinHeight(dp(48));
        sort.setMinWidth(dp(48));
        sort.setTextColor(0xFFE6E1E6);
        sort.setBackground(face(false));
        sort.setFocusable(true);
        sort.setClickable(true);
        // Hidden until the viewer presses left on the first card of this row: the list stays clean.
        sort.setVisibility(active ? View.VISIBLE : View.GONE);
        sort.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                if (!focused && !shelf.id.equals(reorderingId)) v.setVisibility(View.GONE);
            }
        });
        sort.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (shelf.id.equals(reorderingId)) endReorder();
                else beginReorder(shelf);
            }
        });
        // The button sits at the very edge of the row: left from it must not slide to another
        // shelf, and right/down return to the first card.
        sort.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent e) {
                if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    List<View> cards = shelfCards.get(shelf.id);
                    if (cards != null && !cards.isEmpty()) {
                        cards.get(0).requestFocus();
                        return true;
                    }
                }
                return false;
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.rightMargin = dp(12);
        sort.setLayoutParams(slp);
        header.addView(sort);
        sortButtons.put(shelf.id, sort);

        TextView title = new TextView(this);
        title.setText(shelf.title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(active ? 0xFFBDEBE2 : 0xFFB9B9C0);
        header.addView(title);

        if (active) {
            TextView hint = new TextView(this);
            hint.setText(T.of("   ↑↓ переместить · ОК готово"));
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            hint.setTextColor(0xFF5CD6C0);
            header.addView(hint);
        }

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(dp(6), dp(14), 0, dp(8));
        header.setLayoutParams(hlp);
        block.addView(header);

        if (shelf.items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(T.of("Пока пусто. Запустите фильм — он появится здесь."));
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            none.setTextColor(0xFF7C7C85);
            none.setPadding(dp(8), 0, 0, dp(12));
            block.addView(none);
        } else {
            HorizontalScrollView scroll = new HorizontalScrollView(this);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.setClipChildren(false);
            scroll.setClipToPadding(false);
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setClipChildren(false);
            line.setClipToPadding(false);
            line.setPadding(0, dp(4), 0, dp(4));
            List<View> cardsOfShelf = new ArrayList<>();
            shelfCards.put(shelf.id, cardsOfShelf);

            for (int i = 0; i < shelf.items.size(); i++) {
                final Card.Item item = shelf.items.get(i);
                final Card card = new Card(this, item, new View.OnClickListener() {
                    @Override public void onClick(View v) { open(item); }
                }, new Runnable() {
                    @Override public void run() { askMenu(item, shelf); }
                }, prefs);
                card.setTag(shelf.id);

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Card.widthFor(prefs), LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = dp(16);
                card.setLayoutParams(lp);
                line.addView(card);
                cardsOfShelf.add(card);

                if (firstCard == null) firstCard = card;

                final String itemKey = HideStore.keyOf(item) + "|" + prefs.tmdbLangCode();
                // A poster already known from an earlier launch is painted straight away: no still,
                // no swap, no blink. Its title is painted too — but if an older build cached only the
                // poster, the name is still looked up, in the background.
                String cachedPoster = item.tmdbPoster != null ? item.tmdbPoster
                        : posterStore.known(itemKey) ? posterStore.get(itemKey) : null;
                String cachedTitle = posterStore.getTitle(itemKey);
                // A language without its own translation gets the English title from the cache.
                if (T.isArabic() && cachedTitle != null && !cachedTitle.isEmpty()
                        && !Tmdb.hasArabic(cachedTitle)) {
                    String english = posterStore.getEnglish(itemKey);
                    if (english != null && !english.isEmpty()) cachedTitle = english;
                }
                if (cachedPoster != null) {
                    item.tmdbPoster = cachedPoster;
                    if (!cachedPoster.isEmpty()) card.setPoster(cachedPoster);
                    if (cachedTitle != null && !cachedTitle.isEmpty()) {
                        card.setTitle(cachedTitle);
                        englishTitleIfNeeded(card, itemKey, item.title, item.series, cachedTitle);
                    }
                }
                if (cachedTitle == null || cachedTitle.isEmpty()) {
                    final String titleText = item.title;
                    final boolean series = item.series;
                    Tmdb.find(this, titleText, series, new Tmdb.Callback() {
                        @Override public void onResult(org.json.JSONObject found) {
                            String url = Tmdb.posterUrl(found);
                            String loc = Tmdb.localizedTitle(found);
                            item.tmdbPoster = url == null ? "" : url;
                            posterStore.put(itemKey, item.tmdbPoster, loc);
                            if (url != null && cachedPoster == null) card.setPoster(url);
                            card.setTitle(loc);
                        }
                    });
                }
            }
            scroll.addView(line);
            block.addView(scroll);
        }

        blocks.put(shelf.id, block);
        root.addView(block);
    }

    /**
     * TMDB often has no Arabic title and answers with the original script (Korean, Japanese).
     * English reads better there, so it is looked up once and painted over.
     */
    private void englishTitleIfNeeded(final Card card, final String itemKey, final String title,
                                      final boolean series, final String shown) {
        if (!T.isArabic() || shown == null || Tmdb.hasArabic(shown)) return;
        final String cachedEnglish = posterStore.getEnglish(itemKey);
        if (cachedEnglish != null && !cachedEnglish.isEmpty()) {
            card.setTitle(cachedEnglish);
            return;
        }
        Tmdb.findIn(this, title, series, "en-US", new android.os.Handler(getMainLooper()),
                new Tmdb.Callback() {
                    @Override public void onResult(org.json.JSONObject en) {
                        String name = Tmdb.localizedTitle(en);
                        if (name == null) return;
                        posterStore.putEnglish(itemKey, name);
                        card.setTitle(name);
                    }
                });
    }

    /** Asks GitHub for a newer release; offers it once per version unless asked by hand. */
    private void checkUpdates(final boolean manual) {
        Updater.check(this, new Updater.Callback() {
            @Override public void onResult(Updater.Release release, String notes) {
                if (release == null) {
                    if (manual) {
                        android.widget.Toast.makeText(MainActivity.this,
                                T.of("У вас последняя версия"), android.widget.Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                if (!manual && release.version.equals(prefs.offeredVersion())) return;
                UpdateUi.offer(MainActivity.this, release, notes);
            }
        });
    }

    // — rearranging —

    private void beginReorder(Shelf shelf) {
        reorderingId = shelf.id;
        renderShelves(null, 0);
    }

    private void endReorder() {
        final String was = reorderingId;
        reorderingId = null;
        saveOrder();
        renderShelves(null, 0);
        // The spec is explicit: focus comes back to the button that started this.
        View sort = was == null ? null : sortButtons.get(was);
        if (sort != null) {
            final View target = sort;
            target.post(new Runnable() {
                @Override public void run() { target.requestFocus(); }
            });
        }
    }

    private void moveShelf(int delta) {
        if (reorderingId == null) return;
        int from = indexOf(reorderingId);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= shelves.size()) return;   // edges: nothing happens
        Collections.swap(shelves, from, to);
        saveOrder();
        renderShelves(reorderingId, 0);
    }

    private int indexOf(String id) {
        for (int i = 0; i < shelves.size(); i++) if (shelves.get(i).id.equals(id)) return i;
        return -1;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (reorderingId != null) {
                switch (e.getKeyCode()) {
                    case KeyEvent.KEYCODE_DPAD_UP:
                        moveShelf(-1);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        moveShelf(1);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_CENTER:
                    case KeyEvent.KEYCODE_ENTER:
                    case KeyEvent.KEYCODE_BACK:
                        endReorder();
                        return true;
                    default:
                        break;
                }
            }
            if (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT) {
                // Android's own focus search picks a card on the shelf above when there is nothing
                // to the right, and the cursor flies away. Staying on the last poster is what a
                // viewer expects from the end of a shelf.
                View focused = getCurrentFocus();
                if (focused instanceof Card && isRowEnd(focused)) {
                    return true;
                }
            }
            if (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT) {
                View focused = getCurrentFocus();
                if (focused instanceof Card && isRowStart(focused)) {
                    final View sort = sortButtons.get(String.valueOf(focused.getTag()));
                    if (sort != null) {
                        sort.setVisibility(View.VISIBLE);
                        sort.setAlpha(0f);
                        sort.setTranslationX(-dp(10));
                        sort.animate().alpha(1f).translationX(0f).setDuration(120).start();
                        sort.post(new Runnable() {
                            @Override public void run() { sort.requestFocus(); }
                        });
                    }
                    // Same as the right edge: without this the focus search slides to another shelf.
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private View cardAt(String shelfId, int index) {
        List<View> cards = shelfCards.get(shelfId);
        if (cards == null || cards.isEmpty()) return null;
        int i = Math.max(0, Math.min(index, cards.size() - 1));
        return cards.get(i);
    }

    private boolean allEmpty() {
        for (Shelf s : shelves) if (!s.items.isEmpty()) return false;
        return true;
    }

    private boolean isRowStart(View card) {
        if (!(card.getParent() instanceof LinearLayout)) return false;
        return ((LinearLayout) card.getParent()).indexOfChild(card) == 0;
    }

    /** The last card of its shelf: there is nothing to the right, so focus must stay put. */
    private boolean isRowEnd(View card) {
        if (!(card.getParent() instanceof LinearLayout)) return false;
        LinearLayout row = (LinearLayout) card.getParent();
        return row.indexOfChild(card) == row.getChildCount() - 1;
    }

    private void keepVisible(final View block) {
        block.post(new Runnable() {
            @Override public void run() {
                int top = block.getTop();
                int bottom = top + block.getHeight();
                int viewTop = scroller.getScrollY();
                int viewBottom = viewTop + scroller.getHeight();
                if (top < viewTop + dp(10)) {
                    scroller.smoothScrollTo(0, Math.max(0, top - dp(10)));
                } else if (bottom > viewBottom - dp(10)) {
                    scroller.smoothScrollTo(0, bottom - scroller.getHeight() + dp(10));
                }
            }
        });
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
                // A missing package name is not a dead app: some services publish rows without it,
                // and dropping them lost perfectly good entries. Only a package that is installed-
                // nowhere counts as dead.
                if (pkg != null && !pkg.isEmpty() && ai == null) continue;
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
                        ai == null ? T.of("Другое") : label(ai), series,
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

    /** Shelf ids and labels the provider knows right now — used by the settings screen. */
    static List<String[]> shelfInventory(android.content.Context ctx) {
        List<String[]> out = new ArrayList<>();
        out.add(new String[]{"continue", T.of("Продолжить просмотр")});
        TreeMap<String, String> apps = new TreeMap<>(
                java.text.Collator.getInstance(new java.util.Locale("ru", "RU")));
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(Uri.parse(PREVIEW),
                    new String[]{"package_name"}, null, null, null);
            while (c != null && c.moveToNext()) {
                String pkg = str(c, "package_name");
                if (pkg == null || NOISE.contains(pkg) || apps.containsKey(pkg)) continue;
                ApplicationInfo ai = appInfoIn(ctx, pkg);
                if (ai == null) continue;
                CharSequence name = ctx.getPackageManager().getApplicationLabel(ai);
                apps.put(pkg, name == null ? pkg : name.toString());
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        for (java.util.Map.Entry<String, String> e : apps.entrySet()) {
            out.add(new String[]{"app:" + e.getKey(), T.of("Избранное · ") + e.getValue()});
        }
        return out;
    }

    private static ApplicationInfo appInfoIn(android.content.Context ctx, String pkg) {
        try {
            ApplicationInfo ai = ctx.getPackageManager().getApplicationInfo(pkg, 0);
            return ai.enabled ? ai : null;
        } catch (Exception e) {
            return null;
        }
    }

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
        for (Shelf s : shelves) {
            int i = s.items.indexOf(item);
            if (i >= 0) {
                returnShelfId = s.id;
                returnIndex = i;
                break;
            }
        }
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

    // — chrome —

    private void addGearRow() {
        TextView gear = new TextView(this);
        gear.setText(T.of("Настройки"));
        gear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        gear.setTextColor(0xFFCAC4CE);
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
                returnToGear = true;
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        TextView appTitle = new TextView(this);
        appTitle.setText(T.of("История"));
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        appTitle.setTextColor(0xFFCAC4CE);
        appTitle.setPadding(dp(6), 0, 0, 0);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(appTitle, titleLp);
        row.addView(gear);
        gearView = gear;
        root.addView(row);
    }

    private void askMenu(final Card.Item item, final Shelf shelf) {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(24), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        // The dialog names the title the viewer saw on the card, not the service's own spelling.
        String knownTitle = posterStore.getTitle(HideStore.keyOf(item) + "|" + prefs.tmdbLangCode());
        if (knownTitle == null || knownTitle.isEmpty()) knownTitle = item.title;

        TextView title = new TextView(this);
        title.setText(knownTitle);
        title.setMaxLines(2);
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
        row.setClipChildren(false);
        row.setClipToPadding(false);
        row.setPadding(dp(2), dp(2), dp(2), dp(2));

        View hide = dialogButton(T.of("Скрыть"));
        hide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int index = shelf.items.indexOf(item);
                hideStore.hide(item);
                dialog.dismiss();
                rebuild();
                // Hiding one card must not throw the viewer back to the top of the screen.
                View next = cardAt(shelf.id, index);
                if (next != null) {
                    final View target = next;
                    target.post(new Runnable() {
                        @Override public void run() { target.requestFocus(); }
                    });
                } else {
                    View sort = sortButtons.get(shelf.id);
                    if (sort != null) {
                        sort.setVisibility(View.VISIBLE);
                        final View target = sort;
                        target.post(new Runnable() {
                            @Override public void run() { target.requestFocus(); }
                        });
                    }
                }
            }
        });
        row.addView(hide);

        View cancel = dialogButton(T.of("Отмена"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(12);
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        row.addView(cancel);

        box.addView(row);
        Ui.rtl(box);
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
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(face(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                // No scale in dialogs: the grown button is clipped by its row and the frame gets cut.
                b.setBackground(face(focused));
            }
        });
        return b;
    }

    /** Material dark roles: the focus is an accent-tinted surface, the text never turns dark. */
    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(10));
        if (focused) {
            d.setColor(Ui.focusSurface(prefs));
            d.setStroke(dp(2), Ui.accent(prefs));
        } else {
            d.setColor(0xFF232227);
            d.setStroke(dp(2), 0xFF33323A);
        }
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
