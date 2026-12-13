package com.pandadesk.tvlauncher;

import android.content.Context;
import android.content.res.Configuration;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class UiUtil {

    private UiUtil() {
    }

    public static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    public static boolean isTv(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)
                == Configuration.UI_MODE_TYPE_TELEVISION;
    }

    public static String clock() {
        return new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date());
    }

    public static String dateText() {
        String[] week = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        Date now = new Date();
        int w = Integer.parseInt(new SimpleDateFormat("u", Locale.CHINA).format(now)) % 7;
        return new SimpleDateFormat("M月d日", Locale.CHINA).format(now) + " " + week[w];
    }

    public static String timeText(long ts) {
        long diff = System.currentTimeMillis() - ts;
        if (diff < 60_000L) return "刚刚";
        if (diff < 3_600_000L) return (diff / 60_000L) + " 分钟前";
        if (diff < 86_400_000L) return new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date(ts));
        return new SimpleDateFormat("M-d HH:mm", Locale.CHINA).format(new Date(ts));
    }

    public static String sizeText(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(Locale.CHINA, "%.1f MB", bytes / 1024f / 1024f);
    }

    public static DisplayMetrics metrics(Context c) {
        return c.getResources().getDisplayMetrics();
    }

    /** 按设置里的画面比例套用到播放器（0 适应 / 1 拉伸 / 2 裁切） */
    public static void applyResizeMode(androidx.media3.ui.PlayerView view) {
        if (view == null) return;
        int mode;
        switch (Config.resizeMode()) {
            case 0:
                mode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT;
                break;
            case 1:
                mode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL;
                break;
            default:
                mode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
                break;
        }
        view.setResizeMode(mode);
    }

    /** 统一处理卡片式控件的焦点动效 */
    public static void focusScale(final View view) {
        view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                v.animate()
                        .scaleX(hasFocus ? 1.045f : 1f)
                        .scaleY(hasFocus ? 1.045f : 1f)
                        .setDuration(130)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
                v.setSelected(hasFocus);
            }
        });
    }
}