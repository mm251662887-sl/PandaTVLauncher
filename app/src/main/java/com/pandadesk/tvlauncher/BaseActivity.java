package com.pandadesk.tvlauncher;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;

/**
 * 全屏沉浸式基类，同时提供少量通用 UI 能力（含左右滑动返回）。
 */
public class BaseActivity extends AppCompatActivity {

    /** 触摸起点距屏幕左右边缘的判定宽度（dp） */
    private static final float EDGE_DP = 36f;
    /** 触发返回所需的最小横向位移（dp） */
    private static final float MIN_DP = 64f;
    /** 判定为滑动的最长时间（ms） */
    private static final long MAX_MS = 900L;

    private boolean swipeTracking;
    private boolean swipeFromLeft;
    private float swipeDownX;
    private float swipeDownY;
    private long swipeDownAt;

    /**
     * 真正的全屏：状态栏 / 导航栏透明 + 布局延伸到系统栏与刘海区域，
     * 避免横屏时左侧、竖屏时顶部留出一条空带。
     */
    protected void applyImmersive(Activity activity) {
        Window window = activity.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= 21) {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            // 允许内容画进刘海/挖孔区，否则会被系统裁出一条边
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(lp);
            window.setNavigationBarDividerColor(Color.TRANSPARENT);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            // 关键：系统不再为状态栏/导航栏预留空间，内容直接铺满整屏
            window.setDecorFitsSystemWindows(false);
        }

        if (Build.VERSION.SDK_INT >= 19) {
            window.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }

        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // 有些设备切回前台会恢复系统栏，这里再压一次，保持真正全屏
        if (hasFocus) applyImmersive(this);
    }

    /** 子类可关闭滑动返回（如桌面、播放器内部已有横向手势） */
    protected boolean swipeBackEnabled() {
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!swipeBackEnabled()) {
            return super.dispatchTouchEvent(ev);
        }
        float density = getResources().getDisplayMetrics().density;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float width = getResources().getDisplayMetrics().widthPixels;
                float edge = EDGE_DP * density;
                boolean left = ev.getX() <= edge;
                boolean right = ev.getX() >= width - edge;
                swipeTracking = left || right;
                swipeFromLeft = left;
                swipeDownX = ev.getX();
                swipeDownY = ev.getY();
                swipeDownAt = SystemClock.uptimeMillis();
                break;
            }
            case MotionEvent.ACTION_UP: {
                boolean handled = false;
                if (swipeTracking) {
                    float dx = ev.getX() - swipeDownX;
                    float dy = ev.getY() - swipeDownY;
                    long cost = SystemClock.uptimeMillis() - swipeDownAt;
                    boolean farEnough = Math.abs(dx) >= MIN_DP * density;
                    boolean horizontal = Math.abs(dx) > Math.abs(dy) * 1.5f;
                    boolean direction = swipeFromLeft ? dx > 0 : dx < 0;
                    handled = farEnough && horizontal && direction && cost <= MAX_MS;
                }
                swipeTracking = false;
                if (handled) {
                    onBackPressed();
                    return true;
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                swipeTracking = false;
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    protected void toast(CharSequence text) {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_SHORT).show();
    }

    protected Context ctx() {
        return this;
    }
}