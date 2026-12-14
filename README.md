# BAKTV 家庭 KTV 点歌系统

电视当舞台，手机当点歌台，NAS 当曲库。一个 APK 同时支持 **Android TV / 电视盒子** 和 **安卓手机**；不装手机 App 也能用浏览器扫码点歌。

> v2 重做了点歌链路和界面：**整行确认即点歌**，空闲时自动开唱；左侧 KTV 导航、右侧常驻已点、底部播放条；新增 NAS WebDAV 曲库、手机点歌网页/遥控、视频多音轨原伴唱切换、链接导入。


## 为什么上一版“不伦不类”

上一版把首页做成了流媒体风格的大卡片，而真正的 KTV 核心链路没有打通：

| 问题 | 上一版 | v2 |
| --- | --- | --- |
| 点歌 | 点歌卡先弹浮层，加入队列后还要去「已点」按「开始欢唱」 | 整行按确认直接入队；播放器空闲时立刻从队首开唱 |
| 曲库 | 只有 18 首内置合成曲 + 6 条开放目录 + 手机上传 | 新增 NAS WebDAV 递归扫描，识别你的 KTV MV / 音频 / 同名 LRC |
| 界面 | Hero 大卡 + 分类网格，像视频 App | KTV 控制台：左侧点歌/歌手/搜索/已点/收藏/设置，中间歌单带点歌编号，右侧常驻已点，底部播放条 |
| 手机 | 只能上传文件，不能当点歌台 | 电视内置 HTTP 服务 + 二维码；手机浏览器直接点歌/切歌/切原伴唱/配 NAS；同一 APK 装到手机后自动发现电视 |
| 原伴唱 | 只有内置合成曲能切 | 视频多音轨（原唱/伴唱）播放中实时切换，进度不丢 |
| 在线 | 只能看固定开放目录 | 保留开放目录更新，新增「链接导入」把直链音频/MV 下载到本机曲库 |

## 系统结构

```
┌──────────────────────── Android TV / 盒子 ────────────────────────┐
│  KTV 点歌台（Compose for TV）                                      │
│   ├── 曲库：NAS(WebDAV) + 本机 + 在线开放目录 + 内置演示曲          │
│   ├── 已点队列 / 已点持久化 / 顶歌 / 删除 / 自动下一首               │
│   ├── Media3：本地/HTTP/NAS 流播 + 视频多音轨切换 + 歌词             │
│   └── RemoteServer (NanoHTTPD :8787) ── 手机点歌网页 + JSON API      │
│         └── UDP :8799 广播，手机 APK 自动发现电视                    │
└───────────────┬───────────────────────────────┬────────────────────┘
                │ 局域网 HTTP（带随机 token）      │ WebDAV
       ┌────────▼─────────┐            ┌────────▼─────────┐
       │ 手机浏览器 / APK   │            │ NAS（群晖/QNAP…） │
       │ 搜索、点歌、切歌    │            │ KTV MV / 音频/LRC │
       └──────────────────┘            └──────────────────┘
```

不需要在 NAS 上装服务端，也不需要公网。电视 APK 自己扫描 NAS、自己播放、自己提供手机点歌页。

## 功能

- **点歌**：歌单整行确认即点歌；空闲自动开唱；已点队列持久化，支持置顶/上移/下移/删除/清空/点播。
- **找歌**：歌名、歌手、拼音全拼、拼音首字母、5 位点歌编号；遥控器自绘键盘 + 外接键盘。
- **KTV 壳**：左侧导航、右侧常驻已点、底部播放条；演唱页全屏歌词/视频，返回后继续播放。
- **NAS 曲库**：WebDAV 递归扫描，自动解析「歌手 - 歌名」，配对同名 `.lrc`，索引缓存到本机；媒体直接流播，不复制占空间。
- **原伴唱**：内置曲目切引导旋律；MKV/MP4 多音轨视频在播放中切原唱/伴唱。
- **手机点歌**：电视显示二维码；手机浏览器扫码即用；装同一个 APK 的手机端会用 UDP 自动发现电视。
- **在线/导入**：开放许可曲库更新；手机点歌页「链接导入」支持 mp3/m4a/flac/wav/mp4/mkv/webm 直链下载进本机曲库。
- **歌词**：优先同名 LRC，其次 LRCLIB 在线匹配（内置与视频不请求）。
- **本地导入**：保留原有局域网上传页，手机/电脑上传音视频 + LRC。

## 安装

### 构建

环境：JDK 17+、Android SDK（compileSdk 35）。

```bash
./gradlew testDebugUnitTest assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

### 电视

```bash
adb connect <电视IP>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.boai.baktv/.MainActivity
```

也可以把 APK 拷到 U 盘安装。电视首次启动会自动开启「手机点歌服务」，右上角显示「📱 手机点歌」。

### 手机

两种方式任选：

1. **不装 App**：手机连同一 Wi-Fi，扫电视右上角「手机点歌」里的二维码，浏览器直接使用。
2. **装 APK**：把同一 APK 安装到手机，打开后点「重新搜索」，会自动发现同一 Wi-Fi 下的电视；也可以手动输入电视 IP + 6 位配对码。

> 手机端是点歌/遥控器，不承担播放；音视频始终从电视输出，避免手机和电视抢声音。

## 首次配置 NAS（关键）

电视遥控器不适合输地址，所以 NAS 配置放在手机点歌页：

1. 电视打开 BAKTV，右上角「手机点歌」→ 手机扫码。
2. 手机页面底部切到「曲库/NAS」。
3. 填 WebDAV 地址、用户名、密码 → 「保存并扫描」。
4. 扫描完成后，手机「点歌」页和电视左侧「点歌台」会同时出现 NAS 曲库；按歌名/歌手/编号点歌即可。

### 群晖 Synology

1. 套件中心安装/启用 **WebDAV Server**。
2. 控制面板 → 文件服务 → WebDAV，启用 HTTP（默认 5005）或 HTTPS（5006）。
3. 地址示例：`http://192.168.1.10:5005/music`（指向存放 KTV 文件的共享目录）。
4. 账号需要有该目录的读取权限；建议单独建只读账号。

### QNAP / Nextcloud / 其他

- QNAP：启用 WebDAV，地址通常 `http://NAS_IP:8080/<共享名>`。
- Nextcloud：`https://host/remote.php/dav/files/<用户>/<目录>`。
- 自签 HTTPS 证书可能被 Android 拒绝；家庭内网优先用 HTTP，或给 NAS 配受信任证书。

### 文件命名建议

```
周杰伦 - 晴天.mkv
周杰伦 - 晴天.lrc
陈奕迅 - 富士山下 (国语).mp4
邓丽君 - 月亮代表我的心.mp3
```

- 推荐「歌手 - 歌名」；扫描会去掉 `【KTV】`、`(伴奏)`、`1080P`、`国语` 等尾巴。
- 同名 `.lrc` 会自动配对；没有 LRC 时播放中会尝试 LRCLIB。
- KTV MV 建议使用 **AAC/MP3 音轨**；部分电视解不了 AC3/DTS，需要先在 NAS 上转码。

## 电视遥控器操作

| 操作 | 说明 |
| --- | --- |
| 方向键 | 移动焦点；歌单整行可聚焦 |
| 确认 | 点歌；空闲时立即开唱，演唱中只排队 |
| 返回 | 回上一级；演唱页返回后继续播放 |
| 右侧已点 | 顶歌/删除/点播；「管理已点 / 开始欢唱」进队列页 |
| 底部播放条 | 暂停/继续、切换原伴唱、下一首、停止、进入演唱 |
| 演唱页 | 重唱、暂停、原伴唱、下一首、已点面板、返回 |

## 手机点歌页

- **点歌**：搜索框支持歌名/歌手/拼音首字母/5 位编号；结果点「点歌」入队。
- **已点**：顶、上移、下移、删除、清空。
- **曲库/NAS**：配置 WebDAV、查看扫描进度、重新扫描、检查开放曲库、链接导入。
- 底部控制：暂停/继续、重唱、切换音轨、下一首。

## 在线与版权

- **开放曲库**：只收 PD / CC0 / CC BY / CC BY-SA，条目带来源与许可，由 `.github/workflows/update-catalog.yml` 每日更新。
- **链接导入**：只接受可直链下载的媒体文件；请只导入你拥有版权/授权的内容。
- 本项目**不内置**商业音乐平台的搜索/抓取/破解。需要从视频平台下载时，请自行用 `yt-dlp` 等工具取得你有权使用的文件，再放到 NAS 或用直链导入。
- 内置 18 首公有领域/传统旋律仅作离线演示，默认「全部」列表会避开它们；可在「内置」筛选里查看。

## 开发

```bash
# 单测
./gradlew testDebugUnitTest

# 只编译
./gradlew :app:compileDebugKotlin
```

### 目录

```
app/src/main/java/com/boai/baktv/
  data/
    nas/        WebDAV 客户端、XML 解析、扫描索引、LRC
    remote/     手机点歌 HTTP 服务、UDP 发现、服务控制
    ktv/        点歌语义（入队 + 空闲自动开唱）
    local/      本机曲库、上传服务、链接导入
    queue/      已点队列持久化
    catalog/    开放曲库 + 内置 + NAS 合并
    lyrics/     LRC / LRCLIB
  playback/    Media3 引擎（NAS 鉴权、多音轨）与播放协调器
  ui/          KTV 壳、歌单、搜索、已点、设置、演唱页、手机端
  work/        曲库每日更新
app/src/main/assets/remote/   手机点歌网页（index.html + app.js）
catalog/      开放曲库与来源声明
scripts/      开放曲库更新/校验
```

### 关键实现

- **点歌语义**：`KtvController.enqueue` 先入队；若播放器空闲/已结束则 `startQueue()` 从队首开播。
- **NAS 鉴权**：播放器 OkHttp 数据源按目标主机+端口匹配，只在访问 NAS 时加 Basic Auth；不会把密码发给在线曲库。
- **多音轨**：Media3 `Tracks.Group` + `TrackSelectionOverride` 在播放中切换，保留进度。
- **手机网页**：NanoHTTPD 提供 `/r/<token>/` 页面和 `/r/<token>/api/*` JSON；token 每次启动随机生成。
- **发现**：电视 UDP 8799 应答 `BAKTV_DISCOVER`；手机 APK 广播发现后加载网页。

## 与 GitHub 开源 KTV 项目的关系

本项目没有复制它们的代码/素材；只借鉴了家庭 KTV 已被验证的交互与分层：

- [PiKaraoke](https://github.com/vicwomg/pikaraoke)：电视播放 + 手机网页点歌 + 队列。
- [KaraokeEternal](https://github.com/bhj/KaraokeEternal)：手机遥控/共享队列。
- [麦动 KTV](https://github.com/ktv668899/maidong-ktv)：遥控器 + 扫码、原伴唱、边下边唱的产品形态。
- [HomeKTV](https://github.com/ShaoLongFei/home-ktv-system)：NAS 曲库索引、Android TV 播放端、手机控制器。
- [骏耀 K歌](https://github.com/ma303973022/junyao-ktv)：电视/手机/管理三端与 WebDAV/NAS 曲库。
- [KTVyrps](https://github.com/yrps111/KTVyrps)：TV Compose + 手机 H5 + 在线音源。
- [Trinkle KTV](https://github.com/Trinkle23897/karaoke)：歌词/点歌台/多端体验。

## 已知限制 / 下一阶段

- NAS 目前支持 **WebDAV + Basic Auth**；SMB/NFS 直连、Digest/OAuth、Jellyfin/Emby 接口尚未接入。
- 不做麦克风接入、评分、录音；家庭 KTV 的麦克风建议接功放/混音器。
- 不做商业平台在线搜索/下载；只做开放曲库 + 直链导入。
- 大库（数万首）首次扫描取决于 NAS 与网络；索引缓存后启动很快。
- 部分老电视对 MKV/AC3/DTS 支持差，需要在 NAS 侧转成 H.264 + AAC。
- 手机 APK 的遥控页是 WebView 壳；后续可做原生 Compose 遥控。

## License

MIT © 博爱。第三方曲库/歌词/媒体版权归各自权利人；使用本项目时请确保你有权播放/导入相应内容。
