package com.pandadesk.tvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import java.io.File;

/**
 * 透明中转页：从通知点击进入时执行 APK 安装。
 */
public class InstallProxyActivity extends Activity {

    public static final String EXTRA_PATH = "extra_path";
    public static final String EXTRA_TITLE = "extra_title";
    /** true = 来自应用内更新，装之前校验包名与签名 */
    public static final String EXTRA_VERIFY = "extra_verify";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent intent = getIntent();
        String path = intent == null ? null : intent.getStringExtra(EXTRA_PATH);
        String title = intent == null ? "应用" : intent.getStringExtra(EXTRA_TITLE);
        boolean verify = intent != null && intent.getBooleanExtra(EXTRA_VERIFY, false);
        if (path != null && !path.isEmpty()) {
            File apk = new File(path);
            if (verify) {
                String problem = ApkVerify.check(this, apk);
                if (problem != null) {
                    apk.delete();
                    new android.app.AlertDialog.Builder(this)
                            .setTitle("更新包未通过校验")
                            .setMessage(problem + "\n\n可疑安装包已删除。请到 GitHub Releases 手动下载最新版本。")
                            .setPositiveButton("知道了", null)
                            .show();
                    return;   // 不 finish，让对话框留在前台
                }
            }
            ApkInstaller.installFile(this, apk, title);
        }
        finish();
    }
}