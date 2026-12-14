package com.pandadesk.tvlauncher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 天气：Open-Meteo 免费接口（无需 Key，国内外都能访问）。
 *
 * 流程：城市名 → 地理编码拿经纬度（本地缓存）→ 当前温度 + 今日最高最低。
 * 结果落盘缓存 30 分钟，断网时继续显示上一次的数据，只标记「离线」。
 */
public final class Weather {

    private static final String PREF_OK = "weather_json";
    private static final String PREF_TS = "weather_ts";
    private static final String PREF_LAT = "weather_lat_";
    private static final String PREF_LON = "weather_lon_";
    private static final long TTL = 30 * 60 * 1000L;

    /** 展示用的天气快照 */
    public static final class Info {
        public String city = "";
        public int temp;
        public int tmax;
        public int tmin;
        public int code;
        public long time;
        public boolean fresh;

        public boolean valid() {
            return time > 0;
        }

        public String desc() {
            return Weather.desc(code);
        }
    }

    private Weather() {
    }

    /** 读缓存（可能过期，只是给首屏先用） */
    public static Info cached(Context c) {
        try {
            String json = Config.p().getString(PREF_OK, "");
            if (json == null || json.isEmpty()) return new Info();
            JSONObject o = new JSONObject(json);
            Info i = new Info();
            i.city = o.optString("city", "");
            i.temp = o.optInt("temp", 0);
            i.tmax = o.optInt("tmax", 0);
            i.tmin = o.optInt("tmin", 0);
            i.code = o.optInt("code", 0);
            i.time = o.optLong("time", 0);
            i.fresh = System.currentTimeMillis() - i.time < TTL;
            return i;
        } catch (Throwable t) {
            return new Info();
        }
    }

    /** 清掉缓存（换城市时用） */
    public static void clearCache(Context c) {
        try {
            Config.p().edit().remove(PREF_OK).remove(PREF_TS).apply();
        } catch (Throwable ignored) {
        }
    }

    /** 网络拉取（阻塞，请在子线程调用） */
    public static Info fetch(Context c, String city) {
        String name = city == null ? "" : city.trim();
        if (name.isEmpty()) name = Config.DEFAULT_WEATHER_CITY;
        Info info = new Info();
        info.city = name;
        try {
            double[] ll = geocode(name);
            if (ll == null) return cached(c);
            String url = "https://api.open-meteo.com/v1/forecast?latitude=" + ll[0]
                    + "&longitude=" + ll[1]
                    + "&current=temperature_2m,weather_code"
                    + "&daily=temperature_2m_max,temperature_2m_min"
                    + "&timezone=Asia%2FShanghai&forecast_days=1";
            JSONObject o = new JSONObject(get(url));
            JSONObject cur = o.optJSONObject("current");
            if (cur != null) {
                info.temp = (int) Math.round(cur.optDouble("temperature_2m", 0));
                info.code = cur.optInt("weather_code", 0);
            }
            JSONObject daily = o.optJSONObject("daily");
            if (daily != null) {
                JSONArray mx = daily.optJSONArray("temperature_2m_max");
                JSONArray mn = daily.optJSONArray("temperature_2m_min");
                if (mx != null && mx.length() > 0) info.tmax = (int) Math.round(mx.optDouble(0, 0));
                if (mn != null && mn.length() > 0) info.tmin = (int) Math.round(mn.optDouble(0, 0));
            }
            info.time = System.currentTimeMillis();
            info.fresh = true;
            save(c, info);
            return info;
        } catch (Throwable t) {
            Info old = cached(c);
            if (!old.valid()) {
                info.time = System.currentTimeMillis();
                info.fresh = false;
                info.city = name;
            } else {
                old.fresh = false;
                info = old;
            }
            return info;
        }
    }

    private static void save(Context c, Info i) {
        try {
            JSONObject o = new JSONObject();
            o.put("city", i.city);
            o.put("temp", i.temp);
            o.put("tmax", i.tmax);
            o.put("tmin", i.tmin);
            o.put("code", i.code);
            o.put("time", i.time);
            Config.p().edit().putString(PREF_OK, o.toString()).putLong(PREF_TS, i.time).apply();
        } catch (Throwable ignored) {
        }
    }

    /** 城市名 → [纬度, 经度]，本地缓存过就不再请求 */
    private static double[] geocode(String city) {
        String lat = Config.p().getString(PREF_LAT + city, "");
        String lon = Config.p().getString(PREF_LON + city, "");
        if (!lat.isEmpty() && !lon.isEmpty()) {
            try {
                return new double[]{Double.parseDouble(lat), Double.parseDouble(lon)};
            } catch (Throwable ignored) {
            }
        }
        try {
            String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                    + URLEncoder.encode(city, "UTF-8") + "&count=1&language=zh&format=json";
            JSONObject o = new JSONObject(get(url));
            JSONArray arr = o.optJSONArray("results");
            if (arr == null || arr.length() == 0) return null;
            JSONObject r = arr.getJSONObject(0);
            double la = r.getDouble("latitude");
            double lo = r.getDouble("longitude");
            Config.p().edit()
                    .putString(PREF_LAT + city, String.valueOf(la))
                    .putString(PREF_LON + city, String.valueOf(lo))
                    .apply();
            return new double[]{la, lo};
        } catch (Throwable t) {
            return null;
        }
    }

    private static String get(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", "PandaTVLauncher");
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            if (in == null) throw new IllegalStateException("http " + code);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            if (code < 200 || code >= 300) throw new IllegalStateException("http " + code);
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    /** WMO 天气代码 → 中文 */
    public static String desc(int code) {
        if (code == 0) return "晴";
        if (code == 1) return "晴间多云";
        if (code == 2) return "多云";
        if (code == 3) return "阴";
        if (code == 45 || code == 48) return "雾";
        if (code >= 51 && code <= 57) return "毛毛雨";
        if (code >= 61 && code <= 65) return "雨";
        if (code == 66 || code == 67) return "冻雨";
        if (code >= 71 && code <= 77) return "雪";
        if (code >= 80 && code <= 82) return "阵雨";
        if (code == 85 || code == 86) return "阵雪";
        if (code >= 95 && code <= 99) return "雷雨";
        return "多云";
    }

    /** 顶部问候语 */
    public static String greeting(Date now) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTime(now);
        int h = c.get(java.util.Calendar.HOUR_OF_DAY);
        if (h < 5) return "夜深了";
        if (h < 9) return "早上好";
        if (h < 12) return "上午好";
        if (h < 14) return "中午好";
        if (h < 18) return "下午好";
        if (h < 23) return "晚上好";
        return "夜深了";
    }

    /** 桌面日期行：12月13日 星期日 · 农历冬月初五 */
    public static String dateLine(Date now) {
        String[] week = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTime(now);
        String d = new SimpleDateFormat("M月d日", Locale.CHINA).format(now)
                + " " + week[c.get(java.util.Calendar.DAY_OF_WEEK) - 1];
        String lunar = Lunar.text(now);
        return lunar.isEmpty() ? d : d + " · 农历" + lunar;
    }
}