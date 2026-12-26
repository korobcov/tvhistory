package com.nsof.tvhistory;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Search: a query field (mic + search + clear buttons), a full-screen on-screen keyboard
 * (RU / EN / AR / symbols) and sectioned results as poster cards with the side details panel.
 */
public class SearchActivity extends Activity {

    private static final int LAYOUT_RU = 0, LAYOUT_EN = 1, LAYOUT_AR = 2, LAYOUT_SYM = 3;
    private static final int REQ_RECORD_AUDIO = 2;

    private static final String WATCH_NEXT = "content://android.media.tv/watch_next_program";
    private static final String PREVIEW = "content://android.media.tv/preview_program";
    private static final String[] MEDIA_COLS = {
            "title", "package_name", "type", "poster_art_uri", "thumbnail_uri", "intent_uri",
            "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
            "season_display_number", "episode_display_number", "episode_title"
    };
    private static final Set<String> NOISE = new HashSet<>(java.util.Arrays.asList(
            "com.google.android.tvlauncher",
            "com.google.android.tvrecommendations",
            "com.google.android.videos",
            "com.android.vending"));

    private static final String[] DIGITS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
    private static final String[][] ROWS_RU = {
            {"Й", "Ц", "У", "К", "Е", "Н", "Г", "Ш", "Щ", "З", "Х", "Ъ"},
            {"Ф", "Ы", "В", "А", "П", "Р", "О", "Л", "Д", "Ж", "Э"},
            {"Я", "Ч", "С", "М", "И", "Т", "Ь", "Б", "Ю"}
    };
    private static final String[][] ROWS_EN = {
            {"Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"},
            {"A", "S", "D", "F", "G", "H", "J", "K", "L"},
            {"Z", "X", "C", "V", "B", "N", "M"}
    };
    private static final String[][] ROWS_AR = {
            {"ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"},
            {"ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"},
            {"ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ"}
    };
    private static final String[][] ROWS_SYM = {
            {"!", "@", "#", "$", "%", "^", "&", "*", "(", ")"},
            {"-", "_", "+", "=", "/", "\\", ":", ";", "\"", "'"},
            {"<", ">", "[", "]", "{", "}", "|", "~", ",", ".", "?"}
    };

    private Prefs prefs;
    private PosterStore posterStore;
    private String query = "";
    private int layout = LAYOUT_RU;
    private int lastLetters = LAYOUT_RU;
    private boolean keyboardMode = true;

    private TextView queryView;
    private LinearLayout keyboard;
    private ScrollView resultsScroller;
    private LinearLayout results;
    private View loadingView;
    private View firstKey;
    private View firstResult;
    private Panel panel;
    private View micView;
    private SpeechRecognizer recognizer;
    private ImageView wallpaperView;
    private View wallpaperScrim;

    private boolean loaded;
    private boolean loadingLocal;
    private boolean pendingSearch;
    private int searchSeq;
    private long micPermReqAt;
    private boolean micPermRetried;
    private final List<AppList.App> apps = new ArrayList<>();
    private final List<Card.Item> media = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        posterStore = new PosterStore(this);
        T.init(prefs);
        layout = T.isArabic() ? LAYOUT_AR : T.isRussian() ? LAYOUT_RU : LAYOUT_EN;
        lastLetters = layout;
        boolean wallpaperBg = Prefs.SEARCH_BG_WALLPAPER.equals(prefs.searchBackground());

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0D1015);

        if (wallpaperBg) {
            wallpaperView = new ImageView(this);
            wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            screen.addView(wallpaperView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            wallpaperScrim = new View(this);
            wallpaperScrim.setBackgroundColor(0xB30E0E10);
            wallpaperScrim.setVisibility(View.GONE);
            screen.addView(wallpaperScrim, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(20), dp(48), dp(20));

        TextView title = new TextView(this);
        title.setText(T.of("Поиск"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(0xFFFFFFFF);
        root.addView(title);

        root.addView(fieldRow());

        resultsScroller = new ScrollView(this);
        resultsScroller.setFocusable(false);
        resultsScroller.setVerticalScrollBarEnabled(false);
        resultsScroller.setFillViewport(true);
        LinearLayout.LayoutParams rslp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        rslp.topMargin = dp(12);
        root.addView(resultsScroller, rslp);

        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        results.setClipToPadding(false);
        resultsScroller.addView(results, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        keyboard = new LinearLayout(this);
        keyboard.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        klp.topMargin = dp(12);
        root.addView(keyboard, klp);
        buildKeyboard();

        screen.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        panel = new Panel(this, screen);
        panel.setListener(new Panel.Listener() {
            @Override public void onPanelVisible(boolean visible) { }
        });
        panel.placeAbove(root);
        boolean showPanel = prefs.showDetailsPanel();
        results.setPaddingRelative(0, 0, showPanel ? panel.width(prefs) + dp(28) : 0, dp(96));

        Ui.rtl(screen);
        setContentView(screen);

        paintWallpaper();
        preloadLocal();
        updateQueryView();
        showKeyboard();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (!keyboardMode && e.getAction() == KeyEvent.ACTION_DOWN
                && e.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN) {
            View cur = getCurrentFocus();
            if (cur != null && isDescendant(results, cur)) {
                View next = FocusFinder.getInstance().findNextFocus(results, cur, View.FOCUS_DOWN);
                if (next == null) return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private static boolean isDescendant(View ancestor, View v) {
        return Ui.isDescendant(ancestor, v);
    }

    private void paintWallpaper() {
        Wallpaper.apply(this, wallpaperView, wallpaperScrim, prefs);
    }

    @Override public void onBackPressed() {
        if (!keyboardMode) {
            showKeyboard();
            return;
        }
        super.onBackPressed();
    }

    // — modes —

    private void showKeyboard() {
        keyboardMode = true;
        resultsScroller.setVisibility(View.GONE);
        keyboard.setVisibility(View.VISIBLE);
        if (panel != null) panel.hide();
        final View target = firstKey;
        if (target != null) {
            target.post(new Runnable() {
                @Override public void run() {
                    if (keyboardMode) target.requestFocus();
                }
            });
        }
    }

    private void showResults() {
        keyboardMode = false;
        keyboard.setVisibility(View.GONE);
        resultsScroller.setVisibility(View.VISIBLE);
        focusFirstResult();
    }

    private void focusFirstResult() {
        final View target = firstResult;
        if (target == null || keyboardMode) return;
        target.post(new Runnable() {
            @Override public void run() {
                if (!keyboardMode && target.isAttachedToWindow()) target.requestFocus();
            }
        });
    }

    // — query field + buttons —

    private View fieldRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(12);
        row.setLayoutParams(rlp);

        micView = key("🎤", new Runnable() {
            @Override public void run() { startVoice(); }
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(60), dp(52));
        mlp.setMarginEnd(dp(8));
        row.addView(micView, mlp);
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            micView.setVisibility(View.GONE);
        }

        View search = key("🔍", new Runnable() {
            @Override public void run() { search(); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(60), dp(52));
        slp.setMarginEnd(dp(8));
        row.addView(search, slp);

        queryView = new TextView(this);
        queryView.setSingleLine(true);
        queryView.setEllipsize(TextUtils.TruncateAt.END);
        queryView.setFocusable(true);
        queryView.setClickable(true);
        queryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        queryView.setPadding(dp(20), dp(14), dp(20), dp(14));
        queryView.setBackground(face(false));
        queryView.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                if (focused && panel != null) panel.hide();
            }
        });
        queryView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showKeyboard(); }
        });
        row.addView(queryView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View clear = key("✕", new Runnable() {
            @Override public void run() { clear(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(60), dp(52));
        clp.setMarginStart(dp(8));
        row.addView(clear, clp);

        return row;
    }

    private void startVoice() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            micPermReqAt = android.os.SystemClock.elapsedRealtime();
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
            return;
        }
        try {
            if (recognizer != null) stopVoice();
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) { }
                @Override public void onBeginningOfSpeech() { }
                @Override public void onRmsChanged(float rmsdB) { }
                @Override public void onBufferReceived(byte[] buffer) { }
                @Override public void onEndOfSpeech() { }
                @Override public void onError(int error) {
                    stopVoice();
                    if (isFinishing()) return;
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        if (!micPermRetried) {
                            micPermRetried = true;
                            micPermReqAt = android.os.SystemClock.elapsedRealtime();
                            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
                        } else {
                            openMicPermissionSettings();
                        }
                        return;
                    }
                    if (error != SpeechRecognizer.ERROR_CLIENT) {
                        Toast.makeText(SearchActivity.this, T.of("Не удалось распознать речь"),
                                Toast.LENGTH_SHORT).show();
                    }
                }
                @Override public void onResults(Bundle results) {
                    List<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    stopVoice();
                    if (matches != null && !matches.isEmpty()) {
                        query = matches.get(0);
                        updateQueryView();
                        search();
                    }
                }
                @Override public void onPartialResults(Bundle partialResults) { }
                @Override public void onEvent(int eventType, Bundle params) { }
            });
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            String lang = T.isRussian() ? "ru-RU" : T.isArabic() ? "ar-SA" : "en-US";
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            recognizer.startListening(intent);
            Toast.makeText(this, T.of("Слушаю…"), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            stopVoice();
            micView.setVisibility(View.GONE);
        }
    }

    private void openMicPermissionSettings() {
        Toast.makeText(this, T.of("Разрешите доступ к микрофону в настройках приложения"),
                Toast.LENGTH_LONG).show();
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private void stopVoice() {
        if (recognizer == null) return;
        SpeechRecognizer r = recognizer;
        recognizer = null;
        try { r.stopListening(); } catch (Exception ignored) { }
        try { r.destroy(); } catch (Exception ignored) { }
    }

    @Override protected void onStop() {
        stopVoice();
        super.onStop();
    }

    @Override protected void onDestroy() {
        stopVoice();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_RECORD_AUDIO) {
            if (grantResults.length > 0
                    && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                micPermRetried = false;
                startVoice();
            } else if (!isFinishing()) {
                long elapsed = android.os.SystemClock.elapsedRealtime() - micPermReqAt;
                boolean dialogSkipped = elapsed < 350
                        || !shouldShowRequestPermissionRationale(android.Manifest.permission.RECORD_AUDIO);
                if (dialogSkipped) {
                    openMicPermissionSettings();
                } else {
                    Toast.makeText(this, T.of("Нет разрешения на микрофон"), Toast.LENGTH_SHORT).show();
                }
            }
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    // — keyboard —

    private void buildKeyboard() {
        keyboard.removeAllViews();
        firstKey = null;
        keyboard.addView(keyRow(DIGITS));
        for (String[] row : contentRows()) {
            keyboard.addView(keyRow(row));
        }
        keyboard.addView(actionRow());
    }

    private String[][] contentRows() {
        switch (layout) {
            case LAYOUT_EN: return ROWS_EN;
            case LAYOUT_AR: return ROWS_AR;
            case LAYOUT_SYM: return ROWS_SYM;
            default: return ROWS_RU;
        }
    }

    private LinearLayout keyRow(String[] row) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_HORIZONTAL);
        line.setPadding(0, 0, 0, dp(6));
        for (int i = 0; i < row.length; i++) {
            final String ch = row[i];
            View k = key(ch, new Runnable() {
                @Override public void run() { append(ch); }
            });
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(dp(62), dp(58));
            if (i > 0) klp.setMarginStart(dp(6));
            line.addView(k, klp);
        }
        return line;
    }

    private LinearLayout actionRow() {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_HORIZONTAL);

        View lang = key(langLabel(), new Runnable() {
            @Override public void run() { toggleLang(); }
        });
        line.addView(lang, new LinearLayout.LayoutParams(dp(92), dp(58)));

        View space = key(T.of("Пробел"), new Runnable() {
            @Override public void run() { append(" "); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(58), 1f);
        slp.setMarginStart(dp(8));
        slp.setMarginEnd(dp(8));
        line.addView(space, slp);

        View backspace = key("⌫", new Runnable() {
            @Override public void run() { backspace(); }
        });
        line.addView(backspace, new LinearLayout.LayoutParams(dp(92), dp(58)));

        View sym = key(symLabel(), new Runnable() {
            @Override public void run() { toggleSym(); }
        });
        LinearLayout.LayoutParams sylp = new LinearLayout.LayoutParams(dp(92), dp(58));
        sylp.setMarginStart(dp(5));
        line.addView(sym, sylp);
        return line;
    }

    private View key(String label, final Runnable action) {
        TextView k = new TextView(this);
        k.setText(label);
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        k.setTextColor(0xFFF5F7FA);
        k.setGravity(Gravity.CENTER);
        k.setFocusable(true);
        k.setClickable(true);
        k.setBackground(face(false));
        k.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });
        k.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        if (firstKey == null) firstKey = k;
        return k;
    }

    private int nextLettersLayout(int current) {
        if (current == LAYOUT_RU) return LAYOUT_EN;
        if (current == LAYOUT_EN) return LAYOUT_AR;
        return LAYOUT_RU;
    }

    private String langLabel() {
        int next = layout == LAYOUT_SYM ? lastLetters : nextLettersLayout(layout);
        if (next == LAYOUT_EN) return "EN";
        if (next == LAYOUT_AR) return "AR";
        return "RU";
    }

    private String symLabel() {
        if (layout == LAYOUT_SYM) {
            if (lastLetters == LAYOUT_EN) return "ABC";
            if (lastLetters == LAYOUT_AR) return "أبج";
            return "АБВ";
        }
        return "?!#";
    }

    private void toggleLang() {
        if (layout == LAYOUT_SYM) {
            layout = lastLetters;
        } else {
            layout = nextLettersLayout(layout);
            lastLetters = layout;
        }
        buildKeyboard();
        if (firstKey != null) firstKey.requestFocus();
    }

    private void toggleSym() {
        if (layout == LAYOUT_SYM) {
            layout = lastLetters;
        } else {
            lastLetters = layout;
            layout = LAYOUT_SYM;
        }
        buildKeyboard();
        if (firstKey != null) firstKey.requestFocus();
    }

    private void append(String s) {
        query = (query == null ? "" : query) + s;
        updateQueryView();
    }

    private void backspace() {
        if (query != null && !query.isEmpty()) {
            query = query.substring(0, query.length() - 1);
            updateQueryView();
        }
    }

    private void clear() {
        query = "";
        updateQueryView();
        showKeyboard();
    }

    private void search() {
        if (query == null || query.trim().isEmpty()) return;
        if (!loaded) {
            pendingSearch = true;
            results.removeAllViews();
            firstResult = null;
            loadingView = hint(T.of("Поиск…"));
            results.addView(loadingView);
            showResults();
            preloadLocal();
            return;
        }
        pendingSearch = false;
        runSearch();
    }

    private void runSearch() {
        if (query == null || query.trim().isEmpty()) return;
        final int seq = ++searchSeq;
        results.removeAllViews();
        firstResult = null;
        loadingView = null;

        String scope = prefs.searchScope();
        boolean wantLocal = !Prefs.SCOPE_GLOBAL.equals(scope);
        boolean wantGlobal = !Prefs.SCOPE_LOCAL.equals(scope);

        if (wantLocal) renderMediaSection();
        if (wantGlobal) {
            loadingView = hint(T.of("Поиск…"));
            results.addView(loadingView);
            tmdbSearch(wantLocal, seq);
        } else {
            renderAppsSection();
            maybeNothingFound();
        }
        showResults();
    }

    /** Live TMDB: titles not in the local shelves. Apps render after it, once the network answers. */
    private void tmdbSearch(final boolean wantLocal, final int seq) {
        final String q = query.trim();
        Tmdb.searchList(this, q, new Tmdb.ListCallback() {
            @Override public void onResults(List<JSONObject> found) {
                if (isFinishing() || seq != searchSeq) return;
                if (!q.equals(query.trim())) return;
                if (loadingView != null) {
                    results.removeView(loadingView);
                    loadingView = null;
                }
                boolean hadResult = firstResult != null;
                if (found != null && !found.isEmpty()) {
                    List<Card.Item> items = new ArrayList<>();
                    for (JSONObject o : found) {
                        String t = Tmdb.localizedTitle(o);
                        if (t == null) continue;
                        items.add(itemFromTmdb(o));
                    }
                    if (!items.isEmpty()) renderTmdbSection(items);
                }
                if (wantLocal) renderAppsSection();
                maybeNothingFound();
                if (!hadResult && firstResult != null) focusFirstResult();
            }
        });
    }

    private void renderMediaSection() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Card.Item> hits = new ArrayList<>();
        for (Card.Item item : media) {
            String t = item.title == null ? "" : item.title.toLowerCase(Locale.ROOT);
            String a = item.app == null ? "" : item.app.toLowerCase(Locale.ROOT);
            if (t.contains(q) || a.contains(q)) hits.add(item);
        }
        if (hits.isEmpty()) return;
        results.addView(sectionHeader(T.of("История и избранное")));
        results.addView(mediaShelf(hits, true), shelfLp());
    }

    private void renderTmdbSection(List<Card.Item> items) {
        results.addView(sectionHeader(T.of("Глобальный поиск")));
        results.addView(mediaShelf(items, false), shelfLp());
    }

    private void renderAppsSection() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<AppList.App> hits = new ArrayList<>();
        for (AppList.App app : apps) {
            if (app.label != null && app.label.toLowerCase(Locale.ROOT).contains(q)) hits.add(app);
        }
        if (hits.isEmpty()) return;
        results.addView(sectionHeader(T.of("Приложения")));
        results.addView(appsShelf(hits), shelfLp());
    }

    private LinearLayout.LayoutParams shelfLp() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private TextView sectionHeader(String label) {
        TextView h = new TextView(this);
        h.setText(label);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        h.setTextColor(0xFFE2E8F0);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setSingleLine(true);
        h.setEllipsize(TextUtils.TruncateAt.END);
        h.setPadding(0, dp(12), 0, dp(8));
        return h;
    }

    private void maybeNothingFound() {
        if (results.getChildCount() == 0) {
            results.addView(hint(T.of("Ничего не найдено")));
        }
    }

    private Card.Item itemFromTmdb(JSONObject o) {
        String title = Tmdb.localizedTitle(o);
        String poster = Tmdb.posterUrl(o);
        boolean series = "tv".equals(o.optString("media_type"));
        Card.Item item = new Card.Item(title, poster, null, 0, 0, null, series, 0, 0, null, null);
        item.year = Tmdb.year(o);
        item.tmdbRating = Tmdb.rating(o);
        item.overview = Tmdb.text(o, "overview");
        item.backdrop = Tmdb.backdropUrl(o);
        item.tmdbId = String.valueOf(o.optInt("id"));
        return item;
    }

    private void updateQueryView() {
        boolean empty = query == null || query.isEmpty();
        queryView.setText(empty ? T.of("Введите запрос") : query);
        queryView.setTextColor(empty ? 0xFF9C9CA6 : 0xFFFFFFFF);
    }

    // — local search (off UI thread) —

    private void preloadLocal() {
        if (loaded || loadingLocal) return;
        loadingLocal = true;
        Io.net(new Runnable() {
            @Override public void run() {
                final List<AppList.App> loadedApps = AppList.launchers(SearchActivity.this);
                final List<Card.Item> loadedMedia = new ArrayList<>();
                Set<String> seen = new HashSet<>();
                for (Card.Item it : loadMedia(WATCH_NEXT)) {
                    if (it.title != null && seen.add(it.title.toLowerCase(Locale.ROOT))) loadedMedia.add(it);
                }
                for (Card.Item it : loadMedia(PREVIEW)) {
                    if (it.title != null && seen.add(it.title.toLowerCase(Locale.ROOT))) loadedMedia.add(it);
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        apps.clear();
                        apps.addAll(loadedApps);
                        media.clear();
                        media.addAll(loadedMedia);
                        loaded = true;
                        loadingLocal = false;
                        if (pendingSearch) {
                            pendingSearch = false;
                            runSearch();
                        }
                    }
                });
            }
        });
    }

    private List<Card.Item> loadMedia(String uri) {
        List<Card.Item> out = new ArrayList<>();
        ContentResolver cr = getContentResolver();
        Cursor c = null;
        try {
            c = cr.query(Uri.parse(uri), MEDIA_COLS, null, null, null);
            if (c == null) return out;
            while (c.moveToNext()) {
                String pkg = str(c, "package_name");
                if (pkg != null && NOISE.contains(pkg)) continue;
                ApplicationInfo ai = appInfo(pkg);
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
                out.add(item);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private Row mediaShelf(List<Card.Item> items, boolean resolveTmdb) {
        boolean hasPortrait = false;
        for (Card.Item it : items) {
            if (!Youtube.isYoutube(it.pkg)) {
                hasPortrait = true;
                break;
            }
        }
        boolean showPanel = prefs.showDetailsPanel();
        int panelReserve = showPanel ? panel.width(prefs) + dp(28) : 0;
        int margin = dp(14);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int avail = Math.max(dp(260), screenW - dp(48) - dp(48) - panelReserve);
        int count = hasPortrait ? 3 : 2;
        int cardW = Math.max(dp(106), (avail - (count - 1) * margin) / count);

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

        for (final Card.Item item : items) {
            final Card card = new Card(this, item, new View.OnClickListener() {
                @Override public void onClick(View v) { openDetail(item); }
            }, null, prefs, Youtube.isYoutube(item.pkg), cardW, hasPortrait);
            card.setFocusListener(new Card.FocusListener() {
                @Override public void onFocusChange(boolean focused) {
                    if (focused && panel != null) panel.show(item);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    cardW, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(margin);
            card.setLayoutParams(lp);
            line.addView(card);
            if (firstResult == null) firstResult = card;
            if (resolveTmdb && !Youtube.isYoutube(item.pkg)) resolvePoster(item, card);
        }
        scroll.addView(line, new HorizontalScrollView.LayoutParams(
                HorizontalScrollView.LayoutParams.WRAP_CONTENT,
                HorizontalScrollView.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    /** The provider's still may be missing or broken — resolve the TMDB poster and swap it in. */
    private void resolvePoster(final Card.Item item, final Card card) {
        final String key = HideStore.keyOf(item) + "|" + prefs.tmdbLangCode();
        String cached = posterStore.known(key) ? posterStore.get(key) : null;
        if (cached != null && !cached.isEmpty()) {
            card.setPoster(cached);
            return;
        }
        Tmdb.find(this, item.title, item.series, new Tmdb.Callback() {
            @Override public void onResult(JSONObject found) {
                if (isFinishing()) return;
                String url = Tmdb.posterUrl(found);
                if (url != null && !url.isEmpty()) {
                    posterStore.put(key, url, Tmdb.localizedTitle(found));
                    card.setPoster(url);
                }
            }
        });
    }

    private Row appsShelf(List<AppList.App> items) {
        Row scroll = new Row(this);
        int margin = dp(12);
        int tileW = dp(140);
        scroll.setStep(tileW + margin);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.TOP);
        line.setClipChildren(false);
        line.setClipToPadding(false);
        line.setPadding(0, dp(4), 0, dp(4));

        for (final AppList.App app : items) {
            View tile = appTile(app);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    tileW, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(margin);
            tile.setLayoutParams(lp);
            line.addView(tile);
            if (firstResult == null) firstResult = tile;
        }
        scroll.addView(line, new HorizontalScrollView.LayoutParams(
                HorizontalScrollView.LayoutParams.WRAP_CONTENT,
                HorizontalScrollView.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private View appTile(final AppList.App app) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setFocusable(true);
        box.setClickable(true);
        box.setPadding(dp(10), dp(12), dp(10), dp(12));
        box.setBackground(face(false));
        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                if (focused && panel != null) panel.hide();
            }
        });
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openApp(app); }
        });

        Bitmap bmp = toBitmap(app.icon, dp(52));
        if (bmp != null) {
            ImageView icon = new ImageView(this);
            icon.setImageBitmap(bmp);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(52), dp(52));
            ilp.bottomMargin = dp(8);
            box.addView(icon, ilp);
        }
        TextView label = new TextView(this);
        label.setText(app.label);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        label.setTextColor(0xFFDCE2EA);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        box.addView(label, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private TextView hint(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        h.setTextColor(0xFF9C9CA6);
        h.setGravity(Gravity.CENTER);
        h.setPadding(0, dp(24), 0, 0);
        return h;
    }

    private void openApp(AppList.App app) {
        prefs.recordAppLaunch(app.pkg);
        try {
            startActivity(app.launch);
        } catch (Throwable ignored) {
        }
    }

    private void openDetail(Card.Item item) {
        startActivity(DetailActivity.intent(this, item));
    }

    // — helpers —

    private ApplicationInfo appInfo(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            return ai.enabled ? ai : null;
        } catch (Exception e) {
            return null;
        }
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

    private Bitmap toBitmap(Drawable drawable, int size) {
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

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(14));
        d.setColor(focused ? 0xFF263647 : 0xD91E2630);
        d.setStroke(dp(focused ? 3 : 1), focused ? Ui.accent(prefs) : 0x26FFFFFF);
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
