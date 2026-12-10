package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Descriptions of YouTube videos. The TV provider leaves both description columns empty, and TMDB
 * knows nothing useful about a video, so the text is taken from the video page itself and cached on
 * disk: one request per title, then offline.
 */
final class Youtube {

    interface Callback {
        void onResult(String text);
    }

    private static final Pattern ID = Pattern.compile("[?&]v=([A-Za-z0-9_-]{11})");

    private Youtube() {}

    /** True for rows published by the YouTube app; other services keep their own descriptions. */
    static boolean isYoutube(String pkg) {
        return pkg != null && pkg.toLowerCase(java.util.Locale.ROOT).contains("youtube");
    }

    static String videoId(String intentUri) {
        if (intentUri == null) return null;
        Matcher m = ID.matcher(intentUri);
        return m.find() ? m.group(1) : null;
    }

    static void overview(final Activity host, final String intentUri, final Callback cb) {
        final String id = videoId(intentUri);
        if (id == null) {
            cb.onResult(null);
            return;
        }
        final File cache = new File(new File(new File(host.getFilesDir(), "cache"), "yt"), id + ".txt");
        String cached = read(cache);
        if (cached != null) {
            cb.onResult(tidy(cached));
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final String text = tidy(fetch(id));
                write(cache, text == null ? "" : text);
                host.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!host.isFinishing()) cb.onResult(text);
                    }
                });
            }
        }).start();
    }

    private static String fetch(String id) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL("https://www.youtube.com/watch?v=" + id).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 9) AppleWebKit/537.36 (KHTML, like Gecko) "
                            + "Chrome/120.0 Mobile Safari/537.36");
            c.setRequestProperty("Accept-Language", "ru,en;q=0.8");
            if (c.getResponseCode() != 200) return null;
            return parse(readAll(c.getInputStream()));
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Pulls "shortDescription" out of the player response embedded in the page. */
    private static String parse(String body) {
        if (body == null) return null;
        String marker = "\"shortDescription\":\"";
        int at = body.indexOf(marker);
        if (at < 0) return null;
        StringBuilder sb = new StringBuilder();
        for (int p = at + marker.length(); p < body.length(); p++) {
            char ch = body.charAt(p);
            if (ch == '"') break;
            if (ch != '\\') {
                sb.append(ch);
                continue;
            }
            p++;
            if (p >= body.length()) break;
            char esc = body.charAt(p);
            switch (esc) {
                case 'n': sb.append('\n'); break;
                case 't': sb.append(' '); break;
                case 'r': break;
                case 'u':
                    if (p + 4 < body.length()) {
                        try {
                            sb.append((char) Integer.parseInt(body.substring(p + 1, p + 5), 16));
                        } catch (NumberFormatException ignored) {
                        }
                        p += 4;
                    }
                    break;
                default: sb.append(esc);
            }
        }
        String text = sb.toString().trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * Video descriptions are written for a web page: bare links, hashtags, social handles and lines
     * asking to subscribe. On a TV none of that can be tapped, so it is dropped, the empty lines are
     * collapsed and the rest is cut at a sentence — what is left is the actual text.
     */
    static String tidy(String raw) {
        if (raw == null) return null;
        String[] lines = raw.replace("\r", "").split("\n");
        StringBuilder out = new StringBuilder();
        boolean blank = false;
        for (String line : lines) {
            String source = line.trim();
            String low = source.toLowerCase(java.util.Locale.ROOT);
            if (isNoise(low)) continue;
            String text = source
                    .replaceAll("https?://\\S+", " ")
                    .replaceAll("www\\.\\S+", " ")
                    .replaceAll("#[\\p{L}\\p{N}_]+", " ");
            text = stripEmoji(text).replaceAll("\\s{2,}", " ").trim();
            if (text.isEmpty()) {
                if (!blank && out.length() > 0) {
                    out.append("\n");
                    blank = true;
                }
                continue;
            }
            out.append(trimDangling(text)).append("\n");
            blank = false;
        }
        String result = out.toString().trim();
        if (result.length() > 800) {
            int cut = result.lastIndexOf(' ', 800);
            result = result.substring(0, cut > 0 ? cut : 800).trim() + "…";
        }
        return result.isEmpty() ? null : result;
    }

    /** After a dropped hashtag a line may end with a preposition; it reads as a cut-off sentence. */
    private static String trimDangling(String text) {
        String[] tail = {" на", " в", " с", " по", " и", " для", " от", " до", " к", " у", " о", " из"};
        String result = text;
        boolean changed = true;
        while (changed) {
            changed = false;
            String low = result.toLowerCase(java.util.Locale.ROOT);
            for (String part : tail) {
                if (low.endsWith(part)) {
                    result = result.substring(0, result.length() - part.length()).trim();
                    changed = true;
                    break;
                }
            }
        }
        return result;
    }

    /** A line that only advertises the channel's other places or asks to subscribe. */
    private static boolean isNoise(String low) {
        return low.contains("t.me/") || low.contains("vk.com") || low.contains("rutube")
                || low.contains("youtube.com/") || low.contains("youtu.be/")
                || low.contains("instagram") || low.contains("telegram")
                || low.contains("подпис") || low.contains("телеграм")
                || low.contains("соц. сет") || low.contains("соцсет")
                || low.contains("одноклассник") || low.contains("реклам")
                || low.contains("промокод") || low.contains("erid");
    }

    private static String stripEmoji(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == 0x200D || ch == 0xFE0F || (ch >= 0xFE00 && ch <= 0xFE0F)) continue;
            if ((ch >= 0x2600 && ch <= 0x27BF) || (ch >= 0x2B00 && ch <= 0x2BFF)) continue;
            if (Character.isHighSurrogate(ch) && i + 1 < text.length()
                    && Character.isLowSurrogate(text.charAt(i + 1))) {
                int code = Character.toCodePoint(ch, text.charAt(i + 1));
                if (code >= 0x1F000 && code <= 0x1FAFF) { i++; continue; }
            }
            sb.append(ch);
        }
        return sb.toString();
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toString("UTF-8");
    }

    private static String read(File file) {
        if (!file.isFile()) return null;
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            return readAll(in);
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    private static void write(File file, String text) {
        File dir = file.getParentFile();
        if (dir != null && !dir.isDirectory()) dir.mkdirs();
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file);
            out.write(text.getBytes("UTF-8"));
        } catch (Exception ignored) {
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
        }
    }
}
