package com.pandadesk.tvlauncher;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;

import java.util.List;

/**
 * 系统设置跳转：默认桌面、电池优化白名单、自启动管理、应用详情。
 * 各厂商 ROM 的入口差异较大，这里按“能直达就直达，否则退到列表页”的方式处理。
 */
public final class SettingsHelper {

    private SettingsHelper() {
    }

    /** 是否已经是默认桌面 */
    public static boolean isDefaultLauncher(Context context) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = context.getPackageManager()
                    .resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && ri.activityInfo != null
                    && context.getPackageName().equals(ri.activityInfo.packageName);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 拉起系统的“主屏幕应用”选择面板 */
    public static void openHomeSettings(Activity activity) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager) activity.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    Intent i = rm.createRequestRoleIntent(RoleManager.ROLE_HOME);
                    activity.startActivityForResult(i, 1001);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Intent i = new Intent(Settings.ACTION_HOME_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
            return;
        } catch (Throwable ignored) {
        }
        openAppDetails(activity);
    }

    /** 电池优化白名单（Android 6.0+） */
    public static void requestIgnoreBatteryOptimization(Activity activity) {
        try {
            PowerManager pm = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isIgnoringBatteryOptimizations(activity.getPackageName())) {
                Toast.makeText(activity, "已在电池优化白名单中", Toast.LENGTH_SHORT).show();
                openAppDetails(activity);
                return;
            }
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            i.setData(Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(i);
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                activity.startActivity(i);
            } catch (Throwable t2) {
                Toast.makeText(activity, "请在系统设置中手动允许后台运行", Toast.LENGTH_LONG).show();
            }
        }
    }

    /** 应用详情页（多数 ROM 的自启动/后台限制开关都在这附近） */
    public static void openAppDetails(Context context) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:" + context.getPackageName()))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(context, "无法打开应用详情", Toast.LENGTH_SHORT).show();
        }
    }

    /** 尝试直接进入厂商自启动管理页，失败则退到应用详情 */
    public static void openAutoStartManager(Activity activity) {
        String[][] candidates = new String[][]{
                {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
                {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
                {"com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"},
                {"com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"},
                {"com.meizu.safe", "com.meizu.safe.security.SHOW_APPSEC"}
        };
        for (String[] c : candidates) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(c[0], c[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (activity.getPackageManager().resolveActivity(i, 0) != null) {
                    activity.startActivity(i);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        Toast.makeText(activity, "本机未提供自启动管理入口，请在应用详情中允许自启动/后台运行", Toast.LENGTH_LONG).show();
        openAppDetails(activity);
    }
}