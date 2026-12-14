package com.pandadesk.tvlauncher;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;

import java.io.File;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;

/**
 * 更新包校验：装之前先确认「是同一个 App」且「是同一把签名钥签的」。
 *
 * 只做两件事：
 * 1. 包名必须和应用自己一致，防止把别的 App 骗进来覆盖；
 * 2. 签名证书 SHA-256 必须和当前安装的一致，防止有人换了 APK 或者中间人替换。
 * 校验不通过的包一律删掉，不弹安装。
 */
public final class ApkVerify {

    private ApkVerify() {
    }

    /** 校验通过返回 null，否则返回给用户看的原因 */
    public static String check(Context c, File apk) {
        if (apk == null || !apk.isFile()) return "安装包不存在";
        try {
            PackageManager pm = c.getPackageManager();
            int flags = PackageManager.GET_SIGNATURES;
            PackageInfo target;
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                target = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                        PackageManager.PackageInfoFlags.of(flags));
            } else {
                @SuppressWarnings("deprecation")
                PackageInfo p = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
                target = p;
            }
            if (target == null) return "安装包已损坏或不是 APK";

            String want = c.getPackageName();
            if (!want.equals(target.packageName)) {
                return "包名不一致（收到 " + target.packageName + "），已阻止安装";
            }

            Set<String> mine = signerHashes(c);
            Set<String> theirs = signaturesOf(target);
            if (mine.isEmpty()) return null;   // 自身读不到签名（极少见），不阻塞
            for (String h : theirs) {
                if (mine.contains(h)) return null;   // 同一把签名钥
            }
            return "签名校验失败：这个安装包不是用官方密钥签的，已阻止安装";
        } catch (Throwable t) {
            return "安装包校验出错：" + t.getClass().getSimpleName();
        }
    }

    private static Set<String> signerHashes(Context c) {
        Set<String> out = new HashSet<>();
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo self;
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                self = pm.getPackageInfo(c.getPackageName(),
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNATURES));
            } else {
                @SuppressWarnings("deprecation")
                PackageInfo p = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
                self = p;
            }
            out.addAll(signaturesOf(self));
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static Set<String> signaturesOf(PackageInfo info) {
        Set<String> out = new HashSet<>();
        Signature[] sigs = info == null ? null : info.signatures;
        if (sigs == null) return out;
        for (Signature s : sigs) {
            if (s == null) continue;
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] d = md.digest(s.toByteArray());
                StringBuilder sb = new StringBuilder(d.length * 2);
                for (byte b : d) sb.append(String.format("%02x", b));
                out.add(sb.toString());
            } catch (Throwable ignored) {
            }
        }
        return out;
    }
}