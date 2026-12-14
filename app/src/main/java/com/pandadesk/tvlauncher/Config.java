package com.pandadesk.tvlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * 全局配置（SharedPreferences 封装）。
 */
public final class Config {

    private static final String SP_NAME = "panda_tv_config";
    private static SharedPreferences sp;

    /** 主源：vbskycn 每日构建的国内 IPTV4 列表，实测可用率最高（约 90%） */
    public static final String DEFAULT_CHANNEL_URL =
            "https://raw.githubusercontent.com/vbskycn/iptv/master/tv/iptv4.m3u";
    /** 第二源：ibert 自动更新，按频道聚合多线路 */
    public static final String DEFAULT_CHANNEL_URL_2 =
            "https://m3u.ibert.me/o_s_cn.m3u";
    /** 第三源：Guovin 聚合，央视/卫视线路最多 */
    public static final String DEFAULT_CHANNEL_URL_3 =
            "https://raw.githubusercontent.com/Guovin/iptv-api/gd/output/result.m3u";
    /** 第四源：TVBox_live（TXT 格式，每日更新，央视直连线路多） */
    public static final String DEFAULT_CHANNEL_URL_4 =
            "https://raw.githubusercontent.com/Supprise0901/TVBox_live/main/live.txt";
    /** 第五源：ChinaIPTV 央视精编 */
    public static final String DEFAULT_CHANNEL_URL_5 =
            "https://raw.githubusercontent.com/hujingguang/ChinaIPTV/main/cnTV_AutoUpdate.m3u8";
    /** 第六源：wwb521 央视+卫视精简 */
    public static final String DEFAULT_CHANNEL_URL_6 =
            "https://raw.githubusercontent.com/wwb521/live/main/tv.m3u";
    /** 兜底源：iptv-org 中国区 */
    public static final String DEFAULT_CHANNEL_URL_7 =
            "https://iptv-org.github.io/iptv/countries/cn.m3u";

    /** 2.2.0 及更早的三源默认值（升级时自动换成新的七源） */
    private static final String LEGACY_V22 =
            "https://raw.githubusercontent.com/Guovin/iptv-api/gd/output/result.m3u\n"
            + "https://raw.githubusercontent.com/wwb521/live/main/tv.m3u\n"
            + "https://iptv-org.github.io/iptv/countries/cn.m3u";

    /** 旧版默认源（仅用于自动升级迁移） */
    private static final String LEGACY_1 = "https://iptv-org.github.io/iptv/countries/cn.m3u";
    private static final String LEGACY_2 = "https://iptv-org.github.io/iptv/languages/zho.m3u";

    public static String defaultChannelUrls() {
        return DEFAULT_CHANNEL_URL + "\n" + DEFAULT_CHANNEL_URL_2 + "\n" + DEFAULT_CHANNEL_URL_3
                + "\n" + DEFAULT_CHANNEL_URL_4 + "\n" + DEFAULT_CHANNEL_URL_5
                + "\n" + DEFAULT_CHANNEL_URL_6 + "\n" + DEFAULT_CHANNEL_URL_7;
    }
    /** 默认应用市场列表（JSON），留空则使用内置示例 */
    public static final String DEFAULT_STORE_URL = "";
    /** 默认版本更新地址（JSON）：开源仓库 main 分支，由 GitHub Actions 在每次构建后自动改写 */
    public static final String DEFAULT_UPDATE_URL =
            "https://cdn.jsdelivr.net/gh/mm251662887-sl/PandaTVLauncher@main/version.json";

    private Config() {
    }

    public static void init(Context context) {
        if (sp == null) {
            sp = context.getApplicationContext().getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
        }
    }

    static SharedPreferences p() {
        if (sp == null) {
            sp = App.ctx().getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
        }
        return sp;
    }

    // ---------- 直播源（支持多行，多源合并 + 同频道自动换源） ----------
    public static String channelUrl() {
        String v = p().getString("channel_url", "");
        if (v == null || v.trim().isEmpty()) {
            return defaultChannelUrls();
        }
        v = v.trim();
        // 老版本默认值（只有 iptv-org 两条）自动升级为新的国内多源
        String normalized = v.replace("\r", "").replace(" ", "");
        if (normalized.equals(LEGACY_1 + "\n" + LEGACY_2) || normalized.equals(LEGACY_2 + "\n" + LEGACY_1)
                || normalized.equals(LEGACY_1) || normalized.equals(LEGACY_2)
                || normalized.equals(LEGACY_V22.replace("\n", ""))) {
            p().edit().putString("channel_url", defaultChannelUrls()).apply();
            return defaultChannelUrls();
        }
        return v;
    }

    public static void setChannelUrl(String url) {
        p().edit().putString("channel_url", url == null ? "" : url.trim()).apply();
    }

    /** 按行拆分出多个直播源 */
    public static java.util.List<String> channelUrls() {
        java.util.List<String> list = new java.util.ArrayList<>();
        for (String line : channelUrl().split("\n")) {
            String s = line.trim();
            if (!s.isEmpty() && !list.contains(s)) list.add(s);
        }
        return list;
    }

    // ---------- 应用市场 ----------
    public static String storeUrl() {
        String v = p().getString("store_url", DEFAULT_STORE_URL);
        return v == null ? "" : v.trim();
    }

    public static void setStoreUrl(String url) {
        p().edit().putString("store_url", url == null ? "" : url.trim()).apply();
    }

    // ---------- 版本更新 ----------
    public static String updateUrl() {
        String v = p().getString("update_url", DEFAULT_UPDATE_URL);
        return v == null ? "" : v.trim();
    }

    public static void setUpdateUrl(String url) {
        p().edit().putString("update_url", url == null ? "" : url.trim()).apply();
    }

    // ---------- 开机自启 / 保活 ----------
    public static boolean autoStart() {
        return p().getBoolean("auto_start", true);
    }

    public static void setAutoStart(boolean v) {
        p().edit().putBoolean("auto_start", v).apply();
    }

    public static boolean keepAlive() {
        return p().getBoolean("keep_alive", true);
    }

    public static void setKeepAlive(boolean v) {
        p().edit().putBoolean("keep_alive", v).apply();
    }

    // ---------- 桌面 ----------
    public static int gridCols() {
        int v = p().getInt("grid_cols", 6);
        if (v < 4) v = 4;
        if (v > 8) v = 8;
        return v;
    }

    public static void setGridCols(int v) {
        p().edit().putInt("grid_cols", v).apply();
    }

    public static boolean showHintBar() {
        return p().getBoolean("hint_bar", true);
    }

    public static void setShowHintBar(boolean v) {
        p().edit().putBoolean("hint_bar", v).apply();
    }

    // ---------- 壁纸 ----------
    public static final int WALLPAPER_DEFAULT = 0;   // 内置渐变
    public static final int WALLPAPER_SYSTEM = 1;    // 跟随系统壁纸
    public static final int WALLPAPER_CUSTOM = 2;    // 自定义图片
    public static final int WALLPAPER_BUILTIN = 3;   // 内置壁纸（风景/美女/跑车/山水/舞台）

    public static int wallpaperType() {
        return p().getInt("wallpaper_type", WALLPAPER_DEFAULT);
    }

    public static void setWallpaperType(int type) {
        p().edit().putInt("wallpaper_type", type).apply();
    }

    /** 内置壁纸序号（对应 WallpaperHelper.BUILTIN_NAMES） */
    public static int builtinWallpaper() {
        return p().getInt("wallpaper_builtin", 0);
    }

    public static void setBuiltinWallpaper(int index) {
        p().edit().putInt("wallpaper_builtin", index).apply();
    }

    public static String wallpaperPath() {
        return p().getString("wallpaper_path", "");
    }

    public static void setWallpaperPath(String path) {
        p().edit().putString("wallpaper_path", path == null ? "" : path).apply();
    }

    // ---------- 天气 ----------
    public static final String DEFAULT_WEATHER_CITY = "苏州";

    public static String weatherCity() {
        String v = p().getString("weather_city", DEFAULT_WEATHER_CITY);
        return v == null || v.trim().isEmpty() ? DEFAULT_WEATHER_CITY : v.trim();
    }

    public static void setWeatherCity(String city) {
        p().edit().putString("weather_city", city == null ? "" : city.trim()).apply();
    }

    /** 壁纸暗化程度，保证文字可读；0 表示不暗化 */
    public static boolean wallpaperDim() {
        return p().getBoolean("wallpaper_dim", true);
    }

    public static void setWallpaperDim(boolean v) {
        p().edit().putBoolean("wallpaper_dim", v).apply();
    }

    // ---------- 画面比例 ----------
    /** 0 适应屏幕（留黑边） 1 拉伸铺满 2 裁切铺满（默认，保比例不变形） */
    public static int resizeMode() {
        int v = p().getInt("resize_mode", 2);
        if (v < 0 || v > 2) v = 2;
        return v;
    }

    public static void setResizeMode(int v) {
        p().edit().putInt("resize_mode", v).apply();
    }

    public static String resizeModeName() {
        switch (resizeMode()) {
            case 0:
                return "适应屏幕（可能留黑边）";
            case 1:
                return "拉伸铺满（会变形）";
            default:
                return "裁切铺满（不变形，默认）";
        }
    }

    // ---------- 信号源：官方源自动更新 / 家庭组播 / 商店清单 ----------
    public static final String DEFAULT_OFFICIAL_URL =
            "https://iptv-org.github.io/iptv/countries/cn.m3u";

    public static java.util.List<String> officialUrls() {
        java.util.List<String> list = new java.util.ArrayList<>();
        String raw = p().getString("official_urls", DEFAULT_OFFICIAL_URL);
        if (raw == null) return list;
        for (String s : raw.split("\\n")) {
            if (s != null && !s.trim().isEmpty()) list.add(s.trim());
        }
        if (list.isEmpty()) list.add(DEFAULT_OFFICIAL_URL);
        return list;
    }

    public static String officialUrlsRaw() {
        return p().getString("official_urls", DEFAULT_OFFICIAL_URL);
    }

    public static void setOfficialUrls(String raw) {
        p().edit().putString("official_urls", raw == null ? "" : raw).apply();
    }

    public static boolean officialAuto() {
        return p().getBoolean("official_auto", true);
    }

    public static void setOfficialAuto(boolean v) {
        p().edit().putBoolean("official_auto", v).apply();
    }

    public static long officialLast() {
        return p().getLong("official_last", 0L);
    }

    public static void setOfficialLast(long v) {
        p().edit().putLong("official_last", v).apply();
    }

    public static int officialCount() {
        return p().getInt("official_count", 0);
    }

    public static void setOfficialCount(int v) {
        p().edit().putInt("official_count", v).apply();
    }

    public static String udpxyHost() {
        String v = p().getString("udpxy_host", "");
        return v == null ? "" : v.trim();
    }

    public static void setUdpxyHost(String v) {
        p().edit().putString("udpxy_host", v == null ? "" : v.trim()).apply();
    }

    public static String udpxyList() {
        String v = p().getString("udpxy_list", "");
        return v == null ? "" : v;
    }

    public static void setUdpxyList(String v) {
        p().edit().putString("udpxy_list", v == null ? "" : v).apply();
    }

    public static int udpxyCount() {
        return p().getInt("udpxy_count", 0);
    }

    public static void setUdpxyCount(int v) {
        p().edit().putInt("udpxy_count", v).apply();
    }

    public static java.util.List<String> storeUrls() {
        java.util.List<String> list = new java.util.ArrayList<>();
        String raw = p().getString("store_urls", "");
        if (raw != null) {
            for (String s : raw.split("\\n")) {
                if (s != null && !s.trim().isEmpty()) list.add(s.trim());
            }
        }
        if (list.isEmpty()) {
            String single = storeUrl();
            if (!single.isEmpty()) list.add(single);
        }
        return list;
    }

    public static String storeUrlsRaw() {
        return p().getString("store_urls", "");
    }

    public static void setStoreUrls(String raw) {
        p().edit().putString("store_urls", raw == null ? "" : raw).apply();
    }

    // ---------- 直播：地址显示 / 同域名折叠 ----------
    public static boolean showStreamUrl() {
        return p().getBoolean("show_stream_url", false);
    }

    public static void setShowStreamUrl(boolean v) {
        p().edit().putBoolean("show_stream_url", v).apply();
    }

    public static boolean foldSameHost() {
        return p().getBoolean("fold_same_host", true);
    }

    public static void setFoldSameHost(boolean v) {
        p().edit().putBoolean("fold_same_host", v).apply();
    }

    /** 频道列表是否显示台标（源里带 logo 时才有效，关掉可省点流量） */
    public static boolean showChannelLogo() {
        return p().getBoolean("show_channel_logo", true);
    }

    public static void setShowChannelLogo(boolean v) {
        p().edit().putBoolean("show_channel_logo", v).apply();
    }

    // ---------- 屏保动态背景 ----------
    public static final int SAVER_STATIC = 0;
    public static final int SAVER_SLIDES = 1;
    public static final int SAVER_VIDEO = 2;

    public static int saverDynamic() {
        int v = p().getInt("saver_dynamic", SAVER_STATIC);
        if (v < 0 || v > 2) v = SAVER_STATIC;
        return v;
    }

    public static void setSaverDynamic(int v) {
        p().edit().putInt("saver_dynamic", v).apply();
    }

    public static String saverDynamicName() {
        switch (saverDynamic()) {
            case SAVER_SLIDES:
                return "图片轮播";
            case SAVER_VIDEO:
                return "本地视频";
            default:
                return "静态壁纸";
        }
    }

    public static java.util.List<String> saverSlideList() {
        java.util.List<String> list = new java.util.ArrayList<>();
        String raw = p().getString("saver_slides", "");
        if (raw == null || raw.trim().isEmpty()) return list;
        for (String s : raw.split("\n")) {
            if (s != null && !s.trim().isEmpty()) list.add(s.trim());
        }
        return list;
    }

    public static void setSaverSlides(java.util.List<String> uris) {
        StringBuilder sb = new StringBuilder();
        if (uris != null) {
            for (String u : uris) {
                if (u == null || u.trim().isEmpty()) continue;
                if (sb.length() > 0) sb.append("\n");
                sb.append(u.trim());
            }
        }
        p().edit().putString("saver_slides", sb.toString()).apply();
    }

    public static String saverVideo() {
        String v = p().getString("saver_video", "");
        return v == null ? "" : v;
    }

    public static void setSaverVideo(String uri) {
        p().edit().putString("saver_video", uri == null ? "" : uri).apply();
    }

    // ---------- 图标 / 卡片透明度 ----------
    public static int iconAlpha() {
        int v = p().getInt("icon_alpha", 100);
        if (v < 20) v = 20;
        if (v > 100) v = 100;
        return v;
    }

    public static void setIconAlpha(int v) {
        if (v < 20) v = 20;
        if (v > 100) v = 100;
        p().edit().putInt("icon_alpha", v).apply();
    }

    // ---------- 屏保 ----------
    public static boolean screensaverEnabled() {
        return p().getBoolean("saver_enabled", true);
    }

    public static void setScreensaverEnabled(boolean v) {
        p().edit().putBoolean("saver_enabled", v).apply();
    }

    /** 空闲多少分钟后进入屏保，0 表示不自动进入 */
    public static int screensaverTimeoutMin() {
        return p().getInt("saver_timeout", 3);
    }

    public static void setScreensaverTimeoutMin(int min) {
        p().edit().putInt("saver_timeout", min).apply();
    }

    /** 屏保是否显示秒 */
    public static boolean screensaverShowSeconds() {
        return p().getBoolean("saver_seconds", true);
    }

    public static void setScreensaverShowSeconds(boolean v) {
        p().edit().putBoolean("saver_seconds", v).apply();
    }

    // ---------- 上次播放 ----------
    public static String lastChannelName() {
        return p().getString("last_ch_name", "");
    }

    public static String lastChannelUrl() {
        return p().getString("last_ch_url", "");
    }

    public static void setLastChannel(String name, String url) {
        p().edit().putString("last_ch_name", name == null ? "" : name)
                .putString("last_ch_url", url == null ? "" : url).apply();
    }

    // ---------- 开机直接进电视直播 ----------
    public static boolean bootToLive() {
        return p().getBoolean("boot_to_live", false);
    }

    public static void setBootToLive(boolean v) {
        p().edit().putBoolean("boot_to_live", v).apply();
    }

    // ---------- 每个频道记住最近一次播放成功的线路 ----------
    /** 记住某频道可用的播放地址，下次换到该台直接从这条线路起播 */
    public static void rememberGoodSource(String channelKey, String url) {
        if (channelKey == null || channelKey.isEmpty() || url == null || url.isEmpty()) return;
        p().edit().putString("good_src_" + channelKey, url).apply();
    }

    /** 取该频道上次播放成功的线路（没有则返回空串） */
    public static String goodSource(String channelKey) {
        if (channelKey == null || channelKey.isEmpty()) return "";
        return p().getString("good_src_" + channelKey, "");
    }

    /** 清空所有频道的线路记忆 */
    public static void clearGoodSources() {
        SharedPreferences.Editor e = p().edit();
        for (String k : p().getAll().keySet()) {
            if (k.startsWith("good_src_")) e.remove(k);
        }
        e.apply();
    }

    public static int goodSourceCount() {
        int n = 0;
        for (String k : p().getAll().keySet()) {
            if (k.startsWith("good_src_")) n++;
        }
        return n;
    }

    // ---------- 收藏频道 ----------
    public static Set<String> favoriteChannels() {
        return new HashSet<>(p().getStringSet("fav_channels", new HashSet<String>()));
    }

    public static void toggleFavorite(String channelKey) {
        Set<String> set = favoriteChannels();
        if (!set.remove(channelKey)) {
            set.add(channelKey);
        }
        p().edit().putStringSet("fav_channels", set).apply();
    }

    public static boolean isFavorite(String channelKey) {
        return favoriteChannels().contains(channelKey);
    }

    // ---------- 隐藏应用 ----------
    public static Set<String> hiddenApps() {
        return new HashSet<>(p().getStringSet("hidden_apps", new HashSet<String>()));
    }

    public static void setHiddenApps(Set<String> set) {
        p().edit().putStringSet("hidden_apps", new HashSet<>(set)).apply();
    }

    // ---------- 应用市场下载映射 ----------
    public static void putDownload(long id, String filePath, String title) {
        p().edit().putString("dl_" + id + "_path", filePath)
                .putString("dl_" + id + "_title", title).apply();
    }

    /** 标记这次下载是「应用自身更新」，安装前必须校验包名与签名 */
    public static void markUpdateDownload(long id) {
        p().edit().putBoolean("dl_" + id + "_upd", true).apply();
    }

    public static boolean isUpdateDownload(long id) {
        return p().getBoolean("dl_" + id + "_upd", false);
    }

    public static String downloadPath(long id) {
        return p().getString("dl_" + id + "_path", "");
    }

    public static String downloadTitle(long id) {
        return p().getString("dl_" + id + "_title", "应用");
    }

    public static void removeDownload(long id) {
        p().edit().remove("dl_" + id + "_path").remove("dl_" + id + "_title")
                .remove("dl_" + id + "_upd").apply();
    }

    // ---------- 其他 ----------
    public static boolean firstRun() {
        boolean first = p().getBoolean("first_run", true);
        if (first) p().edit().putBoolean("first_run", false).apply();
        return first;
    }

    public static void resetAll() {
        p().edit().clear().apply();
    }
}