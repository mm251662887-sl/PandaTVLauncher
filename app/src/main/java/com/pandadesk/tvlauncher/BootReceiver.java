package com.pandadesk.tvlauncher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 开机 / 系统升级完成后自动拉起桌面。
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        if (!Config.autoStart()) return;
        try {
            // 开启「开机直接看电视」时跳过桌面，直接进直播页
            boolean toLive = Config.bootToLive();
            Intent launch = new Intent(context, toLive ? LiveTvActivity.class : LauncherActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (toLive) launch.putExtra(LiveTvActivity.EXTRA_FROM_BOOT, true);
            context.startActivity(launch);
        } catch (Throwable ignored) {
        }
        if (Config.keepAlive()) {
            KeepAliveService.start(context);
        }
    }
}