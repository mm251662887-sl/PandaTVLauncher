package com.pandadesk.tvlauncher;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 信号源仓库：三种获取方式落地到这里。
 * 1) 官方清单：定时/手动下载 m3u，探活后写入 official.m3u，直播加载时优先合并；
 * 2) 家庭组播：把 udpxy 地址 + 组播列表拼成 http 直播地址，探活后写入 udpxy.m3u；
 * 3) 商店清单：多条 JSON 地址由 StoreActivity 合并展示。
 */
public final class SourceRepo {

    public static final String FILE_OFFICIAL = "official.m3u";
    public static final String FILE_UDP = "udpxy.m3u";

    private static final String[] MIRRORS = {
            "https://gh-proxy.com/",
            "https://ghfast.top/",
            "https://ghproxy.net/"
    };

    private SourceRepo() {
    }

    public static File cacheFile(Context c, String name) {
        return new File(c.getFilesDir(), name);
    }

    // ---------------- 官方清单 ----------------

    /** 下载并保存官方清单，返回收录频道数；0 表示全部失败 */
    public static int refreshOfficial(Context c, boolean probe) {
        List<String> urls = Config.officialUrls();
        List<Channel> all = new ArrayList<>();
        for (String url : urls) {
            String text = download(url);
            if (text == null) continue;
            all.addAll(M3uParser.parse(text));
        }
        if (all.isEmpty()) return 0;

        if (probe) {
            all = probeChannels(all);
        }
        String m3u = buildM3u(all);
        if (writeFile(cacheFile(c, FILE_OFFICIAL), m3u)) {
            Config.setOfficialLast(System.currentTimeMillis());
            Config.setOfficialCount(all.size());
            return all.size();
        }
        return 0;
    }

    /** 启动时按需自动更新：开启开关且超过 24 小时没更新 */
    public static void autoRefreshIfNeeded(Context c) {
        if (!Config.officialAuto()) return;
        if (System.currentTimeMillis() - Config.officialLast() < 24 * 60 * 60 * 1000L) return;
        refreshOfficial(c, false);
    }

    // ---------------- 家庭组播（udpxy） ----------------

    /**
     * 把「udp://@239.1.1.1:1234」这类组播地址转成 udpxy 的 http 地址。
     * host 形如 192.168.1.1:4022，也接受带 http:// 前缀。
     */
    public static String toHttp(String host, String multicast) {
        if (host == null || multicast == null) return "";
        String h = host.trim().replace("http://", "").replace("https://", "");
        if (h.endsWith("/")) h = h.substring(0, h.length() - 1);
        String m = multicast.trim();
        m = m.replace("udp://@", "").replace("udp://", "").replace("rtp://@", "").replace("rtp://", "");
        if (h.isEmpty() || m.isEmpty()) return "";
        return "http://" + h + "/udp/" + m;
    }

    /** 解析用户粘贴的列表：每行「频道名,udp://@239.0.0.1:1234」或只有地址 */
    public static List<Channel> parseUdpList(String host, String raw) {
        List<Channel> list = new ArrayList<>();
        if (raw == null) return list;
        for (String line : raw.split("\\r?\\n")) {
            String s = line == null ? "" : line.trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            String name;
            String source;
            int comma = s.indexOf(',');
            if (comma > 0) {
                name = s.substring(0, comma).trim();
                source = s.substring(comma + 1).trim();
            } else {
                name = s;
                source = s;
            }
            String httpUrl = toHttp(host, source);
            if (httpUrl.isEmpty()) continue;
            Channel ch = new Channel();
            ch.name = name.isEmpty() ? source : name;
            ch.url = httpUrl;
            ch.group = "家庭组播";
            list.add(ch);
        }
        return list;
    }

    /** 生成并探活组播清单，返回可用频道数 */
    public static int buildUdp(Context c) {
        List<Channel> list = parseUdpList(Config.udpxyHost(), Config.udpxyList());
        if (list.isEmpty()) return 0;
        List<Channel> alive = probeChannels(list);
        List<Channel> use = alive.isEmpty() ? list : alive;
        if (!writeFile(cacheFile(c, FILE_UDP), buildM3u(use))) return 0;
        Config.setUdpxyCount(use.size());
        return use.size();
    }

    // ---------------- 探活 ----------------

    private static List<Channel> probeChannels(List<Channel> input) {
        final List<Channel> result = java.util.Collections.synchronizedList(new ArrayList<Channel>());
        ExecutorService pool = Executors.newFixedThreadPool(8);
        int limit = Math.min(input.size(), 400);
        final AtomicInteger done = new AtomicInteger();
        for (int i = 0; i < limit; i++) {
            final Channel ch = input.get(i);
            pool.execute(new Runnable() {
                @Override
                public void run() {
                    if (alive(ch.url)) result.add(ch);
                    done.incrementAndGet();
                }
            });
        }
        pool.shutdown();
        try {
            pool.awaitTermination(90, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
        }
        return result;
    }

    private static boolean alive(String url) {
        if (url == null || url.isEmpty()) return false;
        String head = Net.get(url, 2500, 2500);
        // 只要拿到内容（哪怕是切片索引）就算活；Net 对非 2xx 返回 null
        return head != null && !head.isEmpty();
    }

    // ---------------- 工具 ----------------

    public static String buildM3u(List<Channel> list) {
        StringBuilder sb = new StringBuilder();
        sb.append("#EXTM3U\n");
        for (Channel ch : list) {
            if (ch == null || ch.url == null || ch.url.isEmpty()) continue;
            sb.append("#EXTINF:-1 group-title=\"").append(ch.group == null ? "其他" : ch.group)
                    .append("\",").append(ch.name).append("\n");
            sb.append(ch.url).append("\n");
        }
        return sb.toString();
    }

    private static String download(String url) {
        if (url == null || url.isEmpty()) return null;
        String text = Net.get(url, 10000, 25000);
        if (text != null && text.contains("#EXTINF")) return text;
        if (url.contains("raw.githubusercontent.com") || url.contains("github.com")) {
            String bare = url.replaceFirst("^https?://", "");
            for (String m : MIRRORS) {
                String t = Net.get(m + bare, 10000, 25000);
                if (t != null && t.contains("#EXTINF")) return t;
            }
        }
        return null;
    }

    private static boolean writeFile(File f, String text) {
        try {
            File tmp = new File(f.getAbsolutePath() + ".tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(text.getBytes("UTF-8"));
            fos.flush();
            fos.close();
            if (f.exists()) f.delete();
            return tmp.renameTo(f);
        } catch (Throwable t) {
            return false;
        }
    }

    public static String readFile(File f) {
        if (f == null || !f.exists()) return null;
        try {
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                bos.write(buf, 0, len);
            }
            in.close();
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    public static void clear(Context c) {
        File a = cacheFile(c, FILE_OFFICIAL);
        if (a.exists()) a.delete();
        File b = cacheFile(c, FILE_UDP);
        if (b.exists()) b.delete();
        Config.setOfficialCount(0);
        Config.setOfficialLast(0);
        Config.setUdpxyCount(0);
    }
}