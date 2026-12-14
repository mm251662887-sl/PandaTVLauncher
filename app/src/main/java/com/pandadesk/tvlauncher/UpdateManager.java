package com.pandadesk.tvlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

import org.json.JSONObject;

/**
 * 版本更新检查。
 * 更新 JSON 结构：{"versionCode":2,"versionName":"1.1.0","apkUrl":"https://.../app.apk","changelog":"..."}
 */
public final class UpdateManager {

    private UpdateManager() {
    }

    public static void check(final Activity activity, final boolean silent) {
        final String url = Config.updateUrl();
        if (url.isEmpty()) {
            if (!silent) {
                new AlertDialog.Builder(activity)
                        .setTitle("未配置更新地址")
                        .setMessage("在「功能设置 → 更新地址」中填入版本 JSON 地址后，即可一键检测新版本并下载安装。\n\n" +
                                "示例：\nhttps://your-domain.com/pandatv/version.json")
                        .setPositiveButton("去填写", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                activity.startActivity(new android.content.Intent(activity,
                                        SettingsActivity.class));
                            }
                        })
                        .setNegativeButton("关闭", null)
                        .show();
            }
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String text = Net.get(url);
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        handleResult(activity, text, silent);
                    }
                });
            }
        }).start();
    }

    private static void handleResult(final Activity activity, String text, boolean silent) {
        if (text == null) {
            if (!silent) show(activity, "检查失败", "无法连接更新服务器，请检查网络或地址。");
            return;
        }
        int remoteCode;
        String remoteName = "";
        String apkUrl = "";
        String changelog = "";
        try {
            JSONObject o = new JSONObject(text);
            remoteCode = o.optInt("versionCode", 0);
            remoteName = o.optString("versionName", "");
            apkUrl = o.optString("apkUrl", "");
            changelog = o.optString("changelog", "");
        } catch (Throwable t) {
            if (!silent) show(activity, "检查失败", "更新信息格式不正确。");
            return;
        }
        if (remoteCode <= BuildConfig.VERSION_CODE) {
            if (!silent) show(activity, "已是最新版本",
                    "当前版本 v" + BuildConfig.VERSION_NAME + "\n最新版本 v" + remoteName);
            return;
        }
        if (apkUrl.isEmpty()) {
            show(activity, "发现新版本", "新版本 v" + remoteName + "，但未提供下载地址。");
            return;
        }
        final String finalApk = apkUrl;
        final String finalName = remoteName;
        final boolean insecure = !apkUrl.toLowerCase(java.util.Locale.ROOT).startsWith("https://");
        new AlertDialog.Builder(activity)
                .setTitle("发现新版本 v" + remoteName)
                .setMessage((changelog.isEmpty() ? "有新版本可用，是否立即下载？" : changelog)
                        + (insecure ? "\n\n注意：更新地址不是 HTTPS，传输过程可能被篡改（安装前仍会校验签名）。" : ""))
                .setPositiveButton("立即下载", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        long id = Downloader.enqueue(activity, finalApk,
                                Downloader.safeFileName("PandaTVLauncher-" + finalName), "熊猫TV桌面");
                        if (id > 0) Config.markUpdateDownload(id);
                        android.widget.Toast.makeText(activity,
                                "已开始下载，完成后在通知栏点击安装", android.widget.Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("稍后", null)
                .show();
    }

    private static void show(Activity activity, String title, String msg) {
        new AlertDialog.Builder(activity).setTitle(title).setMessage(msg)
                .setPositiveButton("好的", null).show();
    }
}