package com.pandadesk.tvlauncher;

import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class HistoryActivity extends BaseActivity implements HistoryAdapter.Listener {

    private RecyclerView rv;
    private HistoryAdapter adapter;
    private TextView tvSub;
    private View tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_history);
        rv = findViewById(R.id.rv);
        tvSub = findViewById(R.id.tv_sub);
        tvEmpty = findViewById(R.id.tv_empty);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter(this);
        rv.setAdapter(adapter);
        findViewById(R.id.btn_clear).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HistoryDb.get().clear();
                load();
                toast("已清空浏览记录");
            }
        });
        load();
    }

    private void load() {
        List<HistoryItem> data = HistoryDb.get().recent(200);
        adapter.submit(data);
        tvSub.setText(data.isEmpty() ? "" : "共 " + data.size() + " 条");
        tvEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
        rv.setVisibility(data.isEmpty() ? View.GONE : View.VISIBLE);
        if (!data.isEmpty()) rv.requestFocus();
    }

    @Override
    public void onClick(HistoryItem item) {
        if (item.type == HistoryDb.TYPE_LIVE) {
            Intent i = new Intent(this, LiveTvActivity.class)
                    .putExtra(LiveTvActivity.EXTRA_NAME, item.title)
                    .putExtra(LiveTvActivity.EXTRA_URL, item.payload);
            startActivity(i);
            return;
        }
        if (item.type == HistoryDb.TYPE_APP) {
            try {
                Intent i = getPackageManager().getLaunchIntentForPackage(item.payload);
                if (i != null) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    return;
                }
            } catch (Throwable ignored) {
            }
            toast("应用未安装或已被移除");
        }
    }

    @Override
    public void onLongClick(final HistoryItem item) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("删除这条记录？")
                .setMessage(item.title)
                .setPositiveButton("删除", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        HistoryDb.get().remove(item.id);
                        load();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}