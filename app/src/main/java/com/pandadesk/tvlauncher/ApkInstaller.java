package com.pandadesk.tvlauncher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;

/**
 * APK 安装：统一处理 FileProvider、未知来源授权与跳转。
 */
public final class ApkInstaller {

    private ApkInstaller() {
    }

    public static void installFile(Context context, File file, String title) {
        if (file == null || !file.exists()) {
            Toast.makeText(context, "安装包不存在：" + title, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            boolean allowed;
            try {
                allowed = context.getPackageManager().canRequestPackageInstalls();
            } catch (Throwable t) {
                allowed = true;
            }
            if (!allowed) {
                Toast.makeText(context, "请允许本应用安装未知来源应用后重试", Toast.LENGTH_LONG).show();
                try {
                    Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                            .setData(Uri.parse("package:" + context.getPackageName()))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(i);
                } catch (Throwable ignored) {
                    try {
                        context.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Throwable ignored2) {
                    }
                }
                return;
            }
        }
        try {
            Uri uri = FileProvider.getUriForFile(context,
                    context.getPackageName() + ".fileprovider", file);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(context, "启动安装失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}