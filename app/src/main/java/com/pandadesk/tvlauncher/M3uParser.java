package com.pandadesk.tvlauncher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * M3U / M3U8 播放列表解析器。
 * 兼容 #EXTINF:-1 tvg-logo="" group-title="" , 名称 的常见写法。
 */
public final class M3uParser {

    private static final Map<String, String> GROUP_CN = new HashMap<>();

    static {
        GROUP_CN.put("news", "新闻");
        GROUP_CN.put("general", "综合");
        GROUP_CN.put("sports", "体育");
        GROUP_CN.put("movies", "影视");
        GROUP_CN.put("kids", "少儿");
        GROUP_CN.put("music", "音乐");
        GROUP_CN.put("education", "教育");
        GROUP_CN.put("business", "财经");
        GROUP_CN.put("religious", "宗教");
        GROUP_CN.put("entertainment", "娱乐");
        GROUP_CN.put("documentary", "纪实");
        GROUP_CN.put("lifestyle", "生活");
        GROUP_CN.put("culture", "文化");
        GROUP_CN.put("undefined", "其他");
    }

    /** 中文 / 带 emoji 的分组名归一化（国内聚合源常见 📺央视频道、📡卫视频道 等） */
    private static final String[][] GROUP_CN_RULES = {
            {"央视", "央视"}, {"CCTV", "央视"},
            {"卫视", "卫视"},
            {"港·澳·台", "港澳台"}, {"港澳台", "港澳台"}, {"港台", "港澳台"},
            {"体育", "体育"},
            {"电影", "影视"}, {"影视", "影视"}, {"剧场", "影视"},
            {"少儿", "少儿"}, {"动画", "少儿"}, {"卡通", "少儿"},
            {"纪录", "纪实"}, {"纪实", "纪实"},
            {"音乐", "音乐"}, {"戏曲", "戏曲"}, {"曲艺", "戏曲"},
            {"新闻", "新闻"}, {"综合", "综合"}, {"财经", "财经"},
            {"教育", "教育"}, {"生活", "生活"}, {"购物", "购物"},
            {"4K", "4K"}, {"8K", "4K"}, {"更新时间", ""},
    };

    private M3uParser() {
    }

    public static List<Channel> parse(String text) {
        List<Channel> list = new ArrayList<>();
        if (text == null) return list;
        String[] lines = text.replace("\r", "").split("\n");
        Channel pending = null;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF")) {
                pending = new Channel();
                pending.logo = attr(line, "tvg-logo");
                String group = attr(line, "group-title");
                pending.group = localize(group);
                int comma = line.lastIndexOf(',');
                if (comma >= 0 && comma < line.length() - 1) {
                    pending.name = Channel.pretty(cleanName(line.substring(comma + 1).trim()));
                }
                if (pending.name.isEmpty()) {
                    pending.name = attr(line, "tvg-name");
                }
            } else if (!line.startsWith("#")) {
                if (pending != null && !pending.name.isEmpty()
                        && !pending.group.isEmpty() && !isMetaName(pending.name)) {
                    pending.url = line;
                    if (pending.url.startsWith("http") || pending.url.startsWith("rtmp")
                            || pending.url.startsWith("rtsp") || pending.url.startsWith("udp")
                            || pending.url.startsWith("file")) {
                        list.add(pending);
                    }
                }
                pending = null;
            }
        }
        return list;
    }

    /** 去掉 [Geo-blocked]、[Not 24/7]、(1080p) 这类非频道名标注 */
    private static String cleanName(String raw) {
        if (raw == null) return "";
        String n = raw.replaceAll("\\[[^\\]]*\\]", " ");
        n = n.replaceAll("\\((\\d{3,4}p|\\d+K|Geo-blocked|Not 24/7)\\)", " ");
        n = n.replaceAll("\\s+", " ").trim();
        return n;
    }

    /** 过滤「更新时间」「EPG」这类不是频道的元数据条目 */
    private static boolean isMetaName(String name) {
        String n = name.replace(" ", "");
        if (n.matches("^\\d{4}-\\d{1,2}-\\d{1,2}.*")) return true;
        if (n.matches("^\\d{1,2}:\\d{2}(:\\d{2})?$")) return true;
        String low = n.toLowerCase(Locale.ROOT);
        return low.contains("更新时间") || low.contains("epg") || low.contains("测试");
    }

    private static String attr(String line, String key) {
        String k = key + "=\"";
        int i = line.indexOf(k);
        if (i < 0) return "";
        int start = i + k.length();
        int end = line.indexOf('"', start);
        if (end < 0) return "";
        return line.substring(start, end).trim();
    }

    private static String localize(String group) {
        if (group == null || group.trim().isEmpty()) return "其他";
        String g = group.trim();

        // 1) 英文/复合分类（iptv-org）：Education;Science → 教育/科学
        if (g.indexOf(';') >= 0) {
            StringBuilder sb = new StringBuilder();
            for (String part : g.split(";")) {
                String p = part.trim();
                if (p.isEmpty()) continue;
                String cn = GROUP_CN.get(p.toLowerCase(Locale.ROOT));
                if (cn == null) continue;   // 复合分类里未识别的英文片段直接丢弃
                if (sb.indexOf(cn) >= 0) continue;
                String v = cn;
                if (sb.length() > 0) sb.append('/');
                sb.append(v);
            }
            return sb.length() == 0 ? "其他" : sb.toString();
        }
        String en = GROUP_CN.get(g.toLowerCase(Locale.ROOT));
        if (en != null) return en;

        // 2) 国内聚合源的中文 / 带 emoji 分组
        for (String[] rule : GROUP_CN_RULES) {
            if (g.contains(rule[0])) return rule[1];
        }

        // 3) 剩下的省级/城市台统一归到「地方台」，避免分组条被几十个省刷屏
        String cleaned = g.replaceAll("[^\\u4e00-\\u9fa5A-Za-z0-9]", "")
                .replace("频道", "").replace("IPV4", "").replace("IPV6", "").trim();
        if (cleaned.isEmpty()) return "其他";
        return "地方台";
    }
}
