# BAKTV 电视端 KTV 点歌应用 — 设计文档

- 日期：2026-11-27
- 状态：已批准（2026-11-28，用户确认开始实现）
- 目标设备：Sony BRAVIA 4K 电视（Android 12 / API 31 / `armeabi-v7a` / 1080p UI）
- 仓库：`boai/BAKTV`（当前分支 `develop`，默认分支 `main`）

## 1. 意图与目标

在 BAKTV 仓库里从零做一个**电视端原生 KTV 应用**：用户坐在沙发上用遥控器点歌、搜歌、跟唱，电视全屏播放伴奏/MV 并显示同步歌词。曲库由三部分组成：内置公有领域歌曲（离线可唱）、开放版权在线曲库（自动更新）、局域网导入的本地歌曲（手机/电脑上传）。完成后安装到用户的 Sony 电视上验证，并提交、推送到 GitHub。

用户已确认的方向：

1. **电视端，不是前端网页** —— 做 Android TV 原生应用。
2. **开放曲库 + 本地导入** —— 在线曲库只收开放许可内容，主流版权歌曲由用户本地导入。
3. **中文注释** —— 代码、README、文档使用中文。
4. **完成后自动提交到 GitHub** —— 本地提交并通过 SSH 推送到 `origin/develop`。
5. **自动更新曲库** —— GitHub Action 每日更新目录，应用启动/定时拉取。

## 2. 目标 / 非目标 / 反目标

### 目标

- 遥控器全程可操作：方向键、确认、返回；10 英尺大屏 UI；焦点清晰。
- 点歌：浏览、搜索、查看歌曲信息、加入已点列表、置顶/删除/排序。
- 搜歌：歌名、歌手、拼音全拼/首字母（如 `xxx` 匹配「小星星」，`ysysljj` 匹配标签「一闪一闪亮晶晶」）、标签/分类。
- K 歌：演唱页全屏、同步歌词高亮、进度、暂停/重唱/切歌、自动唱下一首、屏幕常亮。
- 内置曲库开箱即唱：8 首公有领域歌曲，应用内实时合成伴奏与引导旋律，可切「原唱/伴唱」，不依赖网络。
- 在线曲库自动更新：GitHub Action 每日抓取许可合规的开放曲库，生成 `catalog/catalog.json`；应用自动/手动检查更新，缓存回退。
- 本地曲库：电视端开一个局域网上传页，手机/电脑扫码上传音频、视频、LRC；自动解析歌名/歌手、自动匹配同步歌词、可删除、可持久化。
- 完成安装到 Sony 电视，截图/日志验证；代码推送到 GitHub。

### 非目标（本期不做）

- 麦克风评分、录音、修音、混响（当前 Sony 电视没有录音设备，硬件不支持；未来可做手机麦）。
- 手机遥控/手机点歌端（未来可基于已有局域网服务扩展）。
- SAF/系统文件选择器导入（该电视只有 `DocumentsStub`，没有可用的 DocumentsUI）。
- 第三方音乐平台接口、当红流行歌曲抓取（版权与稳定性风险，明确不做）。
- 账号、云同步、多电视、广告、付费。

### 反目标（即使技术可行也算失败）

- 内置或批量抓取未授权的主流版权歌曲。
- 为了「曲库最新」而牺牲合法性或稳定性。
- 一个只能在电脑上跑、电视遥控器操作不了的 Web 页面。
- 只有空壳、不能真正出声/显示歌词的演示。

## 3. 约束与已确认事实

| 项目 | 事实 | 影响 |
| --- | --- | --- |
| 电视 | Sony BRAVIA 4K VH2，Android 12（SDK 31），`armeabi-v7a`，物理 3840×2160，UI 覆盖为 1920×1080，density 320 | 按 1080p/320dpi 设计；APK 必须兼容 32 位 ARM |
| 麦克风 | `pm list features` 无 `android.hardware.microphone`，`/proc/asound/cards` 为空 | 本期不做应用内录音/评分，演唱页为「跟唱/伴唱」模式 |
| 文件选择器 | `OPEN_DOCUMENT_TREE` 只解析到 `com.android.tv.frameworkpackagestubs.Stubs$DocumentsStub` | 不用 SAF，本地导入改用局域网上传页 |
| 网络 | 电视可直连 GitHub raw 443（复测）；archive.org 443 不通；系统代理为空 | 在线目录可直接拉取；Archive 流媒体需要电视走 Clash/代理；离线时有内置曲库与缓存 |
| 仓库可见性 | 当前为私有仓库；用户已选择将 `boai/BAKTV` 改为公开 | 私有仓库的 raw 地址返回 404；应用需在公开后才能匿名拉取在线目录；公开前用缓存/内置曲库，验收时用本地镜像 |
| 开发环境 | JDK 17、Android SDK 34/35、build-tools 34、Gradle 8.9 缓存、TV 模拟器 AVD `shiya29` | 可本地构建 APK；可装到真电视验证 |
| 仓库 | 空仓库，仅 README/LICENSE；SSH 认证正常（`git@github.com`） | 从零搭建；推送走 SSH |
| 在线歌词 | LRCLIB 免密钥，CORS 开放，中文歌可搜到同步歌词 | 本地导入歌曲可自动匹配 LRC |
| 开放曲库 | Internet Archive 有带 PD/CC 许可的卡拉 OK 资源，但数量、质量、许可真实性参差 | 采用严格白名单 + 人工种子；内容规模有限，需在 README 说明 |
| 应用包名 | `com.boai.baktv` | 固定 |

## 4. 方案选择（Approaches）

### 4.1 电视端形态

| 方案 | 说明 | 取舍 |
| --- | --- | --- |
| 电视浏览器 Web 应用 | 静态页面 + D-pad 焦点 | 用户明确要电视端原生，否决 |
| **Android TV 原生（Kotlin + Compose for TV）** | 单 Activity、Compose TV 组件、Media3、原生文件/网络/局域网 | **选定**：遥控器焦点、播放器、后台更新、安装到电视都最顺；本机工具链齐全 |
| Flutter Android TV | 一套代码 | 本机未装 Flutter，TV 焦点/播放能力需额外适配，否决 |
| 桌面应用（Electron/Tauri） | 电脑接电视 | 不是电视端，否决 |

**结论**：Kotlin + Jetpack Compose for TV，单模块 Gradle 工程。

### 4.2 曲库来源

| 方案 | 说明 | 取舍 |
| --- | --- | --- |
| 仅本地导入 | 用户自己放歌 | 开箱无内容，纯播放器，否决 |
| 第三方音乐平台接口 | 曲库最全 | 版权/封禁/不稳定，用户未选，否决 |
| **开放曲库 + 本地导入** | 内置 PD 曲目 + 开放许可在线目录 + 局域网导入 | **用户选定**：合法、可自动更新、能唱自己的歌 |

**结论**：三层曲库（内置 / 在线 / 本地），统一 `Song` 模型和搜索。

### 4.3 本地导入方式

| 方案 | 说明 | 取舍 |
| --- | --- | --- |
| SAF 选择文件夹 | Android 标准做法 | 该电视无 DocumentsUI，不可用 |
| 扫描 USB 存储 | 需要宽存储权限，Android 12 受限 | 不可靠，否决 |
| **局域网 HTTP 上传页** | 电视开服务，手机/电脑扫码上传 | **选定**：不依赖电视文件选择器，手机操作最顺手，可同时上传 LRC |

**结论**：应用内嵌 NanoHTTPD 服务 + 手机端 HTML 上传页 + 二维码。

### 4.4 自动更新交付

| 方案 | 说明 | 取舍 |
| --- | --- | --- |
| 应用内直接爬虫 | 客户端抓取 | 易被封、无缓存/校验、电视性能弱，否决 |
| 专用后端 | 自建服务 | 增加部署成本，用户未要求，否决 |
| **GitHub Action + 静态 catalog** | CI 每日生成 JSON，应用拉取 | **选定**：零后端、可审计、与 GitHub 交付一致 |

**结论**：GitHub Actions 定时更新 `catalog/catalog.json`；应用通过 WorkManager/启动检查拉取，多镜像回退，本地缓存兜底。

## 5. 内容策略

### 5.1 内置曲库（离线、合法、可唱）

8 首，全部为公有领域/传统作品；歌词只使用传统/佚名/公有领域文本，或纯音乐：

| 曲目 | 类型 | 说明 |
| --- | --- | --- |
| 小星星 | 儿歌 | 旋律 PD；中文词为传统佚名 |
| 两只老虎 | 儿歌 | 旋律 PD；中文词为传统佚名 |
| 生日快乐 | 儿歌 | 旋律 PD；简短祝福词 |
| 送别 | 经典 | 旋律 PD；词作者李叔同（1942 年逝世，已进入公有领域） |
| 茉莉花 | 民歌 | 江苏民歌，旋律与歌词为传统 |
| Jingle Bells | 英文 | 旋律与英文歌词均为 PD |
| 欢乐颂 | 纯音乐 | 贝多芬旋律 PD，无歌词，引导旋律可跟唱 |
| 绿袖子 | 纯音乐 | 英国传统旋律 PD，无歌词 |

实现：`BuiltinSongs.kt` 存旋律音符、和弦、鼓点、歌词行与时间；`SynthRenderer` 在设备上渲染为 PCM（伴奏 + 引导旋律两轨），`SynthPlayer` 通过 AudioTrack 流式混音播放。「原唱」= 引导旋律开，「伴唱」= 引导旋律关。无需打包任何音频文件，离线可用，体积小。

> 说明：这是「演示级编曲」，不是专业伴奏；旋律与歌词均来自公有领域，避免版权风险。

### 5.2 在线曲库（开放许可）

- 来源：Internet Archive 的高级搜索 API + 人工维护的种子条目（`catalog/sources.json`）。
- 许可白名单：Public Domain Mark、CC0、CC BY、CC BY-SA。**排除** NC/ND，以及来源明显可疑的商业卡拉 OK 盗录。
- 每条记录必须带：`license`、`licenseUrl`、`attribution`、`sourceUrl`，并生成 `catalog/ATTRIBUTIONS.md`；应用内歌曲详情与设置页展示来源/许可。
- 只收录可验证的音频/视频直链；优先视频（自带歌词），音频可配 LRCLIB 歌词。
- 不内置、不抓取当红流行歌曲；README 明确说明「在线曲库是开放版权补充，最新流行歌请用本地导入自己的文件」。
- 首次生成会写入经过人工核验的种子；自动更新只做增量发现/校验/去重，不改变已有条目的许可。

### 5.3 本地曲库（用户自己的歌）

- 手机/电脑打开电视显示的上传页，选择音频/视频/LRC 上传。
- 支持格式：mp3、m4a、aac、ogg、opus、wav、flac、mp4、mkv、webm、mov；LRC 作为旁车文件。
- 文件名解析：`歌手 - 歌名`、`歌名 - 歌手`、前导序号；解析失败可在手机上传页填写标题/歌手（上传前表单）。
- 歌词：优先同名字 `.lrc`；没有则用 LRCLIB 按歌名/歌手搜索同步歌词；失败则显示「暂无歌词」。
- 存储：应用私有目录 `filesDir/songs/`，索引 `filesDir/local-library.json`；上传页可删除、清空、查看占用。
- 版权责任：上传内容由用户自行负责；应用不提供、不抓取版权歌曲。

### 5.4 「最新曲库」的定义

- 在线目录有 `version` 与 `updatedAt`；首页「最新加入」按 `addedAt` 排序；设置页显示「曲库已更新至 …」。
- GitHub Action 每日更新；应用启动时（距上次 >6 小时）与 WorkManager 每日检查；手动「检查更新」。
- 直连无法访问 GitHub/Archive 时，显示明确的网络提示与代理建议；内置曲库和本地曲库不受影响。

## 6. 产品设计

### 6.1 信息架构

```
首页/曲库 Home
├─ 搜索 Search
├─ 已点 Queue
├─ 演唱 Sing（全屏）
└─ 设置 Settings
   └─ 局域网上传页（手机/电脑浏览器）
```

左侧竖向导航（首页/曲库、已点、设置），顶部搜索入口与曲库状态；演唱页隐藏导航，全屏沉浸。

### 6.2 页面草图（文字）

**首页 / 曲库**

```
┌──────────────────────────────────────────────────────────┐
│ BAKTV    [搜索歌曲/歌手/拼音]        已点(3)   设置       │
│                                                          │
│ 继续欢唱  ▶ 送别 · 李叔同                     [继续]     │
│                                                          │
│ 最新加入  [歌卡] [歌卡] [歌卡] [歌卡] →                  │
│ 内置金曲  [小星星] [两只老虎] [生日快乐] [送别] →        │
│ 在线曲库  [歌卡] [歌卡] →                                │
│ 我的上传  [歌卡] [歌卡] →                                │
│                                                          │
│ 曲库已更新至 2026-11-27 · 共 128 首                      │
└──────────────────────────────────────────────────────────┘
```

- 歌卡：渐变封面（按 id 生成）+ 标题 + 歌手 + 来源徽标（内置/在线/本地）+ 时长。
- 焦点：放大 1.06、霓虹描边、轻微辉光；按确认打开歌曲操作浮层。
- 操作浮层：封面、标题、歌手、语言/标签、来源/许可、[点歌] [立即演唱] [取消]。
- 空状态：在线目录为空/无本地歌时给出引导（「去设置里的上传页添加歌曲」）。

**搜索**

```
┌──────────────────────────────────────────────────────────┐
│ 搜索： y g s ▏                                   [清空]  │
│ 提示：输入拼音首字母，如 xxx = 小星星                  │
│ 结果： [小星星] [一闪一闪亮晶晶] ...                     │
│                                                          │
│ 键盘  Q W E R T Y U I O P                                │
│       A S D F G H J K L                                  │
│       Z X C V B N M ⌫  [空格] [确定]                     │
└──────────────────────────────────────────────────────────┘
```

- 自绘拉丁键盘，方向键移动、确认输入；避免依赖电视中文输入法。
- 匹配：标题/歌手/标签/全拼/首字母；中文用 pinyin4j 预计算；英文不区分大小写。
- 过滤 chips：全部 / 内置 / 在线 / 我的上传；回车/确定把焦点移到结果。

**已点**

```
┌──────────────────────────────────────────────────────────┐
│ 已点 3 首 · 总时长 09:12          [开始欢唱] [清空]      │
│ 1. 送别 - 李叔同        04:12   [置顶][上移][下移][删除] │
│ 2. 小星星 - 传统        02:30   ...                      │
│ 3. 茉莉花 - 江苏民歌    03:10   ...                      │
└──────────────────────────────────────────────────────────┘
```

- 队列持久化（JSON），重启恢复；删除当前曲目时自动切下一首。
- 重复点歌允许；删除/清空需二次确认（清空）。
- 开始欢唱进入演唱页，从队首开始；首页「继续欢唱」恢复上次歌曲与进度（若可恢复）。

**演唱**

```
┌──────────────────────────────────────────────────────────┐
│ 送别 · 李叔同        原唱/伴唱   02:13 / 04:12   网络/许可│
│                                                          │
│              长亭外，古道边（上一行，弱化）              │
│              芳草碧连天（当前行，高亮扫光）              │
│              晚风拂柳笛声残（下一行，弱化）              │
│                                                          │
│   [重唱] [暂停] [原唱/伴唱] [下一首] [退出]              │
│   下一首：小星星 · 8 秒后自动播放            [取消]      │
└──────────────────────────────────────────────────────────┘
```

- 背景：视频 MV 全屏 + 暗色遮罩；音频/内置曲目用随歌曲变化的动态渐变 + 音波纹理。
- 歌词：标准 LRC；当前行大字（约 48sp）扫光，上一行/下一行弱化；无歌词显示「纯音乐 / 暂无歌词」。
- 播放：Media3 ExoPlayer（在线/本地），内置曲目用 SynthPlayer；统一 `PlayerController` 状态。
- 结束：显示「演唱结束」，8 秒倒计时自动下一首，可取消/再唱/返回。
- 失败：播放错误提示 + 自动/手动下一首；不崩溃。
- 演唱时 `FLAG_KEEP_SCREEN_ON`，隐藏系统栏；返回键回首页/曲库。

**设置**

```
┌──────────────────────────────────────────────────────────┐
│ 曲库      版本 v3 · 2026-11-27 04:17 · 128 首   [检查更新]│
│           自动检查：开  目录地址：GitHub raw（只读展示）  │
│ 本地曲库  上传地址 http://<电视IP>:8686/u/AB12  [二维码]     │
│           已用 1.2 GB · 12 首   [管理] [清空]            │
│ 播放      默认原唱/伴唱 · 歌词偏移 0ms                    │
│ 关于      版本、开源许可、曲库来源/致谢、GitHub 链接      │
└──────────────────────────────────────────────────────────┘
```

**上传页（手机/电脑）**

- 电视显示 URL + 二维码；手机打开后是移动端表单：选择文件（多选）、标题/歌手（可选）、上传进度、成功列表、删除本地歌曲。
- 令牌校验（URL 里的随机 4 位 token）；只监听局域网；离开设置页自动停服务。
- 上传完成后电视端列表自动刷新（文件监听/轮询 + 索引重载）。

### 6.3 交互与视觉

- 深色影院风：近黑蓝 `#0B0D14` 背景，品红 `#FF3D81` + 青色 `#22D3EE` 霓虹强调，金色用于进度/评分位。
- 圆角大卡片、玻璃拟态面板、轻微动态极光；字体使用系统 Noto Sans CJK，标题加粗。
- 安全边距 48dp；正文不小于 18sp；焦点态必须有明显缩放/描边/辉光。
- 声音：应用内不播音效（避免与歌曲冲突）。
- 所有文案中文；代码注释中文；标识符英文。

## 7. 技术设计

### 7.1 技术栈与版本（构建时以实际解析为准）

- Kotlin 2.0.x + Jetpack Compose（Compose BOM 2024.12.x）+ `androidx.tv:tv-material:1.0.0`。
- AGP 8.7.x、Gradle 8.9、JDK 17；`compileSdk 35`、`targetSdk 35`、`minSdk 26`。
- Media3 ExoPlayer 1.5.x（在线/本地音视频）。
- OkHttp 4.12.x + kotlinx.serialization JSON 1.7.x。
- Coil Compose 2.7.x（在线封面，可选）。
- DataStore Preferences（设置）+ 文件 JSON（队列/本地索引/目录缓存）。
- pinyin4j 2.5.1（中文拼音/首字母）。
- NanoHTTPD 2.3.1（局域网上传服务）、ZXing core 3.5.3（二维码）。
- WorkManager 2.10.x（每日目录更新）。
- 测试：JUnit 4 + kotlinx-coroutines-test；本地 JVM 单测，不依赖设备。

### 7.2 模块与目录

```
app/src/main/java/com/boai/baktv/
  BaktvApp.kt                  # Application，手动 DI 容器
  MainActivity.kt              # 单 Activity，Compose TV 入口
  data/
    model/Song.kt              # Song / License / SongSource / Catalog
    catalog/CatalogRepository.kt   # 合并、缓存、远程更新
    catalog/CatalogFetcher.kt      # OkHttp 多镜像拉取 + 解析
    catalog/CatalogCache.kt        # 本地 JSON 缓存
    builtin/BuiltinSongs.kt        # 8 首曲目数据（音符/和弦/歌词/时间）
    local/LocalLibraryRepository.kt# 本地索引、上传落盘、删除、LRC
    local/UploadServer.kt          # NanoHTTPD + 手机上传页 + 二维码
    local/FileNameParser.kt        # 文件名 -> 标题/歌手
    queue/QueueRepository.kt       # 已点队列持久化
    settings/SettingsRepository.kt # DataStore 设置
    lyrics/LrcParser.kt            # LRC 解析
    lyrics/LyricsRepository.kt     # LRCLIB 查询 + 缓存
  playback/
    PlayerController.kt        # 统一播放状态/队列联动
    ExoPlayerEngine.kt         # Media3 实现
    synth/SynthPlayer.kt       # AudioTrack 流式混音
    synth/SynthRenderer.kt     # 离线渲染 PCM（伴奏/引导旋律）
    synth/SynthScore.kt        # 曲目数据结构
  ui/
    theme/                     # 颜色、排版、TV 主题
    components/                # 歌卡、焦点、空状态、浮层、二维码
    screens/home/HomeScreen.kt
    screens/search/SearchScreen.kt
    screens/queue/QueueScreen.kt
    screens/sing/SingScreen.kt
    screens/settings/SettingsScreen.kt
    navigation/AppNav.kt       # 简单状态导航 + Back 处理
  util/                        # 拼音、时间格式化、网络、日志
app/src/test/java/com/boai/baktv/  # 单测
catalog/
  catalog.json                 # 在线曲库（Action 自动更新）
  sources.json                 # 允许的源/种子（人工维护）
  ATTRIBUTIONS.md              # 自动生成的许可说明
scripts/update-catalog.mjs     # Node 24，无第三方依赖
scripts/verify-catalog.mjs     # 本地校验 JSON/许可/直链（可选）
.github/workflows/
  android-build.yml            # push/PR 构建 + 单测 + APK artifact
  update-catalog.yml           # 每日 03:17 UTC + 手动触发
docs/superpowers/specs/...     # 本文档
README.md                      # 中文使用/构建/曲库说明
```

### 7.3 数据模型

```kotlin
enum class SongSource { BUILTIN, ONLINE, LOCAL }
enum class MediaKind { SYNTH, AUDIO, VIDEO }

@Serializable
data class LicenseInfo(
  val name: String,
  val url: String? = null,
  val attribution: String? = null
)

@Serializable
data class Song(
  val id: String,                 // builtin:xxx / ia:identifier:file / local:uuid
  val title: String,
  val artist: String,
  val album: String? = null,
  val language: String? = null,
  val tags: List<String> = emptyList(),
  val durationSec: Int? = null,
  val kind: MediaKind = MediaKind.AUDIO,
  val mediaUrl: String? = null,   // 在线/本地的播放地址
  val coverUrl: String? = null,
  val lrc: String? = null,        // 内置/本地内嵌歌词
  val lrclibId: Long? = null,     // 在线歌词按 id 拉取
  val synthId: String? = null,    // 内置曲目 id
  val license: LicenseInfo? = null,
  val source: SongSource = SongSource.ONLINE,
  val sourceUrl: String? = null,
  val addedAt: String? = null,    // ISO 8601
  val localPath: String? = null,  // 本地文件路径（仅本地）
  val localLrcPath: String? = null
)

@Serializable
data class Catalog(
  val schemaVersion: Int = 1,
  val version: Int = 0,
  val updatedAt: String? = null,
  val songs: List<Song> = emptyList()
)
```

- 内置曲目由代码构造，`source = BUILTIN`、`kind = SYNTH`。
- 在线目录只含 `ONLINE`；本地索引单独文件，按 `LOCAL` 合并。
- 合并优先级：本地 > 内置 > 在线（同 id 去重；不同来源同歌保留）。
- 搜索缓存：加载时为每首计算 `pinyin`（全拼）与 `initials`（首字母），存内存；本地新增时增量计算。

### 7.4 曲库更新流水线

```
GitHub Actions (每日 03:17 UTC / 手动)
  └─ node scripts/update-catalog.mjs
       ├─ 读取 catalog/sources.json（种子 + 允许的 IA 查询/条目）
       ├─ 调用 Internet Archive advancedsearch/metadata
       ├─ 许可白名单校验（PD/CC0/CC-BY/CC-BY-SA；排除 NC/ND/可疑商业盗录）
       ├─ 取媒体直链、时长、标题/作者、许可/来源；尝试 LRCLIB 取歌词 id
       ├─ 去重（id = archive identifier + file）、校验直链、限制总量
       ├─ 合并旧 catalog，仅追加新条目，更新 version/updatedAt
       └─ 写入 catalog.json + ATTRIBUTIONS.md；有变化则 git commit/push
应用（TV）
  ├─ 启动：读本地缓存 → 立即展示；距上次检查 >6h 则后台拉取
  ├─ WorkManager：每日一次（联网约束）
  ├─ 拉取顺序：raw.githubusercontent.com/.../main → .../develop → 自定义 URL
  ├─ 版本号更大才替换；失败保留缓存并提示
  └─ 设置页：显示版本/时间/数量 + 手动检查
```

> **公开仓库前提**：`raw.githubusercontent.com` 对私有仓库匿名请求返回 404。用户已选择把 `boai/BAKTV` 设为公开；本机没有 `gh` CLI/GitHub Token，改可见性需要用户在 GitHub 仓库 Settings → General → Danger Zone 中操作。公开前应用回退到内置/缓存目录，并在设置页给出提示；公开后无需任何 Token。

- 默认镜像地址常量写在 `CatalogConfig.kt`；设置页只读展示当前地址（高级用户可改 DataStore）。
- 目录缓存：`filesDir/catalog.json`；首次启动用打包在 assets 的种子目录。
- 网络错误分类：无网络 / 超时 / HTTP 错误 / JSON 解析失败；设置页给出「电视可能需开启代理」提示。
- 定时任务在 `develop` 上不会自动运行（GitHub 只调度默认分支）；推送后合并到 `main` 才启用每日自动更新。合并前可手动 `workflow_dispatch` 或本地跑脚本。

### 7.5 播放引擎

统一接口：

```kotlin
interface PlaybackEngine {
  val state: StateFlow<PlaybackState>  // 位置/时长/播放中/错误/结束
  suspend fun prepare(song: Song)
  fun play(); fun pause(); fun seekTo(ms: Long); fun release()
  fun setMelodyEnabled(enabled: Boolean) // 仅内置曲目有效
}
```

- **Media3 ExoPlayer**：在线/local 音视频；`MediaItem.fromUri`；音频焦点、`handleAudioFocus`；视频用 Compose `AndroidView(PlayerView)` 铺底，`useController=false`；音频时只保留渐变背景。
- **SynthPlayer**：
  - `SynthRenderer` 在 `Dispatchers.Default` 渲染两轨 44.1kHz/16-bit PCM（伴奏、引导旋律），总时长按曲目；渲染时 UI 显示「正在生成伴奏…」。
  - `SynthPlayer` 用 `AudioTrack`（MODE_STREAM）在播放线程按 2048 帧块混音：`out = accompaniment + melody * melodyGain`；软限幅防削波。
  - 播放/暂停/跳转/结束通过索引控制；`melodyEnabled` 实时改变增益（原唱/伴唱无卡顿）。
  - 音频焦点丢失时暂停；退出释放 AudioTrack/PCM。
- `PlayerController` 负责：当前歌曲、队列推进、错误、结束倒计时；演唱页只订阅状态。
- 结束时：若队列有下一首，显示 8 秒倒计时并自动播放；否则提示返回曲库。
- 演唱页保持屏幕常亮；退出/暂停释放保持。

### 7.6 歌词

- `LrcParser`：支持 `[mm:ss.xx]`/`[mm:ss.xxx]`、一行多时间戳、`[offset:±ms]`、忽略元数据标签；输出 `List<LyricLine(startMs, text)>` 并排序。
- 当前行按播放位置二分查找；行内扫光按 `(pos - start)/(nextStart - start)`。
- 内置曲目：歌词行与音符时间在 `BuiltinSongs` 中定义，直接生成 LRC 文本。
- 本地曲目：读取 `.lrc` 文件内容；无则 LRCLIB 搜索（`/api/search?q=标题 歌手`，优先 `syncedLyrics`），保存到索引，离线复用。
- 在线曲目：目录存 `lrclibId` 或搜索提示；播放时按需拉取并缓存；失败显示「暂无歌词」。
- 歌词偏移设置（±500ms）预留在设置页（本期可只存不改，若时间允许加调节）。

### 7.7 搜索

- 归一化：小写、去空格/标点、全角转半角。
- 每首预计算：`titleNorm`、`artistNorm`、`pinyin`（全拼）、`initials`（每个汉字首字母）。
- 查询：子串匹配标题/歌手/标签/全拼/首字母；首字母命中优先级最高；支持多关键词空格分隔（AND）。
- 英文/数字直接子串；中文拼音由 pinyin4j 处理；非中文字符保留。
- 结果排序：内置 > 本地 > 在线？不，按匹配分数（首字母/标题前缀/标题包含/歌手包含），再按 `addedAt` 倒序。
- 搜索页键盘与结果焦点分离；`确定` 从键盘跳到结果；`返回` 回首页。

### 7.8 本地导入 / 上传服务

- 启动：设置页「本地曲库」进入时启动 `UploadServer`；离开停止。
- 端口：默认 8686，占用则尝试 8687–8696；绑定 `0.0.0.0`；显示 `http://<TV-IP>:<port>/u/<token>`。
- 令牌：每次启动随机 4 位大写字母数字；URL 不带令牌返回 403；只允许局域网访问（不校验来源 IP，家庭场景）。
- 页面：内联 HTML/CSS/JS（中文），多文件选择 + 标题/歌手表单 + XHR 进度 + 结果列表 + 删除接口说明。
- 上传处理：
  - 校验扩展名与 `Content-Length`（单文件 ≤500MB，总占用 ≤4GB）。
  - 文件名清洗；保存为 `filesDir/songs/<uuid>.<ext>`；同名 LRC 保存为 `<uuid>.lrc`。
  - `MediaMetadataRetriever` 读时长/内嵌标题/作者；失败用文件名解析。
  - 无 LRC 且开启自动匹配：LRCLIB 搜索并保存；网络失败不阻塞上传。
  - 更新 `local-library.json`（原子写临时文件再 rename）；通知 UI 刷新。
- 删除：`/u/<token>/delete?id=...`（POST），删除文件/索引；电视端「管理」也可删除。
- 安全：路径 `normalize` 后必须在 songs 目录内；不接受任意文件名作为路径；不列目录；限制请求体大小。
- 电视 IP：`ConnectivityManager`/`NetworkInterface` 获取 wlan0 IPv4；无网络时提示先连 Wi-Fi。

### 7.9 状态与持久化

- `SettingsRepository`：DataStore Preferences（自动检查、目录自定义 URL、歌词偏移、默认原唱、上传端口）。
- `QueueRepository`：`filesDir/queue.json`，`Mutex` 保护写；启动加载；曲目被删除时自动剔除。
- `LocalLibraryRepository`：`filesDir/local-library.json`，索引字段与 `Song` 对齐；媒体文件独立存储。
- `CatalogCache`：`filesDir/catalog.json`；带 `version`/`updatedAt`。
- 「继续欢唱」：记录最后歌曲 id 与位置（毫秒）到 DataStore；启动时若歌曲仍存在则展示。

### 7.10 网络与权限

- `INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`（获取 IP）；`FOREGROUND_SERVICE` 不需要（上传页在前台）。
- 明文 HTTP：上传页是入站 HTTP，不需要 `usesCleartextTraffic`；若支持自定义 `http://` 目录源，则通过 `networkSecurityConfig` 仅允许局域网/本地地址（默认目录是 HTTPS）。为测试 `adb reverse` 的 HTTP 源，debug 变体允许 cleartext。
- 不申请存储/麦克风权限。
- User-Agent：`BAKTV/1.0 (Android TV; +https://github.com/boai/BAKTV)`。
- 隐私：无账号、无统计；拉取目录会暴露 IP；LRCLIB 搜索会上传歌名/歌手；README 说明。

### 7.11 架构与并发

- 单 Activity + Compose；简单状态导航（`Screen` sealed class + `BackHandler`），不引入 Navigation Compose，减少依赖。
- 手动 DI：`BaktvApp` 持有 `AppContainer`（OkHttp、JSON、仓库、PlayerController），ViewModel 通过 factory 获取；不引入 Hilt。
- 协程：仓库用 `Dispatchers.IO`，渲染用 `Dispatchers.Default`；`StateFlow` 驱动 UI；所有文件写加锁/原子替换。
- 错误处理：网络/解析/文件错误转为 `UiState` 错误横幅；播放失败自动下一首前先提示。

## 8. 构建、测试与验收

### 8.1 单元测试（JVM）

- `LrcParserTest`：标准/多时间戳/offset/空行/乱序/非法行。
- `SearchTest`：拼音全拼、首字母、英文大小写、多关键词、排序。
- `FileNameParserTest`：`歌手 - 歌名`、`歌名 - 歌手`、序号、扩展名、无分隔符。
- `CatalogMergeTest`：内置/在线/本地合并、去重、版本替换、未知字段兼容。
- `QueueTest`：添加/置顶/上移/下移/删除/清空/下一首/删除当前曲目。
- `SynthRendererTest`：时长、非静音、原唱/伴唱差异、无削波（抽样）；渲染性能冒烟（不设严格阈值）。
- `UploadValidationTest`：扩展名、大小、路径穿越、LRC 配对。
- `LyricsMatchTest`：LRCLIB 响应选优（mock JSON）。
- `CatalogScriptTest`（Node，可选）：许可过滤、去重、输出 schema；用 `node --test`。

### 8.2 构建与安装

```bash
cd /Users/boai/Develop/Github/BAKTV
./gradlew testDebugUnitTest assembleDebug
adb connect "$TV_IP:5555"
adb -s "$TV_IP:5555" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$TV_IP:5555" shell am start -n com.boai.baktv/.MainActivity
```

- 首次安装如被电视拦截，提示用户在电视上允许「未知来源/开发者安装」；不擅自改电视安全设置。
- APK 不提交仓库；`android-build.yml` 上传 artifact；README 给构建/安装命令。

### 8.3 设备验收（必须做）

1. 安装启动无崩溃；首页显示内置 8 首；遥控器上下左右/确认/返回焦点正常。
2. 点歌 → 已点数量变化 → 队列页可置顶/删除 → 开始欢唱。
3. 内置曲目《小星星》能出声（通过 UI 进度与 logcat/`dumpsys media.audio_flinger` 佐证）、歌词随时间高亮、原唱/伴唱切换无卡顿、播完自动下一首。
4. 搜索：遥控器输入 `xxx` 能命中《小星星》（标签「一闪一闪亮晶晶」可用 `ysysljj` 验证）；空结果有提示。
5. 设置页显示曲库版本/更新时间；手动检查更新不崩溃（网络失败有提示）。
6. 上传页：手机/电脑打开 URL，上传一首测试 WAV + LRC；电视端「我的上传」出现并播放；删除后消失。
7. 断网启动：内置曲库可唱、本地曲库可用、在线页有离线提示。
8. 截图：首页、搜索、已点、演唱（歌词高亮）、设置、上传页；保存到 `docs/screenshots/`（可选提交）。
9. `adb logcat` 无 FATAL/ANR；音频播放期间无异常。

> 说明：当前电视无麦克风，验收不包含评分/录音；在线曲库播放取决于电视能否通过代理访问 Archive.org，若直连失败则用 Clash（tv-clash 技能）后复测，并在 README 记录。

### 8.4 曲库更新验收

- 本地运行 `node scripts/update-catalog.mjs`：生成合法 JSON、许可全部在白名单、`ATTRIBUTIONS.md` 有对应条目；重复运行不重复追加。
- `node --test scripts/*.test.mjs`（若写测试）通过。
- 应用侧：用 `adb reverse` + 本地 HTTP 目录源（debug 变体允许 cleartext）验证「检查更新」能替换版本；再验证网络失败时保留缓存。
- GitHub Actions YAML 用 YAML 解析器校验；推送后检查 Actions 运行（若可用）。

## 9. 交付与 GitHub

- 提交内容：Android 工程、`catalog/`、脚本、两个 workflow、设计文档、README、许可证/致谢、可选截图。不提交 `build/`、`.gradle/`、APK、密钥。
- 分支：当前 `develop`；完成后 `git push origin develop`（SSH：`git@github.com:boai/BAKTV.git`）。
- 提交信息：中文 Conventional Commits，例如 `feat: 实现电视端 KTV 点歌与演唱`、`feat: 增加曲库自动更新工作流`。
- 默认分支 `main` 上的定时任务：推送 `develop` 后提醒用户合并到 `main` 才会每日自动运行；合并前可手动触发。
- 仓库可见性：用户选择将 `boai/BAKTV` 设为公开；本机无 `gh`/Token，不能代改，README 与交付说明中写明这一步。公开前不提交任何密钥、Token 或电视内网地址。
- README：功能、截图、构建/安装、曲库机制、许可策略、已知限制（无麦克风、代理需求、开放曲库有限）、FAQ。
- `android-build.yml`：JDK 17 + Gradle 缓存 + 单测 + `assembleDebug`，上传 APK artifact，确保 CI 可复现。
- `update-catalog.yml`：`schedule` + `workflow_dispatch`，`permissions: contents: write`，`concurrency` 防止并发，提交用 `github-actions[bot]`。

## 10. 风险与缓解

| 风险 | 影响 | 缓解 |
| --- | --- | --- |
| 电视直连访问不了 GitHub/Archive | 在线曲库/流媒体失败 | 内置+本地兜底；设置页提示代理；验证时用 tv-clash；目录多镜像/缓存 |
| IA 许可元数据不可靠 | 版权风险 | 严格白名单 + 人工种子 + 排除可疑商业盗录 + 归属展示；不抓主流流行歌 |
| 开放曲库内容少/音质一般 | 「最新曲库」体验弱 | 明确产品定位；本地导入补足；内置 8 首可唱；后续可加用户自定义目录 |
| 电视无麦克风 | 无法评分/录音 | 产品定义为跟唱/伴唱；UI 不出现麦克风入口；README 说明 |
| 无 DocumentsUI | SAF 导入不可用 | 局域网上传页；不申请宽存储权限 |
| 32 位 ABI / 老 GPU | Compose/视频兼容性 | 纯 Kotlin 依赖，无 native 库；用平台 H.264/OGG 解码；真机早验收 |
| 合成伴奏听感一般 | 演示效果打折 | 用简单但完整的编曲（和弦/贝斯/鼓/旋律）；明确为演示级；真歌靠本地导入 |
| 上传服务安全 | 局域网被滥用 | token、大小/配额限制、路径校验、仅前台运行、可随时停止 |
| 电视安装限制 | 无法安装 | 提示用户开启未知来源；这是用户设备设置，不绕过 |
| 渲染 PCM 内存/耗时 | 低端设备卡顿 | 单曲渲染、离开释放、显示进度；必要时降低采样率/单声道 |
| LRCLIB 不可用 | 本地歌无歌词 | 允许上传 LRC；失败显示「暂无歌词」，不阻塞播放 |

## 11. 需要用户确认的约束（设计批准即视为接受）

1. **K 歌形态**：你的 Sony 电视没有麦克风硬件，本期做「跟唱/伴唱 + 同步歌词」，不做应用内评分/录音；外接麦走你自己的音响系统。若你要手机当麦克风/评分，属于二期。
2. **在线功能需要两项前提**：① 仓库改为公开（用户已选择；本机无 GitHub Token，需要你在网页设置里操作）；② 电视访问 Archive.org 需要开 Clash/代理（你有 tv-clash 技能）。目录拉取走 GitHub raw，公开后直连即可；不开代理时，内置曲库和本地曲库完全可用。
3. **曲库内容边界**：在线曲库只收开放许可作品，不含当红流行歌；你自己拥有的歌曲通过局域网导入，应用会自动匹配同步歌词。
4. **安装验证**：完成后会把 debug APK 安装到你的 Sony 电视（当前 adb 已连接的设备）并截图验证；如不希望动电视，请在批准时说明。

## 12. 留给实现者的决定

- 具体编曲细节（乐器音色、鼓点型、前奏/间奏长度）、内置曲目时长（目标 90–150 秒）。
- 颜色微调、间距、动画曲线；焦点态的具体视觉。
- 在线种子曲目的最终清单（先人工核验许可与直链）。
- 上传页的具体 HTML 文案/样式。
- 是否在设置页提供歌词偏移调节（时间允许则加）。
- 是否提交截图到仓库（建议提交 2–3 张）。
- 单测的具体组织与 mock 方式。

## 13. 决策记录

| 决策 | 选择 | 原因 |
| --- | --- | --- |
| 端形态 | Android TV 原生（Kotlin + Compose for TV） | 用户明确要电视端；设备/工具链就绪 |
| 曲库 | 开放曲库 + 本地导入 | 用户选定；合法且可扩展 |
| 本地导入 | 局域网上传页 | 电视无 DocumentsUI；手机操作最顺 |
| 自动更新 | GitHub Action + 静态 catalog + 应用拉取 | 零后端、可审计、与 GitHub 交付一致 |
| 曲库托管 | `boai/BAKTV` 仓库公开，raw 匿名拉取 | 用户选定；零后端自动更新；公开前回退缓存 |
| 在线内容 | 严格许可白名单、人工种子 | 避免版权风险；接受数量有限 |
| 麦克风 | 本期不做 | 电视无录音设备；避免无效复杂度 |
| 播放器 | Media3 + 自研合成器 | 覆盖在线/本地/内置三类内容 |
| UI | 深色霓虹、焦点优先、1080p 安全区 | KTV 氛围 + 遥控器可用性 |
