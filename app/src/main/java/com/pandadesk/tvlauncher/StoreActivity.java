package com.pandadesk.tvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 应用下载：支持远程 JSON 应用列表 + 本地 APK 安装。
 * JSON 结构：{"apps":[{"name":"","desc":"","url":"","version":"","size":"","pkg":""}]}
 */
public class StoreActivity extends BaseActivity implements StoreAdapter.Listener {

    private static final int REQ_PICK_APK = 2001;

    private StoreAdapter adapter;
    private TextView tvSub;
    private final List<StoreApp> data = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_store);

        tvSub = findViewById(R.id.tv_sub);
        RecyclerView rv = findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new StoreAdapter(this, "");
        rv.setAdapter(adapter);

        findViewById(R.id.btn_local).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickLocalApk();
            }
        });
        findViewById(R.id.btn_reload).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load(true);
            }
        });
        load(false);
    }

    private void load(final boolean force) {
        tvSub.setText("加载中…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<StoreApp> list = new ArrayList<>();
                String src;
                java.util.List<String> remotes = Config.storeUrls();
                if (!remotes.isEmpty()) {
                    // 多个清单合并展示，按 name+url 去重
                    java.util.Set<String> seen = new java.util.HashSet<>();
                    int okSources = 0;
                    for (String remote : remotes) {
                        List<StoreApp> part = parse(Net.get(remote));
                        if (!part.isEmpty()) okSources++;
                        for (StoreApp a : part) {
                            String key = a.name + "|" + a.url;
                            if (seen.add(key)) list.add(a);
                        }
                    }
                    src = okSources == 0 ? "清单都没拉到内容"
                            : okSources + " 个清单源";
                } else {
                    String text = readAsset("store_apps.json");
                    list = parse(text);
                    src = "内置示例";
                }
                final List<StoreApp> result = list;
                final String source = src;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        data.clear();
                        data.addAll(result);
                        adapter.submit(data);
                        tvSub.setText(data.isEmpty()
                                ? "没有可用条目，可在设置中配置应用列表地址"
                                : "共 " + data.size() + " 个应用 · " + source);
                    }
                });
            }
        }).start();
    }

    private String readAsset(String name) {
        try {
            InputStream in = getAssets().open(name);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) > 0) bos.write(buf, 0, len);
            in.close();
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private List<StoreApp> parse(String json) {
        List<StoreApp> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("apps");
            if (arr == null) arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                StoreApp a = new StoreApp();
                a.name = o.optString("name", "未命名应用");
                a.desc = o.optString("desc", "");
                a.url = o.optString("url", "");
                a.version = o.optString("version", "");
                a.size = o.optString("size", "");
                a.pkg = o.optString("pkg", "");
                a.icon = o.optString("icon", "");
                out.add(a);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    @Override
    public void onClick(StoreApp app) {
        if (app.url == null || app.url.isEmpty()) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("未配置下载地址")
                    .setMessage("当前条目是内置示例（" + app.name + "）。\n\n可以在「功能设置 → 应用市场地址」里填入你自己的应用列表 JSON 地址，也可以用右侧的「本地APK安装」直接安装已经下载好的安装包。")
                    .setPositiveButton("去设置", new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(android.content.DialogInterface dialog, int which) {
                            startActivity(new Intent(StoreActivity.this, SettingsActivity.class));
                        }
                    })
                    .setNegativeButton("知道了", null)
                    .show();
            return;
        }
        if (!app.url.startsWith("http")) {
            toast("下载地址必须是 http/https 链接");
            return;
        }
        long id = Downloader.enqueue(this, app.url, Downloader.safeFileName(app.name + "-" + app.version),
                app.name);
        if (id > 0) {
            toast("已开始下载：" + app.name + "，完成后通知栏点击安装");
            if (app.pkg != null && !app.pkg.isEmpty()) {
                HistoryDb.get().add(HistoryDb.TYPE_INSTALL, app.name, "开始下载", app.url);
            }
        }
    }

    private void pickLocalApk() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/vnd.android.package-archive"});
            startActivityForResult(i, REQ_PICK_APK);
        } catch (Throwable t) {
            toast("本机不支持文件选择，请用 U 盘文件管理器安装");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_APK && resultCode == Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) return;
            try {
                String name = "local.apk";
                Cursor c = getContentResolver().query(uri, null, null, null, null);
                if (c != null) {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (c.moveToFirst() && idx >= 0) name = c.getString(idx);
                    c.close();
                }
                File out = new File(getCacheDir(), Downloader.safeFileName(name));
                InputStream in = getContentResolver().openInputStream(uri);
                FileOutputStream fos = new FileOutputStream(out);
                byte[] buf = new byte[8192];
                int len;
                while (in != null && (len = in.read(buf)) > 0) fos.write(buf, 0, len);
                if (in != null) in.close();
                fos.close();
                HistoryDb.get().add(HistoryDb.TYPE_INSTALL, name, "本地安装", out.getAbsolutePath());
                ApkInstaller.installFile(this, out, name);
            } catch (Throwable t) {
                toast("读取安装包失败：" + t.getMessage());
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}