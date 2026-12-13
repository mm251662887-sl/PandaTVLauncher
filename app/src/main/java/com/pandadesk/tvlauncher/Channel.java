package com.pandadesk.tvlauncher;

import java.util.ArrayList;
import java.util.List;

public class Channel {
    public String name = "";
    public String url = "";
    public String group = "其他";
    public String logo = "";
    /** 频道号（全表下标 + 1），显示成 001 这种三位数，数字键可直接跳转 */
    public int no = 0;
    /** 排序位次：目录内按固定顺序，目录外排在后面 */
    public int ord = 5000;
    /** 是否没有可用信号源（占位频道） */
    public boolean noSource() {
        return url == null || url.isEmpty();
    }
    /** 同一频道的备用地址（来自其他直播源） */
    public final List<String> extra = new ArrayList<>();

    /** 收藏 / 去重用的稳定 key（不随源地址变化） */
    public String key() {
        return normName(name);
    }

    /**
     * 频道名归一化：去掉空格、括号标注与分隔符，并统一 CCTV 写法。
     * 用于把不同源里的「CCTV1」「CCTV-1」「CCTV-1 高清」「CCTV-1 [Not 24/7]」合并成一个频道。
     */
    public static String normName(String raw) {
        if (raw == null) return "";
        String n = raw.trim();
        n = n.replaceAll("\\[[^\\]]*\\]", "").replaceAll("\\([^)]*\\)", "");
        n = n.replace(" ", "").replace("　", "").replace("-", "").replace("_", "")
                .replace("·", "").replace("：", "").replace(":", "");
        n = n.replace("高清", "").replace("超清", "").replace("标清", "").replace("HD", "")
                .replace("hd", "").replace("SD", "").replace("sd", "");
        return n.toUpperCase(java.util.Locale.ROOT);
    }

    /** 展示名美化：CCTV1 → CCTV-1、CCTV5+ 保持不变 */
    public static String pretty(String raw) {
        if (raw == null) return "";
        String n = raw.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^CCTV[- ]?(\\d{1,2}\\+?|4K|8K|16)$", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(n);
        if (m.find()) return "CCTV-" + m.group(1).toUpperCase(java.util.Locale.ROOT);
        return n;
    }

    /** 按优先级返回该频道的所有播放地址 */
    public List<String> allUrls() {
        List<String> https = new ArrayList<>();
        List<String> http = new ArrayList<>();
        if (url != null && !url.isEmpty()) {
            if (url.startsWith("https")) https.add(url); else http.add(url);
        }
        for (String u : extra) {
            if (u == null || u.isEmpty()) continue;
            List<String> target = u.startsWith("https") ? https : http;
            if (https.contains(u) || http.contains(u)) continue;
            target.add(u);
        }
        // https 优先（更少被运营商劫持），随后 http
        https.addAll(http);
        return https.size() > 10 ? new ArrayList<>(https.subList(0, 10)) : https;
    }

    public int sourceCount() {
        return allUrls().size();
    }
}