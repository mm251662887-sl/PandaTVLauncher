package com.pandadesk.tvlauncher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.io.File;

/**
 * 下载完成回调：发通知，点击进入安装。
 */
public class DownloadReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        if (!android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) return;
        long id = intent.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, -1);
        if (id <= 0) return;
        String path = Config.downloadPath(id);
        if (path == null || path.isEmpty()) return;
        String title = Config.downloadTitle(id);
        boolean verify = Config.isUpdateDownload(id);
        File file = new File(path);
        if (!file.exists()) {
            Config.removeDownload(id);
            return;
        }
        Config.removeDownload(id);
        notifyInstall(context, file, title, verify);
    }

    private void notifyInstall(Context context, File file, String title, boolean verify) {
        try {
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String channelId = "panda_download";
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(channelId,
                        "下载与安装", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent i = new Intent(context, InstallProxyActivity.class)
                    .putExtra(InstallProxyActivity.EXTRA_PATH, file.getAbsolutePath())
                    .putExtra(InstallProxyActivity.EXTRA_TITLE, title)
                    .putExtra(InstallProxyActivity.EXTRA_VERIFY, verify)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(context, (int) (System.currentTimeMillis() % 10000),
                    i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, channelId)
                    : new Notification.Builder(context);
            b.setSmallIcon(R.drawable.ic_store)
                    .setContentTitle("下载完成 · " + title)
                    .setContentText(verify ? "点击安装（将校验签名）" : "点击安装")
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify((int) (System.currentTimeMillis() % 10000), b.build());
        } catch (Throwable ignored) {
        }
    }
}