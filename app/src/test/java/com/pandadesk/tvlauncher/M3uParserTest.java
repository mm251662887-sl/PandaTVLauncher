package com.pandadesk.tvlauncher;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 播放列表解析：m3u 与 TXT 两种格式，以及脏数据容错 */
public class M3uParserTest {

    @Test
    public void parsesBasicM3u() {
        String text = "#EXTM3U\n"
                + "#EXTINF:-1 tvg-logo=\"http://a/1.png\" group-title=\"央视\",CCTV-1 综合\n"
                + "http://example.com/cctv1.m3u8\n"
                + "#EXTINF:-1 group-title=\"卫视\",湖南卫视 HD\n"
                + "http://example.com/hunan.m3u8\n";
        List<Channel> list = M3uParser.parse(text);
        assertEquals(2, list.size());
        assertEquals("央视", list.get(0).group);
        assertEquals("http://example.com/cctv1.m3u8", list.get(0).url);
        assertEquals("http://a/1.png", list.get(0).logo);
        assertEquals("卫视", list.get(1).group);
        // 「湖南卫视 HD」去噪后仍归到同一个频道键
        assertEquals("湖南卫视", Channel.normName(list.get(1).name));
    }

    @Test
    public void skipsNonStreamLinesAndBrokenEntries() {
        String text = "#EXTM3U\n"
                + "#EXTINF:-1 group-title=\"央视\",\n"          // 空名字
                + "http://example.com/x.m3u8\n"
                + "#EXTINF:-1 group-title=\"央视\",正常台\n"
                + "#EXTVLCOPT:network-caching=1000\n"          // 中间插指令
                + "http://example.com/ok.m3u8\n"
                + "#EXTINF:-1 group-title=\"央视\",坏协议\n"
                + "javascript:alert(1)\n";
        List<Channel> list = M3uParser.parse(text);
        assertEquals(1, list.size());
        assertEquals("正常台", list.get(0).name);
    }

    @Test
    public void parsesTxtWithGenreGroups() {
        String text = "🇨🇳央视,#genre#\n"
                + "CCTV-1,http://a.com/1.m3u8\n"
                + "CCTV-2,http://a.com/2.m3u8\n"
                + "🇨🇳卫视,#genre#\n"
                + "浙江卫视,http://a.com/zj.m3u8\n";
        List<Channel> list = M3uParser.parse(text);
        assertEquals(3, list.size());
        assertEquals("央视", list.get(0).group);
        assertEquals("卫视", list.get(2).group);
    }

    @Test
    public void ignoresMetaRows() {
        String text = "# 更新时间,#genre#\n"
                + "2026-12-14 08:00:00,http://a.com/t.m3u8\n"
                + "测试台,http://a.com/t2.m3u8\n"
                + "CCTV-5,http://a.com/5.m3u8\n";
        List<Channel> list = M3uParser.parse(text);
        assertEquals(1, list.size());
        assertEquals("CCTV-5", list.get(0).name);
    }

    @Test
    public void toleratesGarbage() {
        assertTrue(M3uParser.parse(null).isEmpty());
        assertTrue(M3uParser.parse("").isEmpty());
        assertTrue(M3uParser.parse("随便一段文字").isEmpty());
    }
}
