package com.pandadesk.tvlauncher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 桌面应用列表。
 * 结果带内存缓存：回到桌面（onResume）时不再每次全量查询包管理器，
 * 安装 / 卸载 / 更新应用（App 里注册广播）或隐藏列表变化时自动失效。
 */
public final class AppRepository {

    /** 缓存有效期：即使没收到广播，10 分钟后也重新扫一次，防止个别 ROM 不广播 */
    private static final long TTL_MS = 10 * 60 * 1000L;

    private static final Object LOCK = new Object();
    private static List<AppEntry> cache;
    private static long cacheAt;
    private static String cacheSig = "";

    private AppRepository() {
    }

    /** 读取所有可启动的桌面应用（排除自身与已隐藏应用），优先走缓存 */
    public static List<AppEntry> load(Context context) {
        String sig = signature();
        synchronized (LOCK) {
            if (cache != null && System.currentTimeMillis() - cacheAt < TTL_MS
                    && sig.equals(cacheSig)) {
                return new ArrayList<>(cache);
            }
        }
        List<AppEntry> out = scan(context);
        synchronized (LOCK) {
            cache = out;
            cacheAt = System.currentTimeMillis();
            cacheSig = sig;
        }
        return new ArrayList<>(out);
    }

    /** 强制失效（安装 / 卸载 / 改隐藏列表后调用） */
    public static void invalidate() {
        synchronized (LOCK) {
            cache = null;
            cacheAt = 0;
            cacheSig = "";
        }
    }

    /** 隐藏列表参与缓存签名：改完隐藏设置立刻能看到变化 */
    private static String signature() {
        try {
            List<String> hidden = new ArrayList<>(Config.hiddenApps());
            Collections.sort(hidden);
            return hidden.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static List<AppEntry> scan(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list;
        try {
            list = pm.queryIntentActivities(main, 0);
        } catch (Throwable t) {
            list = new ArrayList<>();
        }
        Set<String> hidden = Config.hiddenApps();
        List<AppEntry> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String self = context.getPackageName();
        for (ResolveInfo ri : list) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null) continue;
            String pkg = ai.packageName;
            if (pkg == null || pkg.equals(self)) continue;
            if (hidden.contains(pkg)) continue;
            if (!seen.add(pkg)) continue;
            try {
                AppEntry e = new AppEntry();
                e.pkg = pkg;
                e.label = String.valueOf(ri.loadLabel(pm));
                e.icon = ri.loadIcon(pm);
                e.intent = new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(new ComponentName(pkg, ai.name))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                out.add(e);
            } catch (Throwable ignored) {
            }
        }
        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(out, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return collator.compare(a.label, b.label);
            }
        });
        return out;
    }
}