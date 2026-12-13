package com.pandadesk.tvlauncher;

/**
 * 本地媒体条目：既表示目录，也表示视频/音频文件。
 */
public class MediaEntry {

    public static final int TYPE_DIR = 0;
    public static final int TYPE_VIDEO = 1;
    public static final int TYPE_AUDIO = 2;

    public int type = TYPE_DIR;
    public String name = "";
    public String subtitle = "";
    /** 播放地址：file:// 或 content:// */
    public String uri = "";
    /** 目录或文件的绝对路径（MediaStore 条目可能为空） */
    public String path = "";
    public long size = 0;
    public long durationMs = 0;

    public boolean isDir() {
        return type == TYPE_DIR;
    }
}