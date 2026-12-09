package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Downloads posters in the background; no libraries, http(s) and content:// both. */
final class ImageLoader {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(48 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
            };
    private static final AtomicInteger TOKEN = new AtomicInteger();

    private ImageLoader() {}

    /** Called after the user clears the cache on the settings screen. */
    static void clearMemory() {
        CACHE.evictAll();
    }

    static void load(final Context ctx, final String uri, final ImageView view, final int widthPx) {
        if (uri == null || uri.isEmpty()) return;
        Bitmap hit = CACHE.get(uri);
        if (hit != null) { fit(view, hit, widthPx); return; }
        final int token = TOKEN.incrementAndGet();
        view.setTag(token);
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap bmp = DiskCache.readBitmap(ctx, uri);
                if (bmp == null) {
                    bmp = fetch(ctx, uri);
                    if (bmp != null) DiskCache.writeBitmap(ctx, uri, bmp);
                }
                if (bmp == null) return;
                final Bitmap ready = bmp;
                CACHE.put(uri, ready);
                MAIN.post(new Runnable() {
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

    /** Just sets the bitmap, without touching the view's size: for a fixed-size view. */
    static void loadFill(final Context ctx, final String uri, final ImageView view) {
        if (uri == null || uri.isEmpty()) return;
        Bitmap hit = CACHE.get(uri);
        if (hit != null) { view.setImageBitmap(hit); return; }
        final int token = TOKEN.incrementAndGet();
        view.setTag(token);
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap bmp = DiskCache.readBitmap(ctx, uri);
                if (bmp == null) {
                    bmp = fetch(ctx, uri);
                    if (bmp != null) DiskCache.writeBitmap(ctx, uri, bmp);
                }
                if (bmp == null) return;
                final Bitmap ready = bmp;
                CACHE.put(uri, ready);
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (view.getTag() instanceof Integer && ((Integer) view.getTag()) == token)
                            view.setImageBitmap(ready);
                    }
                });
            }
        });
    }

    /** Full-screen backdrop: scaled down and blurred, drawn behind the content. */
    static void loadBackdrop(final Context ctx, final String uri, final ImageView view) {
        if (uri == null || uri.isEmpty()) return;
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap bmp = DiskCache.readBitmap(ctx, uri);
                if (bmp == null) {
                    bmp = fetch(ctx, uri);
                    if (bmp != null) DiskCache.writeBitmap(ctx, uri, bmp);
                }
                if (bmp == null) return;
                final Bitmap ready = blur(bmp);
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        view.setImageBitmap(ready);
                    }
                });
            }
        });
    }

    /**
     * RenderScript blur. The source is scaled down only to about 720 px wide: a smaller canvas made the
     * upscaled background look like big blocks, which is what "pixelated" was.
     */
    private static Bitmap blur(Bitmap src) {
        int target = 720;
        float scale = Math.min(1f, (float) target / Math.max(1, src.getWidth()));
        int w = Math.max(1, (int) (src.getWidth() * scale));
        int h = Math.max(1, (int) (src.getHeight() * scale));
        Bitmap small = Bitmap.createScaledBitmap(src, w, h, true);
        android.renderscript.RenderScript rs = null;
        try {
            rs = android.renderscript.RenderScript.create(null);
            android.renderscript.Allocation in = android.renderscript.Allocation.createFromBitmap(
                    rs, small, android.renderscript.Allocation.MipmapControl.MIPMAP_NONE,
                    android.renderscript.Allocation.USAGE_SCRIPT);
            android.renderscript.Allocation out = android.renderscript.Allocation.createTyped(
                    rs, in.getType());
            android.renderscript.ScriptIntrinsicBlur script =
                    android.renderscript.ScriptIntrinsicBlur.create(rs,
                            android.renderscript.Element.U8_4(rs));
            script.setRadius(18f);
            script.setInput(in);
            script.forEach(out);
            out.copyTo(small);
            return small;
        } catch (Throwable t) {
            return small;
        } finally {
            if (rs != null) rs.destroy();
        }
    }

    private static Bitmap fetch(Context ctx, String uri) {
        try {
            if (uri.startsWith("content:") || uri.startsWith("file:")) {
                try (InputStream in = ctx.getContentResolver().openInputStream(Uri.parse(uri))) {
                    return in == null ? null : BitmapFactory.decodeStream(in);
                }
            }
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
        } catch (Exception e) {
            return null;
        }
    }
}
