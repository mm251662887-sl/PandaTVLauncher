package com.pandadesk.tvlauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 频道名归一化与目录匹配：各种写法必须落到同一个台 */
public class ChannelCatalogTest {

    @Test
    public void normNameStripsNoiseOnly() {
        // normName 只做去噪，不负责把「综合」这类后缀抹掉——合并交给 matchKey
        assertEquals("CCTV1", Channel.normName("CCTV-1 [Not 24/7]"));
        assertEquals("CCTV1", Channel.normName("cctv1高清"));
        assertEquals("CCTV1综合", Channel.normName("CCTV-1 综合"));
        assertEquals("CCTV1", ChannelCatalog.matchKey("CCTV-1 综合"));
        assertEquals("CCTV1", ChannelCatalog.matchKey("CCTV-1"));
        assertEquals("CCTV1", ChannelCatalog.matchKey("CCTV1高清"));
        assertEquals("CCTV5+", ChannelCatalog.matchKey("CCTV-5+ 体育赛事"));
    }

    @Test
    public void cctv4RegionalSplit() {
        assertEquals("CCTV4EU", ChannelCatalog.matchKey("CCTV-4 欧洲"));
        assertEquals("CCTV4AM", ChannelCatalog.matchKey("CCTV4 美洲版"));
        assertEquals("CCTV4", ChannelCatalog.matchKey("CCTV-4 中文国际"));
    }

    @Test
    public void satelliteKeysAreStable() {
        assertEquals("湖南卫视", ChannelCatalog.matchKey("湖南卫视 HD"));
        assertEquals("湖南卫视", ChannelCatalog.matchKey("湖南卫视"));
        assertEquals("东南卫视", ChannelCatalog.matchKey("东南卫视"));
    }

    @Test
    public void catalogHasNoDuplicateKeys() {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (ChannelCatalog.Entry e : ChannelCatalog.entries()) {
            assertTrue("重复的目录项: " + e.name, keys.add(e.key));
        }
        assertTrue(ChannelCatalog.entries().size() >= 60);
    }

    @Test
    public void prettyFormatsCctvOnly() {
        assertEquals("CCTV-1", Channel.pretty("CCTV1"));
        assertEquals("CCTV-5+", Channel.pretty("cctv-5+"));
        assertEquals("湖南卫视", Channel.pretty("湖南卫视"));
    }

    @Test
    public void allUrlsPrefersHttps() {
        Channel ch = new Channel();
        ch.url = "http://a/1.m3u8";
        ch.extra.add("https://a/2.m3u8");
        ch.extra.add("http://a/1.m3u8");
        assertEquals(2, ch.allUrls().size());
        assertTrue(ch.allUrls().get(0).startsWith("https://"));
    }
}
