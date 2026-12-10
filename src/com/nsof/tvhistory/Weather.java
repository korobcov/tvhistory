package com.nsof.tvhistory;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Weather for the header: Open-Meteo needs no key, and the place comes from ipapi.co once, then is
 * remembered. The answer is cached for half an hour — the header must be there the moment the TV
 * turns on, before any network call could finish.
 */
final class Weather {

    interface Callback {
        /** A string like "+18° · Москва", or null when nothing is known yet. */
        void onResult(String line);
    }

    private static final long TTL_MS = 30 * 60 * 1000L;
    /** Moscow: the fallback when the network is down and no place was ever remembered. */
    private static final double DEFAULT_LAT = 55.7558;
    private static final double DEFAULT_LON = 37.6173;
    private static final String DEFAULT_CITY = "Москва";

    private Weather() {}

    static String cached(Context ctx) {
        File f = file(ctx);
        if (!f.isFile()) return null;
        if (System.currentTimeMillis() - f.lastModified() > TTL_MS) return null;
        String text = read(f);
        return text == null || text.isEmpty() ? null : text;
    }

    static void load(final Context ctx, final Callback cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                final String line = fetch(ctx);
                if (line != null) write(file(ctx), line);
                ui.post(new Runnable() {
                    @Override public void run() { cb.onResult(line); }
                });
            }
        }).start();
    }

    /** Looks the name up and stores its coordinates; answers false when nothing was found. */
    static boolean setCity(Context ctx, String name) {
        if (name == null || name.trim().isEmpty()) {
            new Prefs(ctx).geoPlace("", "", "");
            return true;
        }
        HttpURLConnection c = null;
        try {
            String url = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=ru&format=json&name="
                    + java.net.URLEncoder.encode(name.trim(), "UTF-8");
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            if (c.getResponseCode() != 200) return false;
            JSONObject o = new JSONObject(body(c));
            org.json.JSONArray list = o.optJSONArray("results");
            if (list == null || list.length() == 0) return false;
            JSONObject first = list.getJSONObject(0);
            new Prefs(ctx).geoPlace(first.optString("name", name),
                    String.valueOf(first.optDouble("latitude", DEFAULT_LAT)),
                    String.valueOf(first.optDouble("longitude", DEFAULT_LON)));
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String fetch(Context ctx) {
        double lat = DEFAULT_LAT;
        double lon = DEFAULT_LON;
        String city = DEFAULT_CITY;

        String latS = new Prefs(ctx).geoLat();
        String lonS = new Prefs(ctx).geoLon();
        String cityS = new Prefs(ctx).geoCity();
        if (!latS.isEmpty() && !lonS.isEmpty()) {
            try {
                lat = Double.parseDouble(latS);
                lon = Double.parseDouble(lonS);
                if (!cityS.isEmpty()) city = cityS;
            } catch (NumberFormatException ignored) {
            }
        } else {
            String[] place = locate();
            if (place != null) {
                lat = Double.parseDouble(place[0]);
                lon = Double.parseDouble(place[1]);
                city = place[2];
                new Prefs(ctx).geoPlace(place[2], place[0], place[1]);
            }
        }

        Integer temp = temperature(lat, lon);
        if (temp == null) return null;
        return (temp > 0 ? "+" : "") + temp + "° · " + city;
    }

    /** "lat, lon, city" from ipapi.co, or null when the lookup fails. */
    private static String[] locate() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL("https://ipapi.co/json/").openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            c.setRequestProperty("User-Agent", "tvhistory");
            if (c.getResponseCode() != 200) return null;
            JSONObject o = new JSONObject(body(c));
            String lat = o.optString("latitude", "");
            String lon = o.optString("longitude", "");
            String city = o.optString("city", "");
            if (lat.isEmpty() || lon.isEmpty()) return null;
            if (city.isEmpty()) city = DEFAULT_CITY;
            return new String[]{lat, lon, city};
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static Integer temperature(double lat, double lon) {
        HttpURLConnection c = null;
        try {
            String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                    + "&current=temperature_2m&timezone=auto";
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            if (c.getResponseCode() != 200) return null;
            JSONObject current = new JSONObject(body(c)).optJSONObject("current");
            if (current == null) return null;
            double t = current.optDouble("temperature_2m", Double.NaN);
            return Double.isNaN(t) ? null : (int) Math.round(t);
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String body(HttpURLConnection c) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        return sb.toString();
    }

    private static File file(Context ctx) {
        return new File(new File(ctx.getFilesDir(), "cache"), "weather.txt");
    }

    private static String read(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = in.read(buf);
            return new String(buf, 0, Math.max(0, n), "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    private static void write(File f, String text) {
        File dir = f.getParentFile();
        if (dir != null && !dir.isDirectory()) dir.mkdirs();
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f);
            out.write(text.getBytes("UTF-8"));
        } catch (Exception ignored) {
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
        }
    }
}
