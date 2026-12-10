package com.nsof.tvhistory;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * The launcher's detail layer: a backdrop of the focused title with a panel of its facts on the
 * right. Nothing here is focusable — the focus stays on the card the viewer is looking at.
 */
final class Panel {

    private final Activity host;
    private final ImageView backdrop;
    private final View scrim;
    private final View leftScrim;
    private final View topScrim;
    private final View bottomScrim;
    private final LinearLayout panel;
    private final TextView title;
    private final TextView meta;
    private final TextView overview;
    private final TextView progress;
    private final View bar;
    private final ScrollView overviewScroll;
    private final Handler ui = new Handler(Looper.getMainLooper());

    /** Told when the panel appears or goes: the shelves give it room. */
    interface Listener {
        void onPanelVisible(boolean visible);
    }

    private Listener listener;

    void setListener(Listener l) {
        listener = l;
    }

    private int panelWidth;

    /** Width the shelves must keep free on the right while the panel is open. */
    int width() {
        return panelWidth;
    }

    private String shownKey;
    private int token;

    Panel(Activity host, FrameLayout frame) {
        this.host = host;

        backdrop = new ImageView(host);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setAlpha(0f);
        // At the very bottom of the frame: the picture and its scrim sit under the shelves, not over.
        frame.addView(backdrop, 0, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Two layers: the whole screen dimmed a little, and the left edge darkened more so the
        // clock, the date and the app row always read over a bright frame.
        scrim = new View(host);
        scrim.setBackgroundColor(0x4D0D1015);
        scrim.setAlpha(0f);
        frame.addView(scrim, 1, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        leftScrim = new View(host);
        GradientDrawable leftFade = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xE60D1015, 0x800D1015, 0x000D1015});
        leftScrim.setBackground(leftFade);
        leftScrim.setAlpha(0f);
        frame.addView(leftScrim, 2, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        topScrim = new View(host);
        GradientDrawable topFade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x8C0D1015, 0x260D1015, 0x000D1015});
        topScrim.setBackground(topFade);
        topScrim.setAlpha(0f);
        frame.addView(topScrim, 3, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        bottomScrim = new View(host);
        GradientDrawable bottomFade = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xB30D1015, 0x330D1015, 0x000D1015});
        bottomScrim.setBackground(bottomFade);
        bottomScrim.setAlpha(0f);
        frame.addView(bottomScrim, 4, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        panel = new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(26), dp(22), dp(26), dp(30));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE6101418);   // 90%: the text stays readable over any frame
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0x33FFFFFF);
        panel.setBackground(bg);
        panel.setAlpha(0f);

        title = new TextView(host);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        title.setTextColor(0xFFF2F2F5);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        panel.addView(title);

        meta = new TextView(host);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        meta.setTextColor(0xFF94A3B8);
        meta.setPadding(0, dp(8), 0, dp(12));
        panel.addView(meta);

        overviewScroll = new ScrollView(host);
        overviewScroll.setFocusable(false);
        overviewScroll.setVerticalScrollBarEnabled(false);
        overview = new TextView(host);
        overview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        overview.setTextColor(0xFFCBD5E1);
        overview.setLineSpacing(dp(4), 1f);
        overview.setMaxLines(3);
        overview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        overviewScroll.addView(overview);
        panel.addView(overviewScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        View divider = new View(host);
        GradientDrawable line = new GradientDrawable();
        line.setColor(0x33FFFFFF);
        divider.setBackground(line);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(14);
        panel.addView(divider, dlp);

        progress = new TextView(host);
        progress.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        progress.setTextColor(0xFF94A3B8);
        progress.setPadding(0, dp(14), 0, dp(4));
        panel.addView(progress);

        bar = new View(host);
        GradientDrawable track = new GradientDrawable();
        track.setCornerRadius(dp(2));
        track.setColor(0x55FFFFFF);
        bar.setBackground(track);
        panel.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        // A fixed column on the right: it never covers the posters, which get the same width back
        // as padding, and it never slides over the shelf below.
        panelWidth = Math.min((int) (host.getResources().getDisplayMetrics().widthPixels * 0.30f), dp(560));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(panelWidth,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.END | Gravity.TOP;
        lp.topMargin = dp(252);
        lp.rightMargin = dp(36);
        lp.bottomMargin = dp(30);
        frame.addView(panel, lp);
        panel.setVisibility(View.GONE);
        backdrop.setVisibility(View.GONE);
        scrim.setVisibility(View.GONE);
    }

    /** Only the picture behind the shelves: shown at start and while the focus is on an app. */
    void showBackdrop(final Card.Item item) {
        if (item == null) return;
        final String key = item.title + "|" + item.app;
        if (key.equals(shownKey)) return;
        shownKey = key;
        final int mine = ++token;
        revealBackdrop();
        loadPicture(item, mine);
    }

    /** Facts for the focused card; TMDB fills in the rest when it answers. */
    void show(final Card.Item item) {
        final String key = item.title + "|" + item.app;
        if (key.equals(shownKey)) return;
        shownKey = key;
        final int mine = ++token;

        title.setText(item.title);
        meta.setText(join(item.app, item.series ? T.of("сериал") : T.of("фильм")));
        overview.setText("");
        overviewScroll.setVisibility(View.GONE);
        progress.setText(progressLine(item));
        if (item.duration > 0) {
            final int percent = Math.max(0, Math.min(100,
                    Math.round(100f * item.position / item.duration)));
            bar.post(new Runnable() {
                @Override public void run() {
                    ViewGroup.LayoutParams lp = bar.getLayoutParams();
                    lp.height = dp(3);
                    bar.setLayoutParams(lp);
                    bar.setTag(percent);
                }
            });
            bar.setBackgroundColor(0xFF7FD8C9);
            bar.setLayoutParams(new LinearLayout.LayoutParams(
                    Math.max(1, dp(430 - 52) * percent / 100), dp(3)));
        }

        reveal(true);
        loadPicture(item, mine);

        Tmdb.find(host, item.title, item.series, new Tmdb.Callback() {
            @Override public void onResult(JSONObject json) {
                if (mine != token) return;
                if (json == null) return;
                String name = Tmdb.localizedTitle(json);
                if (name != null && !name.isEmpty()) title.setText(name);
                meta.setText(join(Tmdb.year(json), Tmdb.kind(json),
                        Tmdb.rating(json) > 0
                                ? String.format(java.util.Locale.ROOT, "%.1f", Tmdb.rating(json)) + " TMDB"
                                : null));
                String text = Tmdb.text(json, "overview");
                if (text != null && !text.isEmpty()) {
                    overview.setText(text);
                    overviewScroll.setVisibility(View.VISIBLE);
                }
                String bg = Tmdb.backdropUrl(json);
                if (bg != null) {
                    ImageLoader.loadBackdrop(host, bg, backdrop);
                    fadeScrims(1f, 220);
                }
            }
        });
    }

    void hide() {
        if (shownKey == null) return;
        shownKey = null;
        token++;
        reveal(false);
    }

    private void revealBackdrop() {
        backdrop.setVisibility(View.VISIBLE);
        scrim.setVisibility(View.VISIBLE);
        leftScrim.setVisibility(View.VISIBLE);
        topScrim.setVisibility(View.VISIBLE);
        bottomScrim.setVisibility(View.VISIBLE);
    }

    /** The card's own still is the fallback when TMDB has no backdrop for it. */
    private void loadPicture(final Card.Item item, final int mine) {
        if (item.poster != null && !item.poster.isEmpty()) paintBackdrop(item.poster);
        Tmdb.find(host, item.title, item.series, new Tmdb.Callback() {
            @Override public void onResult(JSONObject json) {
                if (mine != token || json == null) return;
                String bg = Tmdb.backdropUrl(json);
                if (bg != null) paintBackdrop(bg);
            }
        });
    }

    private void paintBackdrop(String url) {
        android.graphics.ColorMatrix brighten = new android.graphics.ColorMatrix();
        brighten.setScale(1.12f, 1.12f, 1.12f, 1f);
        backdrop.setColorFilter(new android.graphics.ColorMatrixColorFilter(brighten));
        ImageLoader.loadBackdrop(host, url, backdrop);
        if (backdrop.getAlpha() < 1f) {
            backdrop.animate().alpha(1f).setDuration(220).start();
            fadeScrims(1f, 220);
        }
    }

    private void fadeScrims(float alpha, long duration) {
        scrim.animate().alpha(alpha).setDuration(duration).start();
        leftScrim.animate().alpha(alpha).setDuration(duration).start();
        topScrim.animate().alpha(alpha).setDuration(duration).start();
        bottomScrim.animate().alpha(alpha).setDuration(duration).start();
    }

    private void reveal(boolean visible) {
        if (listener != null) listener.onPanelVisible(visible);
        if (visible) {
            panel.setVisibility(View.VISIBLE);
            backdrop.setVisibility(View.VISIBLE);
            scrim.setVisibility(View.VISIBLE);
            leftScrim.setVisibility(View.VISIBLE);
            topScrim.setVisibility(View.VISIBLE);
            bottomScrim.setVisibility(View.VISIBLE);
            panel.setAlpha(0f);
            panel.setTranslationX(dp(24));
            panel.animate().alpha(1f).translationX(0f).setDuration(180).start();
        } else {
            panel.animate().alpha(0f).setDuration(140).withEndAction(new Runnable() {
                @Override public void run() { panel.setVisibility(View.GONE); }
            }).start();
            panel.setTranslationX(dp(24));
        }
    }

    private String progressLine(Card.Item item) {
        if (item.duration <= 0 || item.position <= 0) return "";
        int done = (int) (item.position / 60000L);
        int total = (int) (item.duration / 60000L);
        return T.of("Продолжить просмотр · осталось ") + Math.max(0, total - done) + T.of(" мин");
    }

    private String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.isEmpty()) continue;
            if (sb.length() > 0) sb.append("  •  ");
            sb.append(part);
        }
        return sb.toString();
    }

    private int dp(int v) {
        return (int) (v * host.getResources().getDisplayMetrics().density + 0.5f);
    }
}
