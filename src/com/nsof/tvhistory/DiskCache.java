package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;

/**
 * What survives a restart: posters and backdrops as files, TMDB answers as JSON with an age.
 * Without it every launch re-downloaded a hundred images and every description.
 */
final class DiskCache {

    private static long maxBytes(android.content.Context ctx) {
        return Math.max(64, new Prefs(ctx).imageCacheMb()) * 1024L * 1024L;
    }

    private DiskCache() {}

    private static File dir(Context ctx, String name) {
        // Kept in the app's files, not its cache: everything is cached here on purpose, and a cache
        // wipe by the system would send every poster to the network again on the next launch.
        File d = new File(new File(ctx.getFilesDir(), "cache"), name);
        if (!d.exists() && !d.mkdirs()) return null;
        return d;
    }

    private static String name(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] hash = md.digest(key.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(key.hashCode());
        }
    }

    static Bitmap readBitmap(Context ctx, String url) {
        File d = dir(ctx, "img");
        if (d == null) return null;
        File f = new File(d, name(url));
        if (!f.exists() || f.length() == 0) return null;
        Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (bmp == null) f.delete();          // truncated by a kill: drop it
        else f.setLastModified(System.currentTimeMillis());
        return bmp;
    }

    static void writeBitmap(Context ctx, String url, Bitmap bmp) {
        File d = dir(ctx, "img");
        if (d == null) return;
        File f = new File(d, name(url));
        // Written to a temporary file and renamed: a picture read from the cache while another
        // thread was still writing it decoded as half a poster with grey below it.
        File tmp = new File(d, name(url) + ".tmp");
        OutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.flush();
            closeQuietly(out);
            out = null;
            if (!tmp.renameTo(f)) {
                tmp.delete();
                return;
            }
        } catch (Exception ignored) {
            tmp.delete();
        } finally {
            closeQuietly(out);
        }
        trim(d, maxBytes(ctx));
    }

    /** The cached TMDB answer, or null when it is missing or older than maxAgeMs. */
    static String readMeta(Context ctx, String key, long maxAgeMs) {
        File d = dir(ctx, "meta");
        if (d == null) return null;
        File f = new File(d, name(key) + ".json");
        if (!f.exists()) return null;
        if (System.currentTimeMillis() - f.lastModified() > maxAgeMs) return null;
        try {
            byte[] buf = new byte[(int) f.length()];
            RandomAccessFile raf = new RandomAccessFile(f, "r");
            try {
                raf.readFully(buf);
            } finally {
                raf.close();
            }
            String text = new String(buf, "UTF-8");
            // The lifetime counts from the last time this title was actually asked for.
            f.setLastModified(System.currentTimeMillis());
            return text;
        } catch (Exception e) {
            return null;
        }
    }

    static void writeMeta(Context ctx, String key, String json) {
        File d = dir(ctx, "meta");
        if (d == null) return;
        OutputStream out = null;
        try {
            out = new FileOutputStream(new File(d, name(key) + ".json"));
            out.write(json.getBytes("UTF-8"));
        } catch (Exception ignored) {
        } finally {
            closeQuietly(out);
        }
    }

    /** Oldest first, so a runaway cache cannot fill the box. */
    private static void trim(File dir, long max) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) total += f.length();
        if (total <= max) return;
        Arrays.sort(files, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
        for (File f : files) {
            if (total <= max) break;
            total -= f.length();
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    private static void closeQuietly(OutputStream out) {
        if (out == null) return;
        try {
            out.close();
        } catch (Exception ignored) {
        }
    }
}
