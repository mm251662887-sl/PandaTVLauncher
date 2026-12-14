package com.pandadesk.tvlauncher;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class LauncherActivity extends BaseActivity implements AppAdapter.Callback {

    private TextView tvClock;
    private TextView tvGreeting;
    private TextView tvWeatherDesc;
    private TextView tvWeatherTemp;
    private TextView tvWeatherRange;
    private ImageView ivWeather;
    private boolean weatherLoading;
    private TextView tvDate;
    private TextView tvNet;
    private TextView tvAppCount;
    private RecyclerView rvApps;
    private AppAdapter adapter;
    private ImageView ivWallpaper;
    private View vScrim;

    /** 空闲进入屏保 */
    private final Handler idleHandler = new Handler(Looper.getMainLooper());
    private final Runnable idleTask = new Runnable() {
        @Override
        public void run() {
            if (isFinishing()) return;
            try {
                startActivity(new Intent(LauncherActivity.this, ScreensaverActivity.class));
            } catch (Throwable ignored) {
            }
        }
    };

    /**
     * 列数规则：竖屏 4 列、横屏 6 列（电视/盒子横屏统一 6 列）。
     * 极窄屏（每格不足 84dp）时才再降列，避免图标被压扁。
     */
    private int adaptiveCols() {
        boolean landscape = getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int cols = landscape ? 6 : 4;
        float widthDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        while (cols > 3 && widthDp / cols < 84f) cols--;
        return cols;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateStatus();
            handler.postDelayed(this, 15000);
        }
    };

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // 旋转屏幕后按新的方向重新计算列数（竖屏 4 列 / 横屏 6 列）
        if (rvApps != null && rvApps.getLayoutManager() instanceof GridLayoutManager) {
            ((GridLayoutManager) rvApps.getLayoutManager()).setSpanCount(adaptiveCols());
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_launcher);

        tvClock = findViewById(R.id.tv_clock);
        tvGreeting = findViewById(R.id.tv_greeting);
        tvWeatherDesc = findViewById(R.id.tv_weather_desc);
        tvWeatherTemp = findViewById(R.id.tv_weather_temp);
        tvWeatherRange = findViewById(R.id.tv_weather_range);
        ivWeather = findViewById(R.id.iv_weather);
        tvDate = findViewById(R.id.tv_date);
        tvNet = findViewById(R.id.tv_net);
        tvAppCount = findViewById(R.id.tv_app_count);
        rvApps = findViewById(R.id.rv_apps);
        ivWallpaper = findViewById(R.id.iv_wallpaper);
        vScrim = findViewById(R.id.v_wallpaper_scrim);
        applyWallpaper();

        // 窄屏（手机竖屏）隐藏日期，避免顶栏挤在一起
        float wDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        if (wDp < 600f && tvDate != null) tvDate.setVisibility(View.GONE);
        layoutTiles();

        rvApps.setLayoutManager(new GridLayoutManager(this, adaptiveCols()));
        rvApps.setHasFixedSize(true);
        adapter = new AppAdapter(this);
        rvApps.setAdapter(adapter);

        View tileLive = findViewById(R.id.tile_live);
        View tileMedia = findViewById(R.id.tile_media);
        View tileStore = findViewById(R.id.tile_store);
        View tileHistory = findViewById(R.id.tile_history);
        View tileSettings = findViewById(R.id.tile_settings);
        View tileSource = findViewById(R.id.tile_source);
        View tileTransfer = findViewById(R.id.tile_transfer);
        View btnAll = findViewById(R.id.btn_all_apps);

        UiUtil.focusScale(tileLive);
        UiUtil.focusScale(tileMedia);
        UiUtil.focusScale(tileStore);
        UiUtil.focusScale(tileHistory);
        UiUtil.focusScale(tileSettings);
        UiUtil.focusScale(tileSource);
        UiUtil.focusScale(tileTransfer);
        UiUtil.focusScale(btnAll);

        tileTransfer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, TransferActivity.class));
            }
        });
        tileLive.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, LiveTvActivity.class));
            }
        });
        tileMedia.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, LocalMediaActivity.class));
            }
        });
        tileStore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, StoreActivity.class));
            }
        });
        tileSource.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, SourceActivity.class));
            }
        });
        tileHistory.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, HistoryActivity.class));
            }
        });
        tileSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, SettingsActivity.class));
            }
        });
        btnAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, AllAppsActivity.class));
            }
        });

        if (Config.keepAlive()) {
            KeepAliveService.start(this);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3001);
        }
        refreshChannelsAsync();
        autoUpdateOfficial();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
        refreshWeather(false);
        handler.removeCallbacks(tick);
        handler.post(tick);
        loadApps();
        applyWallpaper();
        applyIconAlpha();

        // 窄屏（手机竖屏）隐藏日期，避免顶栏挤在一起
        float wDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        if (wDp < 600f && tvDate != null) tvDate.setVisibility(View.GONE);
        layoutTiles();
        resetIdle();
        rvApps.post(new Runnable() {
            @Override
            public void run() {
                if (adapter.getItemCount() > 0) {
                    rvApps.requestFocus();
                }
            }
        });
        if (Config.firstRun()) {
            showDefaultLauncherTip();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        idleHandler.removeCallbacks(idleTask);
    }

    private void applyWallpaper() {
        if (ivWallpaper == null) return;
        WallpaperHelper.applyTo(this, ivWallpaper, vScrim);
    }

    /**
     * 功能入口磁贴排布：
     * · 竖屏/窄屏（<600dp）4 列 → 7 个入口排成 4+3 两行，不再被压成一条细缝；
     * · 电视横屏 7 列 → 仍然是一排 7 个。
     * 列宽用 GridLayout 的权重均分，间距统一由这里给，避免 XML 里各写一套。
     */
    private void layoutTiles() {
        android.widget.GridLayout grid = findViewById(R.id.tile_grid);
        if (grid == null) return;
        float wDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        int cols = wDp < 600f ? 4 : 7;
        grid.setColumnCount(cols);

        int[] ids = {R.id.tile_live, R.id.tile_media, R.id.tile_store,
                R.id.tile_history, R.id.tile_source, R.id.tile_settings, R.id.tile_transfer};
        int gap = UiUtil.dp(this, 4);
        int h = getResources().getDimensionPixelSize(R.dimen.tile_h);
        for (int id : ids) {
            View v = findViewById(id);
            if (v == null) continue;
            android.widget.GridLayout.LayoutParams lp = new android.widget.GridLayout.LayoutParams(
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f),
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = h;
            lp.setMargins(gap, gap, gap, gap);
            v.setLayoutParams(lp);
        }
    }

    /** 按设置里的百分比，调低桌面卡片与入口卡片的底色不透明度，让壁纸透出来 */
    private void applyIconAlpha() {
        int alpha = Math.round(Config.iconAlpha() * 255f / 100f);
        int[] ids = {R.id.tile_live, R.id.tile_media, R.id.tile_store,
                R.id.tile_history, R.id.tile_source, R.id.tile_settings, R.id.tile_transfer};
        for (int id : ids) {
            applyCardAlpha(findViewById(id), alpha);
        }
        if (adapter != null) adapter.setCardAlpha(alpha);
    }

    private void applyCardAlpha(View v, int alpha) {
        if (v == null) return;
        android.graphics.drawable.Drawable d = v.getBackground();
        if (d == null) return;
        d = d.mutate();
        d.setAlpha(alpha);
        v.setBackground(d);
    }

    private void resetIdle() {
        idleHandler.removeCallbacks(idleTask);
        if (!Config.screensaverEnabled()) return;
        int min = Config.screensaverTimeoutMin();
        if (min <= 0) return;
        idleHandler.postDelayed(idleTask, min * 60_000L);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        resetIdle();
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        resetIdle();
        return super.dispatchTouchEvent(ev);
    }

    private void loadApps() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> apps = AppRepository.load(LauncherActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        adapter.submit(apps);
                        tvAppCount.setText("共 " + apps.size() + " 个");
                    }
                });
            }
        }).start();
    }

    /** 官方信号源：开启「每天自动更新」时，超过 24 小时就在后台拉一次 */
    private void autoUpdateOfficial() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    SourceRepo.autoRefreshIfNeeded(LauncherActivity.this);
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    private void refreshChannelsAsync() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                ChannelRepo.refreshIfNeeded(LauncherActivity.this);
            }
        }).start();
    }

    private void updateStatus() {
        java.util.Date now = new java.util.Date();
        tvClock.setText(UiUtil.clock());
        tvDate.setText(Weather.dateLine(now));
        tvNet.setText(networkText());
        if (tvGreeting != null) tvGreeting.setText(Weather.greeting(now) + " · 熊猫TV桌面");
    }

    /** 先显示缓存，过期或没有就后台刷新 */
    private void refreshWeather(boolean force) {
        if (weatherLoading) return;
        Weather.Info cached = Weather.cached(this);
        bindWeather(cached);
        if (!force && cached.fresh) return;
        weatherLoading = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Weather.Info info = Weather.fetch(LauncherActivity.this, Config.weatherCity());
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        weatherLoading = false;
                        bindWeather(info);
                    }
                });
            }
        }).start();
    }

    private void bindWeather(Weather.Info i) {
        if (i == null || tvWeatherDesc == null) return;
        if (!i.valid()) {
            tvWeatherDesc.setText("天气获取中");
            tvWeatherTemp.setText("");
            tvWeatherRange.setText(Config.weatherCity());
            return;
        }
        tvWeatherDesc.setText(i.desc());
        tvWeatherTemp.setText(i.temp + "°");
        String range = "最高 " + i.tmax + "° 最低 " + i.tmin + "°";
        tvWeatherRange.setText(i.fresh
                ? i.city + " · " + range
                : i.city + " · " + range + "（离线，缓存于 " + UiUtil.timeText(i.time) + "）");
        ivWeather.setImageResource(weatherIcon(i.code));
    }

    /** WMO 代码 -> 图标 */
    private int weatherIcon(int code) {
        if (code == 0 || code == 1) return R.drawable.ic_wx_sun;
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return R.drawable.ic_wx_snow;
        if (code >= 51 && code <= 67 || code >= 80 && code <= 82 || code >= 95) return R.drawable.ic_wx_rain;
        if (code == 45 || code == 48) return R.drawable.ic_wx_fog;
        return R.drawable.ic_wx_cloud;
    }

    private String networkText() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = cm == null ? null : cm.getActiveNetworkInfo();
            if (info == null || !info.isConnected()) return "未联网";
            if (info.getType() == ConnectivityManager.TYPE_WIFI) return "Wi-Fi 已连接";
            if (info.getType() == ConnectivityManager.TYPE_ETHERNET) return "有线已连接";
            return "移动网络";
        } catch (Throwable t) {
            return "";
        }
    }

    private void showDefaultLauncherTip() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("欢迎使用熊猫TV桌面")
                .setMessage("建议把本应用设为默认桌面：\n设置 → 应用 → 默认应用 → 主屏幕应用 → 选择“熊猫TV桌面”。\n\n设置后开机即进入本桌面，Home 键随叫随到。")
                .setPositiveButton("去设置", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        SettingsHelper.openHomeSettings(LauncherActivity.this);
                    }
                })
                .setNegativeButton("稍后", null)
                .show();
    }

    @Override
    public void onBackPressed() {
        // 桌面不退出
    }

    @Override
    protected boolean swipeBackEnabled() {
        // 桌面是根页面，滑动不退出
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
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
                loadApps();
            }
        });
    }
}