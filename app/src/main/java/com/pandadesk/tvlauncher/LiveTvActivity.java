package com.pandadesk.tvlauncher;

import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.util.Rational;
import android.view.View;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 电视直播：左侧频道列表 + 右侧播放器，支持分类、收藏、数字键换台。
 */
public class LiveTvActivity extends BaseActivity implements ChannelAdapter.Listener, GroupAdapter.Listener {

    public static final String EXTRA_NAME = "extra_channel_name";
    public static final String EXTRA_URL = "extra_channel_url";
    /** 由开机自启直接拉起的直播页 */
    public static final String EXTRA_FROM_BOOT = "extra_from_boot";
    private boolean fromBoot = false;
    /** 是否处于画中画小窗 */
    private boolean inPip = false;
    /** 因回到桌面而自动暂停，回来时才自动续播 */
    private boolean pausedByBackground = false;

    private final List<Channel> all = new ArrayList<>();
    private final List<Channel> shown = new ArrayList<>();
    private final List<String> groups = new ArrayList<>();

    private ChannelAdapter chAdapter;
    private GroupAdapter gAdapter;
    private RecyclerView rvChannels;

    private ExoPlayer player;
    private PlayerView playerView;

    private TextView tvNow;
    private TextView tvState;
    private TextView tvDigit;
    private TextView tvCount;
    private TextView tvStreamUrl;
    private TextView tvClockLive;
    private TextView tvChTag;
    private TextView tvChName;
    /** 缺源自动补源只尝试一次，避免反复拉网 */
    private boolean autoFillTried = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final StringBuilder digitBuf = new StringBuilder();
    private Runnable digitReset;
    private int groupIndex = 0;
    private int currentIndex = -1;
    private Channel playingChannel;
    private final List<String> queue = new ArrayList<>();
    private int queueIndex = 0;
    /** 本次播放当前使用的线路 */
    private String currentUrl = "";
    /** 本次播放是否已记录过可用线路，避免反复写配置 */
    private boolean sourceSaved = false;
    private boolean fullscreen = false;
    private View panelChannels;
    private View playerBox;
    private android.widget.ImageView btnFullscreen;
    private View controls;
    private View overlay;
    private android.widget.ImageView btnPlayPause;
    /** 控制条自动隐藏 */
    private final Runnable hideControls = new Runnable() {
        @Override
        public void run() {
            if (controls != null) controls.setVisibility(View.GONE);
            // 顶栏不整块收掉：只收起频道名和提示，右上角的系统时间一直留在画面上
            setInfoVisible(false);
        }
    };

    /** 选台后自动进入全屏（默认全屏，留 0.8 秒让画面先出来） */
    private final Runnable autoFullscreen = new Runnable() {
        @Override
        public void run() {
            if (!isFinishing() && !fullscreen) enterFullscreen();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_live);

        tvNow = findViewById(R.id.tv_now_playing);
        tvState = findViewById(R.id.tv_player_state);
        tvDigit = findViewById(R.id.tv_digit);
        tvCount = findViewById(R.id.tv_channel_count);
        tvStreamUrl = findViewById(R.id.tv_stream_url);
        tvClockLive = findViewById(R.id.tv_clock_live);
        tvChTag = findViewById(R.id.tv_ch_tag);
        tvChName = findViewById(R.id.tv_ch_name);
        bindControlBar();
        if (tvStreamUrl != null && !Config.showStreamUrl()) tvStreamUrl.setVisibility(View.GONE);
        playerView = findViewById(R.id.player_view);
        panelChannels = findViewById(R.id.panel_channels);
        playerBox = findViewById(R.id.player_box);
        btnFullscreen = findViewById(R.id.btn_toggle_fs);
        overlay = findViewById(R.id.player_overlay);
        controls = findViewById(R.id.ll_controls);
        View btnResize = findViewById(R.id.btn_resize_live);
        if (btnResize != null) {
            btnResize.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cycleResizeMode();
                    showControls();
                }
            });
        }
        btnPlayPause = findViewById(R.id.btn_play_pause_live);
        View btnPrev = findViewById(R.id.btn_prev_channel);
        View btnNext = findViewById(R.id.btn_next_channel);
        if (btnPrev != null) {
            btnPrev.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchChannel(-1);
                }
            });
        }
        if (btnNext != null) {
            btnNext.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchChannel(1);
                }
            });
        }
        if (btnPlayPause != null) {
            btnPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    togglePause();
                    showControls();
                }
            });
        }
        if (playerBox != null) {
            playerBox.setOnTouchListener(new View.OnTouchListener() {
                private float downX;
                private float downY;
                private long downAt;

                @Override
                public boolean onTouch(View v, android.view.MotionEvent ev) {
                    switch (ev.getActionMasked()) {
                        case android.view.MotionEvent.ACTION_DOWN:
                            downX = ev.getX();
                            downY = ev.getY();
                            downAt = System.currentTimeMillis();
                            return true;
                        case android.view.MotionEvent.ACTION_UP:
                            float dx = Math.abs(ev.getX() - downX);
                            float dy = Math.abs(ev.getY() - downY);
                            if (dx > 40 || dy > 40
                                    || System.currentTimeMillis() - downAt > 600) {
                                return true;
                            }
                            // 点屏幕左侧三分之一：收起/展开频道列表
                            if (ev.getX() < v.getWidth() * 0.3f) {
                                if (fullscreen) {
                                    exitFullscreen();
                                } else {
                                    enterFullscreen();
                                }
                                showControls();
                            } else if (controls != null
                                    && controls.getVisibility() == View.VISIBLE) {
                                hideControlsNow();
                            } else {
                                showControls();
                            }
                            return true;
                        default:
                            return true;
                    }
                }
            });
        }
        btnFullscreen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (fullscreen) exitFullscreen();
                else enterFullscreen();
            }
        });
        rvChannels = findViewById(R.id.rv_channels);
        RecyclerView rvGroups = findViewById(R.id.rv_groups);

        rvChannels.setLayoutManager(new LinearLayoutManager(this));
        // 台标按 dp 换算成像素，交给加载器做采样
        chAdapter = new ChannelAdapter(this, Math.round(26 * getResources().getDisplayMetrics().density));
        rvChannels.setAdapter(chAdapter);

        // 分类改成竖排的一列（和右侧频道列表用分隔线区分）
        rvGroups.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false));
        gAdapter = new GroupAdapter(this);
        rvGroups.setAdapter(gAdapter);

        findViewById(R.id.btn_refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshChannels();
            }
        });

        fromBoot = getIntent() != null && getIntent().getBooleanExtra(EXTRA_FROM_BOOT, false);
        initPlayer();
        loadChannels(getIntent());
    }

    private void initPlayer() {
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android 11; PandaTV) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/110.0 Safari/537.36")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(8000)
                .setReadTimeoutMs(15000);
        // 加大直播缓冲，弱网下更抗抖
        DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(15000, 60000, 1500, 3000)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build();
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                .setLoadControl(loadControl)
                .build();
        playerView.setPlayer(player);
        UiUtil.applyResizeMode(playerView);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_BUFFERING) {
                    tvState.setText("缓冲中…");
                } else if (state == Player.STATE_READY) {
                    tvState.setText("正在播放");
                    saveWorkingSource();
                    // 画面稳定后 4 秒收起顶部信息条，避免长期挡画面
                    handler.removeCallbacks(hideControls);
                    handler.postDelayed(hideControls, 4000);
                } else if (state == Player.STATE_ENDED) {
                    tvState.setText("播放结束");
                }
                updatePlayPauseIcon();
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                tryNextSource();
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        boolean external = intent != null && intent.getStringExtra(EXTRA_URL) != null;
        // 从桌面点回来时如果频道还在播，直接恢复画面，不重连、不重新下载列表
        if (!external && playingChannel != null && player != null) {
            if (player.getPlaybackState() == Player.STATE_READY
                    || player.getPlaybackState() == Player.STATE_BUFFERING) {
                player.play();
                return;
            }
        }
        loadChannels(intent);
    }

    // ---------------- 画中画（缩到桌面继续播） ----------------

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        // 按 Home 键时优先缩成小窗，直播不断流（Android 8.0+ 且设备支持画中画）
        if (Build.VERSION.SDK_INT >= 26
                && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
                && playingChannel != null) {
            try {
                enterPictureInPictureMode(new PictureInPictureParams.Builder()
                        .setAspectRatio(new Rational(16, 9))
                        .build());
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPipMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPipMode, newConfig);
        inPip = isInPipMode;
        if (panelChannels != null) panelChannels.setVisibility(isInPipMode ? View.GONE : View.VISIBLE);
        View overlay = findViewById(R.id.player_overlay);
        if (overlay != null) overlay.setVisibility(isInPipMode ? View.GONE : View.VISIBLE);
        if (controls != null) {
            if (isInPipMode) controls.setVisibility(View.GONE);
        }
        if (!isInPipMode) {
            // 退出小窗：按当前全屏状态恢复界面，并继续播放
            if (fullscreen && panelChannels != null) panelChannels.setVisibility(View.GONE);
            if (player != null) player.play();
        }
    }

    private void loadChannels(final Intent intent) {
        tvState.setText("加载频道…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Channel> data = ChannelRepo.load(LiveTvActivity.this);
                final List<Channel> result = data;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        all.clear();
                        all.addAll(result);
                        // 全场唯一频道号：切分类不变，数字键直接可跳
                        for (int i = 0; i < all.size(); i++) all.get(i).no = i + 1;
                        buildGroups();
                        applyGroup(Config.favoriteChannels().isEmpty() ? 1 : 0);
                        checkMissing();
                        playFromIntent(intent);
                    }
                });
            }
        }).start();
    }

    private void refreshChannels() {
        toast("正在刷新频道源…");
        tvState.setText("刷新中…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int ok = ChannelRepo.refresh(LiveTvActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (ok > 0) {
                            loadChannels(new Intent());
                            toast("已更新 " + ok + " 个直播源");
                        } else {
                            tvState.setText("更新失败，沿用当前列表");
                            toast("刷新失败，请检查网络或源地址");
                        }
                    }
                });
            }
        }).start();
    }

    /**
     * 分类列顺序固定：央视 → 卫视 → 电影 → 地方 → 音乐 → 儿童 → 体育 → 纪录 → 其他。
     * 只显示实际有频道的分类（占位频道也算，所以 央视/卫视 永远在）。
     */
    private void buildGroups() {
        java.util.Set<String> exist = new java.util.HashSet<>();
        for (Channel c : all) {
            exist.add(c.group == null || c.group.isEmpty() ? ChannelCatalog.G_OTHER : c.group);
        }
        groups.clear();
        groups.add("★ 收藏");
        groups.add("全部");
        for (String g : ChannelCatalog.GROUPS) {
            if (exist.contains(g)) groups.add(g);
        }
        // 目录之外的自定义分类（比如源里自带的分组）追加在最后
        for (Channel c : all) {
            String g = c.group == null || c.group.isEmpty() ? ChannelCatalog.G_OTHER : c.group;
            if (!groups.contains(g)) groups.add(g);
        }
        gAdapter.submit(groups);
    }

    private void applyGroup(int index) {
        groupIndex = index;
        gAdapter.setSelected(index);
        shown.clear();
        if (index == 0) {
            for (Channel c : all) {
                if (Config.isFavorite(c.key())) shown.add(c);
            }
            tvCount.setText("收藏 " + shown.size() + " 个");
        } else if (index == 1) {
            shown.addAll(all);
            tvCount.setText(all.size() + " 个频道");
        } else {
            String g = groups.get(index);
            for (Channel c : all) {
                if (g.equals(c.group)) shown.add(c);
            }
            tvCount.setText(shown.size() + " 个频道");
        }
        chAdapter.submit(shown);
        if (shown.isEmpty()) {
            tvState.setText(index == 0 ? "还没有收藏，长按频道可收藏" : "该分类暂无频道");
        }
        rvChannels.post(new Runnable() {
            @Override
            public void run() {
                rvChannels.requestFocus();
                if (chAdapter.getItemCount() > 0) rvChannels.scrollToPosition(0);
            }
        });
    }

    private void playFromIntent(Intent intent) {
        String url = intent == null ? null : intent.getStringExtra(EXTRA_URL);
        String name = intent == null ? null : intent.getStringExtra(EXTRA_NAME);
        if (url != null && !url.isEmpty()) {
            Channel c = new Channel();
            c.name = name == null ? "直播" : name;
            c.url = url;
            c.group = "外部";
            play(c);
            return;
        }
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).url.equals(Config.lastChannelUrl())) {
                // 默认全屏：直接播放并进入全屏，返回键再退回列表
                play(shown.get(i));
                currentIndex = i;
                chAdapter.setPlayingIndex(i);
                rvChannels.scrollToPosition(i);
                handler.removeCallbacks(autoFullscreen);
                handler.postDelayed(autoFullscreen, 800);
                return;
            }
        }
        // 开机直接看电视且没有观看记录时，自动播第一个频道（频道区切到「全部」）
        if (fromBoot) {
            if (groupIndex != 1) applyGroup(1);
            if (!shown.isEmpty()) playIndex(0);
        }
    }

    private void playIndex(int index) {
        if (index < 0 || index >= shown.size()) return;
        play(shown.get(index));
        currentIndex = index;
        chAdapter.setPlayingIndex(index);
        // 5 秒后才自动全屏，留出继续选台的时间
        handler.removeCallbacks(autoFullscreen);
        handler.removeCallbacks(autoFullscreen);
        handler.postDelayed(autoFullscreen, 800);
    }

    // ---------------- 控制条与换台 ----------------

    /** 上一个 / 下一个频道（循环），只在该分类的可见频道里走 */
    private void switchChannel(int step) {
        if (shown.isEmpty()) {
            toast("频道列表还在加载");
            return;
        }
        int from = currentIndex;
        if (from < 0) {
            from = 0;
        }
        int next = (from + step + shown.size()) % shown.size();
        playIndex(next);
        if (rvChannels != null) rvChannels.scrollToPosition(next);
        showControls();
    }

    /** 底部「比例」按钮：适应 → 拉伸 → 裁切 循环 */
    private void cycleResizeMode() {
        int next = (Config.resizeMode() + 1) % 3;
        Config.setResizeMode(next);
        UiUtil.applyResizeMode(playerView);
        toast("画面比例：" + Config.resizeModeName());
    }

    private void togglePause() {
        if (player == null) return;
        if (player.isPlaying()) {
            player.pause();
        } else {
            player.play();
        }
        updatePlayPauseIcon();
    }

    private void updatePlayPauseIcon() {
        if (btnPlayPause == null || player == null) return;
        btnPlayPause.setImageResource(player.isPlaying()
                ? R.drawable.ic_media_pause_live : R.drawable.ic_play);
    }

    private void showControls() {
        if (controls == null) return;
        controls.setVisibility(View.VISIBLE);
        if (overlay != null) overlay.setVisibility(View.VISIBLE);
        setInfoVisible(true);
        updatePlayPauseIcon();
        handler.removeCallbacks(hideControls);
        handler.postDelayed(hideControls, 5000);
    }

    private void hideControlsNow() {
        handler.removeCallbacks(hideControls);
        if (controls != null) controls.setVisibility(View.GONE);
        setInfoVisible(false);
    }

    /** 顶栏里除时间以外的内容显示 / 隐藏 */
    private void setInfoVisible(boolean visible) {
        if (overlay != null) overlay.setVisibility(View.VISIBLE);
        if (tvNow != null) tvNow.setVisibility(visible ? View.VISIBLE : View.GONE);
        View hint = findViewById(R.id.tv_hint);
        if (hint != null) hint.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (tvStreamUrl != null) {
            boolean showUrl = visible && Config.showStreamUrl();
            tvStreamUrl.setVisibility(showUrl ? View.VISIBLE : View.GONE);
        }
    }

    // ---------------- 全屏 ----------------

    /** 选台后自动进入全屏播放（隐藏左侧列表），返回键退回列表 */
    private void enterFullscreen() {
        if (panelChannels == null || fullscreen) return;
        handler.removeCallbacks(autoFullscreen);
        fullscreen = true;
        panelChannels.setVisibility(View.GONE);
        if (btnFullscreen != null) {
            btnFullscreen.setImageResource(R.drawable.ic_fullscreen_exit);
            btnFullscreen.setVisibility(View.VISIBLE);
        }
        showControls();
        if (playerBox != null) playerBox.requestFocus();
    }

    private void exitFullscreen() {
        if (panelChannels == null || !fullscreen) return;
        handler.removeCallbacks(autoFullscreen);
        fullscreen = false;
        if (btnFullscreen != null) {
            btnFullscreen.setImageResource(R.drawable.ic_fullscreen);
        }
        hideControlsNow();
        panelChannels.setVisibility(View.VISIBLE);
        rvChannels.post(new Runnable() {
            @Override
            public void run() {
                rvChannels.requestFocus();
                if (currentIndex >= 0) {
                    rvChannels.scrollToPosition(currentIndex);
                    chAdapter.setPlayingIndex(currentIndex);
                }
            }
        });
    }

    /** 播放真正起来后，把这条线路记到该频道名下，下次进来先试它 */
    private void saveWorkingSource() {
        if (sourceSaved || playingChannel == null || currentUrl == null || currentUrl.isEmpty()) return;
        sourceSaved = true;
        String old = Config.goodSource(playingChannel.key());
        if (!currentUrl.equals(old)) {
            Config.rememberGoodSource(playingChannel.key(), currentUrl);
        }
    }

    private void play(Channel c) {
        playingChannel = c;
        sourceSaved = false;
        queue.clear();
        queue.addAll(buildQueue(c));
        queueIndex = 0;
        tvNow.setText(c.name);
        updateChannelTag(c);
        startQueuedSource();
        Config.setLastChannel(c.name, c.url);
        HistoryDb.get().add(HistoryDb.TYPE_LIVE, c.name,
                c.group + (c.sourceCount() > 1 ? " · " + c.sourceCount() + " 个源" : ""), c.url);
    }

    /**
     * 组装本次播放的线路队列：
     * 1) 上次播成功过的线路排最前，省去从头试错；
     * 2) 开启「同域名线路折叠」时，同一域名只留第一条——同域名基本等于同一上游、同一段插播广告，换过去也没意义。
     */
    private List<String> buildQueue(Channel c) {
        List<String> urls = c.allUrls();
        List<String> ordered = new ArrayList<>();
        String good = Config.goodSource(c.key());
        if (!good.isEmpty() && urls.contains(good)) {
            ordered.add(good);
            for (String u : urls) {
                if (!u.equals(good)) ordered.add(u);
            }
        } else {
            ordered.addAll(urls);
        }
        if (!Config.foldSameHost()) return ordered;

        List<String> folded = new ArrayList<>();
        Set<String> hosts = new LinkedHashSet<>();
        for (String u : ordered) {
            String host = hostOf(u);
            if (host.isEmpty()) {
                folded.add(u);
                continue;
            }
            if (hosts.add(host)) folded.add(u);
        }
        return folded.isEmpty() ? ordered : folded;
    }

    private static String hostOf(String url) {
        try {
            String h = android.net.Uri.parse(url).getHost();
            return h == null ? "" : h.toLowerCase(java.util.Locale.ROOT);
        } catch (Throwable t) {
            return "";
        }
    }

    /** 从当前队列位置开始播放 */
    private void startQueuedSource() {
        if (queue.isEmpty()) {
            tvState.setText("该频道没有可用地址");
            return;
        }
        if (queueIndex >= queue.size()) queueIndex = 0;
        String url = queue.get(queueIndex);
        currentUrl = url;
        String suffix = queue.size() > 1
                ? "  (源 " + (queueIndex + 1) + "/" + queue.size() + ")" : "";
        tvState.setText("连接中…" + suffix);
        if (tvStreamUrl != null) {
            if (Config.showStreamUrl()) {
                tvStreamUrl.setVisibility(View.VISIBLE);
                tvStreamUrl.setText(queue.size() > 1
                        ? (queueIndex + 1) + "/" + queue.size() + "  " + url
                        : url);
            } else {
                tvStreamUrl.setVisibility(View.GONE);
            }
        }
        try {
            player.setMediaItem(MediaItem.fromUri(url));
            player.prepare();
            player.play();
        } catch (Throwable t) {
            tryNextSource();
        }
    }

    /** 当前地址播放失败时自动切到同一频道的下一个源 */
    private void tryNextSource() {
        if (queueIndex + 1 < queue.size()) {
            queueIndex++;
            tvState.setText("源不可用，切换备用源…");
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    startQueuedSource();
                }
            }, 600);
        } else {
            tvState.setText("该频道 " + queue.size() + " 条线路都连不上 · 按确定重试 / 上下键换台");
        }
    }

    @Override
    public void onPlay(Channel channel, int position) {
        if (channel == null) return;
        if (channel.noSource()) {
            toast("「" + channel.name + "」暂无信号源，正在自动补源…");
            autoFillMissing();
            return;
        }
        playIndex(position);
    }

    @Override
    public void onLongPress(Channel channel) {
        Config.toggleFavorite(channel.key());
        boolean fav = Config.isFavorite(channel.key());
        toast(fav ? "已收藏：" + channel.name : "已取消收藏：" + channel.name);
        chAdapter.notifyDataSetChanged();
        if (groupIndex == 0) applyGroup(0);
    }

    @Override
    public void onSelect(int index) {
        applyGroup(index);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            int digit = keyCode - KeyEvent.KEYCODE_0;
            if (digitBuf.length() < 3) digitBuf.append(digit);
            tvDigit.setText(digitBuf.toString());
            tvDigit.setVisibility(View.VISIBLE);
            if (digitReset != null) handler.removeCallbacks(digitReset);
            digitReset = new Runnable() {
                @Override
                public void run() {
                    int num = 0;
                    try {
                        num = Integer.parseInt(digitBuf.toString());
                    } catch (Throwable ignored) {
                    }
                    digitBuf.setLength(0);
                    tvDigit.setVisibility(View.GONE);
                    jumpToNumber(num);
                }
            };
            handler.postDelayed(digitReset, 1200);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (fullscreen && (keyCode == KeyEvent.KEYCODE_DPAD_UP
                || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            playIndex(Math.min(shown.size() - 1, currentIndex + 1));
            return true;
        }
        if (fullscreen && (keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT)) {
            playIndex(Math.max(0, currentIndex - 1));
            return true;
        }
        if (fullscreen && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER)) {
            // 第一次确定先亮控制条，控制条已亮着再按才重连，避免误触
            if (controls == null || controls.getVisibility() != View.VISIBLE) {
                showControls();
            } else if (queueIndex >= queue.size() - 1 && !playerIsPlaying()) {
                queueIndex = 0;
                startQueuedSource();
                toast("重新连接当前频道");
            } else {
                hideControlsNow();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT || keyCode == KeyEvent.KEYCODE_CHANNEL_UP) {
            playIndex(Math.min(shown.size() - 1, currentIndex + 1));
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS || keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN) {
            playIndex(Math.max(0, currentIndex - 1));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /**
     * 按频道号跳转：先在全表里找，不在当前分类就自动切到它所属分类再播。
     */
    private void jumpToNumber(int num) {
        if (num <= 0 || all.isEmpty()) return;
        Channel target = null;
        for (Channel c : all) {
            if (c.no == num) {
                target = c;
                break;
            }
        }
        if (target == null) return;
        int idx = shown.indexOf(target);
        if (idx < 0) {
            int gi = groups.indexOf(target.group);
            if (gi >= 0) {
                applyGroup(gi);
                idx = shown.indexOf(target);
            }
        }
        if (idx >= 0) {
            playIndex(idx);
            rvChannels.scrollToPosition(idx);
        }
    }

    // ---------------- 顶部时间条 / 底部控制条 ----------------

    /** 底部控制条：上一台 / 频道列表 / 下一台 / 菜单 */
    private void bindControlBar() {
        View prev = findViewById(R.id.tv_ctl_prev);
        View list = findViewById(R.id.tv_ctl_list);
        View next = findViewById(R.id.tv_ctl_next);
        View menu = findViewById(R.id.tv_ctl_menu);
        if (prev != null) prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchChannel(-1);
            }
        });
        if (next != null) next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchChannel(1);
            }
        });
        if (list != null) list.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 呼出 / 收起频道列表（等同于全屏与列表切换）
                if (fullscreen) exitFullscreen();
                else enterFullscreen();
                showControls();
            }
        });
        if (menu != null) menu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQuickMenu();
            }
        });
    }

    /** 顶栏右侧的系统时间，只在页面可见时刷新 */
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            if (tvClockLive != null) {
                tvClockLive.setText(new java.text.SimpleDateFormat("HH:mm",
                        java.util.Locale.getDefault()).format(new java.util.Date()));
            }
            handler.postDelayed(this, 15000);
        }
    };

    private void startClock() {
        handler.removeCallbacks(clockTick);
        handler.post(clockTick);
    }

    private void stopClock() {
        handler.removeCallbacks(clockTick);
    }

    /** 底部「CH40 四川科教」 */
    private void updateChannelTag(Channel c) {
        if (tvChTag != null) {
            tvChTag.setText(c == null || c.no <= 0 ? "CH--" : "CH" + c.no);
        }
        if (tvChName != null) {
            tvChName.setText(c == null ? "未选择频道" : c.name);
        }
    }

    /** 菜单：设置、画面比例、刷新源、收藏，都收在这里，底部只留四个按钮 */
    private void showQuickMenu() {
        final Channel c = playingChannel;
        final boolean fav = c != null && Config.isFavorite(c.key());
        String[] items = {
                "功能设置",
                "画面比例（当前 " + Config.resizeModeName() + "）",
                "刷新频道源",
                fav ? "取消收藏当前频道" : "收藏当前频道"
        };
        new android.app.AlertDialog.Builder(this)
                .setTitle("菜单")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        switch (which) {
                            case 0:
                                startActivity(new Intent(LiveTvActivity.this, SettingsActivity.class));
                                break;
                            case 1:
                                cycleResizeMode();
                                showControls();
                                break;
                            case 2:
                                refreshChannels();
                                break;
                            default:
                                if (c != null) {
                                    Config.toggleFavorite(c.key());
                                    toast(Config.isFavorite(c.key()) ? "已收藏：" + c.name : "已取消收藏：" + c.name);
                                    chAdapter.notifyDataSetChanged();
                                }
                                break;
                        }
                    }
                })
                .show();
        showControls();
    }

    // ---------------- 缺源自动补源 ----------------

    /** 列表里有「暂无信号源」的频道时，后台重拉一次源，补上后自动刷新列表 */
    private void autoFillMissing() {
        if (autoFillTried) {
            toast("仍然没找到可用源，可到「信号源」页添加自己的源");
            return;
        }
        autoFillTried = true;
        tvState.setText("自动补源中…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int ok = ChannelRepo.refresh(LiveTvActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (ok > 0) {
                            loadChannels(new Intent());
                            toast("已重新拉取 " + ok + " 个源，缺失的频道会自动补上");
                        } else {
                            tvState.setText("补源失败");
                            toast("补源失败，请检查网络或在「信号源」页手动添加");
                        }
                    }
                });
            }
        }).start();
    }

    /** 列表加载完检查一次缺口，有缺口就自动补一次 */
    private void checkMissing() {
        int miss = 0;
        for (Channel c : all) if (c.noSource()) miss++;
        if (miss > 0) {
            tvState.setText("有 " + miss + " 个频道待补源");
            // 缺台就自动补一次，不用用户自己点
            if (!autoFillTried) autoFillMissing();
        }
    }

    private boolean playerIsPlaying() {
        return player != null && player.isPlaying();
    }

    @Override
    public void onBackPressed() {
        if (fullscreen) {
            exitFullscreen();
            return;
        }
        // 开机直接拉起的直播页，返回时补一个桌面，避免退回系统默认桌面
        if (fromBoot) {
            try {
                Intent home = new Intent(this, LauncherActivity.class);
                home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(home);
            } catch (Throwable ignored) {
            }
        }
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        startClock();
        if (player != null && currentIndex >= 0 && (pausedByBackground || !player.isPlaying())) {
            player.play();
        }
        pausedByBackground = false;
    }

    @Override
    protected void onStop() {
        super.onStop();
        // 画中画里继续播；没进小窗（如电视盒子不支持）则暂停但保留频道与进度，回到桌面点卡片即续播
        if (!inPip && player != null && player.isPlaying()) {
            player.pause();
            pausedByBackground = true;
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(hideControls);
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
        handler.removeCallbacksAndMessages(null);
    }
}