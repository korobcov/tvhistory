package com.nsof.tvhistory;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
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
    private FrameLayout titleBox;
    private int titleToken;
    private String fullTitle = "";
    private String trimmedTitle = "";
    private boolean titleTruncated;
    private int collapsedTitleHeight;
    private ObjectAnimator titleScrollAnim;
    private Runnable titleScrollTask;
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

    /** Explicit width and orientation: YouTube uses 16:9, films and series use a portrait 2:3 poster. */
    Card(Context ctx, Item item, View.OnClickListener click, final Runnable longPress, Prefs prefs,
         boolean landscape, int wPx) {
        this(ctx, item, click, longPress, prefs, landscape, wPx, !landscape);
    }

    /**
     * When {@code reservePortraitSlot} is true in a mixed row, a 16:9 YouTube thumbnail aligns to
     * the bottom of the portrait slot so its title sits right below the image and shares one
     * baseline with neighbouring film posters. In a pure-YouTube row it uses its natural 16:9 height.
     */
    Card(Context ctx, Item item, View.OnClickListener click, final Runnable longPress, Prefs prefs,
         boolean landscape, int wPx, boolean reservePortraitSlot) {
        super(ctx);
        final int W = wPx;
        pkg = item.pkg;
        setOrientation(VERTICAL);
        setFocusable(true);
        setPadding(dp(6), dp(6), dp(6), dp(6));

        // Portrait art keeps the full TMDB poster; YouTube thumbnails retain their native 16:9 shape.
        widthPx = W - dp(12);
        final int artH = landscape ? (int) (widthPx * 0.5625f) : (int) (widthPx * 1.5f);
        final int slotH = reservePortraitSlot ? (int) (widthPx * 1.5f) : artH;

        FrameLayout artSlot = new FrameLayout(ctx);
        artSlot.setLayoutParams(new LinearLayout.LayoutParams(widthPx, slotH));
        FrameLayout art = new FrameLayout(ctx);
        FrameLayout.LayoutParams artLp = new FrameLayout.LayoutParams(widthPx, artH);
        artLp.gravity = (landscape && reservePortraitSlot) ? Gravity.BOTTOM : Gravity.TOP;
        art.setLayoutParams(artLp);
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(0x00000000);
        frame.setCornerRadius(dp(10));
        art.setBackground(frame);

        final View ring = new View(ctx);
        GradientDrawable ringShape = new GradientDrawable();
        ringShape.setColor(0x00000000);
        ringShape.setCornerRadius(dp(10));
        ringShape.setStroke(dp(3), Ui.accent(prefs));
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
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTextColor(0xFFE6E1E6);
        title.setLineSpacing(dp(1), 1f);
        // Two lines keep the row compact; long titles are ellipsized at a word boundary.
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(0, 0, 0, 0);

        titleBox = new FrameLayout(ctx) {
            @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                if (getLayoutParams() != null && getLayoutParams().height > 0 && getChildCount() > 0) {
                    View child = getChildAt(0);
                    int cw = MeasureSpec.makeMeasureSpec(
                            getMeasuredWidth() - getPaddingLeft() - getPaddingRight(),
                            MeasureSpec.EXACTLY);
                    int ch = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                    child.measure(cw, ch);
                }
            }
        };
        titleBox.setClipChildren(true);
        titleBox.setClipToPadding(true);
        titleBox.addView(title, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        setCardTitle(item.title);

        artSlot.addView(art);
        addView(artSlot);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(7);
        addView(titleBox, titleLp);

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
            ep.setSingleLine(true);
            ep.setEllipsize(TextUtils.TruncateAt.END);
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
                        downAt = 0;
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
                if (focused) startTitleScroll();
                else stopTitleScroll();
                if (focusListener != null) focusListener.onFocusChange(focused);
            }
        });
    }

    @Override protected void onDetachedFromWindow() {
        stopTitleScroll();
        super.onDetachedFromWindow();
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
        return T.timeLeft(leftMin, totalMin);
    }

    /** TMDB knows the title in the chosen language; the provider's own may be in another one. */
    void setTitle(String name) {
        if (name != null && !name.isEmpty() && titleView != null) setCardTitle(name);
    }

    /** Trims a card title strictly at a word boundary once TextView lays out its lines. */
    private void setCardTitle(String raw) {
        if (titleView == null) return;
        stopTitleScroll();
        final String clean = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
        fullTitle = clean;
        trimmedTitle = clean;
        titleTruncated = false;
        collapsedTitleHeight = 0;
        final int maxLines = clean.length() > 30 ? 3 : 2;
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, clean.length() > 30 ? 13f : 14f);
        titleView.setMaxLines(maxLines);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        final int mine = ++titleToken;
        titleView.setText(clean);
        titleView.post(new Runnable() {
            @Override public void run() {
                if (mine != titleToken || titleView == null) return;
                android.text.Layout layout = titleView.getLayout();
                if (layout == null || layout.getLineCount() == 0) return;
                int lines = layout.getLineCount();
                int last = Math.min(maxLines, lines) - 1;
                if (lines <= maxLines && layout.getEllipsisCount(last) == 0) return;
                int cut = layout.getEllipsisCount(last) > 0
                        ? layout.getLineStart(last) + layout.getEllipsisStart(last)
                        : layout.getLineVisibleEnd(last);
                cut = Math.max(0, Math.min(cut, clean.length()));
                if (cut < clean.length()) {
                    int sp = clean.lastIndexOf(' ', Math.max(0, cut - 1));
                    if (sp > 0) cut = sp;
                }
                String trimmed = clean.substring(0, cut).replaceAll("[,;:\\-—–(\\[\\s]+$", "");
                if (!trimmed.isEmpty()) {
                    trimmedTitle = trimmed + "…";
                    titleTruncated = true;
                    collapsedTitleHeight = titleView.getHeight();
                    titleView.setText(trimmedTitle);
                    if (isFocused()) startTitleScroll();
                }
            }
        });
    }

    /** Smooth GPU-accelerated vertical marquee for long truncated titles while the card holds focus. */
    private void startTitleScroll() {
        if (!titleTruncated || titleBox == null || titleView == null || collapsedTitleHeight <= 0) return;
        cancelTitleAnim();
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) titleBox.getLayoutParams();
        lp.height = collapsedTitleHeight;
        titleBox.setLayoutParams(lp);
        titleView.setTranslationY(0f);
        titleView.setMaxLines(Integer.MAX_VALUE);
        titleView.setEllipsize(null);
        titleView.setText(fullTitle);
        final int mine = titleToken;
        titleView.post(new Runnable() {
            @Override public void run() {
                if (mine != titleToken || !isFocused() || titleView == null || titleBox == null) return;
                final float maxY = titleView.getMeasuredHeight() - collapsedTitleHeight;
                if (maxY <= dp(2)) return;
                titleView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                scheduleScrollDown(maxY, mine, 900);
            }
        });
    }

    private void scheduleScrollDown(final float maxY, final int mine, long delayMs) {
        titleScrollTask = new Runnable() {
            @Override public void run() {
                if (mine != titleToken || !isFocused() || titleView == null) return;
                long durMs = Math.max(1400L, (long) (maxY / getResources().getDisplayMetrics().density * 45f));
                titleScrollAnim = ObjectAnimator.ofFloat(titleView, View.TRANSLATION_Y, 0f, -maxY);
                titleScrollAnim.setDuration(durMs);
                titleScrollAnim.setInterpolator(new LinearInterpolator());
                titleScrollAnim.addListener(new AnimatorListenerAdapter() {
                    private boolean canceled;
                    @Override public void onAnimationCancel(Animator a) { canceled = true; }
                    @Override public void onAnimationEnd(Animator a) {
                        if (canceled || mine != titleToken || !isFocused()) return;
                        scheduleScrollReset(maxY, mine);
                    }
                });
                titleScrollAnim.start();
            }
        };
        postDelayed(titleScrollTask, delayMs);
    }

    private void scheduleScrollReset(final float maxY, final int mine) {
        titleScrollTask = new Runnable() {
            @Override public void run() {
                if (mine != titleToken || !isFocused() || titleView == null) return;
                titleScrollAnim = ObjectAnimator.ofFloat(titleView, View.TRANSLATION_Y, -maxY, 0f);
                titleScrollAnim.setDuration(550);
                titleScrollAnim.setInterpolator(new AccelerateDecelerateInterpolator());
                titleScrollAnim.addListener(new AnimatorListenerAdapter() {
                    private boolean canceled;
                    @Override public void onAnimationCancel(Animator a) { canceled = true; }
                    @Override public void onAnimationEnd(Animator a) {
                        if (canceled || mine != titleToken || !isFocused()) return;
                        scheduleScrollDown(maxY, mine, 900);
                    }
                });
                titleScrollAnim.start();
            }
        };
        postDelayed(titleScrollTask, 1300);
    }

    private void cancelTitleAnim() {
        if (titleScrollTask != null) {
            removeCallbacks(titleScrollTask);
            titleScrollTask = null;
        }
        if (titleScrollAnim != null) {
            titleScrollAnim.cancel();
            titleScrollAnim = null;
        }
    }

    private void stopTitleScroll() {
        cancelTitleAnim();
        if (titleBox != null && titleBox.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) titleBox.getLayoutParams();
            if (lp.height != LinearLayout.LayoutParams.WRAP_CONTENT) {
                lp.height = LinearLayout.LayoutParams.WRAP_CONTENT;
                titleBox.setLayoutParams(lp);
            }
        }
        if (titleView != null) {
            titleView.setTranslationY(0f);
            titleView.setLayerType(View.LAYER_TYPE_NONE, null);
            if (titleTruncated) {
                titleView.setMaxLines(fullTitle.length() > 30 ? 3 : 2);
                titleView.setEllipsize(TextUtils.TruncateAt.END);
                titleView.setText(trimmedTitle);
            }
        }
    }

    void setPoster(String uri) {
        if (uri != null && !uri.isEmpty()) {
            // Fade the new picture in instead of cutting to it: the swap was visible as a blink.
            poster.setAlpha(0f);
            poster.animate().alpha(1f).setDuration(160).start();
            ImageLoader.loadCard(getContext(), uri, poster, (ImageView) ((FrameLayout) poster.getParent()).getChildAt(0));
        }
    }

    /** Two lines hold about this much; cutting at a space avoids a clipped word on the card. */
    static String shortTitle(String title) {
        if (title == null || title.length() <= 72) return title;
        int cut = title.lastIndexOf(' ', 72);
        return title.substring(0, cut > 0 ? cut : 72).trim() + "…";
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
        /** The YouTube channel the video belongs to (the @handle from the title); null for films. */
        String channel;
        /** The year carried from a live TMDB search hit, so the panel shows the right entry. */
        String year;
        /** Carried TMDB metadata for a live search hit, so the panel does not re-fetch by title. */
        double tmdbRating;
        String overview;
        String backdrop;
        /** The TMDB id of a live search hit, so the full card can deep-link to the exact title. */
        String tmdbId;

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
