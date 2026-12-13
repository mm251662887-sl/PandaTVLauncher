package com.pandadesk.tvlauncher;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

/**
 * 功能设置页（代码构建 UI，避免 TV 端复杂的布局适配）。
 */
public class SettingsActivity extends BaseActivity {

    private LinearLayout content;
    private boolean built = false;

    private static final int REQ_PICK_WALLPAPER = 3001;
    private static final int REQ_PICK_SLIDES = 3002;
    private static final int REQ_PICK_SAVER_VIDEO = 3003;

    private interface ValueSetter {
        void onValue(String value);
    }

    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundResource(R.drawable.bg_root);
        sv.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = getResources().getDimensionPixelSize(R.dimen.page_pad_h);
        content.setPadding(p,
                getResources().getDimensionPixelSize(R.dimen.page_pad_top),
                p,
                getResources().getDimensionPixelSize(R.dimen.page_pad_bottom));
        sv.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sv);
        buildUi();
        built = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (built) rebuild();
    }

    private void rebuild() {
        content.removeAllViews();
        buildUi();
    }

    private int dp(float v) {
        return UiUtil.dp(this, v);
    }

    private int color(int res) {
        return ContextCompat.getColor(this, res);
    }

    private void buildUi() {
        // 标题
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("功能设置");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(color(R.color.text_primary));
        head.addView(title);
        TextView sub = new TextView(this);
        sub.setText("熊猫TV桌面  v" + BuildConfig.VERSION_NAME + "   ·   包名 " + getPackageName());
        sub.setTextSize(12);
        sub.setTextColor(color(R.color.text_secondary));
        sub.setPadding(0, dp(4), 0, dp(16));
        head.addView(sub);
        content.addView(head);

        // ---------- 桌面 ----------
        addSection("桌面与启动");
        addRow("默认桌面",
                SettingsHelper.isDefaultLauncher(this) ? "已成为系统默认桌面" : "尚未设为默认桌面",
                "去设置", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        SettingsHelper.openHomeSettings(SettingsActivity.this);
                    }
                });
        addSwitch("开机自动启动", "开机或系统升级后自动拉起桌面", Config.autoStart(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setAutoStart(isChecked);
                        toast(isChecked ? "已开启开机自启" : "已关闭开机自启");
                    }
                });
        addSwitch("开机直接进电视直播", "开机 / 升级后跳过桌面，自动播放上次看的频道；返回键回到桌面",
                Config.bootToLive(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setBootToLive(isChecked);
                        toast(isChecked ? "已开启：开机直接看电视" : "已关闭：开机进入桌面");
                    }
                });
        addRow("桌面应用列数", "当前 " + Config.gridCols() + " 列（电视建议 6 列，平板建议 7～8 列）",
                "修改", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseGridCols();
                    }
                });
        addRow("恢复已隐藏的应用", "被隐藏的应用会从桌面移除，可在这里恢复",
                "恢复", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Config.setHiddenApps(new java.util.HashSet<String>());
                        toast("已恢复所有隐藏应用");
                    }
                });

        // ---------- 桌面信息 ----------
        addSection("桌面信息");
        addRow("天气城市", "当前：" + Config.weatherCity() + "（桌面显示当地天气）", "修改",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        inputDialog("天气城市", Config.weatherCity(), "例如：苏州 / 昆山 / 北京",
                                new ValueSetter() {
                                    @Override
                                    public void onValue(String value) {
                                        if (value == null || value.isEmpty()) {
                                            toast("城市不能为空");
                                            return;
                                        }
                                        Config.setWeatherCity(value);
                                        Weather.clearCache(SettingsActivity.this);
                                        toast("已切换为：" + value);
                                        recreate();
                                    }
                                });
                    }
                });

        // ---------- 壁纸与屏保 ----------
        addSection("壁纸与屏保");
        addRow("桌面壁纸", "当前：" + WallpaperHelper.typeName(), "选择",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseWallpaper();
                    }
                });
        addSwitch("壁纸暗化", "壁纸较亮时压暗一层，保证图标与文字清晰", Config.wallpaperDim(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setWallpaperDim(isChecked);
                        toast(isChecked ? "已开启壁纸暗化" : "已关闭壁纸暗化");
                    }
                });
        addRow("屏保动态背景", saverDynamicDesc(), "选择",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseSaverDynamic();
                    }
                });
        addRow("屏保轮播图片", saverSlidesDesc(), "选择",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseSaverSlides();
                    }
                });
        addRow("屏保背景视频", saverVideoDesc(), "选择",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseSaverVideo();
                    }
                });
        addSlider("图标透明度", "调低后桌面卡片更透，壁纸看得更清楚（20%～100%）",
                Config.iconAlpha(), new ValueSetter() {
                    @Override
                    public void onValue(String value) {
                        try {
                            Config.setIconAlpha(Integer.parseInt(value.trim()));
                        } catch (Exception ignored) {
                        }
                    }
                });
        addSwitch("空闲屏保", "无操作一段时间后显示时钟屏保，按任意键返回", Config.screensaverEnabled(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setScreensaverEnabled(isChecked);
                        toast(isChecked ? "已开启空闲屏保" : "已关闭空闲屏保");
                        rebuild();
                    }
                });
        addRow("屏保等待时间", Config.screensaverTimeoutMin() <= 0
                        ? "当前：不自动进入" : "当前：" + Config.screensaverTimeoutMin() + " 分钟无操作",
                "修改", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseScreensaverTimeout();
                    }
                });
        addSwitch("屏保显示秒", "大字号时钟是否显示秒数", Config.screensaverShowSeconds(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setScreensaverShowSeconds(isChecked);
                    }
                });
        addRow("立即预览屏保", "马上进入屏保界面，按任意键返回", "预览",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, ScreensaverActivity.class));
                    }
                });
        addRow("设为系统屏保", "在系统“屏保/Daydream”里选择“熊猫TV桌面”，锁屏待机也能显示",
                "去设置", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            Intent i = new Intent(android.provider.Settings.ACTION_DREAM_SETTINGS);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Throwable t) {
                            toast("本机未提供屏保设置入口");
                        }
                    }
                });

        // ---------- 本地媒体 ----------
        addSection("本地媒体（U盘 / 视频 / 音乐）");
        addRow("打开本地播放", "浏览 U 盘、TF 卡与内置存储里的视频和音频", "进入",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, LocalMediaActivity.class));
                    }
                });
        addRow("全盘文件访问权限", Build.VERSION.SDK_INT >= 30
                        ? (android.os.Environment.isExternalStorageManager()
                        ? "已授权，可浏览全部存储与 U 盘" : "未授权，只能看系统媒体库")
                        : "Android 10 及以下使用普通存储权限",
                "去授权", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (Build.VERSION.SDK_INT >= 30) {
                            try {
                                Intent i = new Intent(
                                        android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        android.net.Uri.parse("package:" + getPackageName()));
                                startActivity(i);
                                return;
                            } catch (Throwable ignored) {
                            }
                            try {
                                startActivity(new Intent(
                                        android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                                return;
                            } catch (Throwable ignored2) {
                            }
                        }
                        toast("Android 10 及以下无需该权限");
                    }
                });
        addRow("支持的格式", "视频 mp4/mkv/ts/m2ts/webm/mov/flv/avi/m3u8；音频 mp3/flac/aac/m4a/wav/ogg/opus", null, null);

        // ---------- 保活 ----------
        // ---------- 系统原生设置 ----------
        addSection("系统原生设置");
        addRow("打开系统设置", "无线网络 / 显示 / 声音 / 存储 / 无障碍等系统页面", "选择",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showSystemSettingsMenu();
                    }
                });
        addRow("本应用信息", "权限、存储占用、默认桌面、电池优化", "进入",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openSystemPage(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    }
                });

        addSection("直播播放");
        addSwitch("显示播放地址", "播放时在顶部信息条显示当前线路地址，便于判断是不是同一个源",
                Config.showStreamUrl(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setShowStreamUrl(isChecked);
                        toast(isChecked ? "已显示当前播放地址" : "已隐藏播放地址");
                    }
                });
        addRow("画面比例", Config.resizeModeName() + "（所有频道统一，不再一会儿宽一会儿窄）", "切换",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseResizeMode();
                    }
                });
        addSwitch("同域名线路折叠", "同一域名只保留一条线路——同域名多为同一上游，换过去广告也一样",
                Config.foldSameHost(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setFoldSameHost(isChecked);
                        toast(isChecked ? "已折叠同域名线路" : "已保留全部线路");
                    }
                });
        addSwitch("显示频道台标", "在频道号后面显示台标图标，由源里的 logo 提供，关掉可省流量",
                Config.showChannelLogo(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setShowChannelLogo(isChecked);
                        toast(isChecked ? "已显示台标" : "已隐藏台标");
                    }
                });

        addSection("后台保活");
        addSwitch("常驻后台", "使用前台服务保持桌面存活，Home 键秒回", Config.keepAlive(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Config.setKeepAlive(isChecked);
                        if (isChecked) {
                            KeepAliveService.start(SettingsActivity.this);
                            toast("已开启常驻后台");
                        } else {
                            KeepAliveService.stop(SettingsActivity.this);
                            toast("已关闭常驻后台");
                        }
                    }
                });
        addRow("电池优化白名单", "关闭系统的省电限制，避免直播时被清理", "去设置",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        SettingsHelper.requestIgnoreBatteryOptimization(SettingsActivity.this);
                    }
                });
        addRow("厂商自启动管理", "小米/华为/OPPO/vivo 等需手动允许自启动", "去设置",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        SettingsHelper.openAutoStartManager(SettingsActivity.this);
                    }
                });

        // ---------- 内容源 ----------
        addSection("频道与应用源");
        final int srcCount = Config.channelUrls().size();
        addRow("直播频道源（可多行）",
                srcCount + " 个源 · 频道自动合并、失败自动换线路", "修改",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        inputDialog("直播源地址（一行一个）", Config.channelUrl(),
                                "每行一个 M3U/M3U8 地址；多个源会合并去重，同名频道的所有线路会依次尝试", 
                                new ValueSetter() {
                            @Override
                            public void onValue(String text) {
                                Config.setChannelUrl(text);
                                toast("已保存，进入直播页点右上角刷新即可生效");
                                recreate();
                            }
                        });
                    }
                });
        addRow("恢复推荐直播源", "央视 + 卫视 + 地方台，每台多线路", "恢复",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Config.setChannelUrl(Config.defaultChannelUrls());
                        toast("已恢复推荐源，刷新后生效");
                        recreate();
                    }
                });
        addSection("版本更新");
        addRow("检查更新", "当前版本 v" + BuildConfig.VERSION_NAME + "（versionCode "
                        + BuildConfig.VERSION_CODE + "）", "检查", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UpdateManager.check(SettingsActivity.this, false);
            }
        });
        addRow("更新地址（version.json）",
                Config.updateUrl().isEmpty() ? "未配置" : shorten(Config.updateUrl(), 56),
                "修改", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        inputDialog("更新信息地址", Config.updateUrl(),
                                "例如 https://your-domain.com/pandatv/version.json",
                                new ValueSetter() {
                                    @Override
                                    public void onValue(String value) {
                                        Config.setUpdateUrl(value);
                                        toast("已保存");
                                        rebuild();
                                    }
                                });
                    }
                });

        // ---------- 数据 ----------
        addSection("数据与隐私");
        addRow("清除浏览记录", "删除应用启动、直播观看与安装记录", "清除",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        HistoryDb.get().clear();
                        toast("浏览记录已清空");
                    }
                });
        addRow("直播线路记忆",
                Config.goodSourceCount() + " 个频道已记住可用线路（切台后直接复用）", "清除",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Config.clearGoodSources();
                        toast("已清除线路记忆，下次会自动重新寻找");
                        rebuild();
                    }
                });
        addRow("崩溃日志",
                "已记录 " + CrashHandler.count(this) + " 份（崩溃时自动保存，可复制发给开发者）",
                "查看", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCrashLog();
                    }
                });
        addRow("恢复默认设置", "直播源、列数、保活等恢复出厂值（不清除应用数据）", "恢复",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        new android.app.AlertDialog.Builder(SettingsActivity.this)
                                .setTitle("恢复默认设置？")
                                .setMessage("将恢复默认直播源、默认列数与默认开关状态。")
                                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        Config.resetAll();
                                        rebuild();
                                        toast("已恢复默认设置");
                                    }
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                });

        // ---------- 关于 ----------
        addSection("关于");
        addRow("熊猫TV桌面", "免费开源的电视桌面 · 版本 " + versionLabel(), "v" +
                (BuildConfig.VERSION_NAME == null ? "?" : BuildConfig.VERSION_NAME), null);
        addRow("作者", "个人开发者 · 有问题或建议欢迎加 QQ 交流", "QQ 251662887",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        copyToClipboard("251662887");
                        toast("QQ 号 251662887 已复制，去 QQ 搜索添加");
                    }
                });
        addRow("开源许可", "GPL-3.0，可自由使用、修改、分发；修改后分发需同样开源", null, null);
        addRow("项目主页", "源码、更新日志与问题反馈都在 GitHub 上", "GitHub",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://github.com/mm251662887-sl/PandaTVLauncher")));
                        } catch (Throwable t) {
                            copyToClipboard("https://github.com/mm251662887-sl/PandaTVLauncher");
                            toast("已复制仓库地址，可用手机浏览器打开");
                        }
                    }
                });
        addRow("开源组件", "AndroidX、Media3(ExoPlayer)、RecyclerView", null, null);
        addRow("提示", "按返回键退出本页；桌面页返回键不会退出", null, null);
    }

    /** 崩溃日志：查看最近一次崩溃并一键复制（电视上没有 adb，复制到手机发出来最快） */
    private void showCrashLog() {
        final String text = CrashHandler.readLatest(this, 12000);
        if (text == null) {
            toast("还没有崩溃记录，运行正常");
            return;
        }
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(10);
        tv.setTextColor(color(R.color.text_primary));
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        int p = dp(16);
        tv.setPadding(p, dp(8), p, dp(8));
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);

        new android.app.AlertDialog.Builder(this)
                .setTitle("最近一次崩溃")
                .setView(sv)
                .setPositiveButton("复制全文", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        copyToClipboard(text);
                    }
                })
                .setNeutralButton("清空", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        CrashHandler.clear(SettingsActivity.this);
                        toast("崩溃日志已清空");
                        rebuild();
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void copyToClipboard(String text) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) {
                toast("此设备不支持剪贴板");
                return;
            }
            cm.setPrimaryClip(android.content.ClipData.newPlainText("熊猫TV桌面崩溃日志", text));
            toast("已复制，粘贴到聊天窗口发我即可");
        } catch (Throwable t) {
            toast("复制失败，可直接截图");
        }
    }

    private String shorten(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return s.substring(0, max) + "…";
    }

    /** 系统原生设置二级菜单：电视/盒子上没有系统入口时，从这里直达 */
    private void showSystemSettingsMenu() {
        final String[] names = {
                "系统设置首页",
                "本应用信息（权限 / 默认桌面）",
                "无线和网络",
                "显示与亮度",
                "声音",
                "存储",
                "电池优化白名单",
                "无障碍",
                "语言和输入法",
                "日期与时间",
                "开发者选项"
        };
        new android.app.AlertDialog.Builder(this)
                .setTitle("系统原生设置")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (which) {
                            case 0:
                                openSystemPage(android.provider.Settings.ACTION_SETTINGS);
                                break;
                            case 1:
                                openSystemPage(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                break;
                            case 2:
                                openSystemPage(android.provider.Settings.ACTION_WIRELESS_SETTINGS);
                                break;
                            case 3:
                                openSystemPage(android.provider.Settings.ACTION_DISPLAY_SETTINGS);
                                break;
                            case 4:
                                openSystemPage(android.provider.Settings.ACTION_SOUND_SETTINGS);
                                break;
                            case 5:
                                openSystemPage(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS);
                                break;
                            case 6:
                                openSystemPage(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                                break;
                            case 7:
                                openSystemPage(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);
                                break;
                            case 8:
                                openSystemPage(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS);
                                break;
                            case 9:
                                openSystemPage(android.provider.Settings.ACTION_DATE_SETTINGS);
                                break;
                            default:
                                openDeveloperOptions();
                                break;
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /**
     * 打开系统设置页面。带 package 的应用详情页需要 Uri；
     * 部分电视盒子精简了某些页面，打不开时回退到系统设置首页。
     */
    private void openSystemPage(String action) {
        try {
            Intent i = new Intent(action);
            if (android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS.equals(action)) {
                // 应用详情页必须带包名
                i.setData(android.net.Uri.parse("package:" + getPackageName()));
            } else if (android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS.equals(action)
                    && Build.VERSION.SDK_INT < 23) {
                toast("Android 5.x 没有电池优化白名单");
                return;
            }
            startActivity(i);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                toast("该机型没有这个设置页，已打开系统设置首页");
            } catch (Throwable t2) {
                toast("此设备没有开放系统设置入口");
            }
        }
    }

    /** 开发者选项没有公开 action，用组件名直达，失败回退首页 */
    private void openDeveloperOptions() {
        try {
            startActivity(new Intent().setComponent(new android.content.ComponentName(
                    "com.android.settings", "com.android.settings.DevelopmentSettings")));
        } catch (Throwable t) {
            openSystemPage(android.provider.Settings.ACTION_SETTINGS);
            toast("该机型没有开发者选项页，已打开系统设置首页");
        }
    }

    /** 「2.0.0 (22)」用于关于页展示 */
    private String versionLabel() {
        return BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")";
    }

    private void addSection(String name) {
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(color(R.color.accent));
        t.setPadding(dp(6), dp(16), 0, dp(8));
        content.addView(t);
    }

    private LinearLayout baseRow(String title, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(74));
        lp.bottomMargin = dp(10);
        row.setLayoutParams(lp);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setFocusable(true);
        row.setClickable(true);
        row.setPadding(dp(20), 0, dp(20), 0);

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
        d.setText(desc == null ? "" : desc);
        d.setTextSize(11);
        d.setTextColor(color(R.color.text_secondary));
        d.setPadding(0, dp(3), 0, 0);
        col.addView(d);

        row.addView(col);
        UiUtil.focusScale(row);
        return row;
    }

    private void addRow(String title, String desc, String action, View.OnClickListener click) {
        LinearLayout row = baseRow(title, desc);
        if (action != null) {
            TextView a = new TextView(this);
            a.setText(action);
            a.setTextSize(12);
            a.setTextColor(color(R.color.gold));
            a.setBackgroundResource(R.drawable.bg_chip);
            a.setPadding(dp(16), dp(8), dp(16), dp(8));
            row.addView(a);
        }
        if (click != null) row.setOnClickListener(click);
        content.addView(row);
    }

    private void addSwitch(String title, String desc, boolean checked,
                           final CompoundButton.OnCheckedChangeListener listener) {
        final LinearLayout row = baseRow(title, desc);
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
        content.addView(row);
    }

    /** 带滑杆的设置项：拖动即时生效，右侧显示当前百分比 */
    private void addSlider(String title, String desc, int percent, final ValueSetter setter) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(20), dp(14), dp(20), dp(12));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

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
        d.setText(desc == null ? "" : desc);
        d.setTextSize(11);
        d.setTextColor(color(R.color.text_secondary));
        d.setPadding(0, dp(3), 0, 0);
        col.addView(d);
        head.addView(col);

        final TextView value = new TextView(this);
        value.setText(percent + "%");
        value.setTextSize(13);
        value.setTextColor(color(R.color.gold));
        value.setBackgroundResource(R.drawable.bg_chip);
        value.setPadding(dp(14), dp(6), dp(14), dp(6));
        head.addView(value);

        card.addView(head);

        final android.widget.SeekBar bar = new android.widget.SeekBar(this);
        bar.setMax(16); // 20% ~ 100%，每档 5%
        bar.setProgress(Math.max(0, Math.min(16, (percent - 20) / 5)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(6);
        bar.setLayoutParams(blp);
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar, int progress,
                                          boolean fromUser) {
                int v = 20 + progress * 5;
                value.setText(v + "%");
                if (fromUser) setter.onValue(String.valueOf(v));
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar seekBar) {
            }
        });
        card.addView(bar);
        content.addView(card);
    }

    private void inputDialog(String title, String value, String hint, final ValueSetter setter) {
        final EditText et = new EditText(this);
        et.setText(value == null ? "" : value);
        et.setHint(hint);
        et.setTextSize(14);
        et.setTextColor(color(R.color.text_primary));
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setPadding(dp(18), dp(10), dp(18), dp(10));
        et.setSingleLine(false);
        et.setMinLines(1);
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setView(et)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        setter.onValue(et.getText().toString().trim());
                    }
                })
                .setNeutralButton("清空", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        setter.onValue("");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void chooseWallpaper() {
        final String[] items = {"内置壁纸（5 张）", "选择本地图片", "跟随系统壁纸", "恢复默认渐变"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("桌面壁纸")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            chooseBuiltinWallpaper();
                        } else if (which == 1) {
                            pickWallpaperImage();
                        } else if (which == 2) {
                            Config.setWallpaperType(Config.WALLPAPER_SYSTEM);
                            toast("已跟随系统壁纸");
                            rebuild();
                        } else {
                            Config.setWallpaperType(Config.WALLPAPER_DEFAULT);
                            toast("已恢复默认渐变壁纸");
                            rebuild();
                        }
                    }
                })
                .show();
    }

    /** 内置 5 张壁纸单选，选中即生效 */
    private void chooseBuiltinWallpaper() {
        int cur = Config.wallpaperType() == Config.WALLPAPER_BUILTIN ? Config.builtinWallpaper() : 0;
        new android.app.AlertDialog.Builder(this)
                .setTitle("内置壁纸")
                .setSingleChoiceItems(WallpaperHelper.BUILTIN_NAMES, cur,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                Config.setBuiltinWallpaper(which);
                                Config.setWallpaperType(Config.WALLPAPER_BUILTIN);
                                dialog.dismiss();
                                toast("已切换壁纸：" + WallpaperHelper.builtinName(which));
                                rebuild();
                            }
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    private void pickWallpaperImage() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, REQ_PICK_WALLPAPER);
        } catch (Throwable t) {
            toast("本机不支持图片选择");
        }
    }

    private void chooseScreensaverTimeout() {
        final int[] mins = {0, 1, 3, 5, 10, 30};
        final String[] labels = {"不自动进入", "1 分钟", "3 分钟", "5 分钟", "10 分钟", "30 分钟"};
        int cur = Config.screensaverTimeoutMin();
        int idx = 2;
        for (int i = 0; i < mins.length; i++) {
            if (mins[i] == cur) idx = i;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("屏保等待时间")
                .setSingleChoiceItems(labels, idx, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Config.setScreensaverTimeoutMin(mins[which]);
                        dialog.dismiss();
                        toast("已设置：" + labels[which]);
                        rebuild();
                    }
                })
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_WALLPAPER && resultCode == RESULT_OK && data != null) {
            boolean ok = WallpaperHelper.saveCustom(this, data.getData());
            toast(ok ? "壁纸已更新" : "图片读取失败，请换一张试试");
            rebuild();
            return;
        }
        if (requestCode == REQ_PICK_SLIDES && resultCode == RESULT_OK && data != null) {
            java.util.List<String> list = new java.util.ArrayList<>(Config.saverSlideList());
            android.content.ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    android.net.Uri u = clip.getItemAt(i).getUri();
                    if (u == null) continue;
                    keepPermission(u);
                    String s = u.toString();
                    if (!list.contains(s)) list.add(s);
                }
            } else if (data.getData() != null) {
                keepPermission(data.getData());
                String s = data.getData().toString();
                if (!list.contains(s)) list.add(s);
            }
            while (list.size() > 20) list.remove(0);
            Config.setSaverSlides(list);
            if (Config.saverDynamic() != Config.SAVER_SLIDES) {
                Config.setSaverDynamic(Config.SAVER_SLIDES);
            }
            toast("已加入 " + Config.saverSlideList().size() + " 张轮播图片");
            rebuild();
            return;
        }
        if (requestCode == REQ_PICK_SAVER_VIDEO && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            keepPermission(data.getData());
            Config.setSaverVideo(data.getData().toString());
            if (Config.saverDynamic() != Config.SAVER_VIDEO) {
                Config.setSaverDynamic(Config.SAVER_VIDEO);
            }
            toast("屏保视频已设置");
            rebuild();
            return;
        }
    }

    private String saverDynamicDesc() {
        int mode = Config.saverDynamic();
        String name = Config.saverDynamicName();
        if (mode == Config.SAVER_SLIDES) {
            return "当前：" + name + "（" + Config.saverSlideList().size() + " 张图片）";
        }
        if (mode == Config.SAVER_VIDEO) {
            return "当前：" + name + (Config.saverVideo().isEmpty() ? "（还没选视频）" : "（已选视频）");
        }
        return "当前：" + name;
    }

    private String saverSlidesDesc() {
        int n = Config.saverSlideList().size();
        if (n == 0) return "还没选图片，选好后每张停留 12 秒并缓慢放大";
        return "已选 " + n + " 张，每张停留 12 秒，交叉淡入 + 缓慢放大";
    }

    private String saverVideoDesc() {
        return Config.saverVideo().isEmpty()
                ? "未选择，视频模式下会自动退回静态壁纸"
                : "已选择视频，屏保时静音循环播放";
    }

    private void chooseSaverDynamic() {
        final String[] items = {"静态壁纸（跟随桌面壁纸）",
                "图片轮播（12 秒一张，缓慢放大）",
                "本地视频（静音循环播放）"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("屏保动态背景")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Config.setSaverDynamic(which);
                        toast("屏保背景已改为：" + Config.saverDynamicName());
                        rebuild();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void chooseSaverSlides() {
        final String[] items = {"选择图片（支持多选）", "清空轮播图片"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("屏保轮播图片")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            pickSaverSlides();
                        } else {
                            Config.setSaverSlides(null);
                            toast("已清空轮播图片");
                            rebuild();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void pickSaverSlides() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(i, REQ_PICK_SLIDES);
        } catch (Throwable t) {
            toast("没有可用的文件选择器，请先安装文件管理");
        }
    }

    private void chooseSaverVideo() {
        final String[] items = {"选择视频", "清除已选视频"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("屏保背景视频")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            pickSaverVideo();
                        } else {
                            Config.setSaverVideo("");
                            toast("已清除屏保视频");
                            rebuild();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void pickSaverVideo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");
        try {
            startActivityForResult(i, REQ_PICK_SAVER_VIDEO);
        } catch (Throwable t) {
            toast("没有可用的文件选择器，请先安装文件管理");
        }
    }

    private void keepPermission(android.net.Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {
        }
    }

    private void chooseResizeMode() {
        final String[] items = {"适应屏幕（保留完整画面，可能留黑边）",
                "拉伸铺满（填满屏幕，画面会变形）",
                "裁切铺满（填满屏幕，不变形，边缘略微裁掉）"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("画面比例")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Config.setResizeMode(which);
                        toast("画面比例：" + Config.resizeModeName());
                        rebuild();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void chooseGridCols() {
        final String[] options = {"4 列", "5 列", "6 列", "7 列", "8 列"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("桌面列数")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Config.setGridCols(which + 4);
                        toast("已设置为 " + (which + 4) + " 列");
                        rebuild();
                    }
                })
                .show();
    }

    @Override
    public void onBackPressed() {
        finish();
    }
}