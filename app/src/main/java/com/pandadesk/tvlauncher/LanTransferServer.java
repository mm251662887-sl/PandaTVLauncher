package com.pandadesk.tvlauncher;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 极简局域网 HTTP 服务器：给「文件互传」用。
 *
 * 不引第三方框架，直接 ServerSocket + 手写 HTTP/1.1 解析，够用且体积为零。
 * 路由：
 *   GET  /                     手机端网页（上传 + 文件列表 + 下载）
 *   GET  /api/list             文件列表 JSON
 *   POST /api/upload           multipart/form-data 上传，落到接收目录
 *   GET  /api/download?name=   下载文件
 *   POST /api/delete?name=     删除文件
 */
public final class LanTransferServer {

    public static final int DEFAULT_PORT = 8080;

    /** 收到新文件时回调（用于刷列表、自动弹安装 APK） */
    public interface Listener {
        void onReceived(final File file);
    }

    private static LanTransferServer instance;

    private final Context app;
    private ServerSocket server;
    private Thread acceptThread;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final AtomicInteger counter = new AtomicInteger(0);
    private volatile boolean running = false;
    /** 配对码：每次启动随机生成，URL 里带上它，局域网里的陌生设备即便猜到 IP 也读不到文件 */
    private volatile String token = "";
    private int port = DEFAULT_PORT;
    private File dir;
    private Listener listener;

    private LanTransferServer(Context ctx) {
        this.app = ctx == null ? null : ctx.getApplicationContext();
        this.dir = defaultDir(app);
        if (!dir.exists()) dir.mkdirs();
    }

    /** 直接指定接收目录（JVM 下跑集成测试用，不碰 Android API） */
    LanTransferServer(File dir) {
        this.app = null;
        this.dir = dir;
        if (!dir.exists()) dir.mkdirs();
    }

    LanTransferServer(File dir, int port) {
        this(dir);
        this.port = port;
    }

    public static synchronized LanTransferServer get(Context ctx) {
        if (instance == null) instance = new LanTransferServer(ctx);
        return instance;
    }

    public static File defaultDir(Context ctx) {
        File base = ctx.getExternalFilesDir(null);
        if (base == null) base = ctx.getFilesDir();
        return new File(base, "transfer");
    }

    public File dir() {
        return dir;
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public boolean isRunning() {
        return running && server != null && !server.isClosed();
    }

    public int port() {
        return port;
    }

    /** 启动；端口占用就往后顺延几个 */
    public synchronized int start() {
        if (isRunning()) return port;
        token = newToken();
        for (int p = port; p < port + 10; p++) {
            try {
                server = new ServerSocket(p);
                server.setReuseAddress(true);
                port = p;
                break;
            } catch (IOException e) {
                server = null;
            }
        }
        if (server == null) return -1;
        running = true;
        acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (running) {
                    try {
                        final Socket s = server.accept();
                        pool.execute(new Runnable() {
                            @Override
                            public void run() {
                                handle(s);
                            }
                        });
                    } catch (IOException e) {
                        break;
                    }
                }
            }
        }, "lan-transfer-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
        return port;
    }

    public synchronized void stop() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (IOException ignored) {
        }
        server = null;
        if (acceptThread != null) acceptThread.interrupt();
        acceptThread = null;
    }

    public String url() {
        String ip = lanIp();
        return "http://" + (ip == null ? "127.0.0.1" : ip) + ":" + port + "/?k=" + token;
    }

    /** 当前配对码（电视上显示给用户，手机上输地址时要用） */
    public String token() {
        return token;
    }

    private static String newToken() {
        final String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // 去掉 0/O/1/I 等易混字符
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) sb.append(chars.charAt(rnd.nextInt(chars.length())));
        return sb.toString();
    }

    /** 校验配对码：来自 query 的 k 参数，或请求头 X-Panda-Key */
    private boolean authorized(Map<String, String> params, Map<String, String> headers) {
        String t = token;
        if (t == null || t.isEmpty()) return true;  // 未启动时不做校验（仅在测试构造下出现）
        String given = params.get("k");
        if (given == null || given.isEmpty()) given = headers.get("x-panda-key");
        return given != null && given.trim().equalsIgnoreCase(t);
    }

    /** 所有可用局域网 IPv4，第一个为主地址 */
    public static java.util.List<String> lanIps() {
        java.util.List<String> list = new java.util.ArrayList<>();
        try {
            java.util.List<NetworkInterface> nis = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface ni : nis) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                String n = ni.getName() == null ? "" : ni.getName();
                if (n.startsWith("rmnet") || n.startsWith("ccmni") || n.startsWith("p2p")) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || a.isLoopbackAddress()) continue;
                    String ip = a.getHostAddress();
                    if (ip != null && !list.contains(ip)) list.add(ip);
                }
            }
        } catch (Throwable ignored) {
        }
        // 私有网段排前面，扫码连不上的概率更低
        final java.util.List<String> priv = new java.util.ArrayList<>();
        final java.util.List<String> other = new java.util.ArrayList<>();
        for (String ip : list) {
            if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) priv.add(ip);
            else other.add(ip);
        }
        priv.addAll(other);
        return priv;
    }

    /** 取本机局域网 IPv4（优先 192.168 / 10. / 172.16-31 私有段） */
    public static String lanIp() {
        String fallback = null;
        try {
            List<NetworkInterface> nis = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface ni : nis) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                String n = ni.getName() == null ? "" : ni.getName();
                if (n.startsWith("rmnet") || n.startsWith("ccmni") || n.startsWith("p2p")) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!(a instanceof Inet4Address)) continue;
                    if (a.isLoopbackAddress()) continue;
                    String ip = a.getHostAddress();
                    if (ip == null) continue;
                    if (ip.startsWith("192.168.") || ip.startsWith("10.")
                            || ip.startsWith("172.16.") || ip.startsWith("172.17.")
                            || ip.startsWith("172.18.") || ip.startsWith("172.19.")
                            || ip.startsWith("172.2") || ip.startsWith("172.30.")
                            || ip.startsWith("172.31.")) {
                        return ip;
                    }
                    if (fallback == null) fallback = ip;
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    // ---------------------------------------------------------------- 请求处理

    private void handle(Socket s) {
        try {
            s.setSoTimeout(20000);
            InputStream in = new BufferedInputStream(s.getInputStream(), 64 * 1024);
            OutputStream out = new BufferedOutputStream(s.getOutputStream(), 64 * 1024);

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.isEmpty()) {
                s.close();
                return;
            }
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) {
                s.close();
                return;
            }
            String method = parts[0];
            String rawPath = parts[1];

            Map<String, String> headers = new HashMap<>();
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int i = line.indexOf(':');
                if (i > 0) {
                    headers.put(line.substring(0, i).trim().toLowerCase(Locale.US),
                            line.substring(i + 1).trim());
                }
            }

            String path = rawPath;
            String query = "";
            int q = rawPath.indexOf('?');
            if (q >= 0) {
                path = rawPath.substring(0, q);
                query = rawPath.substring(q + 1);
            }
            Map<String, String> params = parseQuery(query);

            // 除了 favicon，所有请求都要带配对码；没带就返回输入页，不泄露文件列表
            boolean pairing = authorized(params, headers);
            if (!pairing && !"/favicon.ico".equals(path)) {
                byte[] body = UNAUTHORIZED.getBytes("UTF-8");
                write(out, 401, "Unauthorized", "text/html; charset=utf-8", body);
                out.flush();
                return;
            }

            if ("/".equals(path) || "/index.html".equals(path)) {
                byte[] body = html().getBytes("UTF-8");
                write(out, 200, "OK", "text/html; charset=utf-8", body);
            } else if ("/api/list".equals(path)) {
                write(out, 200, "OK", "application/json; charset=utf-8", listJson().getBytes("UTF-8"));
            } else if ("/api/upload".equals(path) && "POST".equals(method)) {
                String ctype = headers.get("content-type");
                long len = parseLong(headers.get("content-length"), -1);
                String saved = saveUpload(in, ctype, len, params);
                if (saved == null) {
                    write(out, 400, "Bad Request", "application/json; charset=utf-8",
                            "{\"ok\":false}".getBytes("UTF-8"));
                } else {
                    write(out, 200, "OK", "application/json; charset=utf-8",
                            ("{\"ok\":true,\"name\":\"" + escape(saved) + "\"}").getBytes("UTF-8"));
                }
            } else if ("/api/download".equals(path)) {
                serveFile(out, safeName(params.get("name")));
            } else if ("/api/delete".equals(path) && "POST".equals(method)) {
                File f = new File(dir, safeName(params.get("name")));
                boolean ok = f.exists() && f.isFile() && f.delete();
                write(out, 200, "OK", "application/json; charset=utf-8",
                        ("{\"ok\":" + ok + "}").getBytes("UTF-8"));
            } else if ("/favicon.ico".equals(path)) {
                write(out, 204, "No Content", "text/plain", new byte[0]);
            } else {
                write(out, 404, "Not Found", "text/plain; charset=utf-8",
                        "404".getBytes("UTF-8"));
            }
            out.flush();
        } catch (Throwable ignored) {
        } finally {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static long parseLong(String s, long def) {
        try {
            return Long.parseLong(s.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    /** 取 multipart 里的文件，写到接收目录；失败返回 null */
    private String saveUpload(InputStream in, String contentType, long contentLength,
                              Map<String, String> params) {
        try {
            String fileName = safeName(params.get("name"));
            if (contentType != null && contentType.toLowerCase(Locale.US).startsWith("multipart/")) {
                String boundary = null;
                for (String seg : contentType.split(";")) {
                    String t = seg.trim();
                    if (t.toLowerCase(Locale.US).startsWith("boundary=")) {
                        boundary = t.substring("boundary=".length()).trim();
                        if (boundary.startsWith("\"") && boundary.endsWith("\"") && boundary.length() > 1) {
                            boundary = boundary.substring(1, boundary.length() - 1);
                        }
                    }
                }
                if (boundary == null) return null;
                return readMultipart(in, boundary);
            }
            // 非 multipart：整个 body 就是文件内容
            if (fileName == null) fileName = "upload-" + System.currentTimeMillis();
            File dst = uniqueFile(fileName);
            long n = copy(in, dst, contentLength);
            if (n <= 0) {
                dst.delete();
                return null;
            }
            notifyReceived(dst);
            return dst.getName();
        } catch (Throwable t) {
            return null;
        }
    }

    private String readMultipart(InputStream in, String boundary) throws IOException {
        byte[] start = ("--" + boundary).getBytes("UTF-8");
        byte[] delim = ("\r\n--" + boundary).getBytes("UTF-8");
        // 找到第一个 part 头
        if (!skipUntil(in, start)) return null;
        // 跳过 "--\r\n"
        readLine(in);
        String fileName = null;
        String header;
        while ((header = readLine(in)) != null && !header.isEmpty()) {
            String lower = header.toLowerCase(Locale.US);
            if (lower.startsWith("content-disposition")) {
                fileName = fileNameFromDisposition(header);
            }
        }
        if (fileName == null) fileName = "upload-" + System.currentTimeMillis();
        File dst = uniqueFile(fileName);
        long n = copyUntil(in, dst, delim);
        if (n <= 0) {
            dst.delete();
            return null;
        }
        // 收集剩余 part（忽略，只取第一个文件）
        notifyReceived(dst);
        return dst.getName();
    }

    private static String fileNameFromDisposition(String header) {
        String[] segs = header.split(";");
        for (String seg : segs) {
            String t = seg.trim();
            if (t.toLowerCase(Locale.US).startsWith("filename*=")) {
                // filename*=UTF-8''xxx 形式
                int i = t.indexOf("''");
                if (i > 0) return decode(t.substring(i + 2));
            }
            if (t.toLowerCase(Locale.US).startsWith("filename=")) {
                String v = t.substring("filename=".length()).trim();
                if (v.startsWith("\"") && v.endsWith("\"") && v.length() > 1) {
                    v = v.substring(1, v.length() - 1);
                }
                String d = decode(v);
                return d == null || d.isEmpty() ? null : d;
            }
        }
        return null;
    }

    private static String decode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s;
        } catch (IllegalArgumentException e) {
            return s;
        }
    }

    private void notifyReceived(final File f) {
        final Listener l = listener;
        if (l != null) l.onReceived(f);
    }

    private void serveFile(OutputStream out, String name) throws IOException {
        if (name == null) {
            write(out, 400, "Bad Request", "text/plain", "bad name".getBytes("UTF-8"));
            return;
        }
        File f = new File(dir, name);
        if (!f.exists() || !f.isFile() || !f.getCanonicalPath().startsWith(dir.getCanonicalPath())) {
            write(out, 404, "Not Found", "text/plain", "not found".getBytes("UTF-8"));
            return;
        }
        String head = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: application/octet-stream\r\n"
                + "Content-Length: " + f.length() + "\r\n"
                + "Content-Disposition: attachment; filename=\"" + escape(name) + "\"\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes("UTF-8"));
        FileInputStream fis = new FileInputStream(f);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = fis.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            fis.close();
        }
        out.flush();
    }

    // ---------------------------------------------------------------- 工具

    private static final SimpleDateFormat TIME = new SimpleDateFormat("MM-dd HH:mm", Locale.US);

    private String listJson() {
        File[] files = dir.listFiles();
        StringBuilder sb = new StringBuilder("{\"files\":[");
        if (files != null) {
            java.util.Arrays.sort(files, new java.util.Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    return Long.compare(b.lastModified(), a.lastModified());
                }
            });
            boolean first = true;
            for (File f : files) {
                if (!f.isFile()) continue;
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"name\":\"").append(escape(f.getName()))
                        .append("\",\"size\":").append(f.length())
                        .append(",\"time\":\"").append(TIME.format(new Date(f.lastModified())))
                        .append("\"}");
            }
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String escape(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    b.append("\\\"");
                    break;
                case '\\':
                    b.append("\\\\");
                    break;
                case '\n':
                    b.append("\\n");
                    break;
                case '\r':
                    b.append("\\r");
                    break;
                default:
                    if (c < 0x20) b.append(' ');
                    else b.append(c);
            }
        }
        return b.toString();
    }

    /** 去掉路径和后缀里的危险字符 */
    static String safeName(String name) {
        if (name == null) return null;
        String n = name;
        int slash = Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\'));
        if (slash >= 0) n = n.substring(slash + 1);
        n = n.replace("\u0000", "").trim();
        if (n.isEmpty() || n.equals(".") || n.equals("..")) return null;
        return n;
    }

    private File uniqueFile(String name) {
        File f = new File(dir, name);
        if (!f.exists()) return f;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; i < 1000; i++) {
            f = new File(dir, base + "(" + i + ")" + ext);
            if (!f.exists()) return f;
        }
        return new File(dir, base + "-" + System.currentTimeMillis() + ext);
    }

    private static Map<String, String> parseQuery(String q) {
        Map<String, String> m = new HashMap<>();
        if (q == null || q.isEmpty()) return m;
        for (String kv : q.split("&")) {
            int i = kv.indexOf('=');
            if (i > 0) m.put(decode(kv.substring(0, i)), decode(kv.substring(i + 1)));
        }
        return m;
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(128);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') bos.write(b);
        }
        if (b == -1 && bos.size() == 0) return null;
        return new String(bos.toByteArray(), "UTF-8");
    }

    private static boolean skipUntil(InputStream in, byte[] pat) throws IOException {
        int matched = 0;
        int b;
        while ((b = in.read()) != -1) {
            if ((byte) b == pat[matched]) {
                matched++;
                if (matched == pat.length) return true;
            } else {
                matched = ((byte) b == pat[0]) ? 1 : 0;
            }
        }
        return false;
    }

    private static long copy(InputStream in, File dst, long len) throws IOException {
        FileOutputStream fos = new FileOutputStream(dst);
        try {
            BufferedOutputStream bos = new BufferedOutputStream(fos, 64 * 1024);
            byte[] buf = new byte[64 * 1024];
            long remain = len < 0 ? Long.MAX_VALUE : len;
            long total = 0;
            while (remain > 0) {
                int want = (int) Math.min(buf.length, remain);
                int n = in.read(buf, 0, want);
                if (n <= 0) break;
                bos.write(buf, 0, n);
                total += n;
                remain -= n;
            }
            bos.flush();
            return total;
        } finally {
            fos.close();
        }
    }

    /** 流式拷贝，遇到 terminator 停止（terminator 本身不写入）。按 64KB 块扫描，速度比逐字节快两个数量级 */
    private static long copyUntil(InputStream raw, File dst, byte[] term) throws IOException {
        InputStream in = raw instanceof BufferedInputStream
                ? raw : new BufferedInputStream(raw, 64 * 1024);
        BufferedOutputStream fos = new BufferedOutputStream(new FileOutputStream(dst), 64 * 1024);
        long written = 0;
        int matched = 0;
        byte[] buf = new byte[64 * 1024];
        try {
            int r;
            while ((r = in.read(buf, 0, buf.length)) != -1) {
                int i = 0;
                while (i < r) {
                    if (matched == 0) {
                        // 块内快速跳过：直接找到 terminator 首字节
                        int j = i;
                        while (j < r && buf[j] != term[0]) j++;
                        if (j > i) {
                            fos.write(buf, i, j - i);
                            written += j - i;
                            i = j;
                        }
                        if (i >= r) break;
                    }
                    if (buf[i] == term[matched]) {
                        matched++;
                        i++;
                        if (matched == term.length) {
                            fos.flush();
                            return written;
                        }
                    } else {
                        // 失配：已匹配的前缀是普通数据，写回后原地重试
                        if (matched > 0) {
                            fos.write(term, 0, matched);
                            written += matched;
                            matched = 0;
                        }
                    }
                }
            }
            fos.flush();
            return written;
        } finally {
            fos.close();
        }
    }

    private static void write(OutputStream out, int code, String msg, String type, byte[] body)
            throws IOException {
        String head = "HTTP/1.1 " + code + " " + msg + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes("UTF-8"));
        out.write(body);
        out.flush();
    }

    /** 手机端网页：单页，上传 + 列表 + 下载 + 删除 */
    private String html() {
        String k = token == null ? "" : token;
        return HTML.replace("__KEY__", k);
    }

    private static final String UNAUTHORIZED = "<!DOCTYPE html><html lang=\"zh-CN\"><head>"
            + "<meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
            + "<title>需要配对码</title><style>body{margin:0;padding:32px 20px;background:#0f1115;"
            + "color:#e8ecf3;font-family:-apple-system,'PingFang SC','Microsoft YaHei',sans-serif}"
            + "h1{font-size:17px;margin:0 0 10px}p{color:#8b94a6;font-size:14px;line-height:1.7}"
            + "code{background:#1a1e26;padding:2px 6px;border-radius:6px;color:#4c8dff}</style></head><body>"
            + "<h1>这台电视需要配对码</h1>"
            + "<p>请用手机扫描电视上的二维码，或在地址后面加上配对码：<br>"
            + "<code>http://电视IP:端口/?k=配对码</code></p>"
            + "<p>配对码显示在「文件互传」页面，每次开启服务会随机更换。</p>"
            + "</body></html>";

    private static final String HTML = "<!DOCTYPE html><html lang=\"zh-CN\"><head>"
            + "<meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
            + "<title>熊猫TV桌面 · 文件互传</title><style>"
            + "*{box-sizing:border-box}body{margin:0;padding:16px;font-family:-apple-system,"
            + "'PingFang SC','Microsoft YaHei',sans-serif;background:#0f1115;color:#e8ecf3}"
            + "h1{font-size:18px;margin:0 0 4px}p.sub{margin:0 0 16px;color:#8b94a6;font-size:13px}"
            + ".card{background:#1a1e26;border-radius:14px;padding:16px;margin-bottom:14px}"
            + "label.up{display:block;border:2px dashed #2f3846;border-radius:12px;padding:26px 12px;"
            + "text-align:center;color:#7f8ea8;font-size:14px}"
            + "input[type=file]{display:none}"
            + "#bar{height:6px;background:#2a3240;border-radius:3px;overflow:hidden;margin-top:12px;display:none}"
            + "#bar>i{display:block;height:100%;width:0;background:#4c8dff;transition:width .2s}"
            + "ul{list-style:none;margin:0;padding:0}"
            + "li{display:flex;align-items:center;gap:10px;padding:11px 0;border-bottom:1px solid #262d38;font-size:14px}"
            + "li:last-child{border-bottom:none}"
            + ".nm{flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}"
            + ".sz{color:#7f8ea8;font-size:12px;flex:none}"
            + "a.dl{color:#4c8dff;text-decoration:none;font-size:13px;flex:none}"
            + "button.del{background:none;border:none;color:#6b7484;font-size:13px;flex:none}"
            + ".empty{color:#6b7484;font-size:13px;text-align:center;padding:10px 0}"
            + "</style></head><body>"
            + "<h1>熊猫TV桌面 · 文件互传</h1><p class=\"sub\">选文件即可上传到电视；点「下载」把电视上的文件存到手机</p>"
            + "<div class=\"card\"><label class=\"up\" for=\"f\">点击选择文件上传（可多选）</label>"
            + "<input id=\"f\" type=\"file\" multiple><div id=\"bar\"><i></i></div></div>"
            + "<div class=\"card\"><ul id=\"list\"><li class=\"empty\">加载中…</li></ul></div>"
            + "<script>"
            + "const KEY='__KEY__',Q='?k='+KEY;"
            + "const list=document.getElementById('list'),bar=document.getElementById('bar');"
            + "function fmt(n){if(n>1048576)return (n/1048576).toFixed(1)+' MB';if(n>1024)return (n/1024).toFixed(0)+' KB';return n+' B'}"
            + "function esc(s){return s.replace(/[&<>\"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;'}[c]))}"
            + "function refresh(){fetch('/api/list'+Q).then(r=>r.json()).then(d=>{"
            + "if(!d.files.length){list.innerHTML='<li class=\"empty\">还没有文件，先在上面选一个吧</li>';return}"
            + "list.innerHTML=d.files.map(f=>'<li><span class=\"nm\">'+esc(f.name)+'</span>'"
            + "+'<span class=\"sz\">'+fmt(f.size)+'</span>'"
            + "+'<a class=\"dl\" href=\"/api/download?name='+encodeURIComponent(f.name)+'&k='+KEY+'\">下载</a>'"
            + "+'<button class=\"del\" data-n=\"'+esc(f.name)+'\">删除</button></li>').join('');"
            + "list.querySelectorAll('button.del').forEach(b=>b.onclick=()=>{"
            + "if(confirm('删除 '+b.dataset.n+' ?'))fetch('/api/delete?name='+encodeURIComponent(b.dataset.n)+'&k='+KEY,{method:'POST'}).then(refresh)})"
            + "})}"
            + "document.getElementById('f').onchange=function(){"
            + "const fs=[...this.files];if(!fs.length)return;bar.style.display='block';"
            + "let i=0;(function next(){if(i>=fs.length){bar.style.display='none';this.value='';refresh();return}"
            + "const fd=new FormData();fd.append('file',fs[i]);const x=new XMLHttpRequest();"
            + "x.open('POST','/api/upload'+Q);x.upload.onprogress=e=>{if(e.lengthComputable){"
            + "bar.firstElementChild.style.width=((i+e.loaded/e.total)/fs.length*100)+'%'}};"
            + "x.onload=()=>{i++;next()};x.onerror=()=>{alert('上传失败：'+fs[i].name);i++;next()};"
            + "x.send(fd)})()};refresh();setInterval(refresh,4000);"
            + "</script></body></html>";
}