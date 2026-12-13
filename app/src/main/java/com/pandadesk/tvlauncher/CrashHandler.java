package com.pandadesk.tvlauncher;

import android.content.Context;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 全局崩溃捕获：把未捕获异常的堆栈、机型信息与最近一段 logcat 写到
 * files/crash/ 目录，最多保留 MAX_FILES 份，供用户在「设置 → 关于 → 崩溃日志」里查看与复制。
 * 写完后仍交回系统默认处理器，崩溃弹窗 / 系统上报行为不变。
 */
public final class CrashHandler implements Thread.UncaughtExceptionHandler {

    private static final String DIR_NAME = "crash";
    private static final int MAX_FILES = 5;
    /** logcat 最多读取的字节数，避免日志文件过大 */
    private static final int LOGCAT_LIMIT = 64 * 1024;

    private static Thread.UncaughtExceptionHandler previous;
    private static boolean installed = false;

    private CrashHandler() {
    }

    /** 在 Application.onCreate 里调用一次即可 */
    public static void install() {
        if (installed) return;
        installed = true;
        previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new CrashHandler());
    }

    @Override
    public void uncaughtException(Thread thread, Throwable ex) {
        try {
            save(thread, ex);
        } catch (Throwable ignored) {
            // 写日志本身失败不能再抛，否则会掩盖原始异常
        }
        if (previous != null) {
            previous.uncaughtException(thread, ex);
        } else {
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(1);
        }
    }

    // ---------------- 写入 ----------------

    private static void save(Thread thread, Throwable ex) {
        Context ctx = App.get();
        if (ctx == null || ex == null) return;
        File dir = dir(ctx);
        if (!dir.exists() && !dir.mkdirs()) return;

        String name = "crash-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                .format(new Date()) + ".txt";
        File out = new File(dir, name);
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(out);
            StringBuilder sb = new StringBuilder(4096);
            sb.append("=== 熊猫TV桌面 崩溃日志 ===\n");
            sb.append("时间：").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date())).append('\n');
            sb.append("版本：v").append(BuildConfig.VERSION_NAME)
                    .append(" (").append(BuildConfig.VERSION_CODE).append(")\n");
            sb.append("机型：").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
            sb.append("系统：Android ").append(Build.VERSION.RELEASE)
                    .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
            sb.append("ABI：").append(Build.SUPPORTED_ABIS != null
                    ? Arrays.toString(Build.SUPPORTED_ABIS) : "?").append('\n');
            sb.append("线程：").append(thread == null ? "?" : thread.getName()).append('\n');
            sb.append("\n=== 异常堆栈 ===\n");
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            ex.printStackTrace(pw);
            pw.flush();
            sb.append(sw.toString()).append('\n');

            String log = tailLogcat();
            if (log != null && !log.isEmpty()) {
                sb.append("\n=== 最近 logcat ===\n").append(log).append('\n');
            }
            fos.write(sb.toString().getBytes("UTF-8"));
            fos.flush();
        } catch (Throwable ignored) {
            // 部分 ROM 在崩溃现场禁止写盘，忽略即可
        } finally {
            try {
                if (fos != null) fos.close();
            } catch (Throwable ignored) {
            }
        }
        prune(dir);
    }

    /** 读取本进程最近的 logcat（Android 10+ 只能看到自己的日志，正好够用） */
    private static String tailLogcat() {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-t", "400", "-v", "time"});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
                if (sb.length() > LOGCAT_LIMIT) break;
            }
            br.close();
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            try {
                if (p != null) p.destroy();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 只保留最近 MAX_FILES 份 */
    private static void prune(File dir) {
        File[] files = dir.listFiles();
        if (files == null || files.length <= MAX_FILES) return;
        List<File> list = new ArrayList<>(Arrays.asList(files));
        java.util.Collections.sort(list, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        for (int i = MAX_FILES; i < list.size(); i++) {
            try {
                list.get(i).delete();
            } catch (Throwable ignored) {
            }
        }
    }

    // ---------------- 读取（供设置页使用） ----------------

    public static File dir(Context c) {
        return new File(c.getFilesDir(), DIR_NAME);
    }

    public static int count(Context c) {
        File[] files = dir(c).listFiles();
        return files == null ? 0 : files.length;
    }

    /** 最近一次崩溃的文件，没有则返回 null */
    public static File latest(Context c) {
        File[] files = dir(c).listFiles();
        if (files == null || files.length == 0) return null;
        File best = files[0];
        for (File f : files) {
            if (f.lastModified() > best.lastModified()) best = f;
        }
        return best;
    }

    /** 读取最近一次崩溃文本，超长截断 */
    public static String readLatest(Context c, int maxChars) {
        File f = latest(c);
        if (f == null || !f.exists()) return null;
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            byte[] buf = new byte[(int) Math.min(f.length(), maxChars * 3L)];
            int len = in.read(buf);
            if (len <= 0) return null;
            String s = new String(buf, 0, len, "UTF-8");
            return s.length() > maxChars ? s.substring(0, maxChars) + "\n…（已截断）" : s;
        } catch (Throwable t) {
            return null;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void clear(Context c) {
        File[] files = dir(c).listFiles();
        if (files == null) return;
        for (File f : files) {
            try {
                f.delete();
            } catch (Throwable ignored) {
            }
        }
    }
}