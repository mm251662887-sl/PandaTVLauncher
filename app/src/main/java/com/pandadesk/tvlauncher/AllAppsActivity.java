package com.pandadesk.tvlauncher;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class AllAppsActivity extends BaseActivity implements AppAdapter.Callback {

    private AppAdapter adapter;
    private TextView tvCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_allapps);
        tvCount = findViewById(R.id.tv_count);
        RecyclerView rv = findViewById(R.id.rv);
        rv.setLayoutManager(new GridLayoutManager(this, Config.gridCols()));
        adapter = new AppAdapter(this);
        rv.setAdapter(adapter);
        load();
    }

    private void load() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> apps = AppRepository.load(AllAppsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        adapter.submit(apps);
                        tvCount.setText("共 " + apps.size() + " 个应用");
                    }
                });
            }
        }).start();
    }

    @Override
    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onClick(AppEntry entry, View view) {
        AppActions.launch(this, entry);
    }

    @Override
    public void onLongClick(AppEntry entry, View view) {
        AppActions.showMenu(this, entry, new Runnable() {
            @Override
            public void run() {
                load();
            }
        });
    }
}