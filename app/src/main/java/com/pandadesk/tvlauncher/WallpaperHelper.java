package com.pandadesk.tvlauncher;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.View;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * 壁纸管理：默认渐变 / 系统壁纸 / 自定义图片三种模式。
 */
public final class WallpaperHelper {

    private static final String FILE_NAME = "wallpaper.jpg";
    private static final int MAX_EDGE = 2560;

    private WallpaperHelper() {
    }

    public static File customFile(Context c) {
        String path = Config.wallpaperPath();
        if (path != null && !path.isEmpty()) {
            File f = new File(path);
            if (f.exists()) return f;
        }
        return new File(c.getFilesDir(), FILE_NAME);
    }

    public static String typeName() {
        switch (Config.wallpaperType()) {
            case Config.WALLPAPER_SYSTEM:
                return "跟随系统壁纸";
            case Config.WALLPAPER_CUSTOM:
                return "自定义图片";
            default:
                return "默认渐变";
        }
    }

    /** 把当前壁纸套到 ImageView 上，scrim 为可选的暗化遮罩 */
    public static void applyTo(Context c, ImageView iv, View scrim) {
        if (iv == null) return;
        Bitmap bmp = null;
        int type = Config.wallpaperType();
        if (type == Config.WALLPAPER_CUSTOM) {
            bmp = decode(customFile(c));
        } else if (type == Config.WALLPAPER_SYSTEM) {
            bmp = systemWallpaper(c);
        }
        if (bmp == null) {
            iv.setImageDrawable(null);
            iv.setVisibility(View.GONE);
            if (scrim != null) scrim.setVisibility(View.GONE);
            return;
        }
        iv.setImageBitmap(bmp);
        iv.setVisibility(View.VISIBLE);
        if (scrim != null) {
            scrim.setVisibility(Config.wallpaperDim() ? View.VISIBLE : View.GONE);
        }
    }

    public static Bitmap systemWallpaper(Context c) {
        try {
            WallpaperManager wm = WallpaperManager.getInstance(c);
            Drawable d = wm.getDrawable();
            if (d instanceof BitmapDrawable) {
                return ((BitmapDrawable) d).getBitmap();
            }
            if (d != null) {
                int w = Math.max(1, d.getIntrinsicWidth());
                int h = Math.max(1, d.getIntrinsicHeight());
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                android.graphics.Canvas canvas = new android.graphics.Canvas(b);
                d.setBounds(0, 0, w, h);
                d.draw(canvas);
                return b;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static Bitmap decode(File f) {
        if (f == null || !f.exists()) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
            int sample = 1;
            int max = Math.max(bounds.outWidth, bounds.outHeight);
            while (max / sample > MAX_EDGE) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = Math.max(1, sample);
            return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 保存用户选择的图片为壁纸，返回是否成功 */
    public static boolean saveCustom(Context c, Uri uri) {
        if (uri == null) return false;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            File target = new File(c.getFilesDir(), FILE_NAME);
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) return false;
            out = new FileOutputStream(target);
            byte[] buf = new byte[16 * 1024];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            out.flush();
            Config.setWallpaperPath(target.getAbsolutePath());
            Config.setWallpaperType(Config.WALLPAPER_CUSTOM);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
            try {
                if (out != null) out.close();
            } catch (Throwable ignored) {
            }
        }
    }
}