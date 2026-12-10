package com.nsof.tvhistory;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;

/** The picture behind the launcher, copied into the app's files so it survives anything. */
final class Wallpaper {

    private Wallpaper() {}

    static File file(Context ctx) {
        File f = new File(new File(ctx.getFilesDir(), "wallpaper"), "bg.img");
        return f.isFile() ? f : null;
    }

    static boolean has(Context ctx) {
        return file(ctx) != null;
    }

    /** Copies the picked picture in; the previous one is replaced. */
    static boolean save(Context ctx, InputStream in) {
        File dir = new File(ctx.getFilesDir(), "wallpaper");
        if (!dir.isDirectory() && !dir.mkdirs()) return false;
        File target = new File(dir, "bg.img");
        File tmp = new File(dir, "bg.tmp");
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            out.close();
            out = null;
            if (!tmp.renameTo(target)) {
                tmp.delete();
                return false;
            }
            return true;
        } catch (Exception e) {
            tmp.delete();
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
            try { in.close(); } catch (Exception ignored) {}
        }
    }

    static void clear(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "wallpaper");
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
    }

    static InputStream open(File f) throws Exception {
        return new FileInputStream(f);
    }
}
