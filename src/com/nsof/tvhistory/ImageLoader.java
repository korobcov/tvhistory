package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Set;
import java.util.Collections;
import java.util.HashSet;

/** Downloads posters in the background; no libraries, http(s) and content:// both. */
final class ImageLoader {
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(48 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
            };
    private static final AtomicInteger TOKEN = new AtomicInteger();
    /** URLs being downloaded right now: two cards asking for one picture must not race. */
    private static final Set<String> IN_FLIGHT =
            Collections.synchronizedSet(new HashSet<String>());
    /** Posters rounded once, in the background: clipToOutline on a whole card was too slow here. */
    private static final LruCache<String, Bitmap> ROUNDED =
            new LruCache<String, Bitmap>(24 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
            };

    /** Blurred backdrops are computed once per picture, off the UI thread, and kept here. */
    private static final LruCache<String, Bitmap> BLUR =
            new LruCache<String, Bitmap>(16 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
            };

    private static final LruCache<String, Bitmap> BACKDROPS =
            new LruCache<String, Bitmap>(36 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
            };

    private ImageLoader() {}

    /** Called after the user clears the cache on the settings screen. */
    static void clearMemory() {
        CACHE.evictAll();
        ROUNDED.evictAll();
        BLUR.evictAll();
        BACKDROPS.evictAll();
    }

    /**
     * Reads a poster from the disk cache, or downloads it. One fetch per URL: the thread that wins
     * {@link #IN_FLIGHT} downloads, the others wait for it and then read what it wrote. Two cards
     * showing one picture must both get it, even when the download is slow.
     */
    private static Bitmap obtain(Context ctx, String uri) {
        Bitmap bmp = DiskCache.readBitmap(ctx, uri);
        if (bmp != null) return bmp;
        if (IN_FLIGHT.add(uri)) {
            try {
                bmp = fetch(ctx, uri);
                if (bmp != null) DiskCache.writeBitmap(ctx, uri, bmp);
                return bmp;
            } finally {
                IN_FLIGHT.remove(uri);
            }
        }
        long deadline = System.currentTimeMillis() + 45000L;
        while (IN_FLIGHT.contains(uri) && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(150);
            } catch (InterruptedException e) {
                break;
            }
        }
        return DiskCache.readBitmap(ctx, uri);
    }

    static void load(final Context ctx, final String uri, final ImageView view, final int widthPx) {
        if (uri == null || uri.isEmpty()) return;
        Bitmap hit = CACHE.get(uri);
        if (hit != null) { fit(view, hit, widthPx); return; }
        final int token = TOKEN.incrementAndGet();
        view.setTag(token);
        Io.img(new Runnable() {
            @Override public void run() {
                Bitmap bmp = obtain(ctx, uri);
                if (bmp == null) return;
                final Bitmap ready = bmp;
                CACHE.put(uri, ready);
                Io.ui(new Runnable() {
                    @Override public void run() {
                        if (view.getTag() instanceof Integer && ((Integer) view.getTag()) == token)
                            fit(view, ready, widthPx);
                    }
                });
            }
        });
    }

    /** Shows the whole poster at its own aspect ratio, within a sensible height band. */
    private static void fit(ImageView view, Bitmap bmp, int widthPx) {
        int h = (int) (widthPx * (float) bmp.getHeight() / (float) Math.max(1, bmp.getWidth()));
        int min = (int) (widthPx * 0.5f);
        int max = (int) (widthPx * 1.8f);
        h = Math.max(min, Math.min(max, h));
        android.view.ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null && lp.height != h) {
            lp.height = h;
            view.setLayoutParams(lp);
        }
        view.setImageBitmap(bmp);
    }

    /**
     * A card's art. A portrait poster fills its 2:3 frame; a landscape YouTube thumbnail keeps its
     * 16:9 frame. Art of another shape is shown whole over a blurred copy instead of being cropped.
     */
    static void loadCard(final Context ctx, final String uri, final ImageView fg, final ImageView bg) {
        if (uri == null || uri.isEmpty()) return;
        Bitmap hit = CACHE.get(uri);
        if (hit != null) {
            applyCard(hit, ROUNDED.get(uri), BLUR.get(uri), fg, bg);
            if (hit.getWidth() > hit.getHeight() * 1.2f && BLUR.get(uri) == null) {
                blurLater(uri, hit, bg, null);
            }
            return;
        }
        final int token = TOKEN.incrementAndGet();
        fg.setTag(token);
        Io.img(new Runnable() {
            @Override public void run() {
                Bitmap bmp = obtain(ctx, uri);
                if (bmp == null) return;
                final Bitmap ready = bmp;
                CACHE.put(uri, ready);
                final Bitmap rounded = round(ready);
                ROUNDED.put(uri, rounded);
                final Bitmap blurred;
                if (ready.getWidth() > ready.getHeight() * 1.2f) {
                    blurred = tiny(ready);       // 64 px wide: scaling it back up is the blur
                    BLUR.put(uri, blurred);
                } else {
                    blurred = null;
                }
                Io.ui(new Runnable() {
                    @Override public void run() {
                        if (fg.getTag() instanceof Integer && ((Integer) fg.getTag()) == token)
                            applyCard(ready, rounded, blurred, fg, bg);
                    }
                });
            }
        });
    }

    private static void blurLater(final String uri, final Bitmap bmp, final ImageView bg,
                                  final Integer token) {
        Io.img(new Runnable() {
            @Override public void run() {
                Bitmap blurred = BLUR.get(uri);
                if (blurred == null) {
                    blurred = tiny(bmp);
                    BLUR.put(uri, blurred);
                }
                final Bitmap ready = blurred;
                Io.ui(new Runnable() {
                    @Override public void run() {
                        if (bg != null && (token == null || token.equals(bg.getTag()))) {
                            bg.setVisibility(View.VISIBLE);
                            bg.setImageBitmap(ready);
                        }
                    }
                });
            }
        });
    }

    /** A 64 px copy stretched back over the tile reads as a soft blur and costs almost nothing. */
    private static Bitmap tiny(Bitmap src) {
        int w = 64;
        int h = Math.max(1, Math.round(w * (float) src.getHeight() / Math.max(1, src.getWidth())));
        return Bitmap.createScaledBitmap(src, w, h, true);
    }

    /** Rounded corners drawn into the bitmap: cheap at draw time, done once on a worker. */
    private static Bitmap round(Bitmap src) {
        try {
            int w = src.getWidth(), h = src.getHeight();
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(out);
            android.graphics.Path path = new android.graphics.Path();
            float r = Math.max(8f, w / 22f);
            path.addRoundRect(new android.graphics.RectF(0, 0, w, h), r, r,
                    android.graphics.Path.Direction.CW);
            canvas.clipPath(path);
            canvas.drawBitmap(src, 0, 0, null);
            return out;
        } catch (Throwable t) {
            return src;
        }
    }

    private static void applyCard(Bitmap bmp, Bitmap rounded, Bitmap blurred, ImageView fg, ImageView bg) {
        boolean landscape = bmp.getWidth() > bmp.getHeight() * 1.2f;
        // A portrait poster of another shape (some are 2:2.8 or 3:4) is shown whole, not cropped.
        float aspect = bmp.getWidth() / (float) Math.max(1, bmp.getHeight());
        boolean oddShape = Math.abs(aspect - 2f / 3f) > 0.06f;
        boolean fit = landscape || oddShape;
        fg.setScaleType(fit ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        fg.setImageBitmap(fit ? bmp : (rounded == null ? bmp : rounded));
        if (bg == null) return;
        if (fit && blurred != null) {
            bg.setVisibility(View.VISIBLE);
            bg.setImageBitmap(blurred);
        } else {
            bg.setVisibility(View.GONE);
            bg.setImageDrawable(null);
        }
    }

    /** Just sets the bitmap, without touching the view's size: for a fixed-size view. */
    static void loadFill(final Context ctx, final String uri, final ImageView view) {
        // The caller decides how the picture fits; forcing a scale type here cropped the title page.
        if (uri == null || uri.isEmpty()) return;
        Bitmap hit = CACHE.get(uri);
        if (hit != null) { view.setImageBitmap(hit); return; }
        final int token = TOKEN.incrementAndGet();
        view.setTag(token);
        Io.img(new Runnable() {
            @Override public void run() {
                Bitmap bmp = obtain(ctx, uri);
                if (bmp == null) return;
                final Bitmap ready = bmp;
                CACHE.put(uri, ready);
                Io.ui(new Runnable() {
                    @Override public void run() {
                        if (view.getTag() instanceof Integer && ((Integer) view.getTag()) == token)
                            view.setImageBitmap(ready);
                    }
                });
            }
        });
    }

    /** Full-screen backdrop: capped at Full HD and blurred off the UI thread. */
    static void loadBackdrop(final Context ctx, final String uri, final ImageView view) {
        if (uri == null || uri.isEmpty()) return;
        Bitmap cached = BACKDROPS.get(uri);
        if (cached != null) {
            view.setTag(TOKEN.incrementAndGet());
            view.setImageBitmap(cached);
            return;
        }
        final int token = TOKEN.incrementAndGet();
        view.setTag(token);
        Io.img(new Runnable() {
            @Override public void run() {
                Bitmap bmp = DiskCache.readBitmap(ctx, uri);
                if (bmp == null) {
                    bmp = fetch(ctx, uri);
                    if (bmp != null) DiskCache.writeBitmap(ctx, uri, bmp);
                }
                if (bmp == null) return;
                final Bitmap ready = scaleBackdrop(bmp);
                BACKDROPS.put(uri, ready);
                Io.ui(new Runnable() {
                    @Override public void run() {
                        if (view.getTag() instanceof Integer && ((Integer) view.getTag()) == token) {
                            view.setImageBitmap(ready);
                        }
                    }
                });
            }
        });
    }

    /** Cap backdrop width to 1280 px to keep RAM usage and GPU upload fast on Android TV. */
    private static Bitmap scaleBackdrop(Bitmap src) {
        int target = 1280;
        if (src.getWidth() <= target) return src;
        float scale = (float) target / src.getWidth();
        int h = Math.max(1, (int) (src.getHeight() * scale));
        return Bitmap.createScaledBitmap(src, target, h, true);
    }

    private static Bitmap fetch(Context ctx, String uri) {
        try {
            if (uri.startsWith("content:") || uri.startsWith("file:")) {
                try (InputStream in = ctx.getContentResolver().openInputStream(Uri.parse(uri))) {
                    return in == null ? null : BitmapFactory.decodeStream(in);
                }
            }
            // image.tmdb.org is blocked in some networks; the mirrors carry the same paths.
            for (String base : Proxy.imageBases(new Prefs(ctx))) {
                String target = Proxy.rebase(uri, "https://image.tmdb.org", base);
                Bitmap bmp = fetchDirect(ctx, target);
                if (bmp != null) {
                    Proxy.markImage(base);
                    return bmp;
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap fetchDirect(Context ctx, String uri) {
            for (int attempt = 0; attempt < 2; attempt++) {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(uri).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(25000);
                    c.setInstanceFollowRedirects(true);
                    try (InputStream in = c.getInputStream()) {
                        Bitmap bmp = BitmapFactory.decodeStream(in);
                        if (bmp != null) return bmp;
                    }
                } catch (Exception e) {
                    if (attempt == 1) return null;
                } finally {
                    if (c != null) c.disconnect();
                }
            }
            return null;
    }
}
