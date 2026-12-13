package com.pandadesk.tvlauncher;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.VideoView;

import java.io.InputStream;
import java.util.List;

/**
 * 屏保背景：静态壁纸 / 图片轮播（缓慢放大 + 交叉淡入）/ 本地视频循环播放。
 * 时钟由布局叠在上层，三种模式都不影响时钟显示。
 * ScreensaverActivity（应用内屏保）与 PandaDreamService（系统屏保）共用此类。
 */
public class SaverBackdrop {

    /** 每张图片停留时长 */
    private static final long SLIDE_MS = 12000L;
    /** 交叉淡入时长 */
    private static final long FADE_MS = 1400L;
    /** 缓慢放大的终值 */
    private static final float ZOOM = 1.12f;
    /** 解码上限边长：再大的图也压到 2560，4K 屏约 15MB/张，避免轮播撑爆堆 */
    private static final int MAX_DECODE_SIDE = 2560;

    private final Context ctx;
    private final ImageView layerA;
    private final ImageView layerB;
    private final VideoView video;
    private final View scrim;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private List<String> slides;
    private int index;
    private boolean running;
    private boolean aIsFront = true;

    /** 两块图层各自持有的位图：换图时回收被替换掉的那张，整夜轮播也不会累积内存 */
    private Bitmap bmpA;
    private Bitmap bmpB;

    private final Runnable nextSlide = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            showNext();
        }
    };

    public SaverBackdrop(Context ctx, View root) {
        this.ctx = ctx;
        this.layerA = root.findViewById(R.id.iv_saver_wallpaper);
        this.layerB = root.findViewById(R.id.iv_saver_wallpaper_b);
        this.video = root.findViewById(R.id.vv_saver);
        this.scrim = root.findViewById(R.id.saver_scrim);
    }

    /** 按当前设置启动背景，设置不完整时自动退回静态壁纸 */
    public void start() {
        running = true;
        hideVideo();
        int mode = Config.saverDynamic();
        if (mode == Config.SAVER_VIDEO && startVideo()) return;
        if (mode == Config.SAVER_SLIDES && startSlides()) return;
        startStatic();
    }

    public void stop() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (layerA != null) {
            layerA.animate().cancel();
            layerA.setScaleX(1f);
            layerA.setScaleY(1f);
            clearLayer(layerA, true);
        }
        if (layerB != null) {
            layerB.animate().cancel();
            layerB.setScaleX(1f);
            layerB.setScaleY(1f);
            clearLayer(layerB, false);
        }
        hideVideo();
    }

    // ---------------- 位图引用管理 ----------------

    /** 把新位图装到图层上，并回收该图层上一张位图 */
    private void setLayerBitmap(ImageView iv, Bitmap bmp, boolean isLayerA) {
        recycleLayer(isLayerA);
        if (isLayerA) {
            bmpA = bmp;
        } else {
            bmpB = bmp;
        }
        iv.setImageBitmap(bmp);
    }

    /** 释放某一图层持有的位图（图层上不再显示它） */
    private void recycleLayer(boolean isLayerA) {
        Bitmap old = isLayerA ? bmpA : bmpB;
        if (isLayerA) {
            bmpA = null;
        } else {
            bmpB = null;
        }
        if (old != null && !old.isRecycled()) {
            try {
                old.recycle();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 先解绑 ImageView 上的位图再回收，避免已回收的位图被绘制 */
    private void clearLayer(ImageView iv, boolean isLayerA) {
        if (iv == null) return;
        try {
            iv.setImageDrawable(null);
        } catch (Throwable ignored) {
        }
        recycleLayer(isLayerA);
    }

    // ---------------- 静态壁纸 ----------------

    private void startStatic() {
        if (layerB != null) {
            layerB.setVisibility(View.GONE);
            clearLayer(layerB, false);
        }
        if (layerA != null) {
            clearLayer(layerA, true);
            layerA.setAlpha(0f);
            layerA.animate().alpha(1f).setDuration(400L).start();
        }
        WallpaperHelper.applyTo(ctx, layerA, scrim);
    }

    // ---------------- 图片轮播 ----------------

    private boolean startSlides() {
        slides = Config.saverSlideList();
        if (slides.isEmpty()) return false;
        index = 0;
        aIsFront = true;
        if (layerA != null) {
            layerA.setVisibility(View.VISIBLE);
            layerA.setAlpha(1f);
        }
        if (layerB != null) {
            layerB.setVisibility(View.GONE);
            layerB.setAlpha(0f);
        }
        if (scrim != null) scrim.setVisibility(View.VISIBLE);
        showNext();
        return true;
    }

    private void showNext() {
        if (!running || slides == null || slides.isEmpty()) return;
        String uri = slides.get(index % slides.size());
        index++;
        final ImageView incoming = aIsFront ? layerB : layerA;
        final ImageView outgoing = aIsFront ? layerA : layerB;
        if (incoming == null || outgoing == null) return;

        Bitmap bmp = decode(uri);
        if (bmp == null) {
            // 单张图读失败就跳过，最多连续跳一轮，避免死循环
            if (slides.size() > 1) {
                handler.removeCallbacks(nextSlide);
                handler.postDelayed(nextSlide, 800L);
            }
            return;
        }

        // 装图前先回收该图层上一张，避免轮播越跑越占内存
        setLayerBitmap(incoming, bmp, incoming == layerA);
        incoming.setScaleType(ImageView.ScaleType.CENTER_CROP);
        incoming.setAlpha(0f);
        incoming.setScaleX(1f);
        incoming.setScaleY(1f);
        incoming.setVisibility(View.VISIBLE);
        incoming.animate().alpha(1f).setDuration(FADE_MS)
                .setInterpolator(new LinearInterpolator()).start();
        // 整个停留期间缓慢放大，避免静态感
        incoming.animate().scaleX(ZOOM).scaleY(ZOOM)
                .setDuration(SLIDE_MS + FADE_MS)
                .setInterpolator(new LinearInterpolator()).start();
        outgoing.animate().alpha(0f).setDuration(FADE_MS)
                .setInterpolator(new LinearInterpolator()).start();
        aIsFront = !aIsFront;

        handler.removeCallbacks(nextSlide);
        handler.postDelayed(nextSlide, SLIDE_MS);
    }

    /** 按屏幕尺寸采样解码，避免 4K 大图占满内存 */
    private Bitmap decode(String uriString) {
        try {
            Uri uri = Uri.parse(uriString);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream in1 = open(uri);
            BitmapFactory.decodeStream(in1, null, bounds);
            close(in1);

            // 目标边长 = 屏幕最长边，但不超过 MAX_DECODE_SIDE（4K 大图也不至于每张 33MB）
            int target = Math.min(Math.max(screenW(), screenH()), MAX_DECODE_SIDE);
            int sample = 1;
            if (bounds.outWidth > 0 && bounds.outHeight > 0 && target > 0) {
                while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) {
                    sample *= 2;
                }
            }
            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inSampleSize = sample;
            InputStream in2 = open(uri);
            Bitmap bmp = BitmapFactory.decodeStream(in2, null, opt);
            close(in2);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    private InputStream open(Uri uri) throws Exception {
        return ctx.getContentResolver().openInputStream(uri);
    }

    private void close(InputStream in) {
        try {
            if (in != null) in.close();
        } catch (Exception ignored) {
        }
    }

    private int screenW() {
        return ctx.getResources().getDisplayMetrics().widthPixels;
    }

    private int screenH() {
        return ctx.getResources().getDisplayMetrics().heightPixels;
    }

    // ---------------- 视频背景 ----------------

    private boolean startVideo() {
        String uriString = Config.saverVideo();
        if (uriString == null || uriString.isEmpty() || video == null) return false;
        try {
            if (layerA != null) layerA.setVisibility(View.GONE);
            if (layerB != null) layerB.setVisibility(View.GONE);
            if (scrim != null) scrim.setVisibility(View.VISIBLE);

            video.setVisibility(View.VISIBLE);
            video.setVideoURI(Uri.parse(uriString));
            video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    // 屏保静音循环，不打扰休息
                    mp.setVolume(0f, 0f);
                    mp.setLooping(true);
                    try {
                        video.start();
                    } catch (Throwable ignored) {
                    }
                }
            });
            video.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    // 视频坏了就退回静态壁纸，别留黑屏
                    hideVideo();
                    startStatic();
                    return true;
                }
            });
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void hideVideo() {
        if (video == null) return;
        try {
            if (video.isPlaying()) video.stopPlayback();
        } catch (Throwable ignored) {
        }
        video.setVisibility(View.GONE);
    }
}