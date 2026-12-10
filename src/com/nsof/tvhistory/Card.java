package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One poster tile: the whole art, its title, which app it came from, and a progress bar when partly watched. */
final class Card extends LinearLayout {

    static int widthFor(Prefs prefs) {
        String size = prefs.posterSize();
        if (Prefs.SMALL.equals(size)) return 260;
        if (Prefs.LARGE.equals(size)) return 440;
        return 340;
    }

    /** The landscape 16:9 still is a fixed, narrower tile so three fit beside the detail panel. */
    static int widthFor(Prefs prefs, boolean landscape) {
        return landscape ? 290 : widthFor(prefs);
    }

    private final ImageView poster;
    private final String pkg;
    private TextView titleView;
    private final int widthPx;
    private View ring;

    Card(Context ctx, Item item, View.OnClickListener click, final Runnable longPress, Prefs prefs) {
        this(ctx, item, click, longPress, prefs, false);
    }

    /** A landscape 16:9 still for "continue watching", a portrait 2:3 poster for the rest. */
    Card(Context ctx, Item item, View.OnClickListener click, final Runnable longPress, Prefs prefs,
         boolean landscape) {
        this(ctx, item, click, longPress, prefs, landscape, widthFor(prefs, landscape));
    }

    /** Landscape with an explicit pixel width, so the row fits exactly N whole posters. */
    Card(Context ctx, Item item, View.OnClickListener click, final Runnable longPress, Prefs prefs,
         boolean landscape, int wPx) {
        super(ctx);
        final int W = wPx;
        final Ui.Theme theme = Ui.of(prefs);
        pkg = item.pkg;
        setOrientation(VERTICAL);
        setFocusable(true);
        setPadding(dp(6), dp(6), dp(6), dp(6));

        // One frame for every card — a portrait 2:3 tile. Mixed 16:9 and 2:3 art made the row ragged,
        // and a landscape still is centre-cropped rather than shrunk into a short, sad block.
        widthPx = W - dp(12);
        final int artH = landscape ? (int) (widthPx * 0.5625f) : (int) (widthPx * 1.5f);

        FrameLayout art = new FrameLayout(ctx);
        art.setLayoutParams(new LinearLayout.LayoutParams(widthPx, artH));
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(0x00000000);
        frame.setCornerRadius(dp(10));
        art.setBackground(frame);

        final View ring = new View(ctx);
        GradientDrawable ringShape = new GradientDrawable();
        ringShape.setColor(0x00000000);
        ringShape.setCornerRadius(dp(10));
        ringShape.setStroke(dp(3), 0xFF6FF0F5);
        ring.setBackground(ringShape);
        ring.setLayoutParams(new FrameLayout.LayoutParams(widthPx, artH));
        ring.setVisibility(View.GONE);
        ring.setClickable(false);
        ring.setFocusable(false);

        ImageView blurBack = new ImageView(ctx);
        blurBack.setScaleType(ImageView.ScaleType.CENTER_CROP);
        blurBack.setAlpha(0.55f);
        blurBack.setLayoutParams(new FrameLayout.LayoutParams(widthPx, artH));
        blurBack.setVisibility(View.GONE);
        art.addView(blurBack);

        poster = new ImageView(ctx);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        poster.setLayoutParams(new FrameLayout.LayoutParams(widthPx, artH));
        art.addView(poster);
        this.ring = ring;
        ImageLoader.loadCard(ctx, item.poster, poster, blurBack);

        if (item.progress() > 0f && item.progress() < 1f) {
            FrameLayout track = new FrameLayout(ctx);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(5));
            lp.gravity = Gravity.BOTTOM;
            lp.setMargins(dp(6), 0, dp(6), dp(6));   // inside the focus frame, not on top of it
            track.setLayoutParams(lp);
            track.setBackgroundColor(0x88000000);
            art.addView(track);

            View fill = new View(ctx);
            fill.setBackgroundColor(theme.progress);   // never the same colour as the focus frame
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    Math.max(dp(2), (int) ((W - dp(24)) * item.progress())), dp(5));
            flp.gravity = Gravity.BOTTOM;
            flp.setMargins(dp(6), 0, dp(6), dp(6));
            fill.setLayoutParams(flp);
            art.addView(fill);
        }

        if (item.progress() > 0f && item.progress() < 1f) {
            TextView percent = new TextView(ctx);
            percent.setText(Math.round(item.progress() * 100) + "%");
            percent.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            percent.setTextColor(0xFF0D1015);
            percent.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            percent.setPadding(dp(6), dp(2), dp(6), dp(2));
            GradientDrawable badge = new GradientDrawable();
            badge.setColor(0xE65CE1E6);
            badge.setCornerRadius(dp(6));
            percent.setBackground(badge);
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            plp.gravity = Gravity.TOP | Gravity.END;
            plp.setMargins(0, dp(8), dp(8), 0);
            percent.setLayoutParams(plp);
            art.addView(percent);
        }

        if (!landscape && prefs.showAppLabel() && item.app != null && !item.app.isEmpty()) {
            TextView app = new TextView(ctx);
            app.setText(item.app);
            app.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            app.setTextColor(0xFFE6E1E6);
            app.setPadding(dp(7), dp(2), dp(7), dp(2));
            GradientDrawable chip = new GradientDrawable();
            chip.setColor(0xCC000000);
            chip.setCornerRadius(dp(5));
            app.setBackground(chip);
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            clp.gravity = Gravity.BOTTOM | Gravity.START;
            clp.setMargins(dp(6), 0, 0, dp(9));
            app.setLayoutParams(clp);
            art.addView(app);
        }

        // Last child: the focus frame must sit above the poster, the chip and the progress bar —
        // drawn earlier, they covered its bottom edge and it looked cut.
        art.addView(ring, new FrameLayout.LayoutParams(widthPx, artH));

        final TextView title = new TextView(ctx);
        titleView = title;
        title.setText(shortTitle(item.title));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTextColor(0xFFE6E1E6);
        // Three lines at a slightly smaller size: a long YouTube title keeps its last, telling word.
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(0, dp(7), 0, 0);

        addView(art);
        addView(title);

        if (item.duration > 0 && item.position > 0) {
            TextView left = new TextView(ctx);
            left.setText(timeLeft(item));
            left.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            left.setTextColor(0xFF94A3B8);
            left.setPadding(0, dp(2), 0, 0);
            left.setMaxLines(1);
            left.setEllipsize(TextUtils.TruncateAt.END);
            addView(left);
        } else if (prefs.showEpisode() && item.season > 0 && item.episode > 0) {
            TextView ep = new TextView(ctx);
            ep.setText(T.seasonEpisode(item.season, item.episode));
            ep.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            ep.setTextColor(0xFFCAC4CE);
            ep.setPadding(0, dp(2), 0, 0);
            addView(ep);
        }

        setOnClickListener(click);
        setLongClickable(true);
        setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (longPress == null) return false;
                longPress.run();
                return true;
            }
        });

        // A held OK opens the "hide" prompt; a short press stays a plain click.
        setOnKeyListener(new OnKeyListener() {
            private long downAt;

            @Override public boolean onKey(View v, int keyCode, android.view.KeyEvent event) {
                if (keyCode != android.view.KeyEvent.KEYCODE_DPAD_CENTER
                        && keyCode != android.view.KeyEvent.KEYCODE_ENTER) return false;
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    downAt = android.os.SystemClock.elapsedRealtime();
                    // A remote that reports the hold through the flag instead of the timing.
                    if ((event.getFlags() & android.view.KeyEvent.FLAG_LONG_PRESS) != 0 && longPress != null) {
                        longPress.run();
                        return true;
                    }
                    return false;
                }
                if (event.getAction() == android.view.KeyEvent.ACTION_UP && downAt != 0) {
                    long held = android.os.SystemClock.elapsedRealtime() - downAt;
                    downAt = 0;
                    if (held > 700 && longPress != null) {
                        longPress.run();
                        return true;
                    }
                }
                return false;
            }
        });
        // The card itself keeps the edge: when the key reached the activity, focus had already
        // been moved by the system search and the cursor flew to the shelf above.
        setFocusable(true);
        setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                if (ring != null) ring.setVisibility(focused ? View.VISIBLE : View.GONE);
                setElevation(focused ? dp(6) : 0);
                // 10-foot UI: the focused card must be obvious from across the room.
                animate().scaleX(focused ? 1.04f : 1f).scaleY(focused ? 1.04f : 1f)
                        .setDuration(110).start();
                if (focusListener != null) focusListener.onFocusChange(focused);
            }
        });
    }

    /** Told when the card takes or loses the focus: the launcher shows its details panel then. */
    interface FocusListener {
        void onFocusChange(boolean focused);
    }

    private FocusListener focusListener;

    String pkg() {
        return pkg;
    }

    void setFocusListener(FocusListener listener) {
        focusListener = listener;
    }

    /** Swaps the provider's still for the real poster once TMDB answers. */
    private String timeLeft(Item item) {
        long leftMin = Math.max(0, (item.duration - item.position) / 60000L);
        long totalMin = Math.max(1, item.duration / 60000L);
        return shortTime(leftMin) + " из " + shortTime(totalMin);
    }

    private String shortTime(long minutes) {
        if (minutes < 60) return minutes + " мин";
        long h = minutes / 60;
        long m = minutes % 60;
        return m == 0 ? h + " ч" : h + " ч " + m + " мин";
    }

    /** TMDB knows the title in the chosen language; the provider's own may be in another one. */
    void setTitle(String name) {
        if (name != null && !name.isEmpty() && titleView != null) titleView.setText(name);
    }

    void setPoster(String uri) {
        if (uri != null && !uri.isEmpty()) {
            // Fade the new picture in instead of cutting to it: the swap was visible as a blink.
            poster.setAlpha(0f);
            poster.animate().alpha(1f).setDuration(160).start();
            ImageLoader.loadCard(getContext(), uri, poster, (ImageView) ((FrameLayout) poster.getParent()).getChildAt(0));
        }
    }

    /** Three lines hold about this much; cutting at a space avoids "ЭКЗОТИЧЕСКИЕ К…" on the card. */
    static String shortTitle(String title) {
        if (title == null || title.length() <= 56) return title;
        int cut = title.lastIndexOf(' ', 56);
        return title.substring(0, cut > 0 ? cut : 56).trim() + "…";
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    static final class Item {
        final String title, poster, intentUri, app;
        final boolean series;
        final int season, episode;
        final String episodeTitle;
        final String pkg;
        /** Poster found on TMDB, remembered so a redraw does not ask again ("" = none found). */
        String tmdbPoster;
        final long position, duration;
        long engagement;

        Item(String title, String poster, String intentUri, long position, long duration, String app,
             boolean series, int season, int episode, String episodeTitle, String pkg) {
            this.pkg = pkg;
            this.series = series;
            this.season = season;
            this.episode = episode;
            this.episodeTitle = episodeTitle;
            this.title = title == null || title.trim().isEmpty() ? T.of("Без названия") : title.trim();
            this.poster = poster;
            this.intentUri = intentUri;
            this.position = position;
            this.duration = duration;
            this.app = app;
        }

        float progress() {
            if (duration <= 0) return 0f;
            return Math.min(1f, (float) position / (float) duration);
        }
    }

    /** Called when Left is pressed on the first card of a row: opens the shelf list. */
    private Runnable leftEdge;

    void setLeftEdge(Runnable action) {
        leftEdge = action;
    }

    /** At the ends of a row the arrow must do nothing: the system would jump to another shelf. */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) {
            int code = e.getKeyCode();
            if (code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT && isEdge(1)) return true;
            if (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT && isEdge(-1)) {
                if (leftEdge != null) leftEdge.run();
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private boolean isEdge(int direction) {
        if (!(getParent() instanceof android.view.ViewGroup)) return false;
        android.view.ViewGroup row = (android.view.ViewGroup) getParent();
        int index = row.indexOfChild(this);
        if (index < 0) return false;
        return direction > 0 ? index == row.getChildCount() - 1 : index == 0;
    }
}
