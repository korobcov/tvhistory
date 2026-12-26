package com.nsof.tvhistory;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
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

    private final List<Shelf> shelves = new ArrayList<>();
    private final Map<String, View> blocks = new HashMap<>();
    private final Map<String, List<View>> shelfCards = new HashMap<>();
    private View gearView;
    private View searchView;
    private View tvInputsView;
    private View systemSettingsView;
    private TextView clockView;
    private TextView dateView;
    private TextView weatherView;
    private TextView weatherSubView;
    private boolean weatherAsked;
    private Panel details;
    private View headerView;
    private TextView appBadge;
    private ImageView wallpaperView;
    private View wallpaperScrim;
    private final Map<String, View> appTiles = new HashMap<>();
    private final Map<String, android.graphics.drawable.Drawable> appIcons = new HashMap<>();
    private final Map<String, View[]> appArrows = new HashMap<>();
    private final Map<String, String> appLabels = new HashMap<>();
    /** The app whose shelves are shown; null means every shelf. */
    private String selectedPkg;
    private final java.util.Random bgRandom = new java.util.Random();
    private String lastAppRandomBgKey;
    private String focusAppPkg;
    private boolean building;
    /** The tile picked up for reordering: arrows move it, OK puts it down. */
    private String movePkg;
    private boolean moveOkDown;
    private long moveGuardUntil;
    private android.widget.PopupWindow appMenuWindow;
    private long appMenuGuardUntil;
    /** A focus given by the code is not the viewer choosing an app. */
    private boolean suppressAppSelect;
    /** Quick passes over the tiles must not rebuild the shelves on every step. */
    private Runnable pendingSelect;
    private int verticalScrollVersion;
    private int appScrollVersion;
    private final android.os.Handler clockHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateClock();
            showWeather();
            clockHandler.postDelayed(this, 20_000);
        }
    };
    private FrameLayout frame;
    private ScrollView menuHost;
    private LinearLayout menuList;
    private boolean menuOpen;
    private View menuReturn;
    /** Where the focus must land after a rebuild: the card that was opened. */
    private String returnShelfId;
    private int returnIndex = -1;
    /** Set when the title page is opened: coming back must not rebuild the shelves. */
    private boolean skipRebuildOnce;
    private final Map<String, ApplicationInfo> appCache = new LinkedHashMap<>();

    private View focusAfterRebuild;
    private View allAppsView;
    private Row allAppsRow;
    private boolean returnToAllApps;
    private String lastFocusedAppPkg;
    private boolean lastFocusedAllApps;
    private String firstAppPkg;
    private boolean initialFocusDone;
    private boolean resumed;
    private boolean livePrefsNeedRebuild;
    private boolean livePrefsPending;
    private final Runnable livePrefsApply = new Runnable() {
        @Override public void run() {
            boolean full = livePrefsNeedRebuild;
            livePrefsNeedRebuild = false;
            livePrefsPending = false;
            if (isFinishing()) return;
            if (full) {
                T.init(prefs);
                updateClock();
                updateHeaderPrefs();
                showWeather();
                if (details != null) details.applyPrefs(prefs);
                paintWallpaper();
                rebuild();
            } else {
                updateHeaderPrefs();
                showWeather();
                if (details != null) details.applyPrefs(prefs);
                paintWallpaper();
            }
        }
    };

    /** Keys that belong strictly to Search / Detail / background internals and must never touch Home. */
    private static boolean isIgnoredHomePref(String key) {
        return key.equals("default_bg_refresh")
                || key.equals("geo_ts")
                || key.equals("search_scope")
                || key.equals("search_bg")
                || key.equals("search_year")
                || key.equals("blocked_search_apps")
                || key.equals("allowed_search_apps")
                || key.equals("plex_token")
                || key.equals("plex_client_id")
                || key.equals("show_detail_genres")
                || key.equals("click_opens_service")
                || key.equals("check_updates")
                || key.equals("last_update_check")
                || key.equals("good_api_base")
                || key.equals("meta_ttl_days")
                || key.equals("image_cache_mb")
                || key.startsWith("app_launches_");
    }

    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            new android.content.SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override public void onSharedPreferenceChanged(android.content.SharedPreferences sp, String key) {
                    if (key == null || resumed || isFinishing()) return;
                    if (isIgnoredHomePref(key)) return;
                    boolean light = key.equals("show_weather")
                            || key.startsWith("weather_")
                            || key.startsWith("geo_")
                            || key.equals("tv_inputs_mode")
                            || key.equals("show_search")
                            || key.equals("default_bg_theme")
                            || key.equals("wallpaper_ver")
                            || key.equals("backdrop_dim")
                            || key.equals("show_backdrop")
                            || key.equals("show_tmdb")
                            || key.equals("show_imdb")
                            || key.equals("show_rt")
                            || key.equals("show_meta")
                            || key.equals("show_panel_genres")
                            || key.equals("omdb_key")
                            || key.startsWith("tmdb_");
                    if (!light) livePrefsNeedRebuild = true;
                    livePrefsPending = true;
                    clockHandler.removeCallbacks(livePrefsApply);
                    clockHandler.postDelayed(livePrefsApply, 60);
                }
            };
    private android.media.tv.TvInputManager tvInputManager;
    private final android.media.tv.TvInputManager.TvInputCallback tvInputCallback =
            new android.media.tv.TvInputManager.TvInputCallback() {
                @Override public void onInputAdded(String inputId) {
                    clockHandler.post(new Runnable() {
                        @Override public void run() { updateHeaderPrefs(); }
                    });
                }

                @Override public void onInputRemoved(String inputId) {
                    clockHandler.post(new Runnable() {
                        @Override public void run() { updateHeaderPrefs(); }
                    });
                }
            };
    private final Runnable listingsReload = new Runnable() {
        @Override public void run() {
            if (!resumed || movePkg != null || menuOpen) return;
            View cur = getCurrentFocus();
            if (cur != null && cur.getTag() instanceof String && appTiles.containsKey(cur.getTag())) {
                focusAppPkg = (String) cur.getTag();
            }
            rebuild();
        }
    };
    private final android.database.ContentObserver listingsObserver =
            new android.database.ContentObserver(clockHandler) {
                @Override public void onChange(boolean selfChange) {
                    clockHandler.removeCallbacks(listingsReload);
                    clockHandler.postDelayed(listingsReload, 800);
                }
            };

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

    private static final class ShelfScrollView extends ScrollView {
        ShelfScrollView(Context context) {
            super(context);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int fromY = getScrollY();
            super.onLayout(changed, l, t, r, b);
            if (findFocus() instanceof Card) {
                // ScrollView may defer its automatic focus scroll until this layout pass.
                scrollTo(0, fromY);
            }
        }

        @Override public void requestChildFocus(View child, View focused) {
            int fromY = getScrollY();
            super.requestChildFocus(child, focused);
            if (focused instanceof Card) {
                // Card focus owns the final centered position. Cancel the system's preliminary jump;
                // the pending smooth scroll then starts from the position currently on screen.
                scrollTo(0, fromY);
            }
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
        root.setPadding(dp(48), 0, dp(48), getResources().getDisplayMetrics().heightPixels / 2);
        root.setClipChildren(false);       // a focused card grows, the frame must not be cut
        root.setClipToPadding(false);

        scroller = new ShelfScrollView(this);
        // Transparent: the backdrop of the focused title is painted behind the shelves.
        scroller.setBackgroundColor(0x00000000);
        scroller.setFocusable(false);
        // The list must not paint over the header when it scrolls under it.
        scroller.setClipChildren(true);
        scroller.setClipToPadding(true);
        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        // The shelf list slides in over the left edge: Left on the first card of a row opens it,
        // the way the Lampa menu opens from its leftmost poster.
        frame = new FrameLayout(this);
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF12151C, 0xFF0D1015});
        frame.setBackground(base);
        // The header is painted over the list and keeps an opaque background: a scrolled shelf goes
        // under it instead of showing through, and the list starts below it.
        final FrameLayout.LayoutParams scrollerLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        scrollerLp.topMargin = dp(150);
        frame.addView(scroller, scrollerLp);
        // The wallpaper sits under everything; the detail backdrop covers it while a card is in focus.
        wallpaperView = new ImageView(this);
        wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(wallpaperView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        wallpaperScrim = new View(this);
        wallpaperScrim.setBackgroundColor(0xB30E0E10);
        wallpaperScrim.setVisibility(View.GONE);
        frame.addView(wallpaperScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        details = new Panel(this, frame);
        details.setListener(new Panel.Listener() {
            @Override public void onPanelVisible(final boolean visible) {
            }
        });
        details.placeAbove(scroller);
        final View header = buildHeader();
        headerView = header;
        // Soft top scrim: scrolled shelves are already clipped at scrollerLp.topMargin, so the
        // right side of the header stays translucent and lets the backdrop shine behind the pills.
        GradientDrawable fade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB80D1015, 0x700D1015, 0x000D1015});
        header.setBackground(fade);
        frame.addView(header, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        header.post(new Runnable() {
            @Override public void run() {
                if (header.getHeight() > 0) {
                    scrollerLp.topMargin = header.getHeight();
                    scroller.setLayoutParams(scrollerLp);
                }
            }
        });
        setContentView(frame);
        clockHandler.postDelayed(tick, 20_000);
        prefs.register(prefListener);
        try {
            tvInputManager = (android.media.tv.TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
            if (tvInputManager != null) {
                tvInputManager.registerCallback(tvInputCallback, clockHandler);
            }
        } catch (Throwable ignored) {}
        try {
            ContentResolver cr = getContentResolver();
            cr.registerContentObserver(Uri.parse(WATCH_NEXT), true, listingsObserver);
            cr.registerContentObserver(Uri.parse(PREVIEW), true, listingsObserver);
        } catch (Throwable ignored) {}
    }

    @Override protected void onDestroy() {
        clockHandler.removeCallbacks(tick);
        clockHandler.removeCallbacks(listingsReload);
        clockHandler.removeCallbacks(livePrefsApply);
        try {
            prefs.unregister(prefListener);
        } catch (Throwable ignored) {}
        try {
            if (tvInputManager != null) tvInputManager.unregisterCallback(tvInputCallback);
        } catch (Throwable ignored) {}
        try {
            getContentResolver().unregisterContentObserver(listingsObserver);
        } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override protected void onPause() {
        resumed = false;
        clockHandler.removeCallbacks(listingsReload);
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || initialFocusDone || firstCard == null) return;
        initialFocusDone = true;
        View cur = getCurrentFocus();
        if (cur == null || cur == tvInputsView || cur == systemSettingsView || cur == gearView) {
            restoreFocus(firstCard, selectedPkg, false);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        T.init(prefs);   // the interface language may have been changed in the settings panel
        if (checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{PERM}, 1);
        }
        updateClock();
        if (details != null) details.applyPrefs(prefs);
        updateHeaderPrefs();
        showWeather();
        paintWallpaper();
        if (skipRebuildOnce) {
            skipRebuildOnce = false;
            if (livePrefsPending) {
                clockHandler.removeCallbacks(livePrefsApply);
                livePrefsApply.run();
                return;
            }
            if (returnToAllApps) {
                returnToAllApps = false;
                if (allAppsView != null) restoreFocus(allAppsView, null, false);
            } else if (focusAppPkg != null) {
                String pkg = focusAppPkg;
                focusAppPkg = null;
                View tile = appTiles.get(pkg);
                if (tile != null) restoreFocus(tile, pkg, false);
            }
            return;
        }
        rebuild();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] g) {
        super.onRequestPermissionsResult(code, p, g);
        rebuild();
    }

    // — model —

    private void buildShelfMenu() {
        menuHost = new ScrollView(this);
        menuHost.setBackgroundColor(0xE617161A);
        menuHost.setFocusable(false);
        menuHost.setVisibility(View.GONE);
        menuHost.setClipChildren(false);
        menuHost.setClipToPadding(false);

        menuList = new LinearLayout(this);
        menuList.setOrientation(LinearLayout.VERTICAL);
        menuList.setPadding(0, dp(16), 0, dp(16));
        menuHost.addView(menuList, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        menuHost.setTranslationX(-dp(220));
    }

    /** Left on the first card of a row: the list of shelves, so a long collection stays reachable. */
    private void openShelfMenu(String shelfId) {
        if (menuOpen) return;
        menuReturn = getCurrentFocus();
        menuList.removeAllViews();
        View focus = null;
        for (final Shelf shelf : shelves) {
            TextView item = new TextView(this);
            item.setText(shelf.title);
            item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            item.setTextColor(0xFFE8E8EC);
            item.setMaxLines(2);
            item.setEllipsize(android.text.TextUtils.TruncateAt.END);
            item.setPadding(dp(20), dp(12), dp(16), dp(12));
            item.setFocusable(true);
            item.setClickable(true);
            item.setBackground(menuFace(false));
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(menuFace(focused));
                }
            });
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    closeShelfMenu(false);
                    focusShelf(shelf.id);
                }
            });
            item.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int code, KeyEvent e) {
                    if (code == KeyEvent.KEYCODE_DPAD_RIGHT && e.getAction() == KeyEvent.ACTION_DOWN) {
                        closeShelfMenu(true);
                        return true;
                    }
                    return false;
                }
            });
            menuList.addView(item, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            if (shelf.id.equals(shelfId)) focus = item;
        }
        menuOpen = true;
        menuHost.setVisibility(View.VISIBLE);
        menuHost.animate().translationX(0f).setDuration(180).start();
        if (focus != null) {
            final View target = focus;
            target.post(new Runnable() {
                @Override public void run() { target.requestFocus(); }
            });
        }
    }

    private void closeShelfMenu(boolean restoreFocus) {
        if (!menuOpen) return;
        menuOpen = false;
        menuHost.animate().translationX(-dp(220)).setDuration(160).withEndAction(new Runnable() {
            @Override public void run() { menuHost.setVisibility(View.GONE); }
        }).start();
        if (restoreFocus && menuReturn != null) {
            final View target = menuReturn;
            target.post(new Runnable() {
                @Override public void run() { target.requestFocus(); }
            });
        }
        menuReturn = null;
    }

    private void focusShelf(String id) {
        List<View> cards = shelfCards.get(id);
        if (cards == null || cards.isEmpty()) return;
        final View first = cards.get(0);
        // The menu is still sliding out; take the focus once it is gone, or it stays there.
        first.postDelayed(new Runnable() {
            @Override public void run() { first.requestFocus(); }
        }, 220);
    }

    private GradientDrawable menuFace(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(focused ? 0x1AFFFFFF : 0x00000000);
        return d;
    }

    private static boolean isOkKey(int code) {
        return code == android.view.KeyEvent.KEYCODE_DPAD_CENTER
                || code == android.view.KeyEvent.KEYCODE_ENTER
                || code == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                || code == android.view.KeyEvent.KEYCODE_BUTTON_A;
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        int code = event.getKeyCode();
        if (movePkg != null) {
            if (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                    || code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                    || isOkKey(code)) {
                if (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT) {
                    if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) moveApp(movePkg, -1);
                } else if (code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) moveApp(movePkg, 1);
                } else if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) moveOkDown = true;
                } else if (event.getAction() == android.view.KeyEvent.ACTION_UP && moveOkDown) {
                    endMove();
                }
                return true;
            }
        } else if (isOkKey(code) && android.os.SystemClock.elapsedRealtime() < moveGuardUntil) {
            return true;
        }
        if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                && event.getKeyCode() == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
            View focus = getCurrentFocus();
            if (focus == tvInputsView || focus == systemSettingsView || focus == gearView) {
                if (pendingSelect != null) {
                    clockHandler.removeCallbacks(pendingSelect);
                    pendingSelect = null;
                }
                if (lastFocusedAllApps && allAppsView != null) {
                    allAppsView.requestFocus();
                    keepAllAppsVisible(allAppsView);
                    return true;
                }
                View tile = lastFocusedAppPkg == null ? null : appTiles.get(lastFocusedAppPkg);
                if (tile != null) {
                    if (!lastFocusedAppPkg.equals(selectedPkg)) selectApp(lastFocusedAppPkg);
                    tile.requestFocus();
                    centerAppTile(lastFocusedAppPkg);
                    return true;
                }
            } else if (isInAppsRow(focus)) {
                if (pendingSelect != null) {
                    clockHandler.removeCallbacks(pendingSelect);
                    pendingSelect = null;
                }
                if (focus.getTag() instanceof String) {
                    String pkg = (String) focus.getTag();
                    if (!pkg.equals(selectedPkg)) selectApp(pkg);
                }
                View first = firstTopShelfCard();
                if (first != null) first.requestFocus();
                // Always consume Down from the apps row: if the selected app has no shelves,
                // ScrollView must not scroll the ПРИЛОЖЕНИЯ header off-screen.
                return true;
            } else if (focus != null && isDescendantOf(focus, root)) {
                View next = focus.focusSearch(View.FOCUS_DOWN);
                if (next == null || next == focus || !isDescendantOf(next, root)) {
                    // Bottom-most focusable item: do not let ScrollView scroll into empty padding.
                    return true;
                }
            }
        }
        if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                && event.getKeyCode() == android.view.KeyEvent.KEYCODE_DPAD_UP) {
            View focus = getCurrentFocus();
            if (focus instanceof Card && isTopShelf(focus)) {
                // Up from the first poster shelf returns to the app that was left, whichever poster
                // was selected afterwards. Lower shelves keep their normal vertical navigation.
                String pkg = lastFocusedAppPkg;
                if (pkg == null) pkg = selectedPkg;
                if (pkg == null) pkg = ((Card) focus).pkg();
                View tile = pkg == null ? null : appTiles.get(pkg);
                if (tile == null) tile = allAppsView;
                if (tile != null) {
                    // Coming up from the shelves: bring the app back into the middle of the row
                    // and pull the scroll back to the top so the ПРИЛОЖЕНИЯ heading is visible too.
                    tile.requestFocus();
                    if (scroller != null && scroller.getScrollY() > 0) scroller.smoothScrollTo(0, 0);
                    if (pkg != null) centerAppTile(pkg);
                    return true;
                }
            }
        }
        if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                && (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                || code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) {
            View focus = getCurrentFocus();
            if (focus != null && headerView instanceof android.view.ViewGroup
                    && isDescendantOf(focus, headerView)) {
                int dir = code == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                        ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
                View next = android.view.FocusFinder.getInstance()
                        .findNextFocus((android.view.ViewGroup) headerView, focus, dir);
                if (next == null) return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean isTopShelf(View card) {
        return root.getChildCount() > 1 && blocks.get(card.getTag()) == root.getChildAt(1);
    }

    private boolean isInAppsRow(View v) {
        return isDescendantOf(v, allAppsRow);
    }

    private boolean isDescendantOf(View child, View ancestor) {
        return Ui.isDescendant(ancestor, child);
    }

    /** First card of the topmost media shelf (below the apps row), or null if none exist. */
    private View firstTopShelfCard() {
        if (root == null || root.getChildCount() <= 1) return null;
        View topBlock = root.getChildAt(1);
        for (Map.Entry<String, View> e : blocks.entrySet()) {
            if (e.getValue() == topBlock) {
                List<View> cards = shelfCards.get(e.getKey());
                if (cards != null && !cards.isEmpty()) return cards.get(0);
            }
        }
        return null;
    }

    @Override public void onBackPressed() {
        if (movePkg != null) {
            endMove();
            return;
        }
        if (menuOpen) {
            closeShelfMenu(true);
            return;
        }
        // As a home screen there is nothing behind this activity: Back must not leave a black screen.
        if (isDefaultHome()) return;
        super.onBackPressed();
    }

    private boolean isDefaultHome() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo r = getPackageManager().resolveActivity(home, 0);
            return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
        } catch (Throwable e) {
            return false;
        }
    }

    /** Never leave a black screen: any failure falls back to a minimal, working screen. */
    private void showFallback() {
        try {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackgroundColor(0xFF0D1015);
            box.setPadding(dp(60), dp(60), dp(60), dp(60));

            TextView text = new TextView(this);
            text.setText(T.of("Не удалось загрузить историю просмотра"));
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            text.setTextColor(0xFFEDF1F6);
            text.setGravity(Gravity.CENTER);
            box.addView(text);

            TextView apps = pill("", T.of("Открыть приложения"), new Runnable() {
                @Override public void run() {
                    startActivity(new Intent(MainActivity.this, AppsActivity.class));
                }
            }, false);
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            al.topMargin = dp(24);
            apps.setLayoutParams(al);
            box.addView(apps);

            TextView settings = pill("", T.of("Системные настройки"), new Runnable() {
                @Override public void run() { openSystemSettings(); }
            }, false);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sl.topMargin = dp(12);
            settings.setLayoutParams(sl);
            box.addView(settings);

            frame.removeAllViews();
            frame.setBackgroundColor(0xFF0D1015);
            frame.addView(box, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            apps.requestFocus();
        } catch (Throwable ignored) {
        }
    }

    private void rebuild() {
        try {
            rebuildInner();
        } catch (Throwable e) {
            android.util.Log.w("TVHISTORY", "rebuild failed", e);
            showFallback();
        }
    }

    private void rebuildInner() {
        loadRows();
        renderShelves(null, 0, false);
        getWindow().getDecorView().postDelayed(new Runnable() {
            @Override public void run() {
                if (prefs.checkUpdates()) checkUpdates(false);
            }
        }, 2500);
    }

    private void loadRows() {
        shelves.clear();

        List<Card.Item> cont = read(WATCH_NEXT, false, true, new String[]{
                "title", "package_name", "type", "poster_art_uri", "thumbnail_uri", "intent_uri", "watch_next_type",
                "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
                "season_display_number", "episode_display_number", "episode_title"});
        List<Card.Item> favs = read(PREVIEW, true, false, new String[]{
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

        orderShelves();
        for (Shelf s : shelves) orderItems(s);
    }

    /** Launcher mode shows at most Continue Watching and one Favourites shelf for the active app. */
    private void orderShelves() {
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

    private void renderShelves(String animateId, int shiftPx, boolean keepApps) {
        if (pendingSelect != null) {
            clockHandler.removeCallbacks(pendingSelect);
            pendingSelect = null;
        }
        int oldTop = -1;
        if (animateId != null && blocks.containsKey(animateId)) oldTop = blocks.get(animateId).getTop();

        if (keepApps && root.getChildCount() > 0) {
            while (root.getChildCount() > 1) root.removeViewAt(1);
            blocks.clear();
            shelfCards.clear();
            firstCard = null;
            focusAfterRebuild = null;
        } else {
            root.removeAllViews();
            blocks.clear();
            shelfCards.clear();
            firstCard = null;
            focusAfterRebuild = null;

            building = true;
            try {
                addAppsRow();
            } finally {
                building = false;
            }
        }

        String restoreAppPkg = null;
        if (returnToAllApps) {
            returnToAllApps = false;
            focusAfterRebuild = allAppsView;
        } else if (focusAppPkg != null) {
            restoreAppPkg = focusAppPkg;
            focusAppPkg = null;
            View tile = appTiles.get(restoreAppPkg);
            if (tile != null) {
                focusAfterRebuild = tile;
                if (movePkg != null) showArrows(restoreAppPkg, true);
            }
        }

        if (!keepApps) {
            if (focusAfterRebuild != null && focusAfterRebuild.getTag() instanceof String) {
                selectedPkg = (String) focusAfterRebuild.getTag();
                lastFocusedAppPkg = selectedPkg;
                lastFocusedAllApps = false;
            } else if ((selectedPkg == null || !appTiles.containsKey(selectedPkg)) && firstAppPkg != null) {
                selectedPkg = firstAppPkg;
                lastFocusedAppPkg = firstAppPkg;
                lastFocusedAllApps = false;
            }
        }

        if (shelves.isEmpty() || allEmpty()) {
            if (details != null) details.clearBackdrop();
            TextView none = new TextView(this);
            none.setText(T.of("Пока нечего показывать.\n\nЗапустите фильм или серию в Кинопоиске или Plex — ")
                    + T.of("просмотр появится здесь, а приложения добавят своё в избранное."));
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            none.setTextColor(0xFF9C9CA6);
            none.setLineSpacing(dp(6), 1f);
            none.setPadding(dp(8), dp(40), dp(40), 0);
            root.addView(none);
            View target = focusAfterRebuild != null ? focusAfterRebuild : firstCard;
            focusAfterRebuild = null;
            restoreFocus(target, restoreAppPkg, !keepApps);
            return;
        }

        List<Shelf> shown = shelvesFor(selectedPkg);
        updateBadge(selectedPkg);
        if (shown.isEmpty()) {
            if (details != null) details.clearBackdrop();
            View target = focusAfterRebuild != null ? focusAfterRebuild : firstCard;
            focusAfterRebuild = null;
            restoreFocus(target, restoreAppPkg, !keepApps);
            return;
        }
        for (int i = 0; i < shown.size(); i++) addShelfBlock(shown.get(i), i);

        // Show first or random card's backdrop on the apps row if enabled; otherwise keep the standard background.
        if (details != null) {
            boolean found = false;
            String bgMode = prefs.appRowBackdropMode();
            if (Prefs.APP_ROW_BG_RANDOM.equals(bgMode)) {
                List<Card.Item> pool = new ArrayList<>();
                for (Shelf shelf : shown) {
                    for (Card.Item item : shelf.items) {
                        if (item != null) pool.add(item);
                    }
                }
                if (!pool.isEmpty()) {
                    Card.Item picked = pickRandomBackdropItem(pool);
                    if (picked != null) {
                        details.showBackdrop(picked);
                        found = true;
                    }
                }
            } else if (Prefs.APP_ROW_BG_FIRST.equals(bgMode)) {
                for (Shelf shelf : shown) {
                    if (!shelf.items.isEmpty()) {
                        details.showBackdrop(shelf.items.get(0));
                        found = true;
                        break;
                    }
                }
            }
            if (!found) details.clearBackdrop();
        }

        if (hideStore.countAll() > 0) {
            final TextView undo = new TextView(this);
            undo.setText(T.hiddenCount(hideStore.countAll()));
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
                    hideStore.clearAll();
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
        focusAfterRebuild = null;
        if (target == null && returnShelfId != null) {
            target = cardAt(returnShelfId, returnIndex);
            returnShelfId = null;
            returnIndex = -1;
        }
        if (target == null) target = firstCard;
        restoreFocus(target, restoreAppPkg, !keepApps);
    }

    private Card.Item pickRandomBackdropItem(List<Card.Item> pool) {
        if (pool == null || pool.isEmpty()) return null;
        List<Card.Item> candidates = pool;
        if (pool.size() > 1 && lastAppRandomBgKey != null) {
            List<Card.Item> fresh = new ArrayList<>(pool.size() - 1);
            for (Card.Item item : pool) {
                String k = item.pkg + "|" + item.title + "|" + item.poster;
                if (!k.equals(lastAppRandomBgKey)) fresh.add(item);
            }
            if (!fresh.isEmpty()) candidates = fresh;
        }
        Card.Item picked = candidates.get(bgRandom.nextInt(candidates.size()));
        lastAppRandomBgKey = picked.pkg + "|" + picked.title + "|" + picked.poster;
        return picked;
    }

    private void restoreFocus(final View target, final String appPkg, final boolean centerTile) {
        if (target == null) return;
        suppressAppSelect = true;
        target.post(new Runnable() {
            @Override public void run() {
                try {
                    // ScrollView brings a focused child into view by itself; asking twice made it jump.
                    target.requestFocus();
                } finally {
                    suppressAppSelect = false;
                }
            }
        });
        if (target == allAppsView) {
            keepAllAppsVisible(target);
        } else if (centerTile && appPkg != null) {
            centerAppTile(appPkg);
        }
    }

    private void keepAllAppsVisible(final View target) {
        if (target != allAppsView || allAppsRow == null) return;
        allAppsRow.post(new Runnable() {
            @Override public void run() { allAppsRow.fullScroll(View.FOCUS_RIGHT); }
        });
    }

    /** Every shelf, or only the two that belong to the app in focus. */
    private List<Shelf> shelvesFor(String pkg) {
        List<Shelf> result = new ArrayList<>();
        if (pkg == null) {
            // No app chosen yet: only the shared history, no per-app favourites.
            for (Shelf shelf : shelves) {
                if (shelf.continueShelf) result.add(shelf);
            }
            return result;
        }
        String label = appLabels.containsKey(pkg) ? appLabels.get(pkg) : pkg;
        for (Shelf shelf : shelves) {
            if (shelf.continueShelf) {
                List<Card.Item> items = new ArrayList<>();
                for (Card.Item item : shelf.items) {
                    if (pkg.equals(item.pkg)) items.add(item);
                }
                if (!items.isEmpty()) {
                    result.add(new Shelf(shelf.id, T.of("Продолжить просмотр в ") + label, items, true));
                }
            } else if (("app:" + pkg).equals(shelf.id)) {
                result.add(new Shelf(shelf.id, T.of("Избранное из ") + label, shelf.items, false));
            }
        }
        return result;
    }

    /** The viewer moved onto an app: rebuild the shelves for it, keeping the focus on its tile. */
    /** "История • N · Избранное • M" for the app in focus, the way the mockup shows it. */
    private void updateBadge(String pkg) {
        if (appBadge == null) return;
        if (pkg == null) {
            appBadge.setVisibility(View.GONE);
            return;
        }
        int history = 0;
        int favourites = 0;
        for (Shelf shelf : shelves) {
            if (shelf.continueShelf) {
                for (Card.Item item : shelf.items) if (pkg.equals(item.pkg)) history++;
            } else if (("app:" + pkg).equals(shelf.id)) {
                favourites += shelf.items.size();
            }
        }
        if (history == 0 && favourites == 0) {
            appBadge.setVisibility(View.GONE);
            return;
        }
        // A zero counter fades: the line stays readable without shouting "0".
        String left = T.of("История") + " • " + history;
        String right = T.of("Избранное") + " • " + favourites;
        String gap = "    ";
        android.text.SpannableStringBuilder line = new android.text.SpannableStringBuilder(left + gap + right);
        int accent = Ui.accent(prefs);
        line.setSpan(new android.text.style.ForegroundColorSpan(history > 0 ? accent : 0x4DFFFFFF),
                0, left.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        line.setSpan(new android.text.style.ForegroundColorSpan(favourites > 0 ? accent : 0x4DFFFFFF),
                left.length() + gap.length(), line.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        appBadge.setText(line);
        appBadge.setVisibility(View.VISIBLE);
    }

    /** Aligns the focused shelf cleanly to the top of the viewport so no orphaned lines peek above it. */
    private void centerCardVertically(final View card) {
        final int mine = ++verticalScrollVersion;
        card.post(new Runnable() {
            @Override public void run() {
                if (mine != verticalScrollVersion || !card.hasFocus() || scroller == null) return;
                View content = scroller.getChildCount() > 0 ? scroller.getChildAt(0) : null;
                if (content == null) return;

                View block = card.getTag() instanceof String ? blocks.get(card.getTag()) : null;
                int target;
                if (block != null) {
                    target = block.getTop();
                } else {
                    int cardTop = card.getTop();
                    View parent = (View) card.getParent();
                    while (parent != null && parent != scroller) {
                        cardTop += parent.getTop();
                        parent = (View) parent.getParent();
                    }
                    if (parent == null) return;
                    target = cardTop + card.getHeight() / 2 - scroller.getHeight() / 2;
                }

                int viewport = scroller.getHeight();
                int maxScroll = Math.max(0, content.getHeight() - viewport);
                int y = Math.max(0, Math.min(target, maxScroll));
                if (Math.abs(y - scroller.getScrollY()) > dp(2)) scroller.smoothScrollTo(0, y);
            }
        });
    }

    private void centerAppTile(String pkg) {
        if (movePkg != null) return;
        final View tile = pkg == null ? null : appTiles.get(pkg);
        if (tile == null) return;
        final int mine = ++appScrollVersion;
        tile.post(new Runnable() {
            @Override public void run() {
                if (mine != appScrollVersion) return;
                View line = tile.getParent() instanceof View ? (View) tile.getParent() : null;
                View row = line != null && line.getParent() instanceof View ? (View) line.getParent() : null;
                if (!(row instanceof HorizontalScrollView)) return;
                HorizontalScrollView strip = (HorizontalScrollView) row;
                View content = strip.getChildCount() > 0 ? strip.getChildAt(0) : null;
                int width = strip.getWidth();
                int max = content == null ? 0 : Math.max(0, content.getWidth() - width);
                int step = dp(196) + dp(10);
                int ideal = tile.getLeft() + tile.getWidth() / 2 - width / 2;
                int lo = Math.max(0, tile.getRight() - width);
                int hi = Math.min(max, Math.max(0, tile.getLeft()));
                int snapped = Math.round((float) Math.max(0, ideal) / step) * step;
                if (snapped < lo) snapped = ((lo + step - 1) / step) * step;
                if (snapped > hi) snapped = hi;
                int x = Math.max(0, Math.min(snapped, max));
                if (Math.abs(x - strip.getScrollX()) > dp(2)) strip.smoothScrollTo(x, 0);
            }
        });
    }

    private void selectApp(String pkg) {
        if (pkg == null ? selectedPkg == null : pkg.equals(selectedPkg)) return;
        selectedPkg = pkg;
        focusAppPkg = pkg;
        try {
            renderShelves(null, 0, true);
        } catch (Throwable e) {
            android.util.Log.w("TVHISTORY", "shelf selection failed", e);
            showFallback();
        }
    }

    private void addShelfBlock(final Shelf shelf, int index) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setClipChildren(false);
        block.setClipToPadding(false);
        boolean showPanel = prefs.showDetailsPanel();
        int panelGap = showPanel ? dp(28) : 0;
        int panelReserve = showPanel ? ((details != null ? details.width(prefs) : dp(336)) + panelGap) : 0;
        // Fixed right inset for the detail panel when enabled: neither titles nor posters ever enter its zone.
        block.setPadding(0, 0, panelReserve, dp(10));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        // The app's own icon in front of its shelf title, as the reference shows.
        String iconPkg = shelf.id != null && shelf.id.startsWith("app:") ? shelf.id.substring(4)
                : (shelf.continueShelf ? selectedPkg : null);
        android.graphics.drawable.Drawable shelfIcon = iconPkg == null ? null : appIcons.get(iconPkg);
        if (shelfIcon != null) {
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(shelfIcon);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(22), dp(22));
            ilp.rightMargin = dp(8);
            header.addView(icon, ilp);
        }

        TextView title = new TextView(this);
        title.setText(shelf.title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTextColor(0xFFE2E8F0);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        header.addView(title);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(dp(6), dp(12), 0, dp(8));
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
            boolean hasPortrait = false;
            for (Card.Item it : shelf.items) {
                if (!Youtube.isYoutube(it.pkg)) {
                    hasPortrait = true;
                    break;
                }
            }
            // Fit whole cards strictly inside the left zone (or full width when panel is hidden).
            int margin = dp(14);
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int avail = Math.max(dp(260), screenW - dp(48) - dp(48) - panelReserve);
            String sizePref = prefs.posterSize();
            int count;
            if (!showPanel) {
                if (hasPortrait) {
                    count = Prefs.SMALL.equals(sizePref) ? 6 : Prefs.LARGE.equals(sizePref) ? 4 : 5;
                } else {
                    count = Prefs.SMALL.equals(sizePref) ? 4 : 3;
                }
            } else if (hasPortrait) {
                count = Prefs.SMALL.equals(sizePref) ? 4 : Prefs.LARGE.equals(sizePref) ? 2 : 3;
            } else {
                count = Prefs.SMALL.equals(sizePref) ? 3 : 2;
            }
            int computedW = Math.max(dp(106), (avail - (count - 1) * margin) / count);
            if (showPanel && hasPortrait && count == 2) computedW = Math.min(computedW, dp(192));
            final int cardW = computedW;

            Row scroll = new Row(this);
            scroll.setStep(cardW + margin);
            scroll.setStrictRightClip(showPanel);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.setClipChildren(false);
            scroll.setClipToPadding(false);
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.TOP);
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
                }, prefs, Youtube.isYoutube(item.pkg), cardW, hasPortrait);
                card.setTag(shelf.id);

                card.setFocusListener(new Card.FocusListener() {
                    @Override public void onFocusChange(boolean focused) {
                        if (focused) {
                            details.show(item);
                            centerCardVertically(card);
                        }
                    }
                });

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        cardW, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = margin;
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
            // Exactly three whole posters fit to the left of the detail panel. A wider viewport
            // exposes a misleading sliver of the fourth card at the panel's edge.
            int rowW = Math.min(avail, count * cardW + (count - 1) * margin);
            block.addView(scroll, new LinearLayout.LayoutParams(rowW,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            // At the end of a row the scroll stops a few pixels short of a card boundary, which
            // leaves the first card cut at the edge. A tail on the right makes the end land on a
            // boundary too, so the last cards keep the same margin as everywhere else.
            final Row row = scroll;
            final LinearLayout content = line;
            scroll.post(new Runnable() {
                @Override public void run() {
                    int view = row.getWidth();
                    int width = content.getWidth();
                    if (view <= 0 || width <= view) return;
                    int step = cardW + margin;
                    int rest = (width - view) % step;
                    if (rest == 0) return;
                    content.setPadding(0, dp(4), step - rest, dp(4));
                }
            });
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

    private List<Card.Item> read(String uri, boolean groupByApp, boolean fromContinue, String[] cols) {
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
                String channel = null;
                // YouTube appends the channel handle to the title; keep it on the card instead of dropping it.
                if (title != null && ai != null && ai.packageName != null
                        && ai.packageName.contains("youtube")) {
                    channel = Youtube.channelFromTitle(title);
                    title = Youtube.stripChannel(title);
                }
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
                        str(c, "episode_title"), pkg);
                item.channel = channel;
                if (groupByApp && prefs.hideKinopoiskAds() && isPromo(intent)) continue;
                item.engagement = num(c, "last_engagement_time_utc_millis");
                if (hideStore.isHidden(item, fromContinue)) continue;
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
        Intent detail = DetailActivity.intent(this, item);
        if (prefs.clickOpensService()) detail.putExtra("openNow", true);
        // Coming back from a title page changes nothing on the shelves: rebuilding them made every
        // poster blink while it was fetched again.
        skipRebuildOnce = true;
        startActivity(detail);
    }

    // — apps —

    /** The first shelf is the box itself: the apps, with "all apps" as the last tile. */
    private void addAppsRow() {
        firstAppPkg = null;
        final List<AppList.App> apps = AppList.launchers(this, false, prefs);
        if (apps.isEmpty()) return;

        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setClipChildren(false);
        block.setClipToPadding(false);
        // Apps use the full screen width; the three-card limit belongs only to the movie shelves.
        LinearLayout.LayoutParams blockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blockLp.topMargin = dp(18);
        block.setLayoutParams(blockLp);
        root.addView(block);

        TextView title = new TextView(this);
        title.setText(T.of("Приложения"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setTextColor(0xFF94A3B8);
        title.setAllCaps(true);
        title.setLetterSpacing(0.08f);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(dp(6), dp(10), 0, dp(8));
        title.setLayoutParams(hlp);
        block.addView(title);

        Row row = new Row(this);
        allAppsRow = row;
        // or align() snaps the row to the wrong boundaries and the tiles jump.
        row.setStep(dp(196) + dp(10));
        row.setHorizontalScrollBarEnabled(false);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(14);
        row.setLayoutParams(rlp);
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setClipChildren(false);
        row.addView(line, new HorizontalScrollView.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        block.addView(row);

        for (AppList.App app : apps) {
            if (firstAppPkg == null) firstAppPkg = app.pkg;
            line.addView(appTile(app.pkg, app.label, app.icon,
                    new Runnable() {
                        @Override public void run() {
                            prefs.recordAppLaunch(app.pkg);
                            try { startActivity(app.launch); } catch (Throwable ignored) {}
                        }
                    }));
        }
        line.addView(appTile(null, T.of("Все приложения"), null, new Runnable() {
            @Override public void run() {
                returnToAllApps = true;
                startActivity(new Intent(MainActivity.this, AppsActivity.class));
            }
        }));
        allAppsView = line.getChildAt(line.getChildCount() - 1);
        row.setPadding(0, 0, dp(2), 0);

        appBadge = new TextView(this);
        appBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        appBadge.setTextColor(0xFF7FD8C9);
        appBadge.setPadding(dp(6), dp(10), 0, dp(18));
        appBadge.setVisibility(View.GONE);
        block.addView(appBadge);
    }

    /** Long OK on an app tile: a small transparent menu right under the tile. */
    private void showAppMenu(final String pkg, String label, View anchor) {
        if (movePkg != null || android.os.SystemClock.elapsedRealtime() < moveGuardUntil) return;
        if (appMenuWindow != null && appMenuWindow.isShowing()) return;
        if (android.os.SystemClock.elapsedRealtime() < appMenuGuardUntil) return;
        try {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(8), dp(8), dp(8), dp(8));
            GradientDrawable glass = new GradientDrawable();
            glass.setColor(0xF5181C24);   // 96%: nothing shows through the menu
            glass.setCornerRadius(dp(14));
            glass.setStroke(dp(1), 0x33FFFFFF);
            box.setBackground(glass);
            box.setElevation(dp(16));

            String[] items = {T.of("Переместить"), T.of("Скрыть с полки"),
                    T.of("О приложении"), T.of("Удалить")};
            final android.widget.PopupWindow window = new android.widget.PopupWindow(
                    box, dp(210), android.view.ViewGroup.LayoutParams.WRAP_CONTENT, true);
            appMenuWindow = window;
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            window.setOutsideTouchable(true);

            View first = null;
            for (final String item : items) {
                TextView row = new TextView(this);
                row.setText(item);
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                row.setTextColor(0xFFEDF1F6);
                row.setFocusable(true);
                row.setClickable(true);
                row.setPadding(dp(16), dp(12), dp(16), dp(12));
                row.setBackgroundColor(0x00000000);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    @Override public void onFocusChange(View v, boolean focused) {
                        GradientDrawable shape = new GradientDrawable();
                        shape.setCornerRadius(dp(10));
                        shape.setColor(focused ? 0x552E8B9E : 0x00000000);
                        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xFF4CC9F0 : 0x00000000);
                        v.setBackground(shape);
                    }
                });
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        window.dismiss();
                        if (item.equals(T.of("Переместить"))) beginMove(pkg);
                        else if (item.equals(T.of("Скрыть с полки"))) hideApp(pkg);
                        else openAppSettings(pkg, item.equals(T.of("Удалить")));
                    }
                });
                box.addView(row);
                if (first == null) first = row;
            }

            final View dim = new View(this);
            dim.setBackgroundColor(0x80000000);
            dim.setFocusable(false);
            dim.setClickable(true);
            dim.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { window.dismiss(); }
            });
            frame.addView(dim, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            window.setOnDismissListener(new android.widget.PopupWindow.OnDismissListener() {
                @Override public void onDismiss() {
                    frame.removeView(dim);
                    if (appMenuWindow == window) appMenuWindow = null;
                    appMenuGuardUntil = android.os.SystemClock.elapsedRealtime() + 350;
                }
            });
            window.showAsDropDown(anchor, 0, dp(6));
            if (first != null) first.requestFocus();
        } catch (Throwable e) {
            android.util.Log.w("TVHISTORY", "app menu failed", e);
        }
    }

    /** Move mode: the tile is picked up, the arrows shuffle it, OK puts it down. */
    private void beginMove(String pkg) {
        hideAllArrows();
        moveOkDown = false;
        moveGuardUntil = 0;
        movePkg = pkg;
        focusAppPkg = pkg;
        View tile = appTiles.get(pkg);
        if (tile != null) {
            tile.setBackground(face(true));
            tile.requestFocus();
        }
        showArrows(pkg, true);
    }

    private void showArrows(String pkg, boolean visible) {
        View[] arrows = appArrows.get(pkg);
        if (arrows == null) return;
        for (View arrow : arrows) arrow.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void hideAllArrows() {
        for (View[] arrows : appArrows.values()) {
            for (View arrow : arrows) arrow.setVisibility(View.GONE);
        }
    }

    private void endMove() {
        // The order was saved on every step; putting the tile down must not rebuild (the row would
        // be recreated under the finger and the held OK would fire the menu again).
        hideAllArrows();
        moveOkDown = false;
        moveGuardUntil = android.os.SystemClock.elapsedRealtime() + 450;
        movePkg = null;
    }

    /** Shuffles the tile inside its row without rebuilding the row: the focus stays put. */
    private void moveApp(String pkg, int delta) {
        View tile = appTiles.get(pkg);
        if (tile == null || !(tile.getParent() instanceof LinearLayout)) return;
        LinearLayout line = (LinearLayout) tile.getParent();
        int from = line.indexOfChild(tile);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= line.getChildCount()) return;
        if (!(line.getChildAt(to).getTag() instanceof String)) return;
        line.removeViewAt(from);
        line.addView(tile, to);

        java.util.List<String> order = new java.util.ArrayList<>();
        for (int i = 0; i < line.getChildCount(); i++) {
            Object tag = line.getChildAt(i).getTag();
            if (tag instanceof String) order.add((String) tag);
        }
        // Keep the apps hidden from this row (and not seen at all) at the end of the order.
        for (AppList.App app : AppList.launchers(this, true, prefs)) {
            if (!order.contains(app.pkg)) order.add(app.pkg);
        }
        prefs.appOrder(order);
        tile.requestFocus();
        // Keep the moving tile in view: at the edge of the row it used to slide out of sight.
        if (line.getParent() instanceof HorizontalScrollView) {
            final HorizontalScrollView strip = (HorizontalScrollView) line.getParent();
            strip.post(new Runnable() {
                @Override public void run() {
                    int target = tile.getLeft() + tile.getWidth() / 2 - strip.getWidth() / 2;
                    strip.smoothScrollTo(Math.max(0, target), 0);
                }
            });
        }
    }

    private void hideApp(String pkg) {
        prefs.appHide(pkg, true);
        rebuild();
    }

    private void openAppSettings(String pkg, boolean uninstall) {
        Intent intent = uninstall
                ? new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:" + pkg))
                : new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + pkg));
        try {
            startActivity(intent);
        } catch (Throwable e) {
            android.widget.Toast.makeText(this, T.of("Не удалось открыть"),
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private View appTile(final String pkg, String label, android.graphics.drawable.Drawable icon,
                         final Runnable action) {
        // A wide tile, as on the reference: the brand mark on the left, the name beside it.
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setLongClickable(true);
        box.setPadding(dp(14), dp(10), dp(14), dp(10));
        box.setBackground(face(false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(196), dp(96));
        lp.rightMargin = dp(10);
        box.setLayoutParams(lp);

        ImageView art = new ImageView(this);
        if (icon != null) {
            Bitmap bmp = drawableToBitmap(icon, dp(46));
            if (bmp != null) art.setImageBitmap(bmp);
        } else {
            art.setImageResource(R.drawable.icon);
        }
        TextView leftEdge = new TextView(this);
        leftEdge.setText("◀");
        leftEdge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        leftEdge.setTextColor(0xFF4CC9F0);
        leftEdge.setVisibility(View.GONE);
        leftEdge.setPadding(0, 0, dp(8), 0);
        box.addView(leftEdge, 0);

        box.addView(art, new LinearLayout.LayoutParams(dp(46), dp(46)));

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        name.setTextColor(0xFFE7EBF1);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = dp(12);
        box.addView(name, nlp);

        // Arrows that appear while the tile is picked up for moving.
        TextView left = new TextView(this);
        left.setText("◀");
        left.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        left.setTextColor(0xFF4CC9F0);
        left.setVisibility(View.GONE);
        left.setPadding(0, 0, dp(8), 0);
        box.addView(left);

        TextView right = new TextView(this);
        right.setText("▶");
        right.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        right.setTextColor(0xFF4CC9F0);
        right.setVisibility(View.GONE);
        right.setPadding(dp(8), 0, 0, 0);
        box.addView(right);

        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                if (focused) {
                    if (pkg != null) {
                        lastFocusedAppPkg = pkg;
                        lastFocusedAllApps = false;
                    } else {
                        lastFocusedAllApps = true;
                    }
                }
                if (focused && details != null) details.hide();
                if (focused && scroller != null && scroller.getScrollY() > 0) {
                    scroller.smoothScrollTo(0, 0);
                }
                if (pendingSelect != null) clockHandler.removeCallbacks(pendingSelect);
                if (focused && !building && !suppressAppSelect && pkg != null) {
                    pendingSelect = new Runnable() {
                        @Override public void run() {
                            pendingSelect = null;
                            selectApp(pkg);
                        }
                    };
                    clockHandler.postDelayed(pendingSelect, 220);
                }
            }
        });
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (movePkg != null || android.os.SystemClock.elapsedRealtime() < moveGuardUntil) return;
                action.run();
            }
        });
        if (pkg != null) {
            final long[] downAt = {0};
            box.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (movePkg != null || android.os.SystemClock.elapsedRealtime() < moveGuardUntil) {
                        downAt[0] = 0;
                        return true;
                    }
                    if (appMenuWindow != null && appMenuWindow.isShowing()) {
                        downAt[0] = 0;
                        return true;
                    }
                    downAt[0] = 0;
                    showAppMenu(pkg, label, v);
                    return true;
                }
            });
            // A held OK: remotes report the hold through timing, not always through the flag.
            box.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int keyCode, android.view.KeyEvent event) {
                    if (!isOkKey(keyCode)) return false;
                    if (movePkg != null || android.os.SystemClock.elapsedRealtime() < moveGuardUntil) {
                        downAt[0] = 0;
                        return true;
                    }
                    if (appMenuWindow != null && appMenuWindow.isShowing()) {
                        downAt[0] = 0;
                        return true;
                    }
                    if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                        if (event.getRepeatCount() == 0) downAt[0] = android.os.SystemClock.elapsedRealtime();
                        if ((event.getFlags() & android.view.KeyEvent.FLAG_LONG_PRESS) != 0) {
                            downAt[0] = 0;
                            showAppMenu(pkg, label, v);
                            return true;
                        }
                        return false;
                    }
                    if (event.getAction() == android.view.KeyEvent.ACTION_UP) {
                        long started = downAt[0];
                        downAt[0] = 0;
                        if (started != 0 && android.os.SystemClock.elapsedRealtime() - started > 600) {
                            showAppMenu(pkg, label, v);
                            return true;
                        }
                    }
                    return false;
                }
            });
        }
        if (pkg != null) {
            box.setTag(pkg);
            appTiles.put(pkg, box);
            appLabels.put(pkg, label);
            if (icon != null) appIcons.put(pkg, icon);
            appArrows.put(pkg, new View[]{leftEdge, right});
        }
        if (firstCard == null) firstCard = box;
        return box;
    }

    private Bitmap drawableToBitmap(android.graphics.drawable.Drawable drawable, int size) {
        if (drawable == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    // — chrome —

    /** The launcher header: a big clock, the date and the weather, and the system shortcuts. */
    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(48), dp(24), dp(48), dp(6));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.TOP);

        clockView = new TextView(this);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 52);
        clockView.setTextColor(0xFFFFFFFF);
        clockView.setIncludeFontPadding(false);
        clockView.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        clockView.setShadowLayer(dp(6), 0, dp(2), 0xAA000000);
        topRow.addView(clockView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.TOP);
        searchView = pill("🔍", T.of("Поиск"), new Runnable() {
            @Override public void run() {
                markReturnToAppsTile();
                skipRebuildOnce = true;
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
            }
        }, false);
        buttons.addView(searchView);
        tvInputsView = pill("▣", T.of("ТВ и входы"), new Runnable() {
            @Override public void run() { openLiveTv(); }
        }, true);
        buttons.addView(tvInputsView);
        systemSettingsView = pill("⚙", T.of("Настройки ТВ"), new Runnable() {
            @Override public void run() { openSystemSettings(); }
        }, true);
        buttons.addView(systemSettingsView);
        TextView gear = pill("◆", "Lura", new Runnable() {
            @Override public void run() {
                markReturnToAppsTile();
                skipRebuildOnce = true;
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        }, true);
        buttons.addView(gear);
        gearView = gear;
        topRow.addView(buttons);
        header.addView(topRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, dp(6), 0, 0);
        dateView = new TextView(this);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        dateView.setTextColor(0xFFF1F5F9);
        dateView.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
        dateView.setShadowLayer(dp(4), 0, dp(1), 0xD9000000);
        line.addView(dateView);
        weatherView = new TextView(this);
        weatherView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        weatherView.setTextColor(0xFFF1F5F9);
        weatherView.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
        weatherView.setShadowLayer(dp(4), 0, dp(1), 0xD9000000);
        weatherView.setSingleLine(true);
        weatherView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        weatherView.setPadding(dp(12), 0, dp(16), 0);
        line.addView(weatherView);
        header.addView(line, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        weatherSubView = new TextView(this);
        weatherSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        weatherSubView.setTextColor(0xFFE2E8F0);
        weatherSubView.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
        weatherSubView.setShadowLayer(dp(4), 0, dp(1), 0xD9000000);
        weatherSubView.setSingleLine(true);
        weatherSubView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        weatherSubView.setPadding(0, dp(2), 0, 0);
        weatherSubView.setVisibility(View.GONE);
        header.addView(weatherSubView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        updateHeaderPrefs();
        updateClock();
        showWeather();
        return header;
    }

    private void updateHeaderPrefs() {
        boolean showSearch = prefs.showSearch();
        if (searchView != null) {
            if (searchView instanceof TextView) {
                ((TextView) searchView).setText("🔍  " + T.of("Поиск"));
            }
            searchView.setVisibility(showSearch ? View.VISIBLE : View.GONE);
        }
        boolean showTv = false;
        if (tvInputsView != null) {
            String mode = prefs.tvInputsMode();
            showTv = Prefs.TV_INPUTS_SHOW.equals(mode)
                    || (!Prefs.TV_INPUTS_HIDE.equals(mode) && hasTuner());
            if (tvInputsView instanceof TextView) {
                ((TextView) tvInputsView).setText("▣  " + T.of("ТВ и входы"));
            }
            tvInputsView.setVisibility(showTv ? View.VISIBLE : View.GONE);
            if (tvInputsView.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tvInputsView.getLayoutParams();
                lp.leftMargin = showSearch ? dp(10) : 0;
                tvInputsView.setLayoutParams(lp);
            }
        }
        if (systemSettingsView != null) {
            if (systemSettingsView instanceof TextView) {
                ((TextView) systemSettingsView).setText("⚙  " + T.of("Настройки ТВ"));
            }
            if (systemSettingsView.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) systemSettingsView.getLayoutParams();
                lp.leftMargin = (showSearch || showTv) ? dp(10) : 0;
                systemSettingsView.setLayoutParams(lp);
            }
        }
    }

    /** A rounded frosted-glass capsule with a glyph and a label, matching the reference header. */
    private TextView pill(String glyph, String label, final Runnable action, boolean spaced) {
        TextView b = new TextView(this);
        b.setText(glyph.isEmpty() ? label : (glyph + "  " + label));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(0xFFEDF1F7);
        b.setPadding(dp(14), dp(7), dp(14), dp(7));
        b.setFocusable(true);
        b.setClickable(true);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(20));
        shape.setColor(0x73161A22);
        shape.setStroke(dp(1), 0x2EFFFFFF);
        b.setBackground(shape);
        if (spaced) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(10);
            b.setLayoutParams(lp);
        }
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                if (focused) {
                    if (pendingSelect != null) {
                        clockHandler.removeCallbacks(pendingSelect);
                        pendingSelect = null;
                    }
                    if (details != null) details.hide();
                }
                GradientDrawable shape = new GradientDrawable();
                shape.setCornerRadius(dp(20));
                shape.setColor(focused ? 0xBF1E2936 : 0x73161A22);
                shape.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x2EFFFFFF);
                v.setBackground(shape);
            }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
    }

    private TextView chip(String label, final Runnable action) {
        return chip(label, action, false);
    }

    private TextView chip(String label, final Runnable action, boolean spaced) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTextColor(0xFFCAC4CE);
        b.setPadding(dp(14), dp(8), dp(14), dp(8));
        b.setFocusable(true);
        b.setClickable(true);
        b.setBackground(face(false));
        if (spaced) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(10);
            b.setLayoutParams(lp);
        }
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
    }

    /** True when the box has live TV at all: sticks and most boxes do not. */
    private boolean hasTuner() {
        try {
            android.media.tv.TvInputManager tim =
                    (android.media.tv.TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
            if (tim == null) return false;
            for (android.media.tv.TvInputInfo info : tim.getTvInputList()) {
                if (info == null) continue;
                if (info.isPassthroughInput()) return true;
                String id = info.getId();
                if (id != null && id.matches(".*/HW\\d+$")) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private void markReturnToAppsTile() {
        if (lastFocusedAllApps) {
            returnToAllApps = true;
            focusAppPkg = null;
        } else if (lastFocusedAppPkg != null) {
            focusAppPkg = lastFocusedAppPkg;
            returnToAllApps = false;
        }
    }

    private void openLiveTv() {
        markReturnToAppsTile();
        startActivity(new Intent(this, TvInputsActivity.class));
    }

    private void openSystemSettings() {
        markReturnToAppsTile();
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
        } catch (Throwable e) {
            try {
                startActivity(new Intent("com.android.tv.settings.MainSettings"));
            } catch (Throwable ignored) {
            }
        }
    }

    private void paintWallpaper() {
        Wallpaper.apply(this, wallpaperView, wallpaperScrim, prefs);
    }

    private void updateClock() {
        if (clockView == null) return;
        long now = System.currentTimeMillis();
        clockView.setText(new java.text.SimpleDateFormat("HH:mm", java.util.Locale.forLanguageTag(T.code()))
                .format(new java.util.Date(now)));
        String date = new java.text.SimpleDateFormat("EEEE, d MMMM", java.util.Locale.forLanguageTag(T.code()))
                .format(new java.util.Date(now));
        if (date.length() > 0) date = date.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag(T.code())) + date.substring(1);
        dateView.setText(date);
    }

    private void showWeather() {
        if (weatherView == null) return;
        if (!prefs.showWeather()) {
            weatherView.setVisibility(View.GONE);
            if (weatherSubView != null) weatherSubView.setVisibility(View.GONE);
            return;
        }
        weatherView.setVisibility(View.VISIBLE);
        String cached = Weather.cached(this);
        if (cached != null) {
            applyWeather(cached);
            return;
        }
        if (weatherAsked) return;
        weatherAsked = true;
        Weather.load(this, new Weather.Callback() {
            @Override public void onResult(String line) {
                weatherAsked = false;
                if (line != null && weatherView != null && prefs.showWeather()) applyWeather(line);
            }
        });
    }

    private void applyWeather(String raw) {
        String[] parts = raw.split("\n", 2);
        weatherView.setText(parts[0]);
        if (weatherSubView != null) {
            String sub = parts.length > 1 ? parts[1].trim() : "";
            if (!sub.isEmpty()) {
                weatherSubView.setText(sub);
                weatherSubView.setVisibility(View.VISIBLE);
            } else {
                weatherSubView.setText("");
                weatherSubView.setVisibility(View.GONE);
            }
        }
        if (headerView != null && scroller != null) {
            headerView.post(new Runnable() {
                @Override public void run() {
                    int h = headerView.getHeight();
                    if (h > 0 && scroller.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) scroller.getLayoutParams();
                        if (lp.topMargin != h) {
                            lp.topMargin = h;
                            scroller.setLayoutParams(lp);
                        }
                    }
                }
            });
        }
    }

    private void askMenu(final Card.Item item, final Shelf shelf) {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(24), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x00000000);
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
                hideStore.hide(item, shelf.continueShelf);
                dialog.dismiss();
                rebuild();
                // Hiding one card must not throw the viewer back to the top of the screen.
                View next = cardAt(shelf.id, index);
                if (next != null) {
                    final View target = next;
                    target.post(new Runnable() {
                        @Override public void run() { target.requestFocus(); }
                    });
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

    /** Frosted dark glass roles: focus is an accent-outlined glass surface, text stays bright. */
    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(12));
        if (focused) {
            d.setColor(0xEB222A36);
            d.setStroke(dp(2), Ui.accent(prefs));
        } else {
            d.setColor(0xBA181C24);
            d.setStroke(dp(1), 0x24FFFFFF);
        }
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
