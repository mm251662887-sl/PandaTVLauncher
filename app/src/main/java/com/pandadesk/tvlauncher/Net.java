package com.pandadesk.tvlauncher;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 极简网络工具：只做 GET 文本请求，避免引入额外依赖。
 */
public final class Net {

    private static final String UA =
            "Mozilla/5.0 (Linux; Android 11; PandaTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/110.0 Safari/537.36";

    private Net() {
    }

    public static String get(String url, int connectTimeout, int readTimeout) {
        HttpURLConnection conn = null;
        try {
            URL u = new URL(url);
            conn = (HttpURLConnection) u.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(connectTimeout);
            conn.setReadTimeout(readTimeout);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "*/*");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                return null;
            }
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                bos.write(buf, 0, len);
            }
            in.close();
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public static String get(String url) {
        return get(url, 8000, 15000);
    }
}