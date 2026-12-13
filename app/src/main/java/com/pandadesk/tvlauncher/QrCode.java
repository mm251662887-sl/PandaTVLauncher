package com.pandadesk.tvlauncher;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

/** 二维码生成（ZXing 核心库，纯 Java，无 Android 依赖的部分） */
public final class QrCode {

    private QrCode() {
    }

    /**
     * @param text   内容（一般是 http://192.168.x.x:8080/）
     * @param size   输出边长像素
     * @param dark   码点颜色（默认近黑）
     * @param light  底色（默认纯白，扫码最稳）
     */
    public static Bitmap make(String text, int size, int dark, int light) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 2);
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            int w = m.getWidth();
            int h = m.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                int off = y * w;
                for (int x = 0; x < w; x++) {
                    pixels[off + x] = m.get(x, y) ? dark : light;
                }
            }
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bmp.setPixels(pixels, 0, w, 0, 0, w, h);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public static Bitmap make(String text, int size) {
        return make(text, size, Color.rgb(16, 18, 22), Color.WHITE);
    }
}