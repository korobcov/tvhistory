package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** A title's own page: poster and description from TMDB, and only then a button into the service. */
public class DetailActivity extends Activity {

    private ImageView poster;
    private ImageView backdrop;
    private TextView meta;
    private TextView overview;
    private String intentUri;
    private String appName;
    private int season, episode;
    private String providerPoster;
    private String appPackage;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        T.init(new Prefs(this));
        final String title = getIntent().getStringExtra("title");
        intentUri = getIntent().getStringExtra("intent");
        appName = getIntent().getStringExtra("app");
        providerPoster = getIntent().getStringExtra("poster");
        appPackage = getIntent().getStringExtra("pkg");
        season = getIntent().getIntExtra("season", 0);
        episode = getIntent().getIntExtra("episode", 0);

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0E0E10);

        backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        screen.addView(backdrop, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackgroundColor(0xE60E0E10);
        screen.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        // Tighter vertical padding so the poster can stay big, while still keeping a margin.
        root.setPadding(dp(48), dp(20), dp(48), dp(24));
        root.setClipChildren(false);      // a focused button grows: its frame must not be cut

        // The picture alone decides the box: adjustViewBounds makes the view take the poster's own
        // aspect ratio, so a horizontal still gets no bands above and below it.
        FrameLayout posterBox = new FrameLayout(this);
        // Width follows the picture, height is capped: a 2:3 poster otherwise ran off the bottom
        // edge of the screen with no margin at all.
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        plp.rightMargin = dp(36);
        plp.gravity = Gravity.TOP;
        posterBox.setLayoutParams(plp);

        poster = new ImageView(this);
        poster.setAdjustViewBounds(true);
        poster.setMaxHeight(dp(496));
        poster.setMaxWidth(dp(340));
        poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
        poster.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        posterBox.addView(poster);
        root.addView(posterBox);
        ImageLoader.loadFill(this, providerPoster, poster);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        if (T.isArabic()) {
            right.setGravity(Gravity.END);
            right.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_RTL);
        }
        right.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        right.setClipChildren(false);
        right.setClipToPadding(false);

        TextView name = new TextView(this);
        name.setText(title == null ? "" : title);
        if (T.isArabic()) name.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        name.setTextColor(0xFFF2F2F5);
        right.addView(name);

        meta = new TextView(this);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        meta.setTextColor(0xFF9C9CA6);
        meta.setPadding(0, dp(8), 0, dp(14));
        right.addView(meta);

        overview = new TextView(this);
        overview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        overview.setTextColor(0xFFCFCFD6);
        overview.setGravity(T.isArabic() ? Gravity.END : Gravity.START);
        overview.setLineSpacing(dp(4), 1f);
        // The inset is always there: adding it on focus shifted the text down a few pixels.
        overview.setPadding(dp(16), dp(12), dp(16), dp(12));
        right.addView(overview);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        // One action, centred: Back lives on the remote, so it needs no button here.
        buttons.setGravity(Gravity.CENTER);
        buttons.setPadding(0, dp(24), 0, dp(20));
        buttons.setClipChildren(false);

        View open = makeButton(appName == null ? T.of("Перейти в приложение") : T.of("Перейти в ") + appName, true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openService(); }
        });
        buttons.addView(open);

        // Actions under the metadata, then the description: only the description scrolls, the poster
        // and the buttons stay put.
        right.addView(buttons);

        right.removeView(overview);
        final ScrollView description = new ScrollView(this);
        // The description is its own focus stop: the viewer reaches it with ↓ from the buttons and
        // scrolls it with ↑↓, while the poster and buttons stay where they are.
        description.setFocusable(true);
        description.setClickable(true);
        description.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                // The frame hugs the text, not the empty rest of the column.
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(dp(10));
                bg.setColor(focused ? Ui.focusSurface(new Prefs(DetailActivity.this)) : 0x00000000);
                bg.setStroke(dp(2), focused ? Ui.accent(new Prefs(DetailActivity.this)) : 0x00000000);
                overview.setBackground(bg);
            }
        });
        description.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int code, android.view.KeyEvent e) {
                if (e.getAction() != android.view.KeyEvent.ACTION_DOWN) return false;
                int step = dp(140);
                if (code == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (description.canScrollVertically(1)) {
                        description.smoothScrollBy(0, step);
                        return true;
                    }
                    return false;
                }
                if (code == android.view.KeyEvent.KEYCODE_DPAD_UP) {
                    if (description.canScrollVertically(-1)) {
                        description.smoothScrollBy(0, -step);
                        return true;
                    }
                    // At the top of the text go back to the first action, not to "Назад": the focus
                    // search picks the nearest button by position and lands on the last one.
                    open.requestFocus();
                    return true;
                }
                return false;
            }
        });
        description.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        // Full width regardless of how long the text is: a short YouTube description used to sit in a
        // narrow box of its own and looked different from a film's.
        description.addView(overview, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        right.addView(description);

        root.addView(right);
        screen.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);
        open.requestFocus();
        if (getIntent().getBooleanExtra("openNow", false)) {
            getWindow().getDecorView().postDelayed(new Runnable() {
                @Override public void run() {
                    openService();
                    finish();
                }
            }, 350);
        }

        Tmdb.find(this, title, getIntent().getBooleanExtra("series", false), new Tmdb.Callback() {
            @Override public void onResult(JSONObject item) {
                if (item == null) {
                    // No TMDB match: the service's own still, blurred, still beats a black page.
                    ImageLoader.loadBackdrop(DetailActivity.this, providerPoster, backdrop);
                    meta.setText(metaLine(null, null, 0, null));
                    overview.setText(T.of("Описание не найдено."));
                    loadYoutubeOverview();
                    return;
                }
                // The provider's name may be in another language than the poster and the description.
                String localized = Tmdb.localizedTitle(item);
                if (localized != null) name.setText(localized);
                if (T.isArabic() && localized != null && !Tmdb.hasArabic(localized)) {
                    Tmdb.findIn(DetailActivity.this, title, getIntent().getBooleanExtra("series", false),
                            "en-US", new android.os.Handler(getMainLooper()), new Tmdb.Callback() {
                                @Override public void onResult(org.json.JSONObject en) {
                                    String english = Tmdb.localizedTitle(en);
                                    if (english != null) name.setText(english);
                                }
                            });
                }
                String url = Tmdb.posterUrl(item);
                if (url != null) ImageLoader.loadFill(DetailActivity.this, url, poster);
                String bg = Tmdb.backdropUrl(item);
                if (bg != null) ImageLoader.loadBackdrop(DetailActivity.this, bg, backdrop);
                final String year = Tmdb.year(item);
                final String kind = Tmdb.kind(item);
                final double tmdb = new Prefs(DetailActivity.this).showTmdb() ? Tmdb.rating(item) : 0;
                meta.setText(metaLine(year, kind, tmdb, null));
                if (!Youtube.isYoutube(appPackage)) {
                    // Series carry original_name, films original_title; the localised title rarely
                    // matches what OMDb knows.
                    String omdbTitle = Tmdb.text(item, "original_title");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "original_name");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "title");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "name");
                    Omdb.ratings(DetailActivity.this, omdbTitle, Tmdb.year(item),
                            getIntent().getBooleanExtra("series", false), new Omdb.Callback() {
                                @Override public void onResult(String ratings) {
                                    if (!isFinishing()) meta.setText(metaLine(year, kind, tmdb, ratings));
                                }
                            });
                }
                String text = Tmdb.text(item, "overview");
                overview.setText(text == null ? T.of("Описание не найдено.") : text);
                loadYoutubeOverview();
            }
        });
    }

    /** A YouTube row gets the video's own description; the provider leaves its columns empty. */
    private void loadYoutubeOverview() {
        if (!Youtube.isYoutube(appPackage)) return;
        Youtube.overview(this, intentUri, new Youtube.Callback() {
            @Override public void onResult(String text) {
                if (text != null && !isFinishing()) overview.setText(text);
            }
        });
    }

    /**
     * Hands over to the service, but at the title's page: Plex resume links carry viewOffset and
     * playbackOrigin, which start the video, so they are dropped; Kinopoisk's seasons link is reduced
     * to the series (no episodeId) so it opens the series page instead of resuming an episode.
     */
    /**
     * A TV button: unfocused is a quiet dark chip, focused turns white with dark text, so the focus is
     * obvious from across the room.
     */
    private View makeButton(String label, final boolean primary) {
        final TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(30), dp(15), dp(30), dp(15));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(buttonFace(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                // No scale and no shadow on TV buttons: both get clipped by the row and the frame
                // then reads as broken. The tinted fill with an accent outline is enough.
                b.setBackground(buttonFace(focused));
                b.setTextColor(0xFFE6E1E6);
            }
        });
        return b;
    }

    /** Material dark roles: focus is an accent-tinted surface with an outline, text stays light. */
    private GradientDrawable buttonFace(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(12));
        if (focused) {
            d.setColor(Ui.focusSurface(new Prefs(this)));
            d.setStroke(dp(2), Ui.accent(new Prefs(this)));
        } else {
            d.setColor(0xFF232227);
            d.setStroke(dp(2), 0xFF33323A);
        }
        return d;
    }

    /** "2010 • сериал • 8.5 TMDB • 9 сезон, 1 серия • Plex" — the parts that are known. */
    /**
     * The line under the title: year, kind, the app's own icon, the episode, then every rating in
     * order. The icon stands where the service name used to be — it is recognised faster than a word.
     */
    private CharSequence metaLine(String year, String kind, double rating, String ratings) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (year != null) sb.append(year);
        if (kind != null) { sep(sb); sb.append(kind); }
        if (season > 0 && episode > 0) {
            sep(sb); sb.append(T.seasonEpisode(season, episode));
        }
        // The service stays a word: its icon ate the eye that should go to the logos of the ratings.
        if (appName != null) {
            sep(sb);
            sb.append(appName);
        }
        if (rating > 0) {
            sep(sb);
            appendRating(sb, R.drawable.ic_tmdb, String.format(java.util.Locale.ROOT, "%.1f", rating));
        }
        if (ratings != null && !ratings.isEmpty()) {
            for (String part : ratings.split("\\|")) {
                int at = part.indexOf('=');
                if (at <= 0) continue;
                String source = part.substring(0, at);
                String value = part.substring(at + 1);
                int iconRes = "imdb".equals(source) ? R.drawable.ic_imdb
                        : "rt".equals(source) ? R.drawable.ic_rt
                        : "meta".equals(source) ? R.drawable.ic_mc : 0;
                if (iconRes == 0) continue;
                sep(sb);
                appendRating(sb, iconRes, value);
            }
        }
        return sb;
    }

    /** Draws a rating source logo and its score as one unit of the line. */
    private void appendRating(SpannableStringBuilder sb, int iconRes, String value) {
        Drawable logo = null;
        try {
            logo = getResources().getDrawable(iconRes);
        } catch (Throwable ignored) {
        }
        if (logo == null) {
            sb.append(value);
            return;
        }
        Bitmap bmp = toBitmap(logo, dp(22));
        if (bmp == null) {
            sb.append(value);
            return;
        }
        int at = sb.length();
        sb.append("\uFFFC");
        sb.setSpan(new ImageSpan(this, bmp, ImageSpan.ALIGN_CENTER), at, at + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(" ").append(value);
    }

    private void sep(SpannableStringBuilder sb) {
        if (sb.length() > 0) sb.append("  •  ");
    }

    private Bitmap toBitmap(Drawable drawable, int size) {
        try {
            // Keep the source's proportions: a wide IMDb badge squeezed into a square looked blurred.
            int w = drawable.getIntrinsicWidth();
            int h = drawable.getIntrinsicHeight();
            int bw = size;
            int bh = size;
            if (w > 0 && h > 0) {
                if (w >= h) bh = Math.max(1, Math.round((float) size * h / w));
                else bw = Math.max(1, Math.round((float) size * w / h));
            }
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            drawable.setBounds(0, 0, bw, bh);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    /** True for services whose link leads to the title's page; the rest only get their app opened. */
    private boolean pageSupported() {
        if (intentUri == null) return false;
        if (intentUri.contains("/library/metadata/")) return false;   // Plex
        return intentUri.contains("kpatv");                            // Kinopoisk
    }

    private void openService() {
        if (intentUri == null || intentUri.isEmpty()) {
            Toast.makeText(this, T.of("Этот сервис не дал ссылку на запуск"), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent;
        try {
            // Always the exact media: the service's own deep link, only stripped of the playback
            // parameters where the service has a page for it.
            intent = pageSupported() ? pageIntent(intentUri)
                    : Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME);
        } catch (Exception e) {
            Toast.makeText(this, T.of("Не удалось открыть: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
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
