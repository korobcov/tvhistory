package com.nsof.tvhistory;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Header weather with IP geolocation, precipitation and selectable weather providers.
 * Cached on disk for 30 minutes so the header renders immediately at boot.
 */
final class Weather {

    interface Callback {
        /** Formatted header summary like "☁ +1° · Москва" or "🌧 +4°, дождь 1.2 мм · Москва". */
        void onResult(String line);
    }

    private static final class Data {
        final int temp;
        final String icon;
        final String condition;
        final double precipMm;
        final int feelsLike;
        final double windMs;
        final String windDir;
        final int humidity;
        final int pressureMm;
        final boolean dryCondition;

        Data(int temp, String icon, String condition, double precipMm, boolean dryCondition) {
            this(temp, icon, condition, precipMm, dryCondition, Integer.MIN_VALUE, Double.NaN, "", -1, -1);
        }

        Data(int temp, String icon, String condition, double precipMm, boolean dryCondition,
             int feelsLike, double windMs, String windDir, int humidity, int pressureMm) {
            this.temp = temp;
            this.icon = icon;
            this.condition = condition;
            this.precipMm = precipMm;
            this.dryCondition = dryCondition;
            this.feelsLike = feelsLike;
            this.windMs = windMs;
            this.windDir = windDir == null ? "" : windDir;
            this.humidity = humidity;
            this.pressureMm = pressureMm;
        }

        Data withExtras(int feelsLike, double windMs, String windDir, int humidity, int pressureMm) {
            return new Data(temp, icon, condition, precipMm, dryCondition,
                    feelsLike, windMs, windDir, humidity, pressureMm);
        }
    }

    private static final long TTL_MS = 30 * 60 * 1000L;
    private static final long YANDEX_TTL_MS = 6 * 60 * 60 * 1000L;
    private static final long GEO_TTL_MS = 6 * 60 * 60 * 1000L;
    private static final double DEFAULT_LAT = 55.7558;
    private static final double DEFAULT_LON = 37.6173;
    private static final String DEFAULT_CITY = "Москва";
    private static final String UA = "Lura/0.8 (https://github.com/korobcov/lura)";

    private static final Set<String> MET_NO_REGIONS = new HashSet<>(Arrays.asList(
            "RU", "BY", "KZ", "UA", "FI", "NO", "SE", "DE", "PL", "FR", "GB",
            "IT", "ES", "NL", "CZ", "AT", "CH", "LV", "LT", "EE", "GE", "AM"
    ));

    private Weather() {}

    static void invalidate(Context ctx) {
        File f = file(ctx);
        if (f.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    static String cached(Context ctx) {
        File f = file(ctx);
        if (!f.isFile()) return null;
        long ttl = usesYandex(ctx) ? YANDEX_TTL_MS : TTL_MS;
        if (System.currentTimeMillis() - f.lastModified() > ttl) return null;
        String text = read(f);
        if (text == null || text.isEmpty() || !text.trim().startsWith("{")) return null;
        return fromJson(text, new Prefs(ctx));
    }

    private static boolean usesYandex(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        if (prefs.yandexWeatherKey().isEmpty()) return false;
        String selected = prefs.weatherProvider();
        if (Prefs.WEATHER_YANDEX.equals(selected)) return true;
        if (!Prefs.WEATHER_AUTO.equals(selected)) return false;
        String cc = prefs.geoCountry().toUpperCase(Locale.US);
        return cc.isEmpty() || "RU".equals(cc) || "BY".equals(cc) || "KZ".equals(cc);
    }

    static void load(final Context ctx, final Callback cb) {
        Io.net(new Runnable() {
            @Override public void run() {
                final String line = fetch(ctx);
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(line); }
                });
            }
        });
    }

    /** Looks the city name up and saves its coordinates; empty resets to IP auto-detection. */
    static boolean setCity(Context ctx, String name) {
        Prefs prefs = new Prefs(ctx);
        if (name == null || name.trim().isEmpty()) {
            prefs.geoPlace("", "", "", "", false);
            invalidate(ctx);
            return true;
        }
        try {
            String url = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=" + T.code()
                    + "&format=json&name=" + java.net.URLEncoder.encode(name.trim(), "UTF-8");
            JSONObject o = getJson(url, null, null);
            if (o == null) return false;
            JSONArray list = o.optJSONArray("results");
            if (list == null || list.length() == 0) return false;
            JSONObject first = list.getJSONObject(0);
            prefs.geoPlace(
                    first.optString("name", name.trim()),
                    String.valueOf(first.optDouble("latitude", DEFAULT_LAT)),
                    String.valueOf(first.optDouble("longitude", DEFAULT_LON)),
                    first.optString("country_code", ""),
                    true);
            invalidate(ctx);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String fetch(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        double lat = DEFAULT_LAT;
        double lon = DEFAULT_LON;
        String city = T.of(DEFAULT_CITY);
        String country = prefs.geoCountry();

        boolean needAutoGeo = !prefs.geoManual()
                && (prefs.geoLat().isEmpty()
                || prefs.geoLon().isEmpty()
                || prefs.geoCountry().isEmpty()
                || prefs.geoUpdatedAt() == 0L
                || System.currentTimeMillis() - prefs.geoUpdatedAt() > GEO_TTL_MS);

        if (needAutoGeo) {
            String[] place = locate();
            if (place != null) {
                lat = Double.parseDouble(place[0]);
                lon = Double.parseDouble(place[1]);
                city = place[2];
                country = place[3];
                prefs.geoPlace(city, place[0], place[1], country, false);
            } else if (!prefs.geoLat().isEmpty() && !prefs.geoLon().isEmpty()) {
                lat = parseDouble(prefs.geoLat(), DEFAULT_LAT);
                lon = parseDouble(prefs.geoLon(), DEFAULT_LON);
                if (!prefs.geoCity().isEmpty()) city = prefs.geoCity();
            }
        } else if (!prefs.geoLat().isEmpty() && !prefs.geoLon().isEmpty()) {
            lat = parseDouble(prefs.geoLat(), DEFAULT_LAT);
            lon = parseDouble(prefs.geoLon(), DEFAULT_LON);
            if (!prefs.geoCity().isEmpty()) city = prefs.geoCity();
        }

        Data data = fetchFromProviders(prefs, lat, lon, country);
        if (data == null) return null;
        String json = toJson(data, city);
        if (json != null) write(file(ctx), json);
        return format(data, city, prefs);
    }

    private static Data fetchFromProviders(Prefs prefs, double lat, double lon, String country) {
        String selected = prefs.weatherProvider();
        String yandexKey = prefs.yandexWeatherKey();
        List<String> order = new ArrayList<>();

        if (Prefs.WEATHER_YANDEX.equals(selected)) {
            order.add(Prefs.WEATHER_YANDEX);
            order.add(Prefs.WEATHER_MET_NO);
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_WTTR);
        } else if (Prefs.WEATHER_MET_NO.equals(selected)) {
            order.add(Prefs.WEATHER_MET_NO);
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_WTTR);
        } else if (Prefs.WEATHER_OPEN_METEO.equals(selected)) {
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_MET_NO);
            order.add(Prefs.WEATHER_WTTR);
        } else if (Prefs.WEATHER_WTTR.equals(selected)) {
            order.add(Prefs.WEATHER_WTTR);
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_MET_NO);
        } else {
            String cc = country == null ? "" : country.toUpperCase(Locale.US);
            if (!yandexKey.isEmpty() && ("RU".equals(cc) || "BY".equals(cc) || "KZ".equals(cc))) {
                order.add(Prefs.WEATHER_YANDEX);
            }
            if (MET_NO_REGIONS.contains(cc) || cc.isEmpty()) {
                order.add(Prefs.WEATHER_MET_NO);
                order.add(Prefs.WEATHER_OPEN_METEO);
            } else {
                order.add(Prefs.WEATHER_OPEN_METEO);
                order.add(Prefs.WEATHER_MET_NO);
            }
            order.add(Prefs.WEATHER_WTTR);
        }

        for (String provider : order) {
            Data d = null;
            if (Prefs.WEATHER_YANDEX.equals(provider)) d = fetchYandex(lat, lon, yandexKey);
            else if (Prefs.WEATHER_MET_NO.equals(provider)) d = fetchMetNo(lat, lon);
            else if (Prefs.WEATHER_OPEN_METEO.equals(provider)) d = fetchOpenMeteo(lat, lon);
            else if (Prefs.WEATHER_WTTR.equals(provider)) d = fetchWttr(lat, lon);
            if (d != null) return d;
        }
        return null;
    }

    /** Returns {lat, lon, city, countryCode} from multi-provider IP lookup, or null on failure. */
    private static String[] locate() {
        String lang = T.isRussian() ? "ru" : "en";
        String[] res = locateIpApi(lang);
        if (res == null) res = locateIpWho(lang);
        if (res == null) res = locateGeoJs();
        if (res == null) res = locateIpApiCo();
        if (res == null) return null;

        if (T.isRussian() && res[2].matches("[\\p{ASCII}]+")) {
            String ruCity = localizeCity(res[2], "ru");
            if (ruCity != null && !ruCity.isEmpty()) res[2] = ruCity;
        }
        return res;
    }

    private static String[] locateIpApi(String lang) {
        JSONObject o = getJson("http://ip-api.com/json/?fields=status,countryCode,city,lat,lon&lang=" + lang, null, null);
        if (o == null || !"success".equals(o.optString("status"))) return null;
        return geoTuple(o.optDouble("lat", Double.NaN), o.optDouble("lon", Double.NaN),
                o.optString("city", ""), o.optString("countryCode", ""));
    }

    private static String[] locateIpWho(String lang) {
        JSONObject o = getJson("https://ipwho.is/?lang=" + lang, null, null);
        if (o == null || !o.optBoolean("success", false)) return null;
        return geoTuple(o.optDouble("latitude", Double.NaN), o.optDouble("longitude", Double.NaN),
                o.optString("city", ""), o.optString("country_code", ""));
    }

    private static String[] locateGeoJs() {
        JSONObject o = getJson("https://get.geojs.io/v1/ip/geo.json", null, null);
        if (o == null) return null;
        return geoTuple(parseDouble(o.optString("latitude", ""), Double.NaN),
                parseDouble(o.optString("longitude", ""), Double.NaN),
                o.optString("city", ""), o.optString("country_code", ""));
    }

    private static String[] locateIpApiCo() {
        JSONObject o = getJson("https://ipapi.co/json/", "User-Agent", UA);
        if (o == null) return null;
        return geoTuple(o.optDouble("latitude", Double.NaN), o.optDouble("longitude", Double.NaN),
                o.optString("city", ""), o.optString("country_code", ""));
    }

    private static String[] geoTuple(double lat, double lon, String city, String country) {
        if (Double.isNaN(lat) || Double.isNaN(lon)) return null;
        String cleanCity = city == null ? "" : city.trim();
        if (cleanCity.isEmpty()) cleanCity = T.of(DEFAULT_CITY);
        return new String[]{String.valueOf(lat), String.valueOf(lon), cleanCity,
                country == null ? "" : country.trim()};
    }

    private static String localizeCity(String asciiName, String lang) {
        try {
            String url = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=" + lang
                    + "&format=json&name=" + java.net.URLEncoder.encode(asciiName, "UTF-8");
            JSONObject o = getJson(url, null, null);
            JSONArray list = o == null ? null : o.optJSONArray("results");
            if (list == null || list.length() == 0) return null;
            return list.getJSONObject(0).optString("name", "");
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Data fetchYandex(double lat, double lon, String key) {
        if (key == null || key.trim().isEmpty()) return null;
        String url = String.format(Locale.US,
                "https://api.weather.yandex.ru/v2/forecast?lat=%.4f&lon=%.4f&limit=1&hours=false&extra=false",
                lat, lon);
        JSONObject root = getJson(url, "X-Yandex-Weather-Key", key.trim());
        JSONObject fact = root == null ? null : root.optJSONObject("fact");
        if (fact == null || !fact.has("temp")) return null;
        int temp = (int) Math.round(fact.optDouble("temp", Double.NaN));
        String cond = fact.optString("condition", "");
        boolean day = !"n".equals(fact.optString("daytime", "d"));
        double precip = fact.optDouble("prec_mm", 0.0);
        int feelsLike = fact.has("feels_like") && !fact.isNull("feels_like")
                ? (int) Math.round(fact.optDouble("feels_like", Double.NaN)) : Integer.MIN_VALUE;
        double windMs = fact.has("wind_speed") && !fact.isNull("wind_speed")
                ? Math.max(0.0, fact.optDouble("wind_speed", Double.NaN)) : Double.NaN;
        String windDir = yandexWindDir(fact.optString("wind_dir", ""));
        int humidity = fact.has("humidity") && !fact.isNull("humidity") ? fact.optInt("humidity", -1) : -1;
        int pressureMm = fact.has("pressure_mm") && !fact.isNull("pressure_mm") ? fact.optInt("pressure_mm", -1) : -1;
        return mapYandexCondition(temp, cond, day, precip)
                .withExtras(feelsLike, windMs, windDir, humidity, pressureMm);
    }

    private static Data fetchMetNo(double lat, double lon) {
        String url = String.format(Locale.US,
                "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=%.4f&lon=%.4f",
                lat, lon);
        JSONObject root = getJson(url, "User-Agent", UA);
        JSONObject props = root == null ? null : root.optJSONObject("properties");
        JSONArray series = props == null ? null : props.optJSONArray("timeseries");
        if (series == null || series.length() == 0) return null;
        JSONObject data = series.optJSONObject(0).optJSONObject("data");
        JSONObject instant = data == null ? null : data.optJSONObject("instant");
        JSONObject details = instant == null ? null : instant.optJSONObject("details");
        if (details == null || !details.has("air_temperature")) return null;

        int temp = (int) Math.round(details.optDouble("air_temperature", 0.0));
        double windMs = details.has("wind_speed") && !details.isNull("wind_speed")
                ? Math.max(0.0, details.optDouble("wind_speed", Double.NaN)) : Double.NaN;
        String windDir = details.has("wind_from_direction") && !details.isNull("wind_from_direction")
                ? degWindDir(details.optDouble("wind_from_direction", Double.NaN)) : "";
        int humidity = details.has("relative_humidity") && !details.isNull("relative_humidity")
                ? (int) Math.round(details.optDouble("relative_humidity", -1)) : -1;
        double hpa = details.has("air_pressure_at_sea_level") && !details.isNull("air_pressure_at_sea_level")
                ? details.optDouble("air_pressure_at_sea_level", -1) : -1;
        int pressureMm = hpa > 0 ? (int) Math.round(hpa * 0.750062) : -1;
        JSONObject period = data.optJSONObject("next_1_hours");
        if (period == null) period = data.optJSONObject("next_6_hours");

        String symbol = "";
        double precip = 0.0;
        if (period != null) {
            JSONObject summary = period.optJSONObject("summary");
            if (summary != null) symbol = summary.optString("symbol_code", "");
            JSONObject pDetails = period.optJSONObject("details");
            if (pDetails != null) precip = Math.max(0.0, pDetails.optDouble("precipitation_amount", 0.0));
        }
        return mapMetSymbol(temp, symbol, precip)
                .withExtras(Integer.MIN_VALUE, windMs, windDir, humidity, pressureMm);
    }

    private static Data fetchOpenMeteo(double lat, double lon) {
        String url = String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,surface_pressure,"
                        + "weather_code,precipitation,wind_speed_10m,wind_direction_10m,is_day"
                        + "&wind_speed_unit=ms&timezone=auto",
                lat, lon);
        JSONObject root = getJson(url, null, null);
        JSONObject current = root == null ? null : root.optJSONObject("current");
        if (current == null) return null;
        double t = current.optDouble("temperature_2m", Double.NaN);
        if (Double.isNaN(t)) return null;
        int temp = (int) Math.round(t);
        int code = current.optInt("weather_code", 0);
        boolean day = current.optInt("is_day", 1) != 0;
        double precip = Math.max(0.0, current.optDouble("precipitation", 0.0));
        int feelsLike = current.has("apparent_temperature") && !current.isNull("apparent_temperature")
                ? (int) Math.round(current.optDouble("apparent_temperature", Double.NaN)) : Integer.MIN_VALUE;
        double windMs = current.has("wind_speed_10m") && !current.isNull("wind_speed_10m")
                ? Math.max(0.0, current.optDouble("wind_speed_10m", Double.NaN)) : Double.NaN;
        String windDir = current.has("wind_direction_10m") && !current.isNull("wind_direction_10m")
                ? degWindDir(current.optDouble("wind_direction_10m", Double.NaN)) : "";
        int humidity = current.has("relative_humidity_2m") && !current.isNull("relative_humidity_2m")
                ? (int) Math.round(current.optDouble("relative_humidity_2m", -1)) : -1;
        double hpa = current.has("surface_pressure") && !current.isNull("surface_pressure")
                ? current.optDouble("surface_pressure", -1) : -1;
        int pressureMm = hpa > 0 ? (int) Math.round(hpa * 0.750062) : -1;
        return mapWmoCode(temp, code, day, precip)
                .withExtras(feelsLike, windMs, windDir, humidity, pressureMm);
    }

    private static Data fetchWttr(double lat, double lon) {
        String url = String.format(Locale.US, "https://wttr.in/%.4f,%.4f?format=j1", lat, lon);
        JSONObject root = getJson(url, "User-Agent", UA);
        JSONArray cc = root == null ? null : root.optJSONArray("current_condition");
        if (cc == null || cc.length() == 0) return null;
        JSONObject first = cc.optJSONObject(0);
        if (first == null) return null;
        double t = parseDouble(first.optString("temp_C", ""), Double.NaN);
        if (Double.isNaN(t)) return null;
        int temp = (int) Math.round(t);
        int code = (int) parseDouble(first.optString("weatherCode", "113"), 113);
        double precip = Math.max(0.0, parseDouble(first.optString("precipMM", "0"), 0.0));
        double fl = parseDouble(first.optString("FeelsLikeC", ""), Double.NaN);
        int feelsLike = Double.isNaN(fl) ? Integer.MIN_VALUE : (int) Math.round(fl);
        double kmh = parseDouble(first.optString("windspeedKmph", ""), Double.NaN);
        double windMs = Double.isNaN(kmh) ? Double.NaN : Math.max(0.0, kmh / 3.6);
        String windDir = degWindDir(parseDouble(first.optString("winddirDegree", ""), Double.NaN));
        double hum = parseDouble(first.optString("humidity", ""), Double.NaN);
        int humidity = Double.isNaN(hum) ? -1 : (int) Math.round(hum);
        double hpa = parseDouble(first.optString("pressure", ""), Double.NaN);
        int pressureMm = (!Double.isNaN(hpa) && hpa > 0) ? (int) Math.round(hpa * 0.750062) : -1;
        return mapWwoCode(temp, code, precip)
                .withExtras(feelsLike, windMs, windDir, humidity, pressureMm);
    }

    private static String yandexWindDir(String code) {
        if (code == null) return "";
        String c = code.trim().toLowerCase(Locale.US);
        if ("n".equals(c)) return T.of("С");
        if ("ne".equals(c)) return T.of("СВ");
        if ("e".equals(c)) return T.of("В");
        if ("se".equals(c)) return T.of("ЮВ");
        if ("s".equals(c)) return T.of("Ю");
        if ("sw".equals(c)) return T.of("ЮЗ");
        if ("w".equals(c)) return T.of("З");
        if ("nw".equals(c)) return T.of("СЗ");
        return "";
    }

    private static String degWindDir(double deg) {
        if (Double.isNaN(deg)) return "";
        String[] dirs = {"С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ"};
        double norm = ((deg % 360.0) + 360.0) % 360.0;
        int idx = (int) Math.round(norm / 45.0) % 8;
        return T.of(dirs[idx]);
    }

    private static Data mapYandexCondition(int temp, String cond, boolean day, double precip) {
        String c = cond == null ? "" : cond;
        if (c.contains("thunder")) return new Data(temp, "⛈", T.of("гроза"), precip, false);
        if (c.contains("hail")) return new Data(temp, "⛈", T.of("град"), precip, false);
        if (c.contains("wet-snow")) return new Data(temp, "🌨", T.of("мокрый снег"), precip, false);
        if ("snow-showers".equals(c)) return new Data(temp, "❄", T.of("снегопад"), precip, false);
        if ("light-snow".equals(c)) return new Data(temp, "❄", T.of("небольшой снег"), precip, false);
        if (c.contains("snow")) return new Data(temp, "❄", T.of("снег"), precip, false);
        if ("heavy-rain".equals(c) || "showers".equals(c)) {
            return new Data(temp, "🌧", T.of("сильный дождь"), precip, false);
        }
        if ("light-rain".equals(c)) return new Data(temp, "🌦", T.of("небольшой дождь"), precip, false);
        if (c.contains("rain")) return new Data(temp, "🌧", T.of("дождь"), precip, false);
        if ("drizzle".equals(c)) return new Data(temp, "🌦", T.of("морось"), precip, false);
        if ("overcast".equals(c)) return new Data(temp, "☁", T.of("пасмурно"), precip, true);
        if ("cloudy".equals(c)) return new Data(temp, "☁", T.of("облачно"), precip, true);
        if ("partly-cloudy".equals(c)) return new Data(temp, day ? "⛅" : "☁", T.of("малооблачно"), precip, true);
        return new Data(temp, day ? "☀" : "☾", T.of("ясно"), precip, true);
    }

    private static Data mapMetSymbol(int temp, String symbol, double precip) {
        String s = symbol == null ? "" : symbol.toLowerCase(Locale.US);
        if (s.contains("thunder")) return new Data(temp, "⛈", T.of("гроза"), precip, false);
        if (s.contains("sleet")) return new Data(temp, "🌨", T.of("мокрый снег"), precip, false);
        if (s.contains("lightsnow")) return new Data(temp, "❄", T.of("небольшой снег"), precip, false);
        if (s.contains("snow")) return new Data(temp, "❄", T.of("снег"), precip, false);
        if (s.contains("heavyrain")) return new Data(temp, "🌧", T.of("сильный дождь"), precip, false);
        if (s.contains("lightrain")) return new Data(temp, "🌦", T.of("небольшой дождь"), precip, false);
        if (s.contains("rain") || s.contains("drizzle")) return new Data(temp, "🌧", T.of("дождь"), precip, false);
        if (s.contains("fog")) return new Data(temp, "🌫", T.of("туман"), precip, false);
        if (s.contains("partlycloudy")) return new Data(temp, s.contains("night") ? "☁" : "⛅", T.of("малооблачно"), precip, true);
        if (s.contains("cloudy")) return new Data(temp, "☁", T.of("облачно"), precip, true);
        if (s.contains("fair")) return new Data(temp, s.contains("night") ? "☾" : "⛅", T.of("малооблачно"), precip, true);
        if (s.contains("clearsky")) return new Data(temp, s.contains("night") ? "☾" : "☀", T.of("ясно"), precip, true);
        return new Data(temp, "☁", T.of("облачно"), precip, true);
    }

    private static Data mapWmoCode(int temp, int code, boolean day, double precip) {
        if (code == 0) return new Data(temp, day ? "☀" : "☾", T.of("ясно"), precip, true);
        if (code == 1 || code == 2) return new Data(temp, day ? "⛅" : "☁", T.of("малооблачно"), precip, true);
        if (code == 3) return new Data(temp, "☁", T.of("пасмурно"), precip, true);
        if (code == 45 || code == 48) return new Data(temp, "🌫", T.of("туман"), precip, false);
        if (code >= 51 && code <= 55) return new Data(temp, "🌦", T.of("морось"), precip, false);
        if (code == 56 || code == 57 || code == 66 || code == 67) return new Data(temp, "🌨", T.of("мокрый снег"), precip, false);
        if (code == 61 || code == 80) return new Data(temp, "🌦", T.of("небольшой дождь"), precip, false);
        if (code == 65 || code == 82) return new Data(temp, "🌧", T.of("сильный дождь"), precip, false);
        if (code >= 61 && code <= 65 || code == 81) return new Data(temp, "🌧", T.of("дождь"), precip, false);
        if (code == 71) return new Data(temp, "❄", T.of("небольшой снег"), precip, false);
        if (code == 75 || code == 86) return new Data(temp, "❄", T.of("снегопад"), precip, false);
        if ((code >= 72 && code <= 77) || code == 85) return new Data(temp, "❄", T.of("снег"), precip, false);
        if (code == 96 || code == 99) return new Data(temp, "⛈", T.of("град"), precip, false);
        if (code >= 95) return new Data(temp, "⛈", T.of("гроза"), precip, false);
        return new Data(temp, "☁", T.of("облачно"), precip, true);
    }

    private static Data mapWwoCode(int temp, int code, double precip) {
        if (code == 113) return new Data(temp, "☀", T.of("ясно"), precip, true);
        if (code == 116) return new Data(temp, "⛅", T.of("малооблачно"), precip, true);
        if (code == 119) return new Data(temp, "☁", T.of("облачно"), precip, true);
        if (code == 122) return new Data(temp, "☁", T.of("пасмурно"), precip, true);
        if (code == 143 || code == 248 || code == 260) return new Data(temp, "🌫", T.of("туман"), precip, false);
        if (code == 263 || code == 266 || code == 281 || code == 284) return new Data(temp, "🌦", T.of("морось"), precip, false);
        if (code == 179 || code == 182 || code == 185 || code == 317 || code == 320 || code == 362 || code == 365) {
            return new Data(temp, "🌨", T.of("мокрый снег"), precip, false);
        }
        if (code == 200 || code >= 386) return new Data(temp, "⛈", T.of("гроза"), precip, false);
        if (code == 227 || code == 230 || code == 323 || code == 326 || code == 329 || code == 332
                || code == 335 || code == 338 || code == 368 || code == 371) {
            return new Data(temp, "❄", T.of("снег"), precip, false);
        }
        if (code == 176 || (code >= 293 && code <= 314) || (code >= 353 && code <= 359)) {
            return new Data(temp, "🌧", T.of("дождь"), precip, false);
        }
        return new Data(temp, "☁", T.of("облачно"), precip, true);
    }

    private static String toJson(Data d, String city) {
        try {
            JSONObject o = new JSONObject();
            o.put("v", 2);
            o.put("city", city == null ? "" : city);
            o.put("temp", d.temp);
            o.put("icon", d.icon == null ? "" : d.icon);
            o.put("condition", d.condition == null ? "" : d.condition);
            o.put("precipMm", d.precipMm);
            o.put("dry", d.dryCondition);
            o.put("feels", d.feelsLike);
            if (!Double.isNaN(d.windMs)) o.put("windMs", d.windMs);
            o.put("windDir", d.windDir == null ? "" : d.windDir);
            o.put("humidity", d.humidity);
            o.put("pressure", d.pressureMm);
            return o.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private static String fromJson(String text, Prefs prefs) {
        try {
            JSONObject o = new JSONObject(text);
            if (o.optInt("v", 0) != 2) return null;
            double windMs = o.isNull("windMs") ? Double.NaN : o.optDouble("windMs", Double.NaN);
            Data d = new Data(
                    o.optInt("temp", 0),
                    o.optString("icon", ""),
                    o.optString("condition", ""),
                    o.optDouble("precipMm", 0.0),
                    o.optBoolean("dry", false),
                    o.optInt("feels", Integer.MIN_VALUE),
                    windMs,
                    o.optString("windDir", ""),
                    o.optInt("humidity", -1),
                    o.optInt("pressure", -1));
            return format(d, o.optString("city", ""), prefs);
        } catch (Exception e) {
            return null;
        }
    }

    private static String format(Data d, String city, Prefs prefs) {
        StringBuilder sb = new StringBuilder();
        if (d.icon != null && !d.icon.isEmpty()) sb.append(d.icon).append(' ');
        sb.append(fmtTemp(d.temp));
        if (prefs.weatherShowCity() && city != null && !city.isEmpty()) {
            sb.append(" · ").append(city);
        }

        List<String> parts = new ArrayList<>();
        if (prefs.weatherShowCondition()) {
            boolean hasCond = d.condition != null && !d.condition.isEmpty();
            boolean hasMm = d.precipMm >= 0.1;
            if (hasCond) {
                if (!d.dryCondition && hasMm) {
                    parts.add(d.condition + ' ' + fmtMm(d.precipMm));
                } else if (d.dryCondition && hasMm) {
                    parts.add(d.condition + ", " + T.of("осадки") + ' ' + fmtMm(d.precipMm));
                } else if (d.dryCondition) {
                    parts.add(d.condition + ", " + T.of("без осадков"));
                } else {
                    parts.add(d.condition);
                }
            } else if (hasMm) {
                parts.add(T.of("осадки") + ' ' + fmtMm(d.precipMm));
            } else {
                parts.add(T.of("без осадков"));
            }
        }
        if (prefs.weatherShowFeels() && d.feelsLike != Integer.MIN_VALUE) {
            parts.add(T.of("Ощущается") + ' ' + fmtTemp(d.feelsLike));
        }
        if (prefs.weatherShowWind() && !Double.isNaN(d.windMs)) {
            String wind = T.of("Ветер") + ' ' + fmtWind(d.windMs);
            if (!d.windDir.isEmpty()) wind += ' ' + d.windDir;
            parts.add(wind);
        }
        if (prefs.weatherShowHumidity() && d.humidity >= 0 && d.humidity <= 100) {
            parts.add("💧 " + d.humidity + '%');
        }
        if (prefs.weatherShowPressure() && d.pressureMm > 0) {
            parts.add(d.pressureMm + " " + T.of("мм"));
        }
        if (!parts.isEmpty()) {
            StringBuilder sub = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sub.append(" · ");
                sub.append(parts.get(i));
            }
            String line2 = sub.toString();
            if (!line2.isEmpty() && Character.isLetter(line2.charAt(0))) {
                line2 = line2.substring(0, 1).toUpperCase(Locale.forLanguageTag(T.code())) + line2.substring(1);
            }
            sb.append('\n').append(line2);
        }
        return sb.toString();
    }

    private static String fmtTemp(int temp) {
        return (temp > 0 ? "+" : "") + temp + "°";
    }

    private static String fmtWind(double ms) {
        String val = (ms >= 10.0 || Math.abs(ms - Math.round(ms)) < 0.05)
                ? String.valueOf(Math.round(ms))
                : String.format(Locale.US, "%.1f", ms);
        return val + " " + T.of("м/с");
    }

    private static String fmtMm(double mm) {
        String val = mm >= 10.0
                ? String.valueOf(Math.round(mm))
                : String.format(Locale.US, "%.1f", mm);
        return val + " " + T.of("мм");
    }

    private static double parseDouble(String raw, double fallback) {
        if (raw == null || raw.trim().isEmpty()) return fallback;
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static JSONObject getJson(String url, String headerName, String headerValue) {
        try {
            java.util.Map<String, String> headers = (headerName != null && headerValue != null)
                    ? java.util.Collections.singletonMap(headerName, headerValue) : null;
            String body = Http.get(url, 5000, 5000, headers);
            return body == null ? null : new JSONObject(body);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static File file(Context ctx) {
        return new File(new File(ctx.getFilesDir(), "cache"), "weather_v6.txt");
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
