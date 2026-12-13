package com.pandadesk.tvlauncher;

public class HistoryItem {
    public long id;
    public int type;
    public String title;
    public String sub;
    public String payload;
    public long ts;

    public String typeLabel() {
        switch (type) {
            case HistoryDb.TYPE_LIVE:
                return "直播";
            case HistoryDb.TYPE_INSTALL:
                return "安装";
            case HistoryDb.TYPE_APP:
            default:
                return "应用";
        }
    }
}