package com.pandadesk.tvlauncher;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

/**
 * 应用入口。负责初始化全局配置、本地数据库与崩溃捕获。
 */
public class App extends Application {

    private static App instance;

    /** 安装 / 卸载 / 更新应用后，桌面应用列表缓存立即失效 */
    private final BroadcastReceiver packageWatcher = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            AppRepository.invalidate();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        Config.init(this);
        HistoryDb.init(this);
        // 崩溃日志要在其它初始化之前装上，才能抓到初始化阶段的异常
        CrashHandler.install();
        registerPackageWatcher();
    }

    private void registerPackageWatcher() {
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_PACKAGE_ADDED);
            f.addAction(Intent.ACTION_PACKAGE_REMOVED);
            f.addAction(Intent.ACTION_PACKAGE_REPLACED);
            f.addAction(Intent.ACTION_PACKAGE_CHANGED);
            f.addDataScheme("package");
            registerReceiver(packageWatcher, f);
        } catch (Throwable ignored) {
        }
    }

    public static App get() {
        return instance;
    }

    public static Context ctx() {
        return instance.getApplicationContext();
    }
}