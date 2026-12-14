package com.pandadesk.tvlauncher;

import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.Locale;

/**
 * 文件互传：TV 端起一个局域网服务器，手机扫码打开网页即可双向传文件。
 *
 * 只在本页可见期间对外提供服务，退出即关，避免常驻端口被乱用。
 */
public class TransferActivity extends BaseActivity {

    private LanTransferServer server;
    private ImageView ivQr;
    private TextView tvIp, tvPort, tvAlt, tvCode, tvState, tvQrTip, tvDir, tvEmpty, tvListTitle;
    private LinearLayout llFiles;

    private final Handler ui = new Handler(Looper.getMainLooper());

    private int dp(float v) {
        return UiUtil.dp(this, v);
    }

    private int color(int res) {
        return androidx.core.content.ContextCompat.getColor(this, res);
    }

    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {
            renderFiles();
            ui.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transfer);
        applyImmersive(this);

        ivQr = findViewById(R.id.iv_qr);
        tvIp = findViewById(R.id.tv_ip);
        tvPort = findViewById(R.id.tv_port);
        tvAlt = findViewById(R.id.tv_alt);
        tvCode = findViewById(R.id.tv_code);
        tvState = findViewById(R.id.tv_state);
        tvQrTip = findViewById(R.id.tv_qr_tip);
        tvDir = findViewById(R.id.tv_dir);
        tvEmpty = findViewById(R.id.tv_empty);
        tvListTitle = findViewById(R.id.tv_list_title);
        llFiles = findViewById(R.id.ll_files);

        tvDir.setText("保存位置：" + LanTransferServer.defaultDir(this).getAbsolutePath());

        findViewById(R.id.btn_restart).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                restartServer();
            }
        });
        findViewById(R.id.btn_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopServer();
                toast("互传服务已关闭");
                finish();
            }
        });
        findViewById(R.id.btn_clear).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmClear();
            }
        });

        server = LanTransferServer.get(this);
        server.setListener(new LanTransferServer.Listener() {
            @Override
            public void onReceived(final File file) {
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        toast("收到文件：" + file.getName());
                        renderFiles();
                        maybeInstallApk(file);
                    }
                });
            }
        });
        startServer();
    }

    private void startServer() {
        int p = server.start();
        if (p <= 0) {
            tvQrTip.setVisibility(View.VISIBLE);
            tvQrTip.setText("端口被占用，点「重新生成地址」重试");
            tvIp.setText("未连接网络");
            tvPort.setText("-");
            tvState.setText("启动失败");
            return;
        }
        String url = server.url();
        java.util.List<String> ips = LanTransferServer.lanIps();
        String main = ips.isEmpty() ? "127.0.0.1" : ips.get(0);
        tvIp.setText(main);
        tvPort.setText(String.valueOf(p));
        tvCode.setText("配对码 " + server.token() + " · 手动输地址时要带上，例如 http://" + main + ":" + p + "/?k=" + server.token());
        StringBuilder alt = new StringBuilder();
        for (int i = 1; i < ips.size(); i++) {
            if (alt.length() > 0) alt.append("　");
            alt.append("http://").append(ips.get(i)).append(":").append(p);
        }
        if (alt.length() > 0) {
            tvAlt.setText("备用地址（主地址打不开时换这个）：" + alt);
            tvAlt.setVisibility(View.VISIBLE);
        } else {
            tvAlt.setVisibility(View.GONE);
        }
        Bitmap qr = QrCode.make(url, 720);
        if (qr != null) {
            ivQr.setImageBitmap(qr);
            ivQr.setVisibility(View.VISIBLE);
            tvQrTip.setVisibility(View.GONE);
        } else {
            tvQrTip.setVisibility(View.VISIBLE);
            tvQrTip.setText("二维码生成失败，请手动输入上方地址");
        }
        tvState.setText("服务运行中 · 只有扫这个码（或输带配对码的地址）才能传文件");
        renderFiles();
    }

    private void restartServer() {
        server.stop();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                startServer();
            }
        }, 300);
    }

    private void stopServer() {
        ui.removeCallbacks(refreshTask);
        if (server != null) {
            server.setListener(null);
            server.stop();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (server != null && !server.isRunning()) startServer();
        ui.removeCallbacks(refreshTask);
        ui.post(refreshTask);
    }

    @Override
    protected void onDestroy() {
        stopServer();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- 文件列表

    private void renderFiles() {
        if (llFiles == null || isFinishing()) return;
        File dir = LanTransferServer.defaultDir(this);
        File[] files = dir.listFiles();
        llFiles.removeAllViews();
        int count = 0;
        long total = 0;
        if (files != null) {
            java.util.Arrays.sort(files, new java.util.Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    return Long.compare(b.lastModified(), a.lastModified());
                }
            });
            for (final File f : files) {
                if (!f.isFile()) continue;
                count++;
                total += f.length();
                llFiles.addView(row(f));
            }
        }
        tvEmpty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        tvListTitle.setText("已收到的文件（" + count + "）· " + size(total));
    }

    private View row(final File f) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int pad = dp(8);
        r.setPadding(0, pad, 0, pad);

        TextView name = new TextView(this);
        name.setText(f.getName());
        name.setTextColor(color(R.color.text_primary));
        name.setTextSize(14);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        name.setLayoutParams(lp);
        r.addView(name);

        TextView size = new TextView(this);
        size.setText(size(f.length()));
        size.setTextColor(color(R.color.text_secondary));
        size.setTextSize(12);
        size.setPadding(pad, 0, pad, 0);
        r.addView(size);

        TextView act = new TextView(this);
        boolean apk = f.getName().toLowerCase(Locale.US).endsWith(".apk");
        act.setText(apk ? "安装" : "打开");
        act.setTextColor(color(R.color.gold));
        act.setTextSize(13);
        act.setPadding(pad, 0, pad, 0);
        act.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (f.getName().toLowerCase(Locale.US).endsWith(".apk")) {
                    ApkInstaller.installFile(TransferActivity.this, f, "安装 " + f.getName());
                } else {
                    openWith(f);
                }
            }
        });
        r.addView(act);

        TextView del = new TextView(this);
        del.setText("删除");
        del.setTextColor(color(R.color.text_secondary));
        del.setTextSize(13);
        del.setPadding(pad, 0, 0, 0);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (f.delete()) {
                    toast("已删除 " + f.getName());
                    renderFiles();
                }
            }
        });
        r.addView(del);
        return r;
    }

    private void openWith(File f) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(android.net.Uri.fromFile(f), guessMime(f.getName()));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable t) {
            toast("没有能打开 " + f.getName() + " 的应用");
        }
    }

    private static String guessMime(String name) {
        String n = name.toLowerCase(Locale.US);
        if (n.endsWith(".mp4") || n.endsWith(".mkv") || n.endsWith(".avi")) return "video/*";
        if (n.endsWith(".mp3") || n.endsWith(".flac") || n.endsWith(".m4a")) return "audio/*";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")) return "image/*";
        if (n.endsWith(".apk")) return "application/vnd.android.package-archive";
        return "*/*";
    }

    private void maybeInstallApk(File f) {
        if (!f.getName().toLowerCase(Locale.US).endsWith(".apk")) return;
        ApkInstaller.installFile(this, f, "安装收到的 " + f.getName());
    }

    private void confirmClear() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("清空收到的文件？")
                .setMessage("会删除互传目录下的全部文件，不可恢复。")
                .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        File[] files = LanTransferServer.defaultDir(TransferActivity.this).listFiles();
                        int n = 0;
                        if (files != null) {
                            for (File f : files) {
                                if (f.isFile() && f.delete()) n++;
                            }
                        }
                        toast("已删除 " + n + " 个文件");
                        renderFiles();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private static String size(long bytes) {
        if (bytes >= 1024L * 1024 * 1024) return String.format(Locale.US, "%.2f GB", bytes / 1073741824.0);
        if (bytes >= 1024L * 1024) return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
        if (bytes >= 1024) return (bytes / 1024) + " KB";
        return bytes + " B";
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}