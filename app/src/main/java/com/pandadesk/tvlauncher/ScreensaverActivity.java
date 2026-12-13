package com.pandadesk.tvlauncher;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 应用内空闲屏保：大字号时钟 + 壁纸，任意按键/触摸返回桌面。
 */
public class ScreensaverActivity extends BaseActivity {

    private TextView tvClock;
    private TextView tvDate;
    private TextView tvNote;
    private SaverBackdrop backdrop;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_screensaver);

        tvClock = findViewById(R.id.tv_saver_clock);
        tvDate = findViewById(R.id.tv_saver_date);
        tvNote = findViewById(R.id.tv_saver_note);
        android.view.View root = findViewById(R.id.saver_root);
        backdrop = new SaverBackdrop(this, root);
        backdrop.start();

        String ch = Config.lastChannelName();
        if (ch != null && !ch.isEmpty()) {
            tvNote.setText("上次观看：" + ch);
        }
        updateClock();
    }

    private void updateClock() {
        boolean seconds = Config.screensaverShowSeconds();
        String pattern = seconds ? "HH:mm:ss" : "HH:mm";
        tvClock.setText(new SimpleDateFormat(pattern, Locale.CHINA).format(new Date()));
        tvDate.setText(UiUtil.dateText());
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        handler.post(tick);
        if (backdrop != null) backdrop.start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        if (backdrop != null) backdrop.stop();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                finish();
                return true;
            }
            finish();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            finish();
            return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (backdrop != null) {
            backdrop.stop();
            backdrop = null;
        }
    }
}