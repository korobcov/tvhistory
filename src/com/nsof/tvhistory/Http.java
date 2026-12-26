package com.nsof.tvhistory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

/** Minimal HttpURLConnection helpers: shared timeouts, UTF-8 reading and guaranteed disconnect. */
final class Http {

    static final int DEFAULT_CONNECT_MS = 8000;
    static final int DEFAULT_READ_MS = 10000;

    static String get(String url) {
        return get(url, DEFAULT_CONNECT_MS, DEFAULT_READ_MS, null);
    }

    static String get(String url, int connectMs, int readMs, Map<String, String> headers) {
        HttpURLConnection c = null;
        try {
            c = open(url, "GET", connectMs, readMs, headers);
            if (c.getResponseCode() != 200) return null;
            return readAll(c.getInputStream());
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static String postJson(String url, String body, int connectMs, int readMs, Map<String, String> headers) {
        HttpURLConnection c = null;
        try {
            c = open(url, "POST", connectMs, readMs, headers);
            c.setRequestProperty("Content-Type", "application/json");
            c.setDoOutput(true);
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
            int code = c.getResponseCode();
            if (code != 200 && code != 201) return null;
            return readAll(c.getInputStream());
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static String request(String url, String method, int connectMs, int readMs, Map<String, String> headers) {
        HttpURLConnection c = null;
        try {
            c = open(url, method, connectMs, readMs, headers);
            if ("POST".equals(method)) {
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(0);
                c.getOutputStream().close();
            }
            int code = c.getResponseCode();
            if (code != 200 && code != 201) return null;
            return readAll(c.getInputStream());
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static int status(String url, int connectMs, int readMs) {
        HttpURLConnection c = null;
        try {
            c = open(url, "GET", connectMs, readMs, null);
            return c.getResponseCode();
        } catch (Exception e) {
            return -1;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static HttpURLConnection open(String url, String method, int connectMs, int readMs,
                                          Map<String, String> headers) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        c.setInstanceFollowRedirects(true);
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    c.setRequestProperty(e.getKey(), e.getValue());
                }
            }
        }
        return c;
    }

    static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        try {
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
        } finally {
            r.close();
        }
        return sb.toString();
    }

    private Http() {}
}
