package com.nsof.tvhistory;

import android.app.Activity;
import android.app.SearchManager;
import android.app.SearchableInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * Full-screen title page in the launcher's frosted-glass aesthetic: backdrop + directional scrims,
 * rounded poster on the left, scrollable TMDB/YouTube details + progress on the right, and clear
 * remote-friendly action buttons.
 */
public class DetailActivity extends Activity {

    private Prefs prefs;
    private ImageView poster;
    private ImageView backdrop;
    private TextView meta;
    private TextView genres;
    private TextView overview;
    private ScrollView description;
    private View openButton;
    private View firstAppButton;
    private String intentUri;
    private String appName;
    private String channel;
    private int season, episode;
    private long position, duration;
    private String providerPoster;
    private String appPackage;
    private boolean hasOverview;
    private String searchQuery;
    private LinearLayout appSearchRow;
    private LinearLayout buttonLine;
    private int buttonLineWidth;
    private boolean focusedAnyButton;

    /** Build an intent to open this unified title page from any screen (home shelves or search). */
    static Intent intent(Context ctx, Card.Item item) {
        Intent detail = new Intent(ctx, DetailActivity.class);
        detail.putExtra("title", item.title);
        detail.putExtra("intent", item.intentUri);
        detail.putExtra("app", item.app);
        detail.putExtra("poster", item.poster);
        detail.putExtra("series", item.series);
        detail.putExtra("season", item.season);
        detail.putExtra("episode", item.episode);
        detail.putExtra("episodeTitle", item.episodeTitle);
        detail.putExtra("pkg", item.pkg);
        detail.putExtra("position", item.position);
        detail.putExtra("duration", item.duration);
        if (item.year != null) detail.putExtra("year", item.year);
        if (item.overview != null) detail.putExtra("overview", item.overview);
        if (item.tmdbRating > 0) detail.putExtra("rating", item.tmdbRating);
        if (item.backdrop != null) detail.putExtra("backdrop", item.backdrop);
        if (item.tmdbId != null) detail.putExtra("tmdbId", item.tmdbId);
        return detail;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        final String title = getIntent().getStringExtra("title");
        intentUri = getIntent().getStringExtra("intent");
        appName = getIntent().getStringExtra("app");
        providerPoster = getIntent().getStringExtra("poster");
        appPackage = getIntent().getStringExtra("pkg");
        season = getIntent().getIntExtra("season", 0);
        episode = getIntent().getIntExtra("episode", 0);
        position = getIntent().getLongExtra("position", 0L);
        duration = getIntent().getLongExtra("duration", 0L);

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0D1015);

        backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ColorMatrix brighten = new ColorMatrix();
        brighten.setScale(1.08f, 1.08f, 1.08f, 1f);
        backdrop.setColorFilter(new ColorMatrixColorFilter(brighten));
        if (!prefs.showBackdrop()) backdrop.setVisibility(View.GONE);
        screen.addView(backdrop, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        String dim = prefs.backdropDim();
        int baseScrim = Prefs.DIM_LOW.equals(dim) ? 0x330D1015
                : Prefs.DIM_HIGH.equals(dim) ? 0x730D1015 : 0x4D0D1015;
        scrim.setBackgroundColor(baseScrim);
        screen.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View leftScrim = new View(this);
        leftScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xC80D1015, 0x550D1015, 0x180D1015}));
        screen.addView(leftScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View bottomScrim = new View(this);
        bottomScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xB80D1015, 0x000D1015}));
        screen.addView(bottomScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(48), dp(36), dp(48), dp(36));

        FrameLayout posterBox = buildPosterBox();
        root.addView(posterBox);
        ImageLoader.loadFill(this, providerPoster, poster);
        if (prefs.showBackdrop()) {
            String initialBg = getIntent().getStringExtra("backdrop");
            if (initialBg != null && !initialBg.isEmpty()) {
                ImageLoader.loadBackdrop(this, initialBg, backdrop);
            }
        }

        LinearLayout card = buildDetailsCard(title);
        root.addView(card);

        screen.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);
        focusPrimaryButton();

        if (getIntent().getBooleanExtra("openNow", false)) {
            getWindow().getDecorView().postDelayed(new Runnable() {
                @Override public void run() {
                    openService();
                    finish();
                }
            }, 350);
        }

        loadMetadata(title, card.findViewById(android.R.id.text1));
    }

    private FrameLayout buildPosterBox() {
        FrameLayout posterBox = new FrameLayout(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        plp.setMarginEnd(dp(32));
        plp.gravity = Gravity.CENTER_VERTICAL;
        posterBox.setLayoutParams(plp);

        GradientDrawable border = new GradientDrawable();
        border.setColor(0x66161A22);
        border.setCornerRadius(dp(14));
        border.setStroke(dp(1), 0x2EFFFFFF);
        posterBox.setBackground(border);
        posterBox.setPadding(dp(1), dp(1), dp(1), dp(1));
        posterBox.setElevation(dp(12));

        poster = new ImageView(this);
        poster.setAdjustViewBounds(true);
        poster.setMaxWidth(dp(300));
        poster.setMaxHeight(dp(460));
        poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final int r = dp(13);
        poster.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline out) {
                out.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
            }
        });
        poster.setClipToOutline(true);
        posterBox.addView(poster, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        return posterBox;
    }

    private LinearLayout buildDetailsCard(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(28), dp(24), dp(28), dp(24));
        card.setElevation(dp(12));
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(Panel.glassColor(prefs.backdropDim()));
        glass.setCornerRadius(dp(16));
        glass.setStroke(dp(1), 0x29FFFFFF);
        card.setBackground(glass);
        if (T.isArabic()) {
            card.setGravity(Gravity.END);
            card.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_RTL);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        card.setLayoutParams(clp);

        TextView name = new TextView(this);
        name.setId(android.R.id.text1);
        if (T.isArabic()) name.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setTextColor(0xFFFFFFFF);
        name.setEllipsize(TextUtils.TruncateAt.END);
        setDetailTitle(name, title);
        card.addView(name);

        meta = new TextView(this);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        meta.setTextColor(0xFFB8C0CC);
        meta.setPadding(0, dp(8), 0, dp(6));
        card.addView(meta);

        genres = new TextView(this);
        genres.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        genres.setTextColor(0xFFA5B4C8);
        genres.setSingleLine(true);
        genres.setEllipsize(TextUtils.TruncateAt.END);
        genres.setPadding(0, 0, 0, dp(12));
        genres.setVisibility(View.GONE);
        card.addView(genres);

        card.addView(dividerLine(0x1FFFFFFF, 0, 0));

        overview = new TextView(this);
        overview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        overview.setTextColor(0xFFD4DBE5);
        overview.setGravity(T.isArabic() ? Gravity.END : Gravity.START);
        overview.setLineSpacing(dp(5), 1f);

        description = new ScrollView(this);
        description.setFocusable(true);
        description.setClickable(true);
        description.setClipChildren(true);
        description.setClipToPadding(true);
        description.setVerticalScrollBarEnabled(true);
        description.setScrollbarFadingEnabled(false);
        description.setPadding(dp(14), dp(10), dp(14), dp(10));
        description.setBackground(descriptionFace(false));
        description.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(descriptionFace(focused));
            }
        });
        description.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int code, KeyEvent e) {
                if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
                int step = dp(140);
                if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (description.canScrollVertically(1)) {
                        description.smoothScrollBy(0, step);
                    } else {
                        focusPrimaryButton();
                    }
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_UP) {
                    if (description.canScrollVertically(-1)) {
                        description.smoothScrollBy(0, -step);
                    }
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        dlp.topMargin = dp(12);
        dlp.bottomMargin = dp(12);
        description.setLayoutParams(dlp);
        description.addView(overview, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        card.addView(description);

        addProgressBlock(card);

        appSearchRow = new LinearLayout(this);
        appSearchRow.setOrientation(LinearLayout.VERTICAL);
        appSearchRow.setGravity(Gravity.START);
        appSearchRow.setPadding(0, dp(14), 0, 0);
        appSearchRow.setClipChildren(false);
        appSearchRow.setClipToPadding(false);
        card.addView(appSearchRow);

        if (intentUri != null && !intentUri.isEmpty()) {
            String openLabel = appName == null
                    ? T.of("Смотреть") : T.of("Смотреть в ") + appName;
            openButton = makeButton(openLabel, new Runnable() {
                @Override public void run() { openService(); }
            });
            addButton(openButton);
        }
        return card;
    }

    private void addProgressBlock(LinearLayout card) {
        if (duration <= 0 || position <= 0) return;
        card.addView(dividerLine(0x1AFFFFFF, 0, dp(10)));

        long leftMin = Math.max(1, (duration - position) / 60_000L);
        TextView status = new TextView(this);
        status.setText(T.of("Продолжить просмотр · осталось ") + leftMin + T.of(" мин"));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        status.setTextColor(0xFFC4CCD6);
        status.setSingleLine(true);
        status.setEllipsize(TextUtils.TruncateAt.END);
        status.setPadding(0, 0, 0, dp(8));
        card.addView(status);

        final FrameLayout track = new FrameLayout(this);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0x33FFFFFF);
        trackBg.setCornerRadius(dp(2));
        track.setBackground(trackBg);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(4));
        track.setLayoutParams(tlp);

        final View bar = new View(this);
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setColor(Ui.accent(prefs));
        fillBg.setCornerRadius(dp(2));
        bar.setBackground(fillBg);
        track.addView(bar, new FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT));
        card.addView(track);

        final int percent = Math.max(0, Math.min(100, Math.round(100f * position / duration)));
        track.post(new Runnable() {
            @Override public void run() {
                int width = track.getWidth();
                if (width <= 0) return;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bar.getLayoutParams();
                lp.width = Math.max(percent == 0 ? 0 : 1, width * percent / 100);
                bar.setLayoutParams(lp);
            }
        });
    }

    private GradientDrawable descriptionFace(boolean focused) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(focused ? 0x451E2936 : 0x00000000);
        bg.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x14FFFFFF);
        return bg;
    }

    private View dividerLine(int color, int topMargin, int bottomMargin) {
        View line = new View(this);
        line.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = topMargin;
        lp.bottomMargin = bottomMargin;
        line.setLayoutParams(lp);
        return line;
    }

    private void loadMetadata(final String title, final View titleView) {
        final TextView name = (TextView) titleView;
        final String yearOverride = getIntent().getStringExtra("year");
        final String overviewOverride = getIntent().getStringExtra("overview");
        final double ratingOverride = getIntent().getDoubleExtra("rating", 0);
        final String backdropOverride = getIntent().getStringExtra("backdrop");
        final String tmdbId = getIntent().getStringExtra("tmdbId");
        final boolean seriesExtra = getIntent().getBooleanExtra("series", false);
        Tmdb.Callback onTmdb = new Tmdb.Callback() {
            @Override public void onResult(JSONObject item) {
                if (isFinishing()) return;
                if (item == null) {
                    if (prefs.showBackdrop()) ImageLoader.loadBackdrop(DetailActivity.this, providerPoster, backdrop);
                    if (Youtube.isYoutube(appPackage)) {
                        meta.setText(youtubeMeta());
                        loadYoutubeChannel();
                    } else {
                        meta.setText(metaLine(null, null, 0, null));
                    }
                    setOverview(T.of("Описание не найдено."));
                    loadYoutubeOverview();
                    loadAnixartOverview(title, yearOverride);
                    return;
                }
                String localized = Tmdb.localizedTitle(item);
                if (localized != null) setDetailTitle(name, localized);
                if (T.isArabic() && localized != null && !Tmdb.hasArabic(localized)) {
                    Tmdb.findIn(DetailActivity.this, title, seriesExtra,
                            "en-US", new android.os.Handler(getMainLooper()), new Tmdb.Callback() {
                                @Override public void onResult(JSONObject en) {
                                    String english = Tmdb.localizedTitle(en);
                                    if (english != null) setDetailTitle(name, english);
                                }
                            });
                }
                String url = (yearOverride != null && providerPoster != null)
                        ? providerPoster : Tmdb.posterUrl(item);
                if (url != null) ImageLoader.loadFill(DetailActivity.this, url, poster);
                if (prefs.showBackdrop()) {
                    String bg = (yearOverride != null && backdropOverride != null)
                            ? backdropOverride : Tmdb.backdropUrl(item);
                    ImageLoader.loadBackdrop(DetailActivity.this, bg != null ? bg : providerPoster, backdrop);
                }
                final String year = yearOverride != null ? yearOverride : Tmdb.year(item);
                final String kind = Youtube.isYoutube(appPackage) ? null : Tmdb.kind(item);
                final double tmdb = prefs.showTmdb()
                        ? (yearOverride != null ? ratingOverride : Tmdb.rating(item)) : 0;
                meta.setText(metaLine(year, kind, tmdb, null));
                if (prefs.showDetailGenres() && !Youtube.isYoutube(appPackage)) {
                    String g = Tmdb.genres(item, 4);
                    if (!g.isEmpty()) {
                        genres.setText(g);
                        genres.setVisibility(View.VISIBLE);
                    }
                }
                final int itemId = item.optInt("id", 0);
                final String effTmdbId = (tmdbId != null && !tmdbId.isEmpty())
                        ? tmdbId : (itemId > 0 ? String.valueOf(itemId) : null);
                searchQuery = buildSearchQuery(item, title);
                populateSearchApps(effTmdbId);
                String original = Tmdb.text(item, "original_title");
                if (original == null) original = Tmdb.text(item, "original_name");
                boolean hasOpen = intentUri != null && !intentUri.isEmpty();
                if (!hasOpen || !"tv.okko.androidtv".equals(appPackage)) {
                    queryJustWatch(localized != null ? localized : title, effTmdbId);
                }
                if (!hasOpen || !"ru.kinopoisk.tv".equals(appPackage)) {
                    boolean isSeriesKp = "tv".equals(item.optString("media_type"))
                            || item.has("first_air_date")
                            || seriesExtra;
                    queryKinopoisk(localized != null ? localized : title, year, original, effTmdbId, isSeriesKp);
                }
                if (!hasOpen || !"com.plexapp.android".equals(appPackage)) {
                    boolean isSeries = "tv".equals(item.optString("media_type"))
                            || item.has("first_air_date")
                            || seriesExtra;
                    queryPlex(localized != null ? localized : title, original, year,
                            effTmdbId, item.optString("original_language", ""), isSeries);
                }
                if (!hasOpen || !"com.swiftsoft.anixartd".equals(appPackage)) {
                    queryAnixart(localized != null ? localized : title, original, year, Tmdb.isAnime(item));
                }
                if (!Youtube.isYoutube(appPackage)) {
                    String omdbTitle = Tmdb.text(item, "original_title");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "original_name");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "title");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "name");
                    Omdb.ratings(DetailActivity.this, omdbTitle, year,
                            seriesExtra, new Omdb.Callback() {
                                @Override public void onResult(String ratings) {
                                    if (!isFinishing()) meta.setText(metaLine(year, kind, tmdb, ratings));
                                }
                            });
                }
                String text = (yearOverride != null && overviewOverride != null)
                        ? overviewOverride : Tmdb.text(item, "overview");
                boolean noText = text == null || text.trim().isEmpty();
                setOverview(noText ? T.of("Описание не найдено.") : text);
                loadYoutubeOverview();
                loadYoutubeChannel();
                if (noText) loadAnixartOverview(localized != null ? localized : title, year);
            }
        };
        if (tmdbId != null && !tmdbId.isEmpty()) {
            Tmdb.findById(this, tmdbId, seriesExtra, onTmdb);
        } else {
            Tmdb.find(this, title, seriesExtra, onTmdb);
        }
    }

    private void setOverview(String text) {
        String clean = text == null ? "" : text.trim();
        hasOverview = !clean.isEmpty();
        overview.setText(clean);
        description.setFocusable(hasOverview);
        description.post(new Runnable() {
            @Override public void run() { description.scrollTo(0, 0); }
        });
    }

    private void setDetailTitle(TextView name, String raw) {
        String clean = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
        if (clean.length() > 75) {
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f);
            name.setMaxLines(4);
        } else if (clean.length() > 40) {
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
            name.setMaxLines(3);
        } else {
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
            name.setMaxLines(2);
        }
        name.setText(clean);
    }

    private void loadAnixartOverview(final String title, final String year) {
        if (!SearchApps.PKG_ANIXART.equals(appPackage)) return;
        Anixart.overview(this, title, intentUri, year, new Anixart.Callback() {
            @Override public void onResult(String text) {
                if (text != null && !text.trim().isEmpty() && !isFinishing()) setOverview(text);
            }
        });
    }

    /** A YouTube row gets the video's own description; the provider leaves its columns empty. */
    private void loadYoutubeOverview() {
        if (!Youtube.isYoutube(appPackage)) return;
        Youtube.overview(this, intentUri, new Youtube.Callback() {
            @Override public void onResult(String text) {
                if (text != null && !text.trim().isEmpty() && !isFinishing()) setOverview(text);
            }
        });
    }

    /** The YouTube meta line: the app name and, once known, the channel the video came from. */
    private CharSequence youtubeMeta() {
        String app = appName == null || appName.isEmpty() ? "YouTube" : appName;
        String ch = channel == null || channel.isEmpty() ? null : channel;
        return RatingLine.make(this, null, null, 0, 0,
                ch == null ? app : app + " • " + ch, 0, null);
    }

    private void loadYoutubeChannel() {
        if (!Youtube.isYoutube(appPackage)) return;
        Youtube.channel(this, intentUri, new Youtube.Callback() {
            @Override public void onResult(String ch) {
                if (ch != null && !ch.isEmpty() && !isFinishing()) {
                    channel = ch;
                    meta.setText(youtubeMeta());
                }
            }
        });
    }

    private View makeButton(String label, final Runnable action) {
        final TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(24), dp(12), dp(24), dp(12));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(buttonFace(false));
        b.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(buttonFace(focused));
                b.setTextColor(focused ? 0xFFFFFFFF : 0xFFCBD5E1);
            }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        b.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int code, KeyEvent e) {
                if (e.getAction() == KeyEvent.ACTION_DOWN
                        && code == KeyEvent.KEYCODE_DPAD_UP && hasOverview) {
                    description.requestFocus();
                    return true;
                }
                return false;
            }
        });
        return b;
    }

    /** Wrap a button into horizontal lines so several «Смотреть в …» buttons don't run off-screen. */
    private void addButton(View b) {
        if (appSearchRow == null) return;
        b.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int w = b.getMeasuredWidth();
        int maxW = appSearchRow.getWidth();
        if (maxW <= 0) {
            maxW = Math.max(dp(320), getResources().getDisplayMetrics().widthPixels - dp(48 * 2 + 300 + 32 + 28 * 2));
        }
        int margin = buttonLine != null && buttonLine.getChildCount() > 0 ? dp(12) : 0;
        if (buttonLine == null || buttonLineWidth + margin + w > maxW) {
            buttonLine = new LinearLayout(this);
            buttonLine.setOrientation(LinearLayout.HORIZONTAL);
            buttonLine.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (appSearchRow.getChildCount() > 0) lineLp.topMargin = dp(10);
            appSearchRow.addView(buttonLine, lineLp);
            buttonLineWidth = 0;
            margin = 0;
        }
        if (b.getParent() != null) ((android.view.ViewGroup) b.getParent()).removeView(b);
        buttonLine.addView(b);
        if (firstAppButton == null) firstAppButton = b;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) b.getLayoutParams();
        lp.setMarginStart(margin);
        b.setLayoutParams(lp);
        buttonLineWidth += margin + w;
        if (!focusedAnyButton) {
            focusedAnyButton = true;
            final View target = b;
            target.post(new Runnable() {
                @Override public void run() {
                    if (!isFinishing() && target.isAttachedToWindow()) target.requestFocus();
                }
            });
        }
    }

    private GradientDrawable buttonFace(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(12));
        if (focused) {
            d.setColor(0xCC223344);
            d.setStroke(dp(2), Ui.accent(prefs));
        } else {
            d.setColor(0x99232934);
            d.setStroke(dp(1), 0x33FFFFFF);
        }
        return d;
    }

    private CharSequence metaLine(String year, String kind, double rating, String ratings) {
        return RatingLine.make(this, year, kind, season, episode, appName, rating, ratings);
    }

    private String buildSearchQuery(JSONObject item, String fallback) {
        String original = Tmdb.text(item, "original_title");
        if (original == null) original = Tmdb.text(item, "original_name");
        if (original == null) original = Tmdb.text(item, "title");
        if (original == null) original = Tmdb.text(item, "name");
        if (original == null) original = fallback;
        if (!new Prefs(this).searchYear()) return original;
        String year = Tmdb.year(item);
        return year == null ? original : original + " (" + year + ")";
    }

    private void focusPrimaryButton() {
        if (openButton != null) {
            focusedAnyButton = true;
            openButton.requestFocus();
        } else if (firstAppButton != null) {
            focusedAnyButton = true;
            firstAppButton.requestFocus();
        }
    }

    private String currentSearchQuery() {
        return searchQuery != null && !searchQuery.isEmpty()
                ? searchQuery : getIntent().getStringExtra("title");
    }

    private void launchExternal(Intent intent, String pkg) {
        prefs.recordAppLaunch(pkg);
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    private void searchIn(ComponentName searchActivity) {
        Intent intent = new Intent(Intent.ACTION_SEARCH);
        intent.setComponent(searchActivity);
        String q = currentSearchQuery();
        intent.putExtra(SearchManager.QUERY, q);
        intent.putExtra(Intent.EXTRA_TEXT, q);
        launchExternal(intent, searchActivity != null ? searchActivity.getPackageName() : null);
    }

    private static final class SearchEntry {
        final String label;
        final String lampaTmdbId;
        final ComponentName searchActivity;
        SearchEntry(String label, String lampaTmdbId, ComponentName searchActivity) {
            this.label = label;
            this.lampaTmdbId = lampaTmdbId;
            this.searchActivity = searchActivity;
        }
    }

    /** The installed apps that really support search, in the order the launcher lists them. */
    private void populateSearchApps(final String tmdbId) {
        if (appSearchRow == null) return;
        final boolean hasOpen = intentUri != null && !intentUri.isEmpty();
        final String skipPkg = hasOpen ? appPackage : null;
        Io.net(new Runnable() {
            @Override public void run() {
                final java.util.List<SearchEntry> entries = new java.util.ArrayList<>();
                for (SearchApps.Candidate cand : SearchApps.candidates(DetailActivity.this)) {
                    AppList.App app = cand.app;
                    if (!SearchApps.isEnabled(DetailActivity.this, prefs, app.pkg)) continue;
                    if (skipPkg != null && skipPkg.equals(app.pkg)) continue;
                    // LAMPA can deep-link to the exact title by TMDB id — better than opening its search.
                    if (tmdbId != null && !tmdbId.isEmpty() && SearchApps.PKG_LAMPA.equals(app.pkg)) {
                        entries.add(new SearchEntry(T.of("Смотреть в ") + app.label, tmdbId, null));
                        continue;
                    }
                    if (cand.searchActivity == null) continue;
                    entries.add(new SearchEntry(T.of("Искать в ") + app.label, null, cand.searchActivity));
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || appSearchRow == null) return;
                        for (final SearchEntry entry : entries) {
                            if (entry.lampaTmdbId != null) {
                                addButton(makeButton(entry.label, new Runnable() {
                                    @Override public void run() { openInLampa(entry.lampaTmdbId); }
                                }));
                            } else {
                                addButton(makeButton(entry.label, new Runnable() {
                                    @Override public void run() { searchIn(entry.searchActivity); }
                                }));
                            }
                        }
                    }
                });
            }
        });
    }

    /** Open the exact title inside LAMPA via its search-provider deep-link (content://…/video/<id>). */
    private void openInLampa(String id) {
        Intent intent = new Intent("GLOBALSEARCH",
                android.net.Uri.parse("content://top.rootu.lampa.atvsearch/video/" + id));
        intent.setComponent(new ComponentName("top.rootu.lampa", "top.rootu.lampa.MainActivity"));
        intent.putExtra(SearchManager.EXTRA_DATA_KEY,
                getIntent().getBooleanExtra("series", false) ? "tv" : "movie");
        launchExternal(intent, SearchApps.PKG_LAMPA);
    }

    /** Look the title up on JustWatch by TMDB id; add «Смотреть в Okko» if Okko is installed. */
    private void queryJustWatch(final String q, final String tmdbId) {
        if (!hasApp(SearchApps.PKG_OKKO) || !SearchApps.isEnabled(this, prefs, SearchApps.PKG_OKKO)) return;
        boolean series = getIntent().getBooleanExtra("series", false);
        JustWatch.lookup(this, q, tmdbId, series, new JustWatch.Callback() {
            @Override public void onResult(JustWatch.Result r) {
                if (isFinishing() || r == null) return;
                if (r.okko != null) addOkkoButton(r.okko);
            }
        });
    }

    private boolean hasApp(String pkg) {
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** KinoPoisk deep-links by its own id; find it via its search provider (full coverage)
     *  and match by title + original name. For ambiguous single-word Russian titles (where the
     *  provider returns neither year nor original title), cross-check via JustWatch by exact TMDB id. */
    private void queryKinopoisk(final String q, final String year, final String original,
                                final String tmdbId, final boolean series) {
        if (q == null || q.trim().isEmpty()) return;
        if (!hasApp(SearchApps.PKG_KINOPOISK) || !SearchApps.isEnabled(this, prefs, SearchApps.PKG_KINOPOISK)) return;
        final String want = q.trim();
        final String wantOriginal = original == null ? "" : normTitle(original);
        final boolean foreign = !wantOriginal.isEmpty() && !wantOriginal.equals(normTitle(want));
        final boolean ambiguousRussian = !foreign && !normTitle(want).contains(" ");
        if (ambiguousRussian && tmdbId != null && !tmdbId.isEmpty()) {
            JustWatch.lookup(this, want, tmdbId, series, new JustWatch.Callback() {
                @Override public void onResult(JustWatch.Result r) {
                    if (isFinishing() || r == null || r.kinopoisk == null) return;
                    addKinopoiskButton("kpatv://film?filmId=" + r.kinopoisk);
                }
            });
            return;
        }
        final String qy = (year != null && !year.trim().isEmpty()) ? want + " " + year.trim() : want;
        new Thread(new Runnable() {
            @Override public void run() {
                android.database.Cursor c = null;
                String link = null;
                try {
                    c = getContentResolver().query(
                            android.net.Uri.parse("content://ru.kinopoisk.tv.search.kinopoisk.tv/search_suggest_query"),
                            null, " ?", new String[]{qy}, null);
                    if (c == null) return;
                    int i1 = c.getColumnIndex("suggest_text_1");
                    int i2 = c.getColumnIndex("suggest_text_2");
                    int id = c.getColumnIndex("suggest_intent_data");
                    int iYear = c.getColumnIndex("suggest_production_year");
                    if (i1 < 0 || id < 0) return;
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
                        if (!normTitle(t).equals(normTitle(want))) continue;
                        String gotOriginal = t2 == null ? "" : normTitle(t2);
                        boolean ok = foreign ? gotOriginal.equals(wantOriginal) : gotOriginal.isEmpty();
                        if (!ok) continue;
                        int gotYear = parseYear(py);
                        if (wantYear > 0 && gotYear > 0) {
                            int diff = Math.abs(gotYear - wantYear);
                            if (diff == 0) { link = data; break; }
                            if (diff == 1 && nearLink == null) nearLink = data;
                        } else {
                            if (noYearLink == null) noYearLink = data;
                            noYearCount++;
                        }
                    }
                    if (link == null) link = nearLink != null ? nearLink : (noYearCount == 1 ? noYearLink : null);
                } catch (Throwable ignored) {
                } finally {
                    if (c != null) try { c.close(); } catch (Throwable ignored) { }
                }
                final String deep = link;
                if (deep != null) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (!isFinishing()) addKinopoiskButton(deep);
                        }
                    });
                } else if (tmdbId != null && !tmdbId.isEmpty()) {
                    // Provider had ambiguous duplicates — fall back to exact TMDB id check via JustWatch.
                    JustWatch.lookup(DetailActivity.this, want, tmdbId, series, new JustWatch.Callback() {
                        @Override public void onResult(JustWatch.Result r) {
                            if (!isFinishing() && r != null && r.kinopoisk != null) {
                                addKinopoiskButton("kpatv://film?filmId=" + r.kinopoisk);
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private static int parseYear(String s) {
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
    private static String normTitle(String s) {
        if (s == null) return "";
        return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private void addKinopoiskButton(final String deepLink) {
        if (appSearchRow == null) return;
        addButton(makeButton(T.of("Смотреть в ") + "Кинопоиск", new Runnable() {
            @Override public void run() { openInKinopoisk(deepLink); }
        }));
    }

    private void openInKinopoisk(String deepLink) {
        launchExternal(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(deepLink)), SearchApps.PKG_KINOPOISK);
    }

    private void addOkkoButton(final String deepLink) {
        if (appSearchRow == null) return;
        View b = makeButton(T.of("Смотреть в ") + "Okko", new Runnable() {
            @Override public void run() { openInOkko(deepLink); }
        });
        addButton(b);
    }

    private void openInOkko(String deepLink) {
        launchExternal(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(deepLink)), SearchApps.PKG_OKKO);
    }

    /** Look the title up on the user's Plex servers (token from settings) and add "Смотреть в Plex".
     *  If not found by original/localized title and original_language != en (e.g. Japanese anime),
     *  fetch the English TMDB title by id and retry. */
    private void queryPlex(final String localized, final String original, final String year,
                           final String tmdbId, final String origLang, final boolean series) {
        final String token = prefs.plexToken();
        if (!SearchApps.isEnabled(this, prefs, SearchApps.PKG_PLEX)) return;
        if (!hasApp(SearchApps.PKG_PLEX)) return;
        if (token == null || token.trim().isEmpty()) return;
        // The library often keeps the original title (e.g. English), not the localized one.
        final java.util.List<String> titles = new java.util.ArrayList<>();
        if (original != null && !original.trim().isEmpty()) titles.add(original.trim());
        if (localized != null && !localized.trim().isEmpty()) titles.add(localized.trim());
        if (titles.isEmpty()) return;
        Plex.search(this, titles, year, token, new Plex.Callback() {
            @Override public void onResult(String deepLink) {
                if (isFinishing()) return;
                if (deepLink != null) {
                    addPlexButton(deepLink);
                    return;
                }
                if (tmdbId == null || tmdbId.isEmpty() || "en".equalsIgnoreCase(origLang)) return;
                Tmdb.englishTitle(DetailActivity.this, tmdbId, series, new Tmdb.TextCallback() {
                    @Override public void onResult(String english) {
                        if (isFinishing() || english == null || english.trim().isEmpty()) return;
                        String en = english.trim();
                        if (en.equalsIgnoreCase(original) || en.equalsIgnoreCase(localized)) return;
                        Plex.search(DetailActivity.this, java.util.Collections.singletonList(en),
                                year, token, new Plex.Callback() {
                                    @Override public void onResult(String enLink) {
                                        if (!isFinishing() && enLink != null) addPlexButton(enLink);
                                    }
                                });
                    }
                });
            }
        });
    }

    private void addPlexButton(final String deepLink) {
        if (appSearchRow == null) return;
        View b = makeButton(T.of("Смотреть в ") + "Plex", new Runnable() {
            @Override public void run() { openInPlex(deepLink); }
        });
        addButton(b);
    }

    private void openInPlex(String deepLink) {
        launchExternal(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(deepLink)), SearchApps.PKG_PLEX);
    }

    /** Look the anime up on AniXart (api.anixart.tv) and add "Смотреть в AniXart". */
    private void queryAnixart(final String q, final String original, final String year, final boolean anime) {
        if (!anime) return;
        if (q == null || q.trim().isEmpty()) return;
        if (!SearchApps.isEnabled(this, prefs, SearchApps.PKG_ANIXART)) return;
        if (!hasApp(SearchApps.PKG_ANIXART)) return;
        Anixart.search(this, q.trim(), original, year, new Anixart.Callback() {
            @Override public void onResult(String deepLink) {
                if (isFinishing() || deepLink == null) return;
                addAnixartButton(deepLink);
            }
        });
    }

    private void addAnixartButton(final String deepLink) {
        if (appSearchRow == null) return;
        addButton(makeButton(T.of("Смотреть в ") + "AniXart", new Runnable() {
            @Override public void run() { openInAnixart(deepLink); }
        }));
    }

    private void openInAnixart(String deepLink) {
        Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(deepLink));
        intent.setPackage(SearchApps.PKG_ANIXART);
        launchExternal(intent, SearchApps.PKG_ANIXART);
    }

    private boolean pageSupported() {
        if (intentUri == null) return false;
        if (intentUri.contains("/library/metadata/")) return false;
        return intentUri.contains("kpatv");
    }

    private void openService() {
        if (intentUri == null || intentUri.isEmpty()) {
            Toast.makeText(this, T.of("Этот сервис не дал ссылку на запуск"), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent;
        try {
            intent = pageSupported() ? pageIntent(intentUri)
                    : Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME);
        } catch (Exception e) {
            Toast.makeText(this, T.of("Не удалось открыть: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        prefs.recordAppLaunch(appPackage);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, T.of("Не удалось открыть: ") + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private Intent pageIntent(String uri) throws Exception {
        Intent parsed = Intent.parseUri(uri, Intent.URI_INTENT_SCHEME);
        android.net.Uri data = parsed.getData();
        if (data != null && "kpatv".equals(data.getScheme())) {
            String filmId = data.getQueryParameter("filmId");
            if (filmId != null) {
                Intent page = new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("kpatv://seasons?filmId=" + filmId));
                page.setPackage("ru.kinopoisk.tv");
                return page;
            }
        }
        return parsed;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
