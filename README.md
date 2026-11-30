# BAKTV 电视端 KTV 点歌

BAKTV 是一个运行在 Android TV 上的原生 KTV 点歌应用：用遥控器浏览/搜索歌曲、点歌、全屏跟唱、显示同步歌词，并支持局域网上传自己的歌曲与自动更新开放版权曲库。界面按 1080p 电视设计，深色霓虹风格，全程可用方向键 + 确认 + 返回操作。

![首页](docs/screenshots/home.png)

| 搜索 | 已点 | 演唱 | 设置 |
| --- | --- | --- | --- |
| ![搜索](docs/screenshots/search.png) | ![已点](docs/screenshots/queue.png) | ![演唱](docs/screenshots/sing.png) | ![设置](docs/screenshots/settings.png) |

> 截图来自 debug 构建，使用本地曲库镜像验证；不包含电视内网地址或任何密钥。

## 功能

- **点歌**：歌卡 → 点歌浮层 → 已点队列；支持置顶、上移、下移、删除、清空、自动唱下一首。
- **搜歌**：歌名、歌手、拼音全拼/首字母（例如 `xxx` → 小星星）、标签；电视遥控器自绘键盘，也支持外接键盘直接输入。
- **K 歌**：全屏演唱页、同步 LRC 歌词扫光、播放进度、暂停/重唱/下一首/退出、屏幕常亮。
- **原唱/伴唱**：内置曲目可实时切换引导旋律，不需要重新渲染或重启。
- **内置曲库**：18 首公有领域/传统作品，应用内实时合成伴奏与引导旋律，**完全离线可唱**。
- **在线曲库**：开放许可（PD / CC0 / CC BY / CC BY-SA）的社区卡拉 OK 视频，应用内展示来源与许可；GitHub Action 每日检查更新。
- **本地导入**：设置页开启局域网上传服务，手机/电脑扫码上传音频/MV + LRC；自动解析歌名/歌手、自动匹配 LRCLIB 同步歌词、可删除/清空。
- **自动更新**：应用启动/每日检查在线目录，多镜像回退 + 本地缓存；失败时保留内置/缓存并给出提示。

## 快速开始

### 环境

- JDK 17
- Android SDK（compileSdk 35、build-tools）
- 电视已开启开发者调试并可通过 adb 连接（本项目验证设备为 Sony BRAVIA 4K，Android 12 / API 31 / armeabi-v7a）

### 构建与安装

```bash
./gradlew testDebugUnitTest assembleDebug
# 安装到当前唯一 adb 设备：
./scripts/install-tv.sh
```

手动安装：

```bash
DEV=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
adb -s "$DEV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n com.boai.baktv/.MainActivity
```

APK 不提交仓库；GitHub Actions 会把 debug APK 作为构建产物上传。

### 电视操作

- 方向键移动焦点，确认键执行，返回键回首页。
- 首页「搜索」进入搜索页；「已点」进入队列；「设置」管理与上传。
- 搜索页输入拼音首字母/全拼/歌名/歌手，按「确定」把焦点移到结果；选中结果打开点歌浮层。
- 演唱页：`暂停/继续`、`重唱`、`切到伴唱/原唱`、`下一首`、`退出`。
- 播完一首后若有下一首，显示 8 秒倒计时并自动播放，可取消。

## 曲库说明

### 内置曲库（离线）

| 曲目 | 说明 |
| --- | --- |
| 小星星、两只老虎、生日快乐 | 传统儿歌，旋律/歌词公有领域 |
| 送别 | 旋律公有领域；词作者李叔同（1942 年逝世，已进入公有领域） |
| 茉莉花 | 江苏民歌，传统 |
| 无锡景、紫竹调 | 江南传统小调，旋律/歌词佚名 |
| 凤阳花鼓 | 安徽民歌，传统 |
| 放马山歌 | 云南民歌，传统 |
| 孟姜女 | 江苏民歌（春调），传统 |
| 小白菜 | 河北民歌，传统 |
| 兰花花 | 陕北民歌，传统 |
| 杨柳青 | 扬州民歌，传统 |
| 绣荷包 | 山西民歌，传统 |
| 小放牛 | 河北民歌，传统 |
| Jingle Bells | 词曲公有领域 |
| 欢乐颂、绿袖子 | 纯音乐，古典/传统旋律 |

编曲为演示级简单配器（和弦垫 + 贝斯 + 鼓 + 引导旋律），旋律音色与歌词时间在 `BuiltinCharts.kt` / `BuiltinSongs.kt` 中维护。应用不打包任何音频文件，渲染在设备上完成。现代流行歌有版权，内置曲库不收；请用设置页的本地导入添加自己的歌曲。

### 在线曲库（开放许可）

- 目录：`catalog/catalog.json`；来源：`catalog/sources.json`（人工核验条目）。
- 当前种子为 6 条社区上传、许可为 CC0/公有领域标记的卡拉 OK 视频（来源：Internet Archive，见 `catalog/ATTRIBUTIONS.md`）。
- 自动更新脚本只接受 PD / CC0 / CC BY / CC BY-SA，拒绝 NC/ND、商业 DVD/VCD/激光碟与可疑内容；应用内展示许可与来源。脚本会按 `catalog/sources.json` 的 `queries` 自动发现同一社区上传者的新条目（仍经过许可/屏蔽词/媒体格式过滤），也可手动添加 `items`。
- **在线内容有限**：当红流行歌没有开放许可，无法合法内置或自动抓取；请用本地导入添加你拥有的歌曲。
- 播放 Archive.org 媒体需要电视能访问该站点；如直连不通，请开启 Clash/代理（作者自用 `tv-clash` 技能）。
- 在线目录通过 GitHub raw 拉取，**仓库必须公开**；否则会回退到 APK 内置目录并提示 404。

### 本地曲库（局域网上传）

1. 电视进入「设置 → 本地曲库」，按「开启上传服务」。
2. 手机/电脑与电视连同一 Wi-Fi，扫描电视上的二维码或输入显示的 URL。
3. 选择音频/MV（可多选，逐个上传；单选时可选 LRC），填写歌名/歌手后上传。多选时歌名/歌手/LRC 按文件名与自动匹配处理。
4. 电视本地曲库与首页「我的上传」自动刷新；离开设置页时上传服务自动停止。
5. 没有 LRC 时会尝试用 LRCLIB 按歌名/歌手匹配同步歌词；失败则显示「暂无歌词」。

支持格式：mp3、m4a、aac、ogg、opus、wav、flac、mp4、mkv、webm、mov；单文件 ≤ 500MB，本地总占用 ≤ 4GB。LRC 支持 UTF-8/GBK。上传内容版权由用户自行负责。

## 自动更新

- `.github/workflows/update-catalog.yml`：每日 03:17 UTC + 手动触发；运行脚本、测试、校验，变更时提交 `catalog/catalog.json` 与 `catalog/ATTRIBUTIONS.md`。脚本会刷新人工种子，并自动发现 `sources.queries` 范围内的新条目（每次最多 `maxNewPerRun` 条）。
- 应用侧：启动时距上次检查超过 6 小时则后台拉取；WorkManager 每日检查；设置页可手动「检查更新」。拉取顺序为 `main` → `develop`，失败保留缓存/内置目录。
- **启用每日自动运行**：
  1. 在 GitHub 把仓库 `boai/BAKTV` 设为 Public（应用匿名拉取 raw 目录的前提）。
  2. 把 `develop` 合并到 `main`（GitHub 只调度默认分支上的 workflow）。
  3. `main` 上的 Action 会自动提交每日目录更新。
- 手动更新目录：

```bash
node --test scripts/catalog-lib.test.mjs
node scripts/update-catalog.mjs
node scripts/verify-catalog.mjs
```

- 调试本地目录镜像（不修改生产 URL）：

```bash
adb reverse tcp:8080 tcp:8080
python3 -m http.server 8080 --directory catalog
adb shell am start -n com.boai.baktv/.MainActivity \
  --es catalog_url "http://127.0.0.1:8080/catalog.json"
```

## 许可与来源

- 应用代码：MIT（见 `LICENSE`）。
- 内置曲目：仅使用公有领域/传统旋律与歌词；纯音乐不提供歌词。
- 在线曲库：只收 PD / CC0 / CC BY / CC BY-SA；每条带 `license`、`sourceUrl` 与归属，汇总在 `catalog/ATTRIBUTIONS.md`。应用只保存媒体直链，不转载媒体文件。
- 本地导入：用户自行确保拥有相应版权/授权。
- 歌词：内置/本地优先使用自带 LRC；在线曲目按需从 LRCLIB 拉取，不批量转载到仓库。

## 已知限制

- 当前 Sony 电视没有麦克风硬件：本期是**跟唱/伴唱 + 同步歌词**，不做应用内评分/录音。外接麦请接你自己的音响系统；手机当麦克风/评分属于后续扩展。
- 在线曲库为开放版权内容，数量有限，且 Archive 流媒体需要代理。
- 电视直连 GitHub raw 需要仓库公开；否则目录更新显示 404（内置/本地曲库不受影响）。
- 上传服务需在设置页保持开启，离开页面自动停止；电视与手机必须同一局域网。
- 未上架应用商店；通过 adb 安装 debug APK。

## 开发

- Kotlin 2.0.21、AGP 8.7.3、Gradle 8.9、Compose BOM 2024.12.01、`androidx.tv:tv-material`、Media3、OkHttp、kotlinx.serialization、DataStore、WorkManager、pinyin4j、NanoHTTPD、ZXing。
- 单测：

```bash
./gradlew testDebugUnitTest
node --test scripts/catalog-lib.test.mjs
```

- 设计与实现计划：
  - `docs/superpowers/specs/2026-11-27-baktv-android-tv-karaoke-design.md`
  - `docs/superpowers/plans/2026-11-28-baktv-android-tv-karaoke.md`

### 目录

```
app/src/main/java/com/boai/baktv/
  data/       模型、目录拉取/缓存、内置编曲、本地曲库、上传服务、歌词
  playback/   Media3/合成器播放引擎与播放控制器
  ui/         TV 组件、导航、首页/搜索/已点/演唱/设置
  work/       每日曲库更新 Worker
  di/         手动依赖容器
catalog/      在线目录、来源配置、许可归属
scripts/      目录更新/校验与资源生成
.github/      构建与曲库更新 workflow
```

## 隐私

- 无账号、无统计、无广告。
- 应用会访问 GitHub raw（在线目录）、LRCLIB（在线歌词）与你指定的流媒体地址；请求只包含曲名/歌手等必要参数。
- 局域网上传服务只在设置页开启时监听，带随机 token，离开页面即停止；不上传到外部服务器。

## License

MIT © 博爱
