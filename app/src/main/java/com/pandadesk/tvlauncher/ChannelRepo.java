package com.pandadesk.tvlauncher;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 频道数据仓库：支持配置多个直播源，合并去重后同一频道的多个地址作为备用源。
 */
public final class ChannelRepo {

    private static final long EXPIRE_MS = 12 * 60 * 60 * 1000L; // 12 小时

    /** 合并结果的解析缓存：源文件没变就直接复用，不再每次重解析 700+ 频道 */
    private static final Object CACHE_LOCK = new Object();
    private static List<Channel> cacheList;
    private static String cacheSig;

    private ChannelRepo() {
    }

    public static File cacheFile(Context c, int index) {
        return new File(c.getFilesDir(), "channels_" + index + ".m3u");
    }

    public static long lastUpdate(Context c) {
        long max = 0;
        List<String> urls = Config.channelUrls();
        for (int i = 0; i < Math.max(1, urls.size()); i++) {
            File f = cacheFile(c, i);
            if (f.exists()) max = Math.max(max, f.lastModified());
        }
        return max;
    }

    public static boolean cacheExpired(Context c) {
        return System.currentTimeMillis() - lastUpdate(c) > EXPIRE_MS;
    }

    public static List<Channel> load(Context c) {
        String sig = signature(c);
        synchronized (CACHE_LOCK) {
            if (cacheList != null && sig.equals(cacheSig)) return copyOf(cacheList);
        }
        List<Channel> merged = arrange(loadFromDisk(c));
        synchronized (CACHE_LOCK) {
            cacheList = merged;
            cacheSig = sig;
        }
        return copyOf(merged);
    }

    /** 源文件或源地址有变化就重建（文件名 + 大小 + 修改时间足够判断） */
    private static String signature(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append(Config.channelUrls());
        List<String> urls = Config.channelUrls();
        appendSig(sb, SourceRepo.cacheFile(c, SourceRepo.FILE_UDP));
        appendSig(sb, SourceRepo.cacheFile(c, SourceRepo.FILE_OFFICIAL));
        for (int i = 0; i < urls.size(); i++) appendSig(sb, cacheFile(c, i));
        return sb.toString();
    }

    private static void appendSig(StringBuilder sb, File f) {
        sb.append('|').append(f == null ? "-" : f.getName()).append(':');
        if (f != null && f.exists()) {
            sb.append(f.length()).append('@').append(f.lastModified());
        } else {
            sb.append('-');
        }
    }

    /** 返回深拷贝：外部改动频道对象不会污染缓存 */
    private static List<Channel> copyOf(List<Channel> src) {
        List<Channel> out = new ArrayList<>(src.size());
        for (Channel s : src) {
            Channel ch = new Channel();
            ch.name = s.name;
            ch.url = s.url;
            ch.group = s.group;
            ch.logo = s.logo;
            ch.no = s.no;
            ch.ord = s.ord;
            ch.extra.addAll(s.extra);
            out.add(ch);
        }
        return out;
    }

    /** 清掉解析缓存（刷新源之后调用，也可以直接依赖签名变化） */
    public static void invalidate() {
        synchronized (CACHE_LOCK) {
            cacheList = null;
            cacheSig = null;
        }
    }

    /**
     * 按内置频道目录重排：
     * · 目录里的频道一定会有——源里有就用源的地址，没有就生成「暂无信号源」的占位；
     * · 目录外的频道按关键词归类后追加在后面，不会丢；
     * · 最后按「分类固定顺序 → 目录位次 → 名称」排序。
     */
    private static List<Channel> arrange(List<Channel> parsed) {
        java.util.Map<String, Channel> idx = new java.util.HashMap<>();
        for (Channel ch : parsed) {
            if (ch == null || ch.name == null || ch.name.isEmpty()) continue;
            String key = ChannelCatalog.matchKey(ch.name);
            if (key.isEmpty()) continue;
            Channel exist = idx.get(key);
            if (exist == null) {
                ch.name = Channel.pretty(ch.name);
                idx.put(key, ch);
            } else if (!ch.noSource() && !exist.url.equals(ch.url) && !exist.extra.contains(ch.url)
                    && exist.extra.size() < 9) {
                exist.extra.add(ch.url);
                if (exist.logo.isEmpty()) exist.logo = ch.logo;
            }
        }

        List<Channel> out = new ArrayList<>();
        java.util.Set<String> used = new java.util.HashSet<>();
        List<ChannelCatalog.Entry> entries = ChannelCatalog.entries();
        for (int i = 0; i < entries.size(); i++) {
            ChannelCatalog.Entry e = entries.get(i);
            Channel hit = idx.get(e.key);
            if (hit != null) {
                used.add(e.key);
                hit.name = e.name;
                hit.group = e.group;
                hit.ord = i;
                out.add(hit);
            } else {
                // 源里暂时没有：占位，保证列表不缺台，补源后自动填上
                Channel ph = new Channel();
                ph.name = e.name;
                ph.group = e.group;
                ph.ord = i;
                out.add(ph);
            }
        }

        int extra = 0;
        for (java.util.Map.Entry<String, Channel> en : idx.entrySet()) {
            if (used.contains(en.getKey())) continue;
            Channel ch = en.getValue();
            ch.group = ChannelCatalog.groupFor(ch);
            ch.ord = 9000 + extra++;
            out.add(ch);
        }

        java.util.Collections.sort(out, new java.util.Comparator<Channel>() {
            @Override
            public int compare(Channel a, Channel b) {
                int ra = ChannelCatalog.groupRank(a.group);
                int rb = ChannelCatalog.groupRank(b.group);
                if (ra != rb) return ra - rb;
                if (a.ord != b.ord) return a.ord - b.ord;
                return a.name.compareTo(b.name);
            }
        });
        return out;
    }

    private static List<Channel> loadFromDisk(Context c) {
        Map<String, Channel> index = new LinkedHashMap<>();
        List<Channel> merged = new ArrayList<>();
        // 家庭组播与官方清单优先级最高：同频道就用手里的干净源打头
        merge(index, merged, M3uParser.parse(
                SourceRepo.readFile(SourceRepo.cacheFile(c, SourceRepo.FILE_UDP))));
        merge(index, merged, M3uParser.parse(
                SourceRepo.readFile(SourceRepo.cacheFile(c, SourceRepo.FILE_OFFICIAL))));
        // 内置精选源排在用户自有源之后、在线源之前：里面是逐条实测能连的地址，
        // 保证「打开就有台可看」，在线源命中同频道时进 extra，播放失败自动换源
        merge(index, merged, M3uParser.parse(readAsset(c, "default_channels.m3u")));
        List<String> urls = Config.channelUrls();
        for (int i = 0; i < urls.size(); i++) {
            merge(index, merged, M3uParser.parse(readFile(cacheFile(c, i))));
        }
        if (merged.isEmpty()) merged = demo();
        return merged;
    }

    private static void merge(Map<String, Channel> index, List<Channel> out, List<Channel> incoming) {
        for (Channel ch : incoming) {
            if (ch.name == null || ch.name.isEmpty()) continue;
            String key = ch.key();
            if (key.isEmpty()) continue;
            Channel exist = index.get(key);
            if (exist == null) {
                index.put(key, ch);
                out.add(ch);
            } else {
                // 同一频道在不同源里的其他线路全部收集起来，播放失败时逐条换
                if (!exist.url.equals(ch.url) && !exist.extra.contains(ch.url)
                        && exist.extra.size() < 9) {
                    exist.extra.add(ch.url);
                }
                if (exist.logo.isEmpty() && !ch.logo.isEmpty()) exist.logo = ch.logo;
                if (exist.group.equals("其他") && !ch.group.equals("其他")) {
                    exist.group = ch.group;
                }
            }
        }
    }

    /** GitHub raw 在部分地区被墙，失败时自动走镜像 */
    private static final String[] MIRRORS = {
            "https://gh-proxy.com/",
            "https://ghfast.top/",
            "https://ghproxy.net/"
    };

    private static String download(String url) {
        String text = Net.get(url, 12000, 30000);
        if (text != null && text.contains("#EXTINF")) return text;
        if (url.contains("raw.githubusercontent.com") || url.contains("github.com")) {
            String bare = url.replaceFirst("^https?://", "");
            for (String m : MIRRORS) {
                String t = Net.get(m + bare, 12000, 30000);
                if (t != null && t.contains("#EXTINF")) return t;
            }
        }
        return null;
    }

    /**
     * 逐个源下载并写入缓存。返回成功源数量；0 表示全部失败（此时保留旧缓存）。
     */
    public static int refresh(Context c) {
        List<String> urls = Config.channelUrls();
        int ok = 0;
        for (int i = 0; i < urls.size(); i++) {
            if (refreshOne(c, urls.get(i), i)) ok++;
        }
        // 清理不再使用的旧缓存
        for (int i = urls.size(); i < urls.size() + 6; i++) {
            File old = cacheFile(c, i);
            if (old.exists()) old.delete();
        }
        // 源变了，解析缓存作废
        invalidate();
        return ok;
    }

    private static boolean refreshOne(Context c, String url, int index) {
        String text;
        if (url.startsWith("file://")) {
            text = readFile(new File(url.substring(7)));
        } else if (!url.startsWith("http")) {
            text = readFile(new File(url));
        } else {
            text = download(url);
        }
        if (text == null) return false;
        List<Channel> parsed = M3uParser.parse(text);
        if (parsed.isEmpty()) return false;
        File tmp = new File(c.getFilesDir(), "channels_" + index + ".m3u.tmp");
        try {
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(text.getBytes("UTF-8"));
            fos.flush();
            fos.close();
            File target = cacheFile(c, index);
            if (target.exists()) target.delete();
            return tmp.renameTo(target);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 缓存过期时在后台刷新，失败静默保留旧数据 */
    public static void refreshIfNeeded(Context c) {
        if (!cacheExpired(c)) return;
        refresh(c);
    }

    private static String readAsset(Context c, String name) {
        try {
            InputStream in = c.getAssets().open(name);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) bos.write(buf, 0, len);
            in.close();
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private static String readFile(File f) {
        if (f == null || !f.exists()) return null;
        try {
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) bos.write(buf, 0, len);
            in.close();
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private static List<Channel> demo() {
        List<Channel> list = new ArrayList<>();
        Channel a = new Channel();
        a.name = "演示频道 · 高清";
        a.group = "其他";
        a.url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8";
        list.add(a);
        return list;
    }
}