package com.pandadesk.tvlauncher;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;

import java.io.File;

/**
 * 统一下载入口（系统 DownloadManager），下载完成后由 DownloadReceiver 提示安装。
 */
public final class Downloader {

    private Downloader() {
    }

    public static File downloadDir(Context c) {
        File dir = c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) dir = new File(c.getFilesDir(), "Download");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static long enqueue(Context c, String url, String fileName, String title) {
        try {
            DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) {
                Toast.makeText(c, "系统下载服务不可用", Toast.LENGTH_SHORT).show();
                return -1;
            }
            File out = new File(downloadDir(c), fileName);
            if (out.exists()) {
                // 覆盖旧包
                out.delete();
            }
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setTitle(title);
            req.setDescription("熊猫TV桌面 · 正在下载");
            req.setMimeType("application/vnd.android.package-archive");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setAllowedOverRoaming(true);
            req.setDestinationInExternalFilesDir(c, Environment.DIRECTORY_DOWNLOADS, fileName);
            long id = dm.enqueue(req);
            Config.putDownload(id, out.getAbsolutePath(), title);
            return id;
        } catch (Throwable t) {
            Toast.makeText(c, "下载失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
            return -1;
        }
    }

    public static String safeFileName(String name) {
        String n = name == null ? "app" : name;
        n = n.replaceAll("[\\\\/:*?\"<>|\\s]", "_");
        if (!n.toLowerCase().endsWith(".apk")) n = n + ".apk";
        return n;
    }
}