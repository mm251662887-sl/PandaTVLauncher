package com.pandadesk.tvlauncher;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 信号源：三种获取方式集中在一页。
 * ① 官方清单自动更新　② 家庭宽带组播（udpxy）　③ 免费 TV 应用商店清单
 */
public class SourceActivity extends BaseActivity {

    private LinearLayout content;
    private boolean busy = false;

    private interface Setter {
        void value(String text);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundResource(R.drawable.bg_root);
        sv.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.page_pad_h);
        content.setPadding(pad,
                getResources().getDimensionPixelSize(R.dimen.page_pad_top),
                pad,
                getResources().getDimensionPixelSize(R.dimen.page_pad_bottom));
        sv.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sv);
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (content.getChildCount() > 0) rebuild();
    }

    private void rebuild() {
        content.removeAllViews();
        build();
    }

    private int dp(float v) {
        return UiUtil.dp(this, v);
    }

    private int color(int res) {
        return ContextCompat.getColor(this, res);
    }

    private void build() {
        TextView title = new TextView(this);
        title.setText("信号源");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(color(R.color.text_primary));
        content.addView(title);

        TextView sub = new TextView(this);
        sub.setText("三种获取直播信号的途径：官方清单自动更新 / 家庭宽带组播 / 免费应用商店");
        sub.setTextSize(12);
        sub.setTextColor(color(R.color.text_secondary));
        sub.setPadding(0, dp(6), 0, dp(4));
        content.addView(sub);

        buildOfficial();
        buildUdp();
        buildStore();

        TextView foot = new TextView(this);
        foot.setText("信号源只为本机播放服务，内容版权归原播出机构；请仅用于个人与家庭观看");
        foot.setTextSize(10);
        foot.setTextColor(0x80A7B5C6);
        foot.setPadding(dp(6), dp(18), dp(6), dp(6));
        content.addView(foot);
    }

    // ---------------- ① 官方清单 ----------------

    private void buildOfficial() {
        addSection("① 官方信号源 · 自动更新");

        String last = Config.officialLast() <= 0 ? "还没有更新过"
                : "上次更新：" + new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
                .format(new Date(Config.officialLast()));
        addCard("官方清单自动更新",
                last + " · 已收录 " + Config.officialCount() + " 个频道\n"
                        + "清单地址：" + firstLine(Config.officialUrlsRaw()),
                "更新", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        doRefreshOfficial(false);
                    }
                });

        addSwitch("每天自动更新一次",
                "开机后超过 24 小时会自动重新拉取清单，可用频道自动进入直播列表",
                Config.officialAuto(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        Config.setOfficialAuto(checked);
                        toast(checked ? "已开启每日自动更新" : "已关闭自动更新");
                    }
                });

        addCard("更新前先探活（慢一些，更干净）",
                "逐个请求清单里的地址，只保留能连通的；频道多时可能耗时 1 分钟",
                "探活更新", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        doRefreshOfficial(true);
                    }
                });

        addCard("清单地址（可多行）",
                firstLine(Config.officialUrlsRaw()) + "\n可以换成你自己抓的官方直链 m3u",
                "编辑", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        inputDialog("官方清单地址", Config.officialUrlsRaw(),
                                "每行一个 m3u 地址", true, new Setter() {
                                    @Override
                                    public void value(String text) {
                                        Config.setOfficialUrls(text);
                                        toast("已保存清单地址");
                                        rebuild();
                                    }
                                });
                    }
                });
    }

    private void doRefreshOfficial(final boolean probe) {
        if (busy) {
            toast("正在处理，请稍候");
            return;
        }
        busy = true;
        toast(probe ? "开始更新并探活，请稍候…" : "开始更新官方清单…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int n = SourceRepo.refreshOfficial(SourceActivity.this, probe);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        toast(n > 0 ? "已收录 " + n + " 个频道，回到直播即生效"
                                : "更新失败，请检查网络或清单地址");
                        rebuild();
                    }
                });
            }
        }).start();
    }

    // ---------------- ② 家庭组播 ----------------

    private void buildUdp() {
        addSection("② 家庭宽带 · 组播转单播");

        addCard("先装好 udpxy（或在路由器上开 IGMP 代理）",
                "光猫的 IPTV 口接路由器 → 局域网跑 udpxy → 本机填它的地址，"
                        + "就能拿到无广告、不依赖外网的组播信号。",
                null, null);

        addCard("udpxy 地址",
                Config.udpxyHost().isEmpty() ? "还没填，例如 192.168.1.1:4022"
                        : Config.udpxyHost(), "填写", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                inputDialog("udpxy 地址", Config.udpxyHost(),
                        "例如 192.168.1.1:4022，可带 http://", false, new Setter() {
                            @Override
                            public void value(String text) {
                                Config.setUdpxyHost(text.trim());
                                rebuild();
                            }
                        });
            }
        });

        int lines = Config.udpxyList().trim().isEmpty() ? 0
                : Config.udpxyList().trim().split("\n").length;
        addCard("组播频道列表",
                lines == 0 ? "还没填。格式：频道名,udp://@239.1.1.1:1234（每行一个）"
                        : "已填 " + lines + " 行，生成后可用 " + Config.udpxyCount() + " 个",
                "编辑", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        inputDialog("组播频道列表（每行：频道名,udp://@239.x.x.x:端口）",
                                Config.udpxyList(), "", true, new Setter() {
                                    @Override
                                    public void value(String text) {
                                        Config.setUdpxyList(text);
                                        rebuild();
                                    }
                                });
                    }
                });

        addCard("生成并测试",
                "把每行转成 http://udpxy地址/udp/组播地址，逐个测通后写进本地清单",
                "生成", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        doBuildUdp();
                    }
                });
    }

    private void doBuildUdp() {
        if (busy) {
            toast("正在处理，请稍候");
            return;
        }
        if (Config.udpxyHost().isEmpty()) {
            toast("先填 udpxy 地址");
            return;
        }
        if (Config.udpxyList().trim().isEmpty()) {
            toast("先填组播频道列表");
            return;
        }
        busy = true;
        toast("正在生成并测试，请稍候…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int n = SourceRepo.buildUdp(SourceActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        toast(n > 0 ? "已生成 " + n + " 个组播频道" : "一个都没连通，检查 udpxy 地址");
                        rebuild();
                    }
                });
            }
        }).start();
    }

    // ---------------- ③ 商店清单 ----------------

    private void buildStore() {
        addSection("③ TV 应用商店 · 免费清单");

        addCard("应用清单地址（可多行）",
                Config.storeUrls().isEmpty()
                        ? "还没配置。填 JSON 清单后，应用下载页会合并展示"
                        : "已配置 " + Config.storeUrls().size() + " 个清单",
                "编辑", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        inputDialog("商店清单地址", Config.storeUrlsRaw(),
                                "每行一个 JSON 地址，结构见 README", true, new Setter() {
                                    @Override
                                    public void value(String text) {
                                        Config.setStoreUrls(text);
                                        toast("已保存商店清单");
                                        rebuild();
                                    }
                                });
                    }
                });

        addCard("打开应用下载", "合并展示所有清单里的应用，也可直接安装本地 APK",
                "打开", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(SourceActivity.this, StoreActivity.class));
                    }
                });
    }

    // ---------------- UI 辅助 ----------------

    private void addSection(String name) {
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(color(R.color.accent));
        t.setPadding(dp(6), dp(18), 0, dp(8));
        content.addView(t);
    }

    private void addCard(String title, String desc, String action, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        row.setLayoutParams(lp);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setPadding(dp(20), dp(16), dp(20), dp(16));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(color(R.color.text_primary));
        col.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(11);
        d.setTextColor(color(R.color.text_secondary));
        d.setPadding(0, dp(4), 0, 0);
        col.addView(d);
        row.addView(col);

        if (action != null) {
            TextView a = new TextView(this);
            a.setText(action);
            a.setTextSize(12);
            a.setTextColor(color(R.color.gold));
            a.setBackgroundResource(R.drawable.bg_chip);
            a.setPadding(dp(16), dp(8), dp(16), dp(8));
            row.addView(a);
            row.setFocusable(true);
            row.setClickable(true);
        }
        if (click != null) {
            row.setOnClickListener(click);
            UiUtil.focusScale(row);
        }
        content.addView(row);
    }

    private void addSwitch(String title, String desc, boolean checked,
                           final CompoundButton.OnCheckedChangeListener listener) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(80));
        lp.bottomMargin = dp(10);
        row.setLayoutParams(lp);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setPadding(dp(20), 0, dp(20), 0);
        row.setFocusable(true);
        row.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(color(R.color.text_primary));
        col.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(11);
        d.setTextColor(color(R.color.text_secondary));
        d.setPadding(0, dp(3), 0, 0);
        col.addView(d);
        row.addView(col);

        final Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setFocusable(false);
        sw.setClickable(false);
        row.addView(sw);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sw.setChecked(!sw.isChecked());
                listener.onCheckedChanged(sw, sw.isChecked());
            }
        });
        UiUtil.focusScale(row);
        content.addView(row);
    }

    private void inputDialog(String title, String value, String hint, boolean multiline,
                             final Setter setter) {
        final EditText et = new EditText(this);
        et.setText(value == null ? "" : value);
        et.setHint(hint);
        et.setTextSize(13);
        et.setTextColor(color(R.color.text_primary));
        et.setInputType(InputType.TYPE_CLASS_TEXT
                | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : InputType.TYPE_TEXT_VARIATION_URI));
        et.setPadding(dp(18), dp(10), dp(18), dp(10));
        et.setSingleLine(!multiline);
        et.setMinLines(multiline ? 4 : 1);

        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setView(et)
                .setPositiveButton("保存", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        setter.value(et.getText().toString());
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private String firstLine(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "（空）";
        String[] lines = raw.trim().split("\n");
        return lines.length == 0 ? "（空）" : lines[0].trim();
    }

    @Override
    public void onBackPressed() {
        finish();
    }
}