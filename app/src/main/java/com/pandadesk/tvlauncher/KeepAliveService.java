package com.pandadesk.tvlauncher;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

/**
 * 常驻前台服务：降低被系统回收的概率（配合电池优化白名单、厂商自启动白名单）。
 *
 * Android 14 起，dataSync 类型的前台服务不允许从 BOOT_COMPLETED 广播里启动，
 * 会在 startForeground 时抛 ForegroundServiceStartNotAllowedException。
 * 本服务只做“让桌面常驻”，因此改用 specialUse 类型：既符合系统分类，
 * 也不受开机场景的限制。
 */
public class KeepAliveService extends Service {

    private static final String CHANNEL_ID = "panda_alive";
    private static final int NOTIFY_ID = 1001;
    private static final long RESTART_DELAY_MS = 3000L;

    public static void start(Context context) {
        try {
            Intent i = new Intent(context, KeepAliveService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(i);
            } else {
                context.startService(i);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void stop(Context context) {
        try {
            context.stopService(new Intent(context, KeepAliveService.class));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (!goForeground()) {
            // 极少数 ROM 连 specialUse 也不放行：直接退出，桌面本身仍可正常使用
            stopSelf();
        }
    }

    /**
     * 前台化。Android 14+ 需要显式声明服务类型，
     * 这里传 SERVICE_TYPE_SPECIAL_USE，与清单里的 foregroundServiceType 保持一致。
     */
    private boolean goForeground() {
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startForeground(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
                return true;
            } catch (Throwable ignored) {
                // 落到下面的兼容分支
            }
        }
        try {
            startForeground(NOTIFY_ID, n);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                    "桌面常驻", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Intent i = new Intent(this, LauncherActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_live)
                .setContentTitle("熊猫TV桌面运行中")
                .setContentText("点击回到桌面")
                .setOngoing(true)
                .setPriority(Notification.PRIORITY_MIN)
                .setContentIntent(pi);
        return b.build();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        if (!Config.keepAlive()) return;
        try {
            Intent restart = new Intent(this, KeepAliveService.class);
            PendingIntent pi = PendingIntent.getService(this, 1, restart,
                    PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (am != null) {
                am.set(AlarmManager.ELAPSED_REALTIME,
                        SystemClock.elapsedRealtime() + RESTART_DELAY_MS, pi);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}