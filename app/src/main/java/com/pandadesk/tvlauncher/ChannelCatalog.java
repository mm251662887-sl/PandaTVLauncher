package com.pandadesk.tvlauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 内置标准频道目录：央视 1~17、各省卫视、电影/音乐/儿童等固定频道。
 *
 * 作用有两个：
 * 1. 保证列表结构永远完整——某个源里没有这个频道，也会生成一条「暂无信号源」的占位，
 *    不会出现"少台"的情况，源补齐后自动填上；
 * 2. 统一分类与显示名——「CCTV-1」「CCTV1 高清」「cctv1综合」都归到同一个「CCTV-1 综合」。
 */
public final class ChannelCatalog {

    public static final String G_CCTV = "央视";
    public static final String G_SAT = "卫视";
    public static final String G_MOVIE = "电影";
    public static final String G_LOCAL = "地方";
    public static final String G_MUSIC = "音乐";
    public static final String G_KIDS = "儿童";
    public static final String G_SPORT = "体育";
    public static final String G_DOC = "纪录";
    public static final String G_OTHER = "其他";

    /** 固定分类顺序（点左侧分类列就是这个顺序） */
    public static final String[] GROUPS = {
            G_CCTV, G_SAT, G_MOVIE, G_LOCAL, G_MUSIC, G_KIDS, G_SPORT, G_DOC, G_OTHER
    };

    public static final class Entry {
        public final String name;   // 标准显示名
        public final String group;  // 固定分类
        public final String key;    // 匹配键

        Entry(String name, String group, String key) {
            this.name = name;
            this.group = group;
            this.key = key;
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private ChannelCatalog() {
    }

    private static void add(String name, String group, String key) {
        ENTRIES.add(new Entry(name, group, key));
    }

    private static void cctv(String name, String key) {
        add(name, G_CCTV, key);
    }

    /** 卫视：key 直接用归一化后的名字 */
    private static void sat(String name) {
        add(name, G_SAT, Channel.normName(name));
    }

    static {
        // ---------- 央视 1~17（含 5+） ----------
        cctv("CCTV-1 综合", "CCTV1");
        cctv("CCTV-2 财经", "CCTV2");
        cctv("CCTV-3 综艺", "CCTV3");
        cctv("CCTV-4 中文国际", "CCTV4");
        cctv("CCTV-5 体育", "CCTV5");
        cctv("CCTV-5+ 体育赛事", "CCTV5+");
        cctv("CCTV-6 电影", "CCTV6");
        cctv("CCTV-7 国防军事", "CCTV7");
        cctv("CCTV-8 电视剧", "CCTV8");
        cctv("CCTV-9 纪录", "CCTV9");
        cctv("CCTV-10 科教", "CCTV10");
        cctv("CCTV-11 戏曲", "CCTV11");
        cctv("CCTV-12 社会与法", "CCTV12");
        cctv("CCTV-13 新闻", "CCTV13");
        cctv("CCTV-14 少儿", "CCTV14");
        cctv("CCTV-15 音乐", "CCTV15");
        cctv("CCTV-16 奥林匹克", "CCTV16");
        cctv("CCTV-17 农业农村", "CCTV17");
        add("CCTV-4 欧洲", G_CCTV, "CCTV4EU");
        add("CCTV-4 美洲", G_CCTV, "CCTV4AM");

        // ---------- 省级卫视 ----------
        sat("北京卫视");
        sat("东方卫视");
        sat("湖南卫视");
        sat("浙江卫视");
        sat("江苏卫视");
        sat("安徽卫视");
        sat("山东卫视");
        sat("天津卫视");
        sat("重庆卫视");
        sat("广东卫视");
        sat("深圳卫视");
        sat("四川卫视");
        sat("湖北卫视");
        sat("河南卫视");
        sat("河北卫视");
        sat("山西卫视");
        sat("陕西卫视");
        sat("辽宁卫视");
        sat("吉林卫视");
        sat("黑龙江卫视");
        sat("内蒙古卫视");
        sat("宁夏卫视");
        sat("甘肃卫视");
        sat("青海卫视");
        sat("新疆卫视");
        sat("西藏卫视");
        sat("云南卫视");
        sat("贵州卫视");
        sat("广西卫视");
        sat("海南卫视");
        sat("东南卫视");
        sat("江西卫视");
        sat("厦门卫视");
        sat("兵团卫视");
        sat("延边卫视");
        sat("三沙卫视");

        // ---------- 电影 ----------
        add("CHC 家庭影院", G_MOVIE, "CHC家庭影院");
        add("CHC 动作电影", G_MOVIE, "CHC动作电影");
        add("CHC 高清电影", G_MOVIE, "CHC高清电影");
        add("CHC 影迷电影", G_MOVIE, "CHC影迷电影");

        // ---------- 音乐 ----------
        add("咪咕音乐", G_MUSIC, "咪咕音乐");
        add("音乐现场", G_MUSIC, "音乐现场");

        // ---------- 儿童 ----------
        add("卡酷少儿", G_KIDS, "卡酷少儿");
        add("金鹰卡通", G_KIDS, "金鹰卡通");
        add("优漫卡通", G_KIDS, "优漫卡通");
        add("嘉佳卡通", G_KIDS, "嘉佳卡通");
        add("哈哈炫动", G_KIDS, "哈哈炫动");

        // ---------- 体育 ----------
        add("五星体育", G_SPORT, "五星体育");
        add("广东体育", G_SPORT, "广东体育");
        add("劲爆体育", G_SPORT, "劲爆体育");
        add("咪咕体育", G_SPORT, "咪咕体育");
    }

    public static List<Entry> entries() {
        return ENTRIES;
    }

    /** 分类固定顺序的权重，越小越靠前 */
    public static int groupRank(String g) {
        if (g == null) return GROUPS.length;
        for (int i = 0; i < GROUPS.length; i++) {
            if (GROUPS[i].equals(g)) return i;
        }
        return GROUPS.length;
    }

    private static final Pattern CCTV = Pattern.compile("CCTV(\\d{1,2})(\\+)?");

    /**
     * 把任意源里的频道名压成匹配键：
     * 「CCTV-1」「cctv1 综合」「CCTV1高清」→ CCTV1；「CCTV4欧洲」→ CCTV4EU。
     */
    public static String matchKey(String raw) {
        if (raw == null) return "";
        String s = raw.toUpperCase(Locale.ROOT)
                .replace(" ", "").replace("　", "")
                .replace("-", "").replace("_", "").replace("·", "");
        if (s.contains("CCTV4") && (s.contains("欧洲") || s.contains("EURO"))) return "CCTV4EU";
        if (s.contains("CCTV4") && (s.contains("美洲") || s.contains("AMER"))) return "CCTV4AM";
        Matcher m = CCTV.matcher(s);
        if (m.find()) {
            return "CCTV" + m.group(1) + (m.group(2) == null ? "" : "+");
        }
        return Channel.normName(raw);
    }

    /**
     * 给目录之外的频道归类：先看源里的分组名，再按频道名兜底。
     */
    public static String groupFor(Channel ch) {
        String g = ch.group == null ? "" : ch.group;
        String n = ch.name == null ? "" : ch.name;
        String mapped = byKeyword(g);
        if (mapped != null) return mapped;
        mapped = byKeyword(n);
        if (mapped != null) return mapped;
        return G_OTHER;
    }

    private static String byKeyword(String s) {
        if (s == null || s.isEmpty()) return null;
        if (s.contains("CCTV") || s.contains("cctv") || s.contains("央视")) return G_CCTV;
        if (s.contains("卫视")) return G_SAT;
        if (s.contains("电影") || s.contains("CHC") || s.contains("影院") || s.contains("影视")) return G_MOVIE;
        if (s.contains("音乐") || s.contains("MTV")) return G_MUSIC;
        if (s.contains("少儿") || s.contains("儿童") || s.contains("卡通") || s.contains("动漫")) return G_KIDS;
        if (s.contains("体育") || s.contains("足球") || s.contains("篮球")) return G_SPORT;
        if (s.contains("纪录") || s.contains("纪实")) return G_DOC;
        if (s.contains("地方") || s.contains("省市") || s.contains("本地") || s.contains("城市")) return G_LOCAL;
        return null;
    }
}