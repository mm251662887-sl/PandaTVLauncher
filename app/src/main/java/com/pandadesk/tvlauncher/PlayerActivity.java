package com.pandadesk.tvlauncher;

import android.content.pm.ActivityInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 本地媒体播放器：视频与音频共用一套播放内核（Media3/ExoPlayer），
 * 支持 mp4/mkv/ts/webm/mov/flv/m3u8 与 mp3/flac/aac/wav/ogg 等格式。
 */
public class PlayerActivity extends BaseActivity {

    @Override
    protected boolean swipeBackEnabled() {
        // 播放器内部左右滑动用于快进快退，避免手势冲突
        return false;
    }


    public static final String EXTRA_URI = "extra_uri";
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_SUB = "extra_sub";
    public static final String EXTRA_AUDIO = "extra_audio";
    public static final String EXTRA_PATH = "extra_path";

    private ExoPlayer player;
    private PlayerView playerView;
    private ImageView btnPlay;
    private ImageView btnRewind;
    private ImageView btnForward;
    private ImageView btnLock;
    private ImageView btnFullscreen;
    private View root;
    private View topBar;
    private View controlBar;
    private TextView tvSeekHint;
    private TextView tvLockHint;
    private boolean locked = false;
    private boolean isFullscreen = false;
    private TextView tvPos;
    private TextView tvDur;
    private TextView tvState;
    private SeekBar seek;

    private boolean dragging = false;
    /** 依次尝试的播放地址：媒体库 content:// → 文件路径 → 原始 uri */
    private final List<Uri> candidates = new ArrayList<>();
    private int candidateIndex = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());

    /** 5 秒无操作自动隐藏控制条与状态栏 */
    private static final long HIDE_DELAY = 5000L;
    /** 锁定提示只显示 2 秒 */
    private static final long LOCK_HINT_DELAY = 2000L;
    private final Runnable lockHintHide = new Runnable() {
        @Override
        public void run() {
            if (tvLockHint != null) tvLockHint.setVisibility(View.GONE);
        }
    };
    private final Runnable hideTask = new Runnable() {
        @Override
        public void run() {
            hideControls();
        }
    };

    private final Runnable progress = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_player);

        playerView = findViewById(R.id.player_view);
        root = findViewById(R.id.player_root);
        topBar = findViewById(R.id.top_bar);
        controlBar = findViewById(R.id.control_bar);
        tvSeekHint = findViewById(R.id.tv_seek_hint);
        tvLockHint = findViewById(R.id.tv_lock_hint);
        btnRewind = findViewById(R.id.btn_rewind);
        btnForward = findViewById(R.id.btn_forward);
        btnLock = findViewById(R.id.btn_lock);
        btnFullscreen = findViewById(R.id.btn_fullscreen);
        btnPlay = findViewById(R.id.btn_play);
        tvPos = findViewById(R.id.tv_pos);
        tvDur = findViewById(R.id.tv_dur);
        tvState = findViewById(R.id.tv_state);
        seek = findViewById(R.id.seek);

        String uri = getIntent().getStringExtra(EXTRA_URI);
        String path = getIntent().getStringExtra(EXTRA_PATH);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        String sub = getIntent().getStringExtra(EXTRA_SUB);
        boolean audio = getIntent().getBooleanExtra(EXTRA_AUDIO, false);

        ((TextView) findViewById(R.id.tv_title)).setText(title == null ? "本地播放" : title);
        ((TextView) findViewById(R.id.tv_audio_title)).setText(title == null ? "" : title);
        ((TextView) findViewById(R.id.tv_audio_sub)).setText(sub == null ? "" : sub);
        if (audio) {
            findViewById(R.id.audio_panel).setVisibility(View.VISIBLE);
            playerView.setVisibility(View.GONE);
        }

        initPlayer(uri, path);
        bindControls();
        bindGestures();
        showControls();

        btnPlay.requestFocus();
    }

    private void initPlayer(String uri, String path) {
        buildCandidates(uri, path);
        if (candidates.isEmpty()) {
            tvState.setText("找不到可播放的文件");
            return;
        }
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(30000);
        // 用 DefaultDataSource，同时支持 file:// 与 content://（U 盘、媒体库）
        DefaultDataSource.Factory dataSource =
                new DefaultDataSource.Factory(this, http);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(dataSource))
                .build();
        playerView.setPlayer(player);
        UiUtil.applyResizeMode(playerView);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_BUFFERING) tvState.setText("缓冲中…");
                else if (state == Player.STATE_READY) tvState.setText("播放中");
                else if (state == Player.STATE_ENDED) tvState.setText("播放结束");
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                tryNextCandidate(error);
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                btnPlay.setImageResource(isPlaying ? R.drawable.ic_media_pause
                        : R.drawable.ic_media_play);
            }
        });
        candidateIndex = 0;
        playCandidate();
    }

    /**
     * 构造候选地址。优先用媒体库的 content://（Scoped Storage 下最稳），
     * 其次用 File 对象生成的 file://（避免文件名里 ? # 等字符被 Uri.parse 截断）。
     */
    private void buildCandidates(String uri, String path) {
        candidates.clear();
        if (path != null && !path.isEmpty()) {
            Uri media = queryMediaStoreUri(path);
            if (media != null) candidates.add(media);
            File f = new File(path);
            if (f.exists()) candidates.add(Uri.fromFile(f));
        }
        if (uri != null && !uri.isEmpty()) {
            Uri u = Uri.parse(uri);
            if (!candidates.contains(u)) candidates.add(u);
        }
    }

    /** 按文件路径从媒体库查出 content:// 地址 */
    private Uri queryMediaStoreUri(String path) {
        Cursor c = null;
        try {
            c = getContentResolver().query(MediaStore.Files.getContentUri("external"),
                    new String[]{MediaStore.Files.FileColumns._ID},
                    MediaStore.Files.FileColumns.DATA + "=?", new String[]{path}, null);
            if (c != null && c.moveToFirst()) {
                long id = c.getLong(0);
                return Uri.withAppendedPath(MediaStore.Files.getContentUri("external"),
                        String.valueOf(id));
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try {
                c.close();
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private void playCandidate() {
        if (player == null || candidateIndex >= candidates.size()) return;
        Uri u = candidates.get(candidateIndex);
        try {
            player.setMediaItem(MediaItem.fromUri(u));
            player.prepare();
            player.play();
            tvState.setText("正在打开…" + (candidates.size() > 1
                    ? "（线路 " + (candidateIndex + 1) + "/" + candidates.size() + "）" : ""));
        } catch (Throwable t) {
            tryNextCandidate(null);
        }
    }

    /** 一个地址打不开就换下一个（媒体库 → 文件路径 → 原始地址） */
    private void tryNextCandidate(PlaybackException error) {
        candidateIndex++;
        if (candidateIndex < candidates.size()) {
            tvState.setText("换个方式打开…");
            playCandidate();
            return;
        }
        String code = error == null || error.getErrorCodeName() == null ? "" : error.getErrorCodeName();
        String cause = "";
        if (error != null && error.getCause() != null && error.getCause().getMessage() != null) {
            cause = error.getCause().getMessage();
        }
        String msg = "无法播放该文件";
        if (!code.isEmpty()) msg += "（" + code + "）";
        if (!cause.isEmpty()) msg += "\n" + cause;
        if (!candidates.isEmpty() && "file".equals(candidates.get(0).getScheme())) {
            msg += "\n提示：若文件在 U 盘上，请在设置里授予「访问所有文件」权限";
        }
        msg += "\n若为 rmvb / ape / wma 格式，内置解码器不支持；按「确定」重试";
        tvState.setText(msg);
        toast("播放失败，按确定键重试");
    }

    private void bindControls() {
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlay();
                showControls();
            }
        });
        btnRewind.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                seekBy(-10_000);
                showControls();
            }
        });
        btnForward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                seekBy(10_000);
                showControls();
            }
        });
        btnLock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLocked(!locked);
            }
        });
        btnFullscreen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleFullscreen();
            }
        });
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    long dur = player.getDuration();
                    if (dur > 0) player.seekTo(dur * progress / 1000);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                dragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                dragging = false;
            }
        });
    }

    private void togglePlay() {
        if (player == null) return;
        if (player.isPlaying()) player.pause();
        else player.play();
    }

    // ---------------- 控制条显隐 ----------------

    private void showControls() {
        if (locked) {
            showLockHint();
            return;
        }
        topBar.setVisibility(View.VISIBLE);
        controlBar.setVisibility(View.VISIBLE);
        tvLockHint.setVisibility(View.GONE);
        applyImmersive(this);
        scheduleHide();
    }

    private void hideControls() {
        topBar.setVisibility(View.GONE);
        controlBar.setVisibility(View.GONE);
        if (locked) showLockHint();
        // 连系统状态栏 / 导航栏一起隐藏（沉浸式）
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    /** 锁定提示：显示 2 秒后自动消失，避免一直挡在画面上 */
    private void showLockHint() {
        if (tvLockHint == null) return;
        tvLockHint.setVisibility(View.VISIBLE);
        handler.removeCallbacks(lockHintHide);
        handler.postDelayed(lockHintHide, LOCK_HINT_DELAY);
    }

    private void scheduleHide() {
        handler.removeCallbacks(hideTask);
        if (!locked) handler.postDelayed(hideTask, HIDE_DELAY);
    }

    private void setLocked(boolean value) {
        locked = value;
        btnLock.setImageResource(R.drawable.ic_lock);
        btnLock.setAlpha(locked ? 0.45f : 1f);
        if (locked) {
            topBar.setVisibility(View.GONE);
            controlBar.setVisibility(View.GONE);
            handler.removeCallbacks(hideTask);
            showLockHint();
        } else {
            handler.removeCallbacks(lockHintHide);
            tvLockHint.setVisibility(View.GONE);
            toast("已解锁");
            showControls();
        }
    }

    private void toggleFullscreen() {
        isFullscreen = !isFullscreen;
        setRequestedOrientation(isFullscreen
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        btnFullscreen.setImageResource(isFullscreen
                ? R.drawable.ic_fullscreen_exit : R.drawable.ic_fullscreen);
        showControls();
        toast(isFullscreen ? "已进入全屏" : "已退出全屏");
    }

    private void seekBy(long deltaMs) {
        if (player == null) return;
        long dur = player.getDuration();
        long target = Math.max(0, player.getCurrentPosition() + deltaMs);
        if (dur > 0) target = Math.min(dur, target);
        player.seekTo(target);
        updateProgress();
    }

    // ---------------- 手势：左右滑动快进快退 ----------------

    private void bindGestures() {
        final float density = getResources().getDisplayMetrics().density;
        final float[] down = new float[2];
        final long[] downPos = new long[1];
        final boolean[] swiping = new boolean[1];
        final long[] previewMs = new long[1];

        root.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        down[0] = e.getX();
                        down[1] = e.getY();
                        downPos[0] = player == null ? 0 : player.getCurrentPosition();
                        swiping[0] = false;
                        previewMs[0] = downPos[0];
                        showControls();
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        if (player == null || locked) return true;
                        float dx = e.getX() - down[0];
                        float dy = e.getY() - down[1];
                        if (!swiping[0] && Math.abs(dx) > 20 * density
                                && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                            swiping[0] = true;
                        }
                        if (swiping[0]) {
                            long dur = player.getDuration();
                            if (dur <= 0) return true;
                            // 横向滑满一屏 ≈ 视频总时长的 30%，最多 10 分钟
                            long span = Math.min(dur, 600_000L);
                            long delta = (long) ((double) dx / Math.max(1, v.getWidth()) * span);
                            long target = Math.max(0, Math.min(dur, downPos[0] + delta));
                            previewMs[0] = target;
                            tvSeekHint.setText((delta >= 0 ? "快进 " : "快退 ")
                                    + fmt(target) + " / " + fmt(dur));
                            tvSeekHint.setVisibility(View.VISIBLE);
                        }
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        if (swiping[0] && player != null) {
                            player.seekTo(previewMs[0]);
                            updateProgress();
                        }
                        swiping[0] = false;
                        tvSeekHint.setVisibility(View.GONE);
                        if (locked) {
                            // 锁屏时单击即解锁
                            float dx = Math.abs(e.getX() - down[0]);
                            float dy = Math.abs(e.getY() - down[1]);
                            if (dx < 20 * density && dy < 20 * density) setLocked(false);
                        } else {
                            scheduleHide();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void updateProgress() {
        if (player == null) return;
        long pos = Math.max(0, player.getCurrentPosition());
        long dur = player.getDuration();
        tvPos.setText(fmt(pos));
        if (dur > 0) {
            tvDur.setText(fmt(dur));
            if (!dragging) seek.setProgress((int) (pos * 1000 / dur));
        } else {
            tvDur.setText("直播/未知");
        }
    }

    private static String fmt(long ms) {
        long total = ms / 1000;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        return h > 0 ? String.format(Locale.CHINA, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.CHINA, "%02d:%02d", m, s);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(progress);
        handler.post(progress);
        showControls();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(progress);
        if (player != null) player.pause();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (locked) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
                setLocked(false);
            } else {
                showLockHint();
            }
            return true;
        }
        showControls();
        if (player == null) return super.onKeyDown(keyCode, event);
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                togglePlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (player != null && player.getPlaybackState() == Player.STATE_IDLE
                        && candidateIndex >= candidates.size() && !candidates.isEmpty()) {
                    candidateIndex = 0;
                    playCandidate();
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (!seek.hasFocus()) {
                    player.seekTo(Math.max(0, player.getCurrentPosition() - 10_000));
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (!seek.hasFocus()) {
                    long dur = player.getDuration();
                    long target = player.getCurrentPosition() + 10_000;
                    if (dur > 0) target = Math.min(dur, target);
                    player.seekTo(target);
                    return true;
                }
                break;
            default:
                break;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(lockHintHide);
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            player.release();
            player = null;
        }
    }
}