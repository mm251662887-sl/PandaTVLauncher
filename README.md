# 熊猫TV桌面 · PandaTV Launcher

> 一款免费、开源、无广告、无内购的 Android 电视桌面。可设为默认桌面、开机直接进直播，内置 IPTV 直播（多源自动换源）、本地 U 盘播放、应用安装与在线更新。

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/mm251662887-sl/PandaTVLauncher?style=social)](https://github.com/mm251662887-sl/PandaTVLauncher/stargazers)
![Platform](https://img.shields.io/badge/Android-5.0%2B-brightgreen)
![Version](https://img.shields.io/badge/version-2.4.1-orange)

- 包名：`com.pandadesk.tvlauncher`
- 当前版本：`2.4.1 (versionCode 31)`
- 最低系统：Android 5.0（API 21），目标 Android 14（API 34）
- 技术栈：Java + AndroidX + Media3(ExoPlayer)
- 第三方依赖：仅 AndroidX（appcompat / recyclerview / core）、Media3（exoplayer / exoplayer-hls / ui）
- 许可证：**GPL-3.0**，可自由使用、修改、分发；修改后分发同样必须开源

## 快速开始

```bash
git clone https://github.com/mm251662887-sl/PandaTVLauncher.git
cd PandaTVLauncher
# 需要 JDK 17 + Android SDK 34；没有 keystore 会自动用 debug 签名
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

也可以在 [Releases](https://github.com/mm251662887-sl/PandaTVLauncher/releases) 里直接下载编译好的 APK，装到电视 / 盒子上。

有问题请到 [Issues](https://github.com/mm251662887-sl/PandaTVLauncher/issues) 反馈。

## 目录结构

```
app/src/main/java/com/pandadesk/tvlauncher/
├── LauncherActivity.java     桌面（应用宫格、入口卡片）
├── LiveTvActivity.java       直播页（播放器 + 频道列表 + 顶栏时钟 + 底部控制条）
├── ChannelCatalog.java       内置标准频道目录（CCTV1-17 / 卫视 / 电影 / 地方 / 音乐 / 儿童…）
├── ChannelRepo.java          直播源解析、合并、缓存、目录对齐
├── SourceActivity.java       信号源管理（官方源 / udpxy 组播 / 商店源）
├── SettingsActivity.java     设置（屏保、图标透明度、开机直进直播…）
└── ...
app/src/main/res/layout/      界面布局
```

## 关于作者

| | |
| --- | --- |
| 作者 | 独立开发者（个人项目） |
| 联系 / 反馈 | **QQ：251662887**（加好友请注明「熊猫TV桌面」） |
| 项目定位 | 完全免费、无广告、无内购，代码全开源，欢迎自编译、二创、提 PR |
| 打赏 | 不需要。觉得好用就把项目分享给需要的人，或者在 GitHub 点个 Star |

遇到问题优先在 [Issues](../../issues) 里提，附上机型、系统版本和崩溃日志（应用内「功能设置 → 关于 → 崩溃日志」可一键复制），比口头描述好定位得多。

## 免责声明

- 本应用**不提供、不托管、不销售**任何电视频道或影视内容，播放地址全部来自使用者自行配置的公开 M3U / M3U8 链接。
- 直播源的可用性、合法性由源站负责；请仅将本软件用于个人学习与家庭自用，不要用于商业传播。
- 若你所在地区对相关内容的接收有资质要求，请自行确保合规。


## 一、功能清单

| 需求 | 实现方式 |
| --- | --- |
| 系统级桌面，可设为默认开机启动 | `LauncherActivity` 同时注册 `CATEGORY_LAUNCHER` 与 `CATEGORY_HOME`，带 `stateNotNeeded`、`singleTask`、`clearTaskOnLaunch`；`BootReceiver` 监听 `BOOT_COMPLETED / MY_PACKAGE_REPLACED` 自动拉起 |
| 缩到桌面不退出 | 直播中按 Home：支持画中画的手机/平板自动进入 16:9 小窗继续播；电视盒子等不支持画中画的设备会暂停但保留频道与进度，回到直播卡片即在原频道续播，不重新下载列表 |
| 内置壁纸 | 5 张 1920×1080 内置壁纸（风景·海岸黄昏 / 美女·自然光人像 / 跑车·夜色霓虹 / 山水·水墨云峰 / 舞台·演唱会追光），设置页一键切换，另支持自定义图片与跟随系统壁纸 |
| 文件互传（手机↔电视） | 桌面「文件互传」入口开启局域网 HTTP 服务，屏幕显示二维码；手机扫码在网页里上传文件到电视、或把电视上的文件下载到手机；收到的 APK 自动提示安装；服务仅在本页打开时对外提供 |
| 开机直接看电视 | 设置页一键开关：开机 / 升级后跳过桌面直接进直播页，自动续播上次频道（无记录则播第一个台）；返回键补一次桌面再退出，不会掉到系统默认桌面 |
| 免杀后台 | `KeepAliveService` 前台服务（`specialUse` 类型 + MIN 级常驻通知，Android 14 起也能从开机广播启动）、`onTaskRemoved` 定时自拉、电池优化白名单引导、厂商自启动管理跳转（华为/小米/OPPO/vivo/三星/魅族…） |
| 多种电视频道直播 | M3U/M3U8 解析；**默认三源合并**（Guovin 国内聚合 + wwb521 央视卫视精编 + iptv-org 兜底），实测合并后 **736 个频道、352 个频道有多条线路，CCTV-6 最多 10 条**；「CCTV1 / CCTV-1 / CCTV-1 高清」自动识别为同一频道，多条线路逐个试；单条线路 8 秒连不上即换下一条；GitHub 被墙自动走 gh-proxy 镜像；支持分类（央视/卫视/地方台/体育/影视/少儿…）、收藏、数字键换台、记忆上次频道、12 小时缓存刷新 |
| 选台自动全屏 | 点选频道后 **5 秒自动进入全屏播放**（留出继续选台时间）；右上角「全屏 / 列表」按钮可手动切换，返回键退回列表；全屏下 ↑↓←→ 或 CH+/- 换台，确定键重连当前频道 |
| 本地媒体播放 | `LocalMediaActivity` 枚举 `/storage` 下所有存储卷（含 U 盘 / TF 卡），也可按「视频 / 音频」汇总系统媒体库；`PlayerActivity` 三路候选地址依次尝试（媒体库 `content://` → `file://` 文件路径 → 原始 uri），修复 v1.2 的 `ERROR_CODE_IO_UNSPECIFIED`；控制条含 **快退 10s / 播放暂停 / 快进 10s / 进度条 / 锁定 / 全屏**，**左右滑动屏幕即可快进快退**（滑满一屏≈总时长 30%，最多 10 分钟），**播放 5 秒后自动隐藏控制条与系统状态栏**，任意按键或触摸重新唤出 |
| 多格式支持 | 视频：mp4 / mkv / ts / m2ts / webm / mov / flv / avi / m3u8（HLS）；音频：mp3 / flac / aac / m4a / wav / ogg / opus。**不支持 rmvb / ape / wma**（ExoPlayer 无对应解码器，列表可见但点击会提示无法播放） |
| 系统原生设置 | 设置页新增「系统原生设置」分区：系统设置首页 / 本应用信息（权限、默认桌面）/ 无线和网络 / 显示 / 声音 / 存储 / 电池优化白名单 / 无障碍 / 语言输入法 / 日期时间 / 开发者选项，盒子与电视没有系统入口时可直接从这里进 |
| 功能设置 | 默认桌面、开机自启、常驻后台、电池白名单、厂商自启动、直播源、应用市场源、列数（4~8 列）、更新地址、清除记录、恢复默认 |
| 应用下载 | 远程 JSON 应用清单 + 系统 `DownloadManager` 下载 + 通知栏点击安装；也支持「本地 APK 安装」（U 盘 / 文件管理器选择 APK） |
| 浏览记录 | SQLite 记录「应用启动 / 直播观看 / 安装下载」三类行为，支持点击回到现场、长按删除、一键清空 |
| 屏保 | 应用内空闲屏保（大字号时钟 + 壁纸 + 上次观看频道），等待时间可选 1/3/5/10/30 分钟或关闭；另提供系统 Daydream 屏保服务，可在系统屏保列表中选「熊猫TV桌面」 |
| 壁纸 | 三种模式：默认渐变 / 跟随系统壁纸 / 自定义本地图片（支持相册或 U 盘选择，自动压缩到 2560px 内防 OOM），可开关「壁纸暗化」保证文字可读 |
| 屏幕适配 | 竖屏每行 4 个应用、横屏每行 6 个（电视/盒子横屏 6 列），旋转后自动重排；极窄屏（每格不足 84dp）才继续降列。屏幕边距、卡片高度、图标与字号分「手机」和「平板/电视（sw600dp 起）」两套资源，手机不再被 56dp 大边距挤成黑边竖条 |
| 生成 APK 与工程打包 | 已产出签名 Release APK；工程可直接用 Android Studio 或命令行编译 |
| 实时更新版本 | 应用内「检查更新」读取 `version.json` → 比对 `versionCode` → 下载新 APK → 覆盖安装；配套 GitHub Actions 自动出包 |

---

## 一之一、版本更新记录

- **2.4.1 (versionCode 31)**：修竖屏功能栏挤成一条缝。
  - 7 个入口磁贴原先用 `LinearLayout` 均分一行，手机竖屏（<600dp）每个只剩 50 多 dp，标题被截成「电视…」「文件…」。
  - 改为 `GridLayout`，代码按屏宽决定列数：**竖屏 4 列 → 4+3 两行**，横屏/电视 7 列一排；列宽权重均分、间距统一在 `layoutTiles()` 里给，旋屏后 `onResume` 自动重排。

- **2.4.0 (versionCode 30)**：安全与工程化。
  - 文件互传加**配对码**：服务启动随机生成 6 位码，写进二维码 URL（`/?k=XXXXXX`），所有接口（列表/上传/下载/删除）都要校验；没带码直接 401 拦掉，页面也不再吐文件列表。电视端把配对码单独显示出来，手动输地址也用得上。
  - 更新包**安装前校验**：下载完标记为「更新包」，安装前比对包名与签名证书 SHA-256，和自己不一致直接删包并提示，防中间人替换；非 HTTPS 更新源会在对话框里明确警告。
  - 开启 **R8**（`minifyEnabled` + `shrinkResources`）：APK 从 6.27MB 降到 **3.3MB**，规则见 `app/proguard-rules.pro`，保留自家类、Media3、ZXing 与反射所需属性。
  - 新增 **18 个单元测试**（`app/src/test/`）：M3uParser（m3u/TXT/脏数据）、Channel 与 ChannelCatalog（归一化、CCTV-4 地区拆分、目录去重）、Lunar（固定日期对表 + 两年逐日不空）、Weather（WMO 码映射、问候语、日期行）。CI 在编译前跑 `./gradlew testReleaseUnitTest`，失败会传测试报告。
  - 测试顺带修掉一个真 bug：未知天气代码（如 999）原先会命中 `code >= 95` 被判成「雷雨」，现在限定 95–99。

- **2.3.0 (versionCode 29)**：把「频道一堆点不开」当成 bug 修了。
  - 抓取 10 个公开 GitHub 直播源共 **6316 条**候选地址，逐条 HTTP 探测（跟随跳转、识别 m3u8/TS/FLV），得到 **952 条**可连接地址；按标准频道归并后生成 `assets/default_channels.m3u`，每台最多 3 条，**央视 20/20、卫视 36/36 全覆盖**，另有 40 个热门补充台。
  - 内置精选源改为「永远最先并入」，保证新装即有台可看；在线源命中同频道时进备用列表，播放失败自动换源。
  - 默认源扩到 7 个：vbskycn（实测可用率 90%）、ibert 自动更新、Guovin、TVBox_live、ChinaIPTV、wwb521、iptv-org；老用户的三源默认值自动迁移。
  - `M3uParser` 新增 TXT 列表解析（`名称,地址` + `#genre#` 分组），国内大量源是 TXT 格式，此前直接被丢掉。
  - 精选地址优先「无时效签名、非内网 IP、高可用源」，避免把几小时就过期的 migu 带签地址放在第一位。

- **2.2.0 (versionCode 28)**：桌面加天气/农历，互传页改版。
  - 桌面顶部：问候语、42sp 大时钟、日期 + 农历（`Lunar.java` 内置 2023–2050 农历表，查表零依赖）、当地天气（图标 + 温度 + 今日最高/最低）；网络断开时沿用上次缓存并标注「离线」。
  - 天气数据用 Open-Meteo 免密钥接口（geocoding + forecast），30 分钟缓存，地理编码结果本地持久化；设置 → 桌面信息 → 天气城市可改，默认“苏州”。
  - 文件互传页：IP 与端口拆成大字号分别显示（`http://` + IP + `:` + 端口），多网卡时列出备用地址，三步操作提示（连同一 Wi-Fi → 扫码/输地址 → 选文件上传）。
  - 修复上传慢：`copyUntil` 由逐字节读取+逐字节落盘改为 64KB 块扫描 + 缓冲写，60MB 文件上传从 >120s 降到 1.2s（实测字节级一致）。

- **2.1.1 (versionCode 27)**：内置 5 张壁纸。
  - `res/drawable-nodpi/` 内置 1920×1080 JPEG（共约 1MB），`WallpaperHelper.BUILTIN_NAMES/BUILTIN_RES` 对应。
  - 设置 → 桌面壁纸 → 内置壁纸，单选即生效；位图静态缓存，避免 onResume 反复解码。
- **2.1.0 (versionCode 26)**：新增局域网「文件互传」。
  - 桌面新增入口卡片；进入后自建 HTTP 服务（默认 8080，占用自动顺延）并显示二维码与地址。
  - 手机扫码打开网页即可上传（支持多选、带进度条）、浏览电视已收文件、下载、删除。
  - 新增 `LanTransferServer`（手写 HTTP/1.1 + multipart 流式解析，零第三方依赖）、`QrCode`（ZXing core 生成二维码）、`TransferActivity`。
  - 服务仅在本页可见时开启，退出即关闭端口。
- **2.0.3 (versionCode 25)**：接入自动更新。
  - `Config.DEFAULT_UPDATE_URL` 默认指向仓库 `version.json`，设置页可查看/修改，应用内可一键检查更新并下载安装。
  - CI 每次构建后自动改写 `version.json` 并推到 `main`（带 `[skip ci]` 防循环），APK 同时以固定名 `PandaTVLauncher-latest.apk` 发布，更新链接永远有效。
- **2.0.2 (versionCode 24)**：正式开源发布。
  - 设置 → 关于 →「项目主页」可直接跳转 GitHub 仓库。
  - README 补充 clone 地址、Star/Issue 入口，仓库镜像可一键构建。
- **2.0.1 (versionCode 23)**：补充作者与开源信息。
  - 设置页「关于」新增作者 QQ（点一下自动复制）、GPL-3.0 许可说明、版本号展示。
  - README 增加「关于作者」与开源说明，仓库不含签名私钥。
- **2.0.0 (versionCode 22)**：直播页按 IPTV 机顶盒截图改版。
  - 顶栏：26sp 大字频道名 + 操作提示（↑↓ 换台 · OK 频道列表 · 数字键选台）+ 右上角 `HH:mm` 系统时间；播放中只收起频道名与提示，时间常显。
  - 底栏：`CH号 + 频道名`，右侧 `‹上一台 / 频道列表 / 下一台› / 菜单`，暂停、画面比例、刷新源、收藏都收进「菜单」。
  - 新增 `ChannelCatalog`：内置 CCTV1–17（含 CCTV5+、CCTV4 欧洲/美洲）、36 个省级卫视、CHC 四套、咪咕音乐、卡酷/金鹰/优漫/嘉佳/哈哈炫动、五星体育等标准目录，分类固定为 央视 → 卫视 → 电影 → 地方 → 音乐 → 儿童 → 体育 → 纪录 → 其他。
  - 列表不再「有什么源显示什么台」：按目录逐台生成，没有源的台也占位显示并打「无源」灰标，首次进入自动补源一次；目录外的频道按关键词归类追加在后面。
  - 频道号按目录顺序固定（CCTV1=001），数字键跳台同步。
- **1.9.0 (versionCode 21)**：直播页按机顶盒样式重排。
  1. 左侧区改成「分类竖列 + 分隔线 + 频道列表」三段结构，分类和频道不再是同一块里的横向标签，视觉上完全区分；
  2. 频道行 = 频道号（三位数 001）+ 台标 + 频道名，频道号取自全表下标，切分类不变；
  3. 分类顺序固定：家庭组播 → 央视 → 卫视 → 港台国际 → 体育 → 影视 → 少儿 → 地方 → 纪录 → 其他，同档按频道数排序；
  4. 数字键改为按频道号直接跳台，目标不在当前分类时自动切到所属分类；
  5. 新增 `LogoLoader`（两线程 + 内存 LRU，无第三方库）加载源里的台标，设置里可一键关闭；
  6. 新增 `bg_channel_item` / `bg_group_item`：正在播放用强调色淡底，遥控器焦点再亮一档，选中分类左侧有竖条。

- **1.8.3 (versionCode 20)**：稳定性版本，无界面改动。
  1. 屏保轮播换图时回收上一张位图，解码边长上限 2560px，整夜轮播不再持续涨内存；
  2. `KeepAliveService` 前台服务类型由 `dataSync` 改为 `specialUse`（Android 14 起 `dataSync` 禁止从开机广播启动），开机后常驻真正生效；
  3. 新增全局崩溃捕获 `CrashHandler`：崩溃时自动把机型、版本、堆栈与最近 logcat 写入 `files/crash/`（最多 5 份），设置页「数据与隐私 → 崩溃日志」可查看并一键复制；
  4. 桌面应用列表加内存缓存（10 分钟 TTL + 安装/卸载/更新广播失效），Home 键回桌面不再每次全量扫描；
  5. 频道列表加解析缓存，按源文件「大小 + 修改时间」判断是否重建，进入直播不再每次重解析 700+ 频道；返回的是深拷贝，外部改动不会污染缓存。

- **1.8.2 (versionCode 19)**：直播播完 4 秒自动收起顶部信息条；点画面左侧 1/3 呼出/收起频道列表；底部控制条改半透明圆角并新增「画面比例」按钮（点击循环切换适应 / 拉伸 / 裁切）。
- **1.8.1 (versionCode 18)**：新增「画面比例」三档（适应屏幕 / 拉伸铺满 / 裁切铺满，默认裁切铺满），直播与本地播放统一套用 `RESIZE_MODE_ZOOM`，解决不同频道一会儿 4:3 带黑边、一会儿铺满的问题。
- **1.8.0 (versionCode 17)**：桌面入口新增「信号源」页（`SourceActivity`），集中三种取源方式——① 官方清单自动更新（每日自检 / 手动更新 / 可先探活，写入 `official.m3u` 并优先合并）；② 家庭宽带组播转单播（填 udpxy 地址 + `频道名,udp://@…` 列表，自动拼 `http://host:port/udp/…` 并探活，写入 `udpxy.m3u`）；③ 免费 TV 应用商店（多条 JSON 清单地址，`StoreActivity` 合并去重展示）。
- **1.7.1 (versionCode 16)**：直播默认全屏（进入即全屏，返回键退回列表）；关掉 PlayerView 自带控制器，换成自制控制条——左右两个按钮改为「上一个频道 / 下一个频道」循环换台，中间为暂停/继续，5 秒自动隐藏，「确定」键唤出。
- **1.7.0 (versionCode 15)**：直播新增两个开关——「显示播放地址」（顶部信息条显示 `序号/总数 + 当前 URL`，用来判断是不是同一个源）与「同域名线路折叠」（同域名只保留第一条线路，避免在同一个上游的镜像间空转换源，默认开启）。
- **1.6.1 (versionCode 14)**：屏保支持动态背景，三选一（静态壁纸 / 图片轮播 / 本地视频），时钟始终叠加在上层不受影响；轮播最多 20 张、每张 12 秒、交叉淡入 + 缓慢放大（Ken Burns）；视频静音循环，播放失败自动退回静态壁纸；应用内屏保与系统 Daydream 共用 `SaverBackdrop` 同一套实现。
- **1.6.0 (versionCode 13)**：新增「图标透明度」滑杆（20%～100%，拖动即时生效，只调卡片底色、图标与文字不透明）；重做沉浸式全屏——状态栏/导航栏透明、`setDecorFitsSystemWindows(false)`、刘海区 `shortEdges` 铺满，修掉横屏左侧、竖屏顶部那条空带；去掉导航栏对比度遮罩。
- **1.5.2 (versionCode 12)**：修竖屏「本地播放」「应用下载」页面显示不全——标题与按钮分行，按钮行改横向可滚动，页面边距改用 `page_pad_*` 自适应尺寸；新增左右滑动返回（从屏幕左/右边缘向内滑，桌面与播放器除外）。
- **1.5.1 (versionCode 11)**：直播支持「缩到桌面不退出」——支持画中画的设备按 Home 自动缩成小窗继续播；不支持的设备暂停但保留频道与进度，点桌面「电视直播」原频道无缝续播（`singleTask` + 不重新拉列表）。
- **1.5.0 (versionCode 10)**：新增「开机直接进电视直播」开关——开启后开机自动进入直播页并接着播上次频道（没有记录就播第一个台），省去每次点卡片；直播页按返回先回桌面。
- **1.4.4 (versionCode 9)**：直播线路记忆——某频道播成功即把这条线路存到该频道名下，下次切回该台直接从这条线路起播，不再从头逐条试；设置页可查看记忆数量并一键清除。
- **1.4.3 (versionCode 8)**：功能设置新增「系统原生设置」分区，可直达系统设置首页、本应用信息、无线和网络、显示、声音、存储、电池优化白名单、无障碍、语言输入法、日期时间、开发者选项（打不开时自动回退首页）。
- **1.4.2 (versionCode 7)**：锁定提示改为显示 2 秒后自动消失（不再常驻画面，也去掉了重复的 Toast）。
- **1.4.1 (versionCode 6)**：修复手机上桌面左右大面积黑边、卡片被压成竖条——边距/尺寸改用 `values`+`values-sw600dp` 两套资源（手机 18dp、平板电视 44dp），背景改为整屏均匀渐变；窄屏自动隐藏顶栏日期；Manifest 声明 `resizeableActivity` 与 `max_aspect`，避免系统给应用加黑边。
- **1.4.0 (versionCode 5)**：桌面列数改为竖屏 4 列 / 横屏 6 列；本地播放器新增全屏切换、屏幕锁定、快进/快退按钮、左右滑动快进快退，播放 5 秒后自动隐藏控制条与状态栏；直播选台后 5 秒自动全屏，并支持手动全屏/退出全屏。
- **1.3.0 (versionCode 4)**：直播源换成国内三源聚合（736 频道、多线路自动换源、镜像回退）；选台自动全屏；修复本地视频 `ERROR_CODE_IO_UNSPECIFIED`（三路候选地址）；修复竖屏下入口卡片与应用图标被压扁（入口改纵向排布、列数按屏宽自适应）；设置页新增「恢复推荐直播源」。
- **1.2.0 (versionCode 3)**：新增本地媒体播放（U 盘/视频/音频）、桌面五入口、多源合并与自动换源。
- **1.1.0 (versionCode 2)**：新增空闲屏保、系统 Daydream 屏保、壁纸三模式。
- **1.0.0 (versionCode 1)**：首版，桌面 / 直播 / 应用下载 / 浏览记录 / 设置 / 在线更新。

## 二、工程结构

```
PandaTVLauncher/
├── app/
│   ├── build.gradle                  # 模块配置（版本号、签名、依赖）
│   └── src/main/
│       ├── AndroidManifest.xml       # HOME 桌面声明、权限、服务、广播
│       ├── assets/
│       │   ├── default_channels.m3u  # 内置备用频道（无网时兜底）
│       │   └── store_apps.json       # 应用市场示例数据
│       ├── java/com/pandadesk/tvlauncher/
│       │   ├── App.java              # Application：配置与数据库初始化
│       │   ├── Config.java           # 全局配置（SharedPreferences）
│       │   ├── BaseActivity.java     # 全屏沉浸式基类
│       │   ├── LauncherActivity.java # 桌面主页（时钟/网络/入口卡片/应用宫格）
│       │   ├── AllAppsActivity.java  # 全部应用
│       │   ├── LiveTvActivity.java   # 电视直播（列表 + 播放器）
│       │   ├── StoreActivity.java    # 应用下载
│       │   ├── HistoryActivity.java  # 浏览记录
│       │   ├── SettingsActivity.java # 功能设置
│       │   ├── Channel / M3uParser / ChannelRepo / ChannelAdapter / GroupAdapter
│       │   ├── AppEntry / AppRepository / AppAdapter / AppActions
│       │   ├── HistoryDb / HistoryItem / HistoryAdapter
│       │   ├── StoreApp / StoreAdapter
│       │   ├── Downloader / DownloadReceiver / ApkInstaller / InstallProxyActivity
│       │   ├── UpdateManager.java    # 版本更新
│       │   ├── KeepAliveService.java # 常驻保活
│       │   ├── BootReceiver.java     # 开机自启
│       │   ├── ScreensaverActivity.java  # 应用内空闲屏保
│       │   ├── PandaDreamService.java    # 系统屏保（Daydream）
│       │   ├── WallpaperHelper.java      # 壁纸读取/保存/套用
│       │   ├── SettingsHelper.java   # 系统设置跳转（默认桌面/白名单/自启动）
│       │   ├── Net.java / UiUtil.java
│       └── res/                      # 布局、图标、颜色、主题、FileProvider
├── keystore/pandatv.jks              # 签名文件（口令 pandatv / 请务必自行替换）
├── build.gradle / settings.gradle / gradle.properties
├── version.json                      # 更新描述文件模板
├── build.sh                          # 一键命令行打包脚本
└── .github/workflows/android.yml      # CI 自动构建
```

---

## 三、编译与打包

### 方式 1：Android Studio（推荐日常开发）

1. Android Studio（Hedgehog 以上）→ Open → 选择 `PandaTVLauncher` 目录；
2. 等待 Gradle 同步完成（首次需联网下载依赖）；
3. `Build > Generate Signed Bundle / APK > APK`，或直接 `./gradlew assembleRelease`。

### 方式 2：命令行

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk      # 需要 platforms;android-34、build-tools;34.0.0
./gradlew assembleRelease                      # 产物：app/build/outputs/apk/release/app-release.apk
```

或使用自带脚本：

```bash
./build.sh release
```

> 未安装 Gradle Wrapper 时，可先用 `gradle wrapper --gradle-version 8.9` 生成，或直接使用本机 Gradle 8.9。

### 签名

仓库出于安全考虑**不含任何签名私钥**。自己构建正式包时：

```bash
keytool -genkeypair -v -keystore keystore/pandatv.jks -alias pandatv \
        -keyalg RSA -keysize 2048 -validity 10000
# 然后带上密码构建
./gradlew assembleRelease -PSTORE_PASS=你的密码 -PKEY_PASS=你的密码
```

找不到 `keystore/pandatv.jks` 时会自动退回 debug 签名，clone 下来直接能编译安装，只是不能覆盖官方发布的 APK 升级。

---

## 四、配置说明

### 1. 直播源（M3U / M3U8）

默认：`https://iptv-org.github.io/iptv/countries/cn.m3u`

入口：`功能设置 → 直播频道源`，支持：

- `http(s)://...m3u`、`http(s)://...m3u8`（M3U8 直链也可作为单频道源）
- `file:///sdcard/panda/my.m3u`（本地文件）
- 支持 `#EXTINF:-1 tvg-logo="" group-title="CCTV",CCTV-1 综合` 形式的分组与台标字段

多源与换源机制：

- 多个源下载后**按归一化频道名合并**（去空格、去 `[Geo-blocked]`/`(1080p)` 标注、去 `-`、去 HD，`CCTV1` 与 `CCTV-1` 视为同一频道），其余线路进入备用地址列表，每个频道最多保留 10 条，https 线路优先；
- 播放走「同频道多线路队列」：当前线路 8 秒内起不来或报错，自动换下一条，全部失败才提示，此时按确定键可重连；
- **线路记忆**：某频道真正播起来后，把当前这条线路写进 `good_src_<频道key>`；下次播放该频道时这条线路排到队列第一位，直接起播。线路失效时会自动退化到逐条尝试，并在成功后再更新记忆，因此不需要手动维护；
- GitHub raw 下载失败会自动尝试 `gh-proxy.com` / `ghfast.top` / `ghproxy.net` 三个镜像；
- 缓存按源分别落盘（`channels_0.m3u`、`channels_1.m3u`…），单个源失败不影响其他源；
- 仍播不动时，说明该源站的这条流本身已失效——换源（换成你自有/付费的 M3U）是唯一可靠解。

刷新策略：启动桌面时若缓存超过 12 小时自动后台更新；直播页右上角「刷新」可强制更新；更新失败自动沿用旧列表。

> 频道内容来自第三方公开索引，版权与可用性由源站负责，仅供个人学习与家庭自用，请勿用于商业转播。

### 2. 应用市场 JSON

入口：`功能设置 → 应用市场列表`，格式：

```json
{
  "apps": [
    {
      "name": "应用名称",
      "desc": "一句话描述",
      "url": "https://your-domain.com/app/xxx.apk",
      "version": "1.2.0",
      "size": "23.5 MB",
      "pkg": "com.example.app"
    }
  ]
}
```

- `url` 必须是 http/https 直链（返回 `application/vnd.android.package-archive`）；
- 留空则使用内置示例（仅演示，需自行替换）；
- 下载走系统 `DownloadManager`，完成后在通知栏点击即安装；
- 首次安装会要求「允许安装未知应用」，应用会自动跳转授权。

### 3. 版本更新 JSON

入口：`功能设置 → 更新地址`，格式（参考工程根目录 `version.json`）：

```json
{
  "versionCode": 3,
  "versionName": "1.2.0",
  "apkUrl": "https://your-domain.com/pandatv/PandaTVLauncher-1.2.0.apk",
  "changelog": "1. 新增收藏同步\n2. 修复部分频道无法播放"
}
```

发版流程：改 `app/build.gradle` 的 `versionCode/versionName` → 打包 → 上传 APK → 更新 `version.json` → 客户端「检查更新」即可提示升级。

---

## 五、壁纸与屏保

### 壁纸

`功能设置 → 桌面壁纸`：

- **选择本地图片**：调用系统文件选择器，支持相册、U 盘、TF 卡内的 jpg/png/webp；保存到应用私有目录 `files/wallpaper.jpg`，自动按最长边 2560px 采样，避免大图 OOM；
- **跟随系统壁纸**：读取系统 `WallpaperManager` 当前壁纸；
- **恢复默认渐变**：回到内置深色渐变；
- **壁纸暗化**：默认开启，叠一层 40% 黑色遮罩，保证图标与文字在任何壁纸上都清晰。

壁纸同时作用于桌面与屏保界面。

### 屏保

两种形态，均可在设置中控制：

1. **应用内空闲屏保**：桌面停留且无按键/触摸达到设定时间（1/3/5/10/30 分钟，可关闭）后自动进入 `ScreensaverActivity`，显示大字号时钟、日期、壁纸与「上次观看」频道；按任意键或触摸屏幕立即返回桌面。
2. **系统级屏保（Daydream）**：`PandaDreamService` 已注册 `android.service.dreams.DreamService`，在 `功能设置 → 设为系统屏保` 或系统「设置 → 显示 → 屏保」中选择「熊猫TV桌面」即可在待机/充电时显示。

> 部分电视盒子 ROM 精简了 Daydream 服务，此时系统屏保入口可能不存在，应用内空闲屏保仍然可用。

## 六、本地媒体播放（U 盘 / 视频 / 音乐）

### 播放器手势与按键

| 操作 | 效果 |
| --- | --- |
| 左右滑动屏幕 | 快进 / 快退（松手生效，滑动时中间显示目标时间） |
| 单击屏幕 / 任意按键 | 唤出控制条，5 秒后自动隐藏 |
| 快退 / 快进按钮 | ±10 秒 |
| 锁定按钮 | 锁屏防误触（提示 2 秒后自动消失），之后按确定键或单击屏幕解锁 |
| 全屏按钮 | 横竖屏切换（`SENSOR_LANDSCAPE` ↔ 跟随系统） |
| 返回键 | 退出播放器 |


入口：桌面「本地播放」卡片，或 `功能设置 → 本地媒体 → 打开本地播放`。

- **存储卷**：自动枚举 `/storage/` 下的所有卷（内置存储、`sdcard1`、`usbhost0/1` 等 U 盘挂载点），点进去就是普通文件浏览；顶层另有「视频」「音频」两个汇总入口，走 MediaStore 列出全机媒体文件。
- **播放器**：`PlayerActivity` 横屏全屏，ExoPlayer 内核；遥控器 **左右键 ±10 秒**、**确定键暂停/播放**、**上键呼出进度条**（进度条可左右拖动）、**返回键退出**。音频文件同样用这个播放器，显示封面占位与文件名。
- **权限**：Android 11+ 需要「所有文件访问权限」。首次进入会弹引导，也可在 `功能设置 → 全盘文件访问权限 → 去授权` 手动打开；未授权时只能看到媒体库里的文件，看不到 U 盘目录结构。
- **格式**：见上表。`rmvb`、`ape`、`wma` 属于 ExoPlayer 不支持的编码，点击会提示「无法播放该文件」，属预期行为，不是播放器 bug。

## 七、设为默认桌面 & 保活

1. 安装后在桌面页按「去设置」，或手动进入 **设置 → 应用 → 默认应用 → 主屏幕应用**，选择「熊猫TV桌面」；
2. 部分 TV 盒子需在 **设置 → 桌面/Launcher** 中切换；
3. 开启 `功能设置 → 常驻后台`；
4. 点击「电池优化白名单」并允许；
5. 点击「厂商自启动管理」并在系统页面中允许自启动、关闭「省电策略」限制。

> Android 10+ 对后台弹 Activity 有限制，个别机型开机自启会被拦截，属系统策略限制，需在上述白名单中放行。

---

## 八、常见问题

| 现象 | 处理 |
| --- | --- |
| 直播黑屏 / 一直缓冲 | 该源失效或需要区域网络；换频道或在设置里换一个 M3U 源 |
| 频道列表为空 | 检查网络与直播源地址；进入直播页点「刷新」 |
| 安装 APK 无反应 | 到系统设置允许「安装未知应用」；确认文件未损坏 |
| 开机没进桌面 | 确认已设为默认桌面 + 允许自启动；部分盒子需在系统设置内手动开启 |
| Home 键回不到桌面 | 未设为默认桌面，按上文设置 |
| 屏保不出现 | 检查「空闲屏保」开关与等待时间；直播/视频播放页不触发屏保，属正常设计 |
| 自定义壁纸没生效 | 换一张 jpg/png 图片重试；超大图会先压缩，稍等 1～2 秒 |

---

## 九、免责声明

本项目仅用于个人学习、家庭自用与企业内部分发场景。直播源与应用清单均由使用者自行配置，请遵守当地法律法规与内容版权，不得用于商业转播或传播侵权内容。使用本工程造成的任何法律责任由使用者自行承担。