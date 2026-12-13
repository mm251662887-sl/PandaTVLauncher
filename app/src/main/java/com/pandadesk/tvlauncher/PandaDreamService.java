package com.pandadesk.tvlauncher;

import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 系统级屏保（Daydream）：可在 设置 → 显示 → 屏保 中选择「熊猫TV桌面」。
 * 与 App 内空闲屏保共用同一套界面。
 */
public class PandaDreamService extends DreamService {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView tvClock;
    private TextView tvDate;
    private TextView tvNote;
    private SaverBackdrop backdrop;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(true);
        setFullscreen(true);
        setContentView(R.layout.activity_screensaver);

        tvClock = findViewById(R.id.tv_saver_clock);
        tvDate = findViewById(R.id.tv_saver_date);
        tvNote = findViewById(R.id.tv_saver_note);
        android.view.View root = findViewById(R.id.saver_root);
        backdrop = new SaverBackdrop(this, root);
        backdrop.start();
        updateClock();
    }

    private void updateClock() {
        if (tvClock == null) return;
        boolean seconds = Config.screensaverShowSeconds();
        String pattern = seconds ? "HH:mm:ss" : "HH:mm";
        tvClock.setText(new SimpleDateFormat(pattern, Locale.CHINA).format(new Date()));
        if (tvDate != null) tvDate.setText(UiUtil.dateText());
        if (tvNote != null) {
            String ch = Config.lastChannelName();
            tvNote.setText(ch == null || ch.isEmpty() ? "" : "上次观看：" + ch);
        }
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override
    public void onDreamingStopped() {
        super.onDreamingStopped();
        handler.removeCallbacks(tick);
        if (backdrop != null) backdrop.stop();
    }

    @Override
    public void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        if (backdrop != null) {
            backdrop.stop();
            backdrop = null;
        }
        super.onDetachedFromWindow();
    }
}