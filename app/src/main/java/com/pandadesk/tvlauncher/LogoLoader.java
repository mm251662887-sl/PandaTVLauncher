package com.pandadesk.tvlauncher;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 频道台标加载：两线程下载 + 内存 LRU 缓存，不引入第三方图片库。
 * 只缓存内存，不落盘；同一个 ImageView 复用时用 tag 校验，避免串图。
 */
public final class LogoLoader {

    /** 大图也先裁到这么小，一张台标几十字节级别 */
    private static final int MAX_BYTES = 512 * 1024;
    private static final int TIMEOUT_MS = 6000;

    private static final LruCache<String, Bitmap> CACHE;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static {
        int maxKb = (int) Math.min(Runtime.getRuntime().maxMemory() / 1024L / 8L, 16 * 1024L);
        CACHE = new LruCache<String, Bitmap>(maxKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value == null ? 0 : value.getByteCount() / 1024;
            }
        };
    }

    private LogoLoader() {
    }

    /** 给 ImageView 装台标；url 为空或有缓存就直接用，否则后台下载 */
    public static void load(final String url, final ImageView view, final int sizePx) {
        if (view == null) return;
        if (url == null || url.isEmpty() || !url.startsWith("http")) {
            view.setTag(null);
            view.setImageDrawable(null);
            view.setVisibility(android.view.View.GONE);
            return;
        }
        view.setTag(url);
        Bitmap cached = CACHE.get(url);
        if (cached != null && !cached.isRecycled()) {
            view.setVisibility(android.view.View.VISIBLE);
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);
        view.setVisibility(android.view.View.VISIBLE);
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bmp = download(url, sizePx);
                if (bmp == null) return;
                CACHE.put(url, bmp);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        // 行被复用成别的频道了，就别贴上去
                        if (url.equals(String.valueOf(view.getTag()))) {
                            view.setImageBitmap(bmp);
                        }
                    }
                });
            }
        });
    }

    private static Bitmap download(String url, int sizePx) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 PandaTV");
            if (conn.getResponseCode() / 100 != 2) return null;
            InputStream in = new BufferedInputStream(conn.getInputStream());
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            int total = 0;
            while ((len = in.read(buf)) > 0) {
                total += len;
                if (total > MAX_BYTES) break;
                bos.write(buf, 0, len);
            }
            in.close();
            byte[] data = bos.toByteArray();
            if (data.length == 0) return null;

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            int sample = 1;
            int max = Math.max(bounds.outWidth, bounds.outHeight);
            while (max / sample > sizePx * 2) sample *= 2;

            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inSampleSize = Math.max(1, sample);
            return BitmapFactory.decodeByteArray(data, 0, data.length, opt);
        } catch (Throwable t) {
            return null;
        } finally {
            try {
                if (conn != null) conn.disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void clear() {
        CACHE.evictAll();
    }
}