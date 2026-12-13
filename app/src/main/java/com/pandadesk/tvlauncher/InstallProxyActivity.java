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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent intent = getIntent();
        String path = intent == null ? null : intent.getStringExtra(EXTRA_PATH);
        String title = intent == null ? "应用" : intent.getStringExtra(EXTRA_TITLE);
        if (path != null && !path.isEmpty()) {
            ApkInstaller.installFile(this, new File(path), title);
        }
        finish();
    }
}