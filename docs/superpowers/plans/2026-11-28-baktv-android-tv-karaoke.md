# BAKTV 电视端 KTV 点歌应用 — 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 从零交付一个可安装到 Sony Android TV 的原生 KTV 点歌应用：点歌、搜歌、跟唱、同步歌词、内置公有领域曲库、开放版权在线曲库自动更新、局域网上传本地歌曲，并推送到 GitHub。

**Architecture:** 单模块 Android TV 应用，Kotlin + Jetpack Compose for TV；单 Activity + 状态导航；手动 DI（`AppContainer`）；Media3 + 自研 AudioTrack 合成器统一播放；目录/队列/设置持久化为 JSON/DataStore；NanoHTTPD 提供局域网上传页；GitHub Action 生成静态 `catalog.json`，应用启动/每日拉取并缓存。

**Tech Stack:** Kotlin 2.0.21、AGP 8.7.3、Gradle 8.9、Compose BOM 2024.12.01、`androidx.tv:tv-material:1.0.0`、Media3 1.5.1、OkHttp 4.12、kotlinx.serialization 1.7.3、DataStore 1.1.1、pinyin4j 2.5.1、NanoHTTPD 2.3.1、ZXing 3.5.3、WorkManager 2.10、JUnit 4。

**Spec:** `docs/superpowers/specs/2026-11-27-baktv-android-tv-karaoke-design.md`

## Global Constraints

- 包名 `com.boai.baktv`；`minSdk 26`、`targetSdk 35`、`compileSdk 35`；JDK 17；Gradle 8.9；Kotlin 2.0.21。
- 目标电视：Android 12 / API 31、`armeabi-v7a`、1920×1080 UI、320dpi、纯遥控器操作、无麦克风、无 DocumentsUI。
- UI 与代码注释全部中文；标识符英文；用户可见文案不出现英文（歌曲名/歌手除外）。
- 只申请 `INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`；不申请麦克风/存储权限。
- 在线曲库只允许 PD / CC0 / CC BY / CC BY-SA；禁止 NC/ND 与来源可疑的商业盗录；不内置/抓取当红流行歌。
- 不提交密钥、Token、电视内网 IP、APK、`build/`、`.gradle/`、`local.properties`、`.omc/`。
- 内置曲库与本地曲库必须离线可用；在线失败必须优雅降级，不崩溃。
- 默认 HTTPS；仅 debug 变体允许局域网 HTTP（`adb reverse`/本地镜像测试）。
- 每个任务结束前测试/构建必须通过，并提交一次；提交信息用中文 Conventional Commits。
- 最终推送到 `origin/develop`（SSH：`git@github.com:boai/BAKTV.git`）；仓库公开由用户在 GitHub 设置中完成。

## Review Focus

1. **遥控器焦点/导航**：首页横向歌单、搜索键盘、队列操作、演唱控制、设置/上传页都必须只用方向键+确认+返回可完成；用真电视逐屏验证（Task 10–14、16）。
2. **离线/网络失败**：目录拉取、LRCLIB 歌词、Archive 流媒体失败时保留缓存/显示提示/可继续下一首，不崩溃（Task 5、7、9、16 的测试与验收）。
3. **上传边界**：超大文件、非 ASCII 文件名、GBK/UTF-8 LRC、路径穿越、端口占用、无 Wi-Fi 时必须拒绝或给出明确错误（Task 8、9 测试 + Task 14 联调）。
4. **队列/播放竞态**：删除当前/下一首、连按下一首、队列为空、应用重启、播放器报错时状态一致（Task 4、7 测试）。
5. **媒体兼容性**：上传不支持的编码/损坏文件、32 位 ABI、在线 OGG/MP4 必须显示错误并可切歌（Task 7、13、16 验证）。

---

### Task 0: 提交设计与实现计划

**Files:**
- Create（已存在）: `docs/superpowers/specs/2026-11-27-baktv-android-tv-karaoke-design.md`、`docs/superpowers/plans/2026-11-28-baktv-android-tv-karaoke.md`

**Interfaces:**
- Consumes: 无。
- Produces: 仓库中的设计与计划基线。

- [ ] **Step 1: 提交文档**

```bash
git add docs/superpowers/specs docs/superpowers/plans
git commit -m "docs: 增加 BAKTV 电视端设计与实现计划"
```

---

### Task 1: Android TV 工程骨架、主题与安装验证

**Files:**
- Create: `settings.gradle.kts`、`build.gradle.kts`、`gradle.properties`、`gradle/libs.versions.toml`、`gradle/wrapper/gradle-wrapper.properties`、`gradlew`、`gradlew.bat`、`app/build.gradle.kts`、`.gitignore`
- Create: `app/src/main/AndroidManifest.xml`、`app/src/main/java/com/boai/baktv/BaktvApp.kt`、`MainActivity.kt`、`ui/theme/Theme.kt`、`res/values/strings.xml`、`res/values/themes.xml`
- Create: `scripts/gen_assets.py`（Pillow 生成 320×180 banner 与各密度图标）
- Create: `catalog/README.md`（占位，说明目录由 Task 15 填充；保证 assets 源目录存在）
- Create locally（不提交）: `local.properties`（`sdk.dir=/Users/boai/Library/Android/sdk`）

**Interfaces:**
- Consumes: 无。
- Produces: 可构建/安装的 `com.boai.baktv` 应用，`MainActivity` 显示 TV 主题的 "BAKTV" 空壳；`BaktvApp` 作为 Application 入口。

- [ ] **Step 1: 写入 Gradle 配置与版本目录**

`gradle/libs.versions.toml` 使用 Global Constraints 的版本；`app/build.gradle.kts` 设置 `applicationId = "com.boai.baktv"`、`versionCode = 1`、`versionName = "1.0.0"`、`buildFeatures.compose = true`、`compileOptions`/`kotlinOptions` 为 Java 17，依赖包括：Compose BOM、`androidx.tv:tv-material`、`activity-compose`、`lifecycle-viewmodel-compose`、`lifecycle-runtime-compose`、`material-icons-extended`、Media3 exoplayer/ui、OkHttp、kotlinx-serialization-json、DataStore、Coil、pinyin4j、NanoHTTPD、ZXing core、WorkManager、core-ktx；测试：JUnit、coroutines-test、OkHttp MockWebServer。
`sourceSets["main"].assets.srcDir(rootProject.file("catalog"))`，使 `catalog/catalog.json` 以 `assets/catalog.json` 打进 APK。

- [ ] **Step 2: 生成 Gradle wrapper 并验证环境**

```bash
cd /Users/boai/Develop/Github/BAKTV
GRADLE=$(find ~/.gradle/wrapper/dists/gradle-8.9-bin -type f -path '*/bin/gradle' | head -1)
"$GRADLE" wrapper --gradle-version 8.9
./gradlew --version
```

Expected: 输出 Gradle 8.9、JVM 17。

- [ ] **Step 3: 写入 Manifest、主题与空壳界面**

Manifest：`uses-feature android.software.leanback required=true`、`android.hardware.touchscreen required=false`；权限 `INTERNET`/`ACCESS_NETWORK_STATE`/`ACCESS_WIFI_STATE`；Application `android:banner="@drawable/tv_banner"`、`android:icon="@mipmap/ic_launcher"`、主题 `Theme.Baktv`；MainActivity `LEANBACK_LAUNCHER` + `LAUNCHER`、`screenOrientation="landscape"`、`exported=true`。
`MainActivity`：`ComponentActivity` + `setContent { BaktvTheme { Surface { Text("BAKTV") } } }`。
运行 `python3 scripts/gen_assets.py` 生成 banner/icon，验证：
```bash
python3 -c "from PIL import Image; im=Image.open('app/src/main/res/drawable/tv_banner.png'); print(im.size)"
```
Expected: `(320, 180)`。

- [ ] **Step 4: 构建**

```bash
./gradlew assembleDebug
```
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 5: 安装到电视并截图**

```bash
DEV=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
adb -s "$DEV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n com.boai.baktv/.MainActivity
adb -s "$DEV" exec-out screencap -p > /tmp/baktv-shell.png
adb -s "$DEV" logcat -d -t 200 | grep -E "FATAL|AndroidRuntime" || true
```
Expected: 电视显示 BAKTV 空壳；无 FATAL。若安装被拦截，提示用户在电视上允许未知来源安装，不绕过安全设置。

- [ ] **Step 6: 提交**

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties gradle/ gradlew gradlew.bat app/ .gitignore scripts/gen_assets.py
git commit -m "feat: 搭建 Android TV 工程与深色主题"
```

---

### Task 2: 核心数据模型、内置曲目元数据与目录合并

**Files:**
- Create: `app/src/main/java/com/boai/baktv/data/model/Song.kt`、`data/catalog/CatalogMerger.kt`、`data/builtin/BuiltinSongs.kt`
- Test: `app/src/test/java/com/boai/baktv/data/model/CatalogMergerTest.kt`、`data/builtin/BuiltinSongsTest.kt`

**Interfaces:**
- Consumes: 无。
- Produces:
```kotlin
enum class SongSource { BUILTIN, ONLINE, LOCAL }
enum class MediaKind { SYNTH, AUDIO, VIDEO }
@Serializable data class LicenseInfo(val name: String, val url: String? = null, val attribution: String? = null)
@Serializable data class Song(
  val id: String, val title: String, val artist: String,
  val album: String? = null, val language: String? = null,
  val tags: List<String> = emptyList(), val durationSec: Int? = null,
  val kind: MediaKind = MediaKind.AUDIO, val mediaUrl: String? = null,
  val coverUrl: String? = null, val lrc: String? = null, val lrclibId: Long? = null,
  val synthId: String? = null, val license: LicenseInfo? = null,
  val source: SongSource = SongSource.ONLINE, val sourceUrl: String? = null,
  val addedAt: String? = null, val localPath: String? = null
)
@Serializable data class Catalog(val schemaVersion: Int = 1, val version: Int = 0, val updatedAt: String? = null, val songs: List<Song> = emptyList())
object CatalogMerger { fun merge(priorityOrder: List<List<Song>>): List<Song> }
object BuiltinSongs { val songs: List<Song> }
```

- [ ] **Step 1: 写失败测试**

```kotlin
class CatalogMergerTest {
  private fun s(id: String, src: SongSource) = Song(id = id, title = id, artist = "测试", source = src)

  @Test fun `按 id 去重且高优先级来源保留`() {
    val local = s("same", SongSource.LOCAL)
    val builtin = s("same", SongSource.BUILTIN)
    val merged = CatalogMerger.merge(listOf(listOf(local), listOf(builtin)))
    assertEquals(1, merged.size)
    assertEquals(SongSource.LOCAL, merged[0].source)
  }

  @Test fun `无冲突时保持优先级顺序`() {
    val merged = CatalogMerger.merge(listOf(
      listOf(s("l", SongSource.LOCAL)),
      listOf(s("b", SongSource.BUILTIN)),
      listOf(s("o", SongSource.ONLINE))
    ))
    assertEquals(listOf("l", "b", "o"), merged.map { it.id })
  }
}

class BuiltinSongsTest {
  @Test fun `八首内置曲目 id 唯一且有许可信息`() {
    assertEquals(8, BuiltinSongs.songs.size)
    assertEquals(8, BuiltinSongs.songs.map { it.id }.toSet().size)
    BuiltinSongs.songs.forEach {
      assertEquals(SongSource.BUILTIN, it.source)
      assertNotNull(it.license)
      assertNotNull(it.synthId)
    }
  }
}
```

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.model.CatalogMergerTest" --tests "com.boai.baktv.data.builtin.BuiltinSongsTest"
```
Expected: FAIL（类未定义）。

- [ ] **Step 3: 实现模型、合并与内置元数据**

`CatalogMerger.merge` 遍历 `priorityOrder`，用 `LinkedHashMap<String, Song>` 按 id 保留首次出现（`putIfAbsent`），返回 values。
`BuiltinSongs` 写入设计文档 5.1 的 8 首曲目：标题、歌手（传统/佚名/李叔同/贝多芬/英国传统）、`kind = SYNTH`、`synthId`、`license = LicenseInfo("公有领域/传统")`、`tags`（儿歌/民歌/经典/英文/纯音乐；《小星星》加标签 `"一闪一闪亮晶晶"`）、`lrc`（只使用公有领域/传统歌词；纯音乐为 null）、近似 `durationSec`；不写实际音频地址。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.model.CatalogMergerTest" --tests "com.boai.baktv.data.builtin.BuiltinSongsTest"
```
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data app/src/test/java/com/boai/baktv/data
git commit -m "feat: 增加歌曲模型、内置曲目元数据与目录合并"
```

---

### Task 3: LRC 解析、拼音与搜索索引

**Files:**
- Create: `data/lyrics/LrcLine.kt`、`data/lyrics/LrcParser.kt`、`util/Pinyin.kt`、`data/search/SongIndex.kt`
- Test: `app/src/test/java/com/boai/baktv/data/lyrics/LrcParserTest.kt`、`util/PinyinTest.kt`、`data/search/SongIndexTest.kt`

**Interfaces:**
- Consumes: `Song`（Task 2）。
- Produces:
```kotlin
data class LrcLine(val startMs: Long, val text: String)
object LrcParser {
  fun parse(lrc: String): List<LrcLine>
  fun currentIndex(lines: List<LrcLine>, positionMs: Long): Int // 无行时 -1
}
object Pinyin {
  fun full(text: String): String      // 小写、去空格/标点
  fun initials(text: String): String  // 每个汉字首字母，非中文转小写保留
}
data class IndexedSong(val song: Song, val titleNorm: String, val artistNorm: String, val pinyin: String, val initials: String, val tagText: String)
class SongIndex {
  fun index(songs: List<Song>): List<IndexedSong>
  fun search(indexed: List<IndexedSong>, query: String): List<Song>
}
```

- [ ] **Step 1: 写失败测试**

```kotlin
class LrcParserTest {
  @Test fun `多时间戳与 offset`() {
    val lines = LrcParser.parse("[offset:100]\n[00:01.00][00:03.00]你好\n[00:05.5]世界")
    assertEquals(listOf(1100L, 3100L, 5600L), lines.map { it.startMs })
    assertEquals("你好", lines[0].text)
    assertEquals(1, LrcParser.currentIndex(lines, 4000))
    assertEquals(-1, LrcParser.currentIndex(lines, 500))
  }
}

class PinyinTest {
  @Test fun `中文全拼与首字母`() {
    assertEquals("xxx", Pinyin.initials("小星星"))
    assertTrue(Pinyin.full("小星星").startsWith("xiaoxingxing"))
    assertEquals("abc", Pinyin.initials("abc"))
  }
}

class SongIndexTest {
  private val song = Song(id = "s1", title = "小星星", artist = "传统", tags = listOf("儿歌", "一闪一闪亮晶晶"), source = SongSource.BUILTIN)
  @Test fun `拼音首字母与标签命中`() {
    val idx = SongIndex().index(listOf(song))
    assertEquals(listOf(song), SongIndex().search(idx, "ysysljj"))
    assertEquals(listOf(song), SongIndex().search(idx, "xiaoxingxing"))
    assertEquals(listOf(song), SongIndex().search(idx, "小星星"))
  }
}
```

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.lyrics.LrcParserTest" --tests "com.boai.baktv.util.PinyinTest" --tests "com.boai.baktv.data.search.SongIndexTest"
```
Expected: FAIL。

- [ ] **Step 3: 实现解析、拼音与搜索**

`LrcParser`：正则 `\[(\d{1,2}):(\d{1,2})(?:[.:](\d{1,3}))?\]`，毫秒按位数补零；一行多时间戳展开；`[offset:...]` 全局加到所有行；忽略 `[ar:]` 等标签与空行；结果按 `startMs` 排序。
`Pinyin`：pinyin4j `PinyinHelper.toHanyuPinyinStringArray`，取第一个读音、去声调；非中文转小写；`full` 拼接，`initials` 取每个汉字首字母。
`SongIndex.search`：归一化查询；按 `initials` 前缀 100、`titleNorm` 前缀 80、`titleNorm` 包含 60、`artistNorm` 包含 40、`tagText` 包含 20 打分；多关键词空格分隔取 AND；同分按标题排序。标签也要建 `tagText`（含标签的拼音全拼/首字母），保证 `ysysljj` 命中《小星星》的标签。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.lyrics.LrcParserTest" --tests "com.boai.baktv.util.PinyinTest" --tests "com.boai.baktv.data.search.SongIndexTest"
```
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/lyrics app/src/main/java/com/boai/baktv/data/search app/src/main/java/com/boai/baktv/util app/src/test/java/com/boai/baktv
git commit -m "feat: 增加 LRC 解析、拼音搜索与歌曲索引"
```

---

### Task 4: 已点队列与设置持久化

**Files:**
- Create: `data/queue/QueueEntry.kt`、`data/queue/QueueOps.kt`、`data/queue/QueueStore.kt`、`data/queue/QueueRepository.kt`、`data/settings/SettingsRepository.kt`
- Test: `app/src/test/java/com/boai/baktv/data/queue/QueueOpsTest.kt`、`data/queue/QueueRepositoryTest.kt`

**Interfaces:**
- Consumes: `Song`（Task 2）。
- Produces:
```kotlin
@Serializable data class QueueEntry(val id: String, val songId: String, val addedAt: Long)
object QueueOps {
  fun add(entries: List<QueueEntry>, songId: String, now: Long, id: String = UUID.randomUUID().toString()): List<QueueEntry>
  fun remove(entries: List<QueueEntry>, entryId: String): List<QueueEntry>
  fun top(entries: List<QueueEntry>, entryId: String): List<QueueEntry>
  fun moveUp(entries: List<QueueEntry>, entryId: String): List<QueueEntry>
  fun moveDown(entries: List<QueueEntry>, entryId: String): List<QueueEntry>
  fun clear(): List<QueueEntry>
}
interface QueueStore {
  val entries: StateFlow<List<QueueEntry>>
  suspend fun load()
  suspend fun add(songId: String)
  suspend fun popNext(): QueueEntry?
  suspend fun remove(entryId: String)
  suspend fun top(entryId: String)
  suspend fun moveUp(entryId: String)
  suspend fun moveDown(entryId: String)
  suspend fun clear()
}
class QueueRepository(file: File, json: Json, io: CoroutineDispatcher = Dispatchers.IO) : QueueStore
interface CatalogSettings {
  val autoCheck: Flow<Boolean>
  val lastCatalogCheckAt: Flow<Long>
  val catalogUrlOverride: Flow<String?>
  suspend fun setLastCatalogCheckAt(v: Long)
}
interface PlayerSettings {
  val defaultMelody: Flow<Boolean>
  suspend fun setContinue(songId: String?, positionMs: Long)
}
class SettingsRepository(dataStore: DataStore<Preferences>) : CatalogSettings, PlayerSettings {
  override val autoCheck: Flow<Boolean>
  override val defaultMelody: Flow<Boolean>
  override val lastCatalogCheckAt: Flow<Long>
  override val catalogUrlOverride: Flow<String?>
  val continueSongId: Flow<String?>; val continuePositionMs: Flow<Long>
  override suspend fun setLastCatalogCheckAt(v: Long)
  override suspend fun setContinue(songId: String?, positionMs: Long)
  suspend fun setAutoCheck(v: Boolean); suspend fun setDefaultMelody(v: Boolean)
  suspend fun setCatalogUrlOverride(v: String?)
}
```

- [ ] **Step 1: 写失败测试**

```kotlin
class QueueOpsTest {
  private fun e(id: String) = QueueEntry(id = id, songId = "s-$id", addedAt = 0)
  @Test fun `置顶与上下移动`() {
    val list = listOf(e("a"), e("b"), e("c"))
    assertEquals(listOf("b", "a", "c"), QueueOps.top(list, "b").map { it.id })
    assertEquals(listOf("a", "c", "b"), QueueOps.moveDown(list, "b").map { it.id })
    assertEquals(listOf("b", "a", "c"), QueueOps.moveUp(list, "b").map { it.id })
    assertEquals(listOf("a", "c"), QueueOps.remove(list, "b").map { it.id })
  }
}

class QueueRepositoryTest {
  @Test fun `持久化后可重载且 popNext 移除队首`() = runTest {
    val file = File.createTempFile("queue", ".json"); file.delete()
    val repo = QueueRepository(file, Json { ignoreUnknownKeys = true }, Dispatchers.Unconfined)
    repo.load(); repo.add("s1"); repo.add("s2")
    assertEquals("s1", repo.popNext()?.songId)
    val reloaded = QueueRepository(file, Json { ignoreUnknownKeys = true }, Dispatchers.Unconfined)
    reloaded.load()
    assertEquals(listOf("s2"), reloaded.entries.value.map { it.songId })
  }
}
```

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.queue.QueueOpsTest" --tests "com.boai.baktv.data.queue.QueueRepositoryTest"
```
Expected: FAIL。

- [ ] **Step 3: 实现队列与设置**

`QueueRepository` 用 `Mutex` 串行化写入；`popNext` 取首项并持久化；原子写（临时文件 + rename）；加载失败用空队列。
`SettingsRepository` 用 `preferencesDataStore`，键：`auto_check`、`default_melody`、`last_catalog_check_at`、`catalog_url_override`、`continue_song_id`、`continue_position_ms`；默认值见设计文档。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.queue.QueueOpsTest" --tests "com.boai.baktv.data.queue.QueueRepositoryTest"
./gradlew assembleDebug
```
Expected: PASS + BUILD SUCCESSFUL。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/queue app/src/main/java/com/boai/baktv/data/settings app/src/test/java/com/boai/baktv/data/queue
git commit -m "feat: 增加已点队列与设置持久化"
```

---

### Task 5: 在线目录拉取、缓存与合并

**Files:**
- Create: `data/catalog/CatalogConfig.kt`、`CatalogRemote.kt`、`HttpCatalogRemote.kt`、`CatalogCache.kt`、`CatalogRepository.kt`
- Test: `app/src/test/java/com/boai/baktv/data/catalog/CatalogRepositoryTest.kt`

**Interfaces:**
- Consumes: `Catalog`/`Song`（Task 2）、`CatalogMerger`（Task 2）、`SettingsRepository`（Task 4）。
- Produces:
```kotlin
object CatalogConfig {
  val DEFAULT_URLS = listOf(
    "https://raw.githubusercontent.com/boai/BAKTV/main/catalog/catalog.json",
    "https://raw.githubusercontent.com/boai/BAKTV/develop/catalog/catalog.json"
  )
  const val CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000
}
interface CatalogRemote { suspend fun fetchBest(urls: List<String>): Catalog }
class HttpCatalogRemote(client: OkHttpClient, json: Json) : CatalogRemote
class CatalogCache(file: File, json: Json) { fun read(): Catalog?; suspend fun write(catalog: Catalog) }
data class CatalogStatus(val version: Int = 0, val updatedAt: String? = null, val count: Int = 0, val lastCheckAt: Long = 0, val isUpdating: Boolean = false, val error: String? = null)
interface SongLookup { fun findById(id: String): Song? }
class CatalogRepository(
  builtin: List<Song>,
  localSongs: StateFlow<List<Song>>,
  private val remote: CatalogRemote,
  private val cache: CatalogCache,
  private val settings: CatalogSettings,
  private val seed: Catalog?,
  private val scope: CoroutineScope,
  private val io: CoroutineDispatcher = Dispatchers.IO
) : SongLookup {
  val songs: StateFlow<List<Song>>
  val status: StateFlow<CatalogStatus>
  suspend fun load()
  suspend fun refresh(force: Boolean = false): Result<Unit>
  suspend fun refreshIfStale()
  override fun findById(id: String): Song?
}
```
`load()` 的在线部分使用 `cache.read() ?: seed`；`seed` 由 AppContainer 从 `assets/catalog.json` 解析传入（Task 10），测试可传 null。

- [ ] **Step 1: 写失败测试**

```kotlin
class CatalogRepositoryTest {
  private val online = Song(id = "o1", title = "在线歌", artist = "A", source = SongSource.ONLINE)
  private val builtin = Song(id = "b1", title = "内置", artist = "B", source = SongSource.BUILTIN)

  @Test fun `远端失败保留缓存且状态记录错误`() = runTest {
    val cache = fakeCache(Catalog(version = 2, songs = listOf(online)))
    val repo = repo(cache = cache, remote = object : CatalogRemote {
      override suspend fun fetchBest(urls: List<String>): Catalog = error("offline")
    })
    repo.load()
    val result = repo.refresh(force = true)
    assertTrue(result.isFailure)
    assertEquals(2, repo.status.value.version)
    assertTrue(repo.songs.value.any { it.id == "o1" })
    assertNotNull(repo.status.value.error)
  }

  @Test fun `高版本远端替换缓存`() = runTest {
    val cache = fakeCache(Catalog(version = 2, songs = listOf(online)))
    val repo = repo(cache = cache, remote = object : CatalogRemote {
      override suspend fun fetchBest(urls: List<String>): Catalog =
        Catalog(version = 3, songs = listOf(online.copy(id = "o2")), updatedAt = "2026-11-28T00:00:00Z")
    })
    repo.load(); repo.refresh(force = true)
    assertEquals(3, repo.status.value.version)
    assertTrue(repo.songs.value.any { it.id == "o2" })
  }
}
```

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.catalog.CatalogRepositoryTest"
```
Expected: FAIL。

- [ ] **Step 3: 实现拉取/缓存/仓库**

`HttpCatalogRemote.fetchBest` 依次请求 URL，`User-Agent: BAKTV/1.0 (Android TV)`，超时 10s；解析 `Catalog`（`ignoreUnknownKeys = true`）；选择 `version` 最大且 `songs` 非空的结果；全部失败抛最后一个异常。
`CatalogRepository.load()`：先合并 `local + builtin + cache/seed`（优先级 `local, builtin, online`），更新 `songs/status`；在 `scope` 中收集 `localSongs`，变化时重新合并；随后 `refreshIfStale()`。`refresh` 成功后写缓存；版本不高于缓存则只更新 `lastCheckAt`；失败保留缓存并写 `error`。`settings.catalogUrlOverride` 非空时优先于默认 URL；`autoCheck` 关闭时 `refreshIfStale` 直接返回。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.catalog.CatalogRepositoryTest" --tests "com.boai.baktv.data.model.CatalogMergerTest"
```
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/catalog app/src/test/java/com/boai/baktv/data/catalog
git commit -m "feat: 增加在线曲库拉取、缓存与合并"
```

---

### Task 6: 内置曲目编曲数据与 AudioTrack 合成渲染

**Files:**
- Create: `playback/synth/SynthSong.kt`、`playback/synth/SynthRenderer.kt`
- Modify: `data/builtin/BuiltinSongs.kt`（补充 `chartFor` 与 8 首编曲数据，更新 `durationSec`）
- Test: `app/src/test/java/com/boai/baktv/playback/synth/SynthRendererTest.kt`、`data/builtin/BuiltinSongsChartTest.kt`

**Interfaces:**
- Consumes: `Song`（Task 2）、`LrcParser`（Task 3）。
- Produces:
```kotlin
data class NoteEvent(val midi: Int, val startBeat: Double, val durationBeats: Double)
enum class ChordQuality { MAJOR, MINOR }
data class ChordEvent(val rootMidi: Int, val quality: ChordQuality, val startBeat: Double, val durationBeats: Double)
data class DrumPattern(val kickBeats: List<Double>, val snareBeats: List<Double>, val hatBeats: List<Double>)
data class SynthSong(
  val id: String, val bpm: Int, val beatsPerBar: Int, val totalBeats: Int,
  val melody: List<NoteEvent>, val chords: List<ChordEvent>, val drumPattern: DrumPattern
)
data class RenderedSynth(val accompanimentPcm: ShortArray, val melodyPcm: ShortArray, val sampleRate: Int, val frameCount: Int, val durationMs: Long)
class SynthRenderer(val sampleRate: Int = 44100) {
  suspend fun render(song: SynthSong, onProgress: (Float) -> Unit = {}): RenderedSynth
}
object BuiltinSongs { val songs: List<Song>; fun chartFor(synthId: String?): SynthSong? }
```
PCM 为交错立体声 `ShortArray`（`size == frameCount * 2`）。

- [ ] **Step 1: 写失败测试**

```kotlin
class SynthRendererTest {
  @Test fun `渲染长度、双轨非静音且不削波`() = runTest {
    val chart = SynthSong(
      id = "t", bpm = 120, beatsPerBar = 4, totalBeats = 4,
      melody = listOf(NoteEvent(60, 0.0, 1.0), NoteEvent(62, 1.0, 1.0)),
      chords = listOf(ChordEvent(48, ChordQuality.MAJOR, 0.0, 4.0)),
      drumPattern = DrumPattern(kickBeats = listOf(0.0, 2.0), snareBeats = listOf(1.0, 3.0), hatBeats = listOf(0.0, 0.5, 1.0, 1.5))
    )
    val out = SynthRenderer(sampleRate = 8000).render(chart)
    assertEquals(16_000, out.frameCount)
    assertEquals(32_000, out.accompanimentPcm.size)
    assertTrue(out.accompanimentPcm.any { it != 0.toShort() })
    assertTrue(out.melodyPcm.any { it != 0.toShort() })
    assertNotEquals(out.accompanimentPcm.take(256), out.melodyPcm.take(256))
    assertTrue(out.accompanimentPcm.maxOf { kotlin.math.abs(it.toInt()) } < 32767)
  }
}

class BuiltinSongsChartTest {
  @Test fun `每首内置曲目都有编曲且 LRC 可解析`() {
    BuiltinSongs.songs.forEach { song ->
      val chart = BuiltinSongs.chartFor(song.synthId)
      assertNotNull("缺少编曲: ${song.title}", chart)
      if (song.lrc != null) assertTrue(LrcParser.parse(song.lrc).isNotEmpty())
    }
  }
}
```

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.playback.synth.SynthRendererTest" --tests "com.boai.baktv.data.builtin.BuiltinSongsChartTest"
```
Expected: FAIL。

- [ ] **Step 3: 实现渲染器与 8 首编曲**

渲染器：按 `samplesPerBeat = sampleRate * 60 / bpm` 计算；对每个采样叠加：
- 伴奏：和弦垫（3 个正弦/三角波 + ADSR）、贝斯（和弦根音低八度、短包络）、鼓（kick 正弦扫频、snare/hat 噪声 + 高通近似）、轻混响延迟（可选）；立体声轻微展宽。
- 引导旋律：三角波 + 轻微颤音 + ADSR，单声道居中。
- 软限幅（`tanh` 近似或 clamp 到 32767），回调进度每 5% 一次；用 `withContext(Dispatchers.Default)`。
`BuiltinSongs` 为 8 首曲目写 `SynthSong`：旋律用公有领域主题，和弦用 I–V–vi–IV 等简单进行；《生日快乐》《送别》按 3/4 或 4/4 处理；纯音乐《欢乐颂》《绿袖子》保留引导旋律；LRC 时间按 BPM/拍数对齐（可先用近似值，Task 13 联调微调）。更新 `durationSec = round(totalBeats * 60 / bpm)`。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.playback.synth.SynthRendererTest" --tests "com.boai.baktv.data.builtin.BuiltinSongsChartTest"
```
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/playback/synth app/src/main/java/com/boai/baktv/data/builtin app/src/test/java/com/boai/baktv/playback app/src/test/java/com/boai/baktv/data/builtin
git commit -m "feat: 增加内置曲目编曲与 PCM 合成渲染"
```

---

### Task 7: 播放引擎、合成播放器与播放控制器

**Files:**
- Create: `playback/PlaybackEngine.kt`、`playback/MediaPlayerEngine.kt`、`playback/synth/SynthPlayer.kt`、`playback/PlayerController.kt`、`playback/EngineFactory.kt`、`playback/LyricsProvider.kt`
- Test: `app/src/test/java/com/boai/baktv/playback/PlayerControllerTest.kt`

**Interfaces:**
- Consumes: `Song`/`MediaKind`（Task 2）、`LrcParser`（Task 3）、`QueueStore`（Task 4）、`CatalogRepository.findById`（Task 5）、`SynthRenderer`/`BuiltinSongs.chartFor`（Task 6）、`SettingsRepository`（Task 4）。
- Produces:
```kotlin
enum class PlaybackStatus { IDLE, PREPARING, READY, PLAYING, PAUSED, ENDED, ERROR }
data class PlaybackState(val song: Song? = null, val status: PlaybackStatus = IDLE, val positionMs: Long = 0, val durationMs: Long = 0, val melodyEnabled: Boolean = true, val error: String? = null)
interface PlaybackEngine {
  val state: StateFlow<PlaybackState>
  suspend fun prepare(song: Song); fun play(); fun pause(); fun seekTo(positionMs: Long)
  fun setMelodyEnabled(enabled: Boolean); fun release()
}
fun interface EngineFactory { fun create(song: Song): PlaybackEngine }
fun interface LyricsProvider { suspend fun lyricsFor(song: Song): List<LrcLine> }
class MediaPlayerEngine(context: Context) : PlaybackEngine { val exoPlayer: ExoPlayer }
class SynthPlayer(...) : PlaybackEngine
data class PlayerUiState(
  val song: Song? = null, val status: PlaybackStatus = IDLE, val positionMs: Long = 0,
  val durationMs: Long = 0, val lyrics: List<LrcLine> = emptyList(),
  val melodyEnabled: Boolean = true, val autoNextRemainingSec: Int? = null,
  val error: String? = null, val completed: Boolean = false
)
class PlayerController(
  queue: QueueStore, catalog: SongLookup, engineFactory: EngineFactory,
  lyricsProvider: LyricsProvider, settings: PlayerSettings,
  scope: CoroutineScope, autoNextDelayMs: Long = 8_000L
) {
  val uiState: StateFlow<PlayerUiState>
  fun playSong(song: Song); fun startQueue(); fun togglePlayPause(); fun restart()
  fun next(); fun toggleMelody(); fun stop(); fun cancelAutoNext(); fun exoPlayer(): ExoPlayer?
}
```
播放时调用 `settings.setContinue(song.id, 0)`，暂停/退出时写入当前 `positionMs`，供首页「继续欢唱」使用。

- [ ] **Step 1: 写失败测试**

使用 `FakeEngine`、`FakeQueueStore`、`FakeLyricsProvider`、临时真实 `QueueRepository` 或内存实现。断言：
```kotlin
@Test fun `播放结束且有队列时倒计时后自动下一首`() = runTest {
  val engine = FakeEngine(); val queue = FakeQueueStore(mutableListOf(entry("s2")))
  val controller = controller(engine, queue, autoNextDelayMs = 1_000)
  controller.playSong(song("s1"))
  engine.finish()
  advanceTimeBy(1_100)
  assertEquals("s2", controller.uiState.value.song?.id)
  assertEquals(PlaybackStatus.PLAYING, controller.uiState.value.status)
}

@Test fun `队列为空时结束并标记 completed`() = runTest {
  val controller = controller(FakeEngine(), FakeQueueStore())
  controller.playSong(song("s1")); controller.next()
  assertTrue(controller.uiState.value.completed)
}

@Test fun `连按下一首不会重复播放`() = runTest {
  val engine = FakeEngine(); val queue = FakeQueueStore(mutableListOf(entry("s2"), entry("s3")))
  val controller = controller(engine, queue)
  controller.playSong(song("s1")); controller.next(); controller.next()
  assertEquals("s3", controller.uiState.value.song?.id)
  assertEquals(1, engine.prepareCount("s3"))
}
```

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.playback.PlayerControllerTest"
```
Expected: FAIL。

- [ ] **Step 3: 实现播放层**

`MediaPlayerEngine`：主线程创建 `ExoPlayer`，`setAudioAttributes(..., true)`；`prepare` 设 `MediaItem`（在线 URL 或 `Uri.fromFile`）并 `prepare()`；监听 `onPlaybackStateChanged`/`onPlayerError`/`onIsPlayingChanged`；播放时每 200ms 轮询位置；`setMelodyEnabled` 对媒体曲目为空操作。
`SynthPlayer`：`prepare` 查 `BuiltinSongs.chartFor(song.synthId)`（拼写按实际 `BuiltinSongs`），后台渲染，AudioTrack `MODE_STREAM` 播放；播放线程按 2048 帧混音 `accompaniment + melody * gain`；暂停/恢复/seek/结束/错误；音频焦点丢失暂停；`release` 释放 PCM/AudioTrack。
`PlayerController`：持有当前引擎（切换时释放旧引擎）；`playSong` 读歌词（`song.lrc` 或 `LyricsProvider`）、读取 `settings.defaultMelody` 并应用、准备并播放；`next()` 先取消倒计时，再 `queue.popNext()`，解析歌曲失败则继续弹；结束回调启动 8 秒倒计时（每秒更新）后 `next()`；队列空则 `completed = true`；`stop` 暂停并释放视频表面；`exoPlayer()` 返回当前 Media3 实例供演唱页视频使用。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.playback.PlayerControllerTest"
./gradlew assembleDebug
```
Expected: PASS + BUILD SUCCESSFUL。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/playback app/src/test/java/com/boai/baktv/playback
git commit -m "feat: 增加 Media3/合成播放引擎与播放控制器"
```

---

### Task 8: 本地曲库索引与文件名解析

**Files:**
- Create: `data/local/FileNameParser.kt`、`data/local/MediaMetadataReader.kt`、`data/local/LocalEntry.kt`、`data/local/LocalLibraryRepository.kt`
- Test: `app/src/test/java/com/boai/baktv/data/local/FileNameParserTest.kt`、`LocalLibraryRepositoryTest.kt`

**Interfaces:**
- Consumes: `Song`/`MediaKind`（Task 2）。
- Produces:
```kotlin
data class ParsedName(val title: String, val artist: String)
object FileNameParser { fun parse(fileName: String): ParsedName }
data class MediaInfo(val durationSec: Int?, val embeddedTitle: String?, val embeddedArtist: String?)
interface MediaMetadataReader { fun read(file: File): MediaInfo? }
@Serializable data class LocalEntry(
  val id: String, val title: String, val artist: String, val fileName: String,
  val lrc: String? = null, val kind: MediaKind, val durationSec: Int? = null,
  val addedAt: String, val originalName: String
)
class LocalLibraryRepository(
  dir: File, reader: MediaMetadataReader, json: Json, io: CoroutineDispatcher = Dispatchers.IO
) {
  val songs: StateFlow<List<Song>>
  suspend fun load()
  suspend fun addUpload(mediaTemp: File, originalName: String, title: String?, artist: String?, lrcText: String?, lrcName: String?): Song
  suspend fun delete(id: String)
  suspend fun clear()
  fun totalBytes(): Long
}
```

- [ ] **Step 1: 写失败测试**

```kotlin
class FileNameParserTest {
  @Test fun `常见命名`() {
    assertEquals(ParsedName("晴天", "周杰伦"), FileNameParser.parse("周杰伦 - 晴天.mp3"))
    assertEquals(ParsedName("晴天", "周杰伦"), FileNameParser.parse("01 - 晴天 - 周杰伦.mp3"))
    assertEquals(ParsedName("test", "未知"), FileNameParser.parse("test.mp3"))
  }
}

class LocalLibraryRepositoryTest {
  @Test fun `上传后可重载、删除清理文件`() = runTest {
    val dir = Files.createTempDirectory("baktv-local").toFile()
    val media = File.createTempFile("song", ".mp3").apply { writeBytes(byteArrayOf(1, 2, 3)) }
    val repo = LocalLibraryRepository(dir, FakeReader(durationSec = 120), Json { ignoreUnknownKeys = true }, Dispatchers.Unconfined)
    val song = repo.addUpload(media, "周杰伦 - 晴天.mp3", null, null, null, null)
    assertEquals("晴天", song.title); assertEquals("周杰伦", song.artist)
    assertTrue(File(dir, File(song.localPath!!).name).exists())
    val reloaded = LocalLibraryRepository(dir, FakeReader(120), Json { ignoreUnknownKeys = true }, Dispatchers.Unconfined)
    reloaded.load(); assertEquals(1, reloaded.songs.value.size)
    reloaded.delete(song.id)
    assertFalse(File(dir, File(song.localPath!!).name).exists())
    assertTrue(reloaded.songs.value.isEmpty())
  }
}
```

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.local.FileNameParserTest" --tests "com.boai.baktv.data.local.LocalLibraryRepositoryTest"
```
Expected: FAIL。

- [ ] **Step 3: 实现本地索引**

`FileNameParser`：去扩展名、去前导 `^\d+[\s._-]*`；按 ` - ` 分段；两段时优先 `歌手 - 歌名`，若第二段更像歌手（2–4 字且首段更长）则交换；一段时 title=文件名、artist=未知。
`LocalLibraryRepository`：目录 `filesDir/songs`、索引 `local-library.json`；`addUpload` 校验扩展名（`.mp3/.m4a/.aac/.ogg/.opus/.wav/.flac/.mp4/.mkv/.webm/.mov`），用 UUID 命名复制媒体；`lrcText` 由上传服务按 UTF-8/GBK 解码后传入并存入索引；`MediaMetadataReader` 读时长/内嵌标题/歌手；构建 `Song(source=LOCAL, kind=VIDEO/AUDIO, localPath=绝对路径, lrc=lrcText, license=LicenseInfo("用户导入"))`；`load` 清理缺失文件；原子写索引。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.local.FileNameParserTest" --tests "com.boai.baktv.data.local.LocalLibraryRepositoryTest"
```
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/local app/src/test/java/com/boai/baktv/data/local
git commit -m "feat: 增加本地曲库索引与文件名解析"
```

---

### Task 9: 局域网上传服务、二维码与 LRCLIB 歌词匹配

**Files:**
- Create: `data/local/UploadValidator.kt`、`data/local/UploadPage.kt`、`data/local/UploadServer.kt`、`data/lyrics/LrclibTrack.kt`、`data/lyrics/LyricsMatcher.kt`、`data/lyrics/LyricsRepository.kt`、`data/lyrics/DefaultLyricsProvider.kt`、`util/NetworkUtils.kt`、`util/QrCode.kt`
- Test: `app/src/test/java/com/boai/baktv/data/local/UploadValidatorTest.kt`、`data/lyrics/LyricsMatcherTest.kt`、`util/QrCodeTest.kt`

**Interfaces:**
- Consumes: `LocalLibraryRepository`（Task 8）、`Song`（Task 2）、`LrcParser`（Task 3）、`LyricsProvider`（Task 7）。
- Produces:
```kotlin
object UploadValidator {
  val ALLOWED_EXTENSIONS: Set<String>
  const val MAX_FILE_BYTES = 500L * 1024 * 1024
  const val MAX_TOTAL_BYTES = 4L * 1024 * 1024 * 1024
  fun allowed(name: String): Boolean
  fun safeStoredName(name: String): String
}
object UploadPage { fun html(token: String): String }
class UploadServer(
  library: LocalLibraryRepository, lyrics: LyricsRepository?,
  requestedPort: Int = 8686, val token: String = newToken()
) {
  fun start(): Int           // 返回实际端口，失败抛异常
  fun stop()
  fun url(ip: String): String
  companion object { fun newToken(): String }
}
@Serializable data class LrclibTrack(val trackName: String, val artistName: String, val syncedLyrics: String? = null, val plainLyrics: String? = null)
object LyricsMatcher { fun pick(tracks: List<LrclibTrack>, title: String, artist: String): String? }
class LyricsRepository(client: OkHttpClient, json: Json, cacheFile: File, io: CoroutineDispatcher = Dispatchers.IO) {
  suspend fun fetch(song: Song): String?
  suspend fun search(title: String, artist: String): String?
}
class DefaultLyricsProvider(repository: LyricsRepository) : LyricsProvider {
  override suspend fun lyricsFor(song: Song): List<LrcLine>
}
object NetworkUtils { fun lanIp(): String? }
object QrCode { fun matrix(text: String, size: Int = 512): BitMatrix }
```

- [ ] **Step 1: 写失败测试**

```kotlin
class UploadValidatorTest {
  @Test fun `扩展名与路径安全`() {
    assertTrue(UploadValidator.allowed("a.mp3")); assertFalse(UploadValidator.allowed("a.exe"))
    assertFalse(UploadValidator.allowed("../a.mp3"))
    assertEquals("a.mp3", UploadValidator.safeStoredName("../../a.mp3"))
  }
}
class LyricsMatcherTest {
  @Test fun `优先同步歌词`() {
    val tracks = listOf(
      LrclibTrack("送别", "韩红", syncedLyrics = "[00:01.00]长亭外"),
      LrclibTrack("送别", "韩红", syncedLyrics = null, plainLyrics = "纯文本"),
      LrclibTrack("别的歌", "别人", syncedLyrics = "[00:01.00]x")
    )
    assertEquals("[00:01.00]长亭外", LyricsMatcher.pick(tracks, "送别", "韩红"))
    assertNull(LyricsMatcher.pick(emptyList(), "送别", "韩红"))
  }
}
```
`QrCodeTest`：`assertTrue(QrCode.matrix("http://x", 256).width > 0)`。

- [ ] **Step 2: 运行测试确认失败**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.local.UploadValidatorTest" --tests "com.boai.baktv.data.lyrics.LyricsMatcherTest"
```
Expected: FAIL。

- [ ] **Step 3: 实现上传服务与歌词**

`UploadServer` 继承 NanoHTTPD：GET `/u/{token}` 返回上传页；POST `/u/{token}/upload` 用 `parseBody` 取 `media`（必需）与 `lrc`（可选）两个文件字段 + `title/artist` 表单；校验 token、扩展名、`MAX_FILE_BYTES`、总配额；读取 LRC（UTF-8，失败回退 GBK）；无 LRC 时用 `lyrics.search` 自动匹配；调用 `localLibrary.addUpload(..., lrcText, lrcName)`；返回 JSON。GET `/u/{token}/list` 返回本地歌曲；POST `/u/{token}/delete` 删除。端口 8686–8696 依次尝试；`stop` 关闭服务。上传页单文件/多文件选择 + 进度 + 列表 + 删除；内联 CSS/JS，移动端适配；所有文案中文。
`LyricsRepository`：`/api/search?track_name=&artist_name=`；解析 `List<LrclibTrack>`；`LyricsMatcher.pick` 按标题/歌手精确优先、同步优先；缓存 `title|artist -> lrc` 到 JSON 文件；网络失败返回 null。`DefaultLyricsProvider`：`song.lrc` 优先，否则 `repository.fetch(song)`，返回 `LrcParser.parse`。
`NetworkUtils.lanIp`：遍历 `NetworkInterface` 取非回环 IPv4（优先 wlan0）。`QrCode`：ZXing `QRCodeWriter` 生成 `BitMatrix`。

- [ ] **Step 4: 运行测试确认通过**

```bash
./gradlew testDebugUnitTest --tests "com.boai.baktv.data.local.UploadValidatorTest" --tests "com.boai.baktv.data.lyrics.LyricsMatcherTest" --tests "com.boai.baktv.util.QrCodeTest"
./gradlew assembleDebug
```
Expected: PASS + BUILD SUCCESSFUL。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/local app/src/main/java/com/boai/baktv/data/lyrics app/src/main/java/com/boai/baktv/util app/src/test/java/com/boai/baktv
git commit -m "feat: 增加局域网上传服务、二维码与歌词匹配"
```

---

### Task 10: 应用容器、TV 导航、主题组件与首页

**Files:**
- Create: `di/AppContainer.kt`、`ui/navigation/AppNav.kt`、`ui/components/SongCard.kt`、`GradientCover.kt`、`SectionRow.kt`、`NavRail.kt`、`EmptyState.kt`、`ErrorBanner.kt`、`ui/screens/home/HomeViewModel.kt`、`HomeScreen.kt`、`work/CatalogUpdateWorker.kt`、`data/local/AndroidMediaMetadataReader.kt`
- Modify: `BaktvApp.kt`、`MainActivity.kt`、`ui/theme/Theme.kt`
- Test: 设备验证 + 构建；无 JVM UI 测试。

**Interfaces:**
- Consumes: 所有数据/播放层（Task 2–9）。
- Produces: 可导航的首页/导航壳；`AppContainer` 暴露 `catalog`、`queue`、`localLibrary`、`settings`、`player`、`lyrics`、`uploadServerFactory`；`CatalogUpdateWorker` 每日刷新。

- [ ] **Step 1: 实现 AppContainer 与 Application 初始化**

`AppContainer(context: Context)`：`Json { ignoreUnknownKeys = true; prettyPrint = true }`、`OkHttpClient`（10s 超时）、DataStore、`QueueRepository(File(context.filesDir, "queue.json"), json)`、`LocalLibraryRepository(File(context.filesDir, "songs"), AndroidMediaMetadataReader(), json)`、`LyricsRepository(..., File(context.filesDir, "lyrics-cache.json"))`、`CatalogRepository(BuiltinSongs.songs, localLibrary.songs, HttpCatalogRemote, CatalogCache(File(filesDir, "catalog.json")), settings, seed = readAssetCatalog(), scope)`、`SynthRenderer/SynthPlayer/MediaPlayerEngine` + `EngineFactory`、`DefaultLyricsProvider`、`PlayerController`。`readAssetCatalog()` 从 `assets/catalog.json` 解析 `Catalog`，失败返回 null。启动时 `scope.launch { catalog.load(); queue.load(); localLibrary.load() }`，并调度 `CatalogUpdateWorker`（唯一周期 24h，联网约束；`enqueueUniquePeriodicWork("catalog-update", ExistingPeriodicWorkPolicy.KEEP, ...)`）。
- `BaktvApp` 持有容器；`MainActivity` 从 `application as BaktvApp` 取容器。debug 变体支持 `adb shell am start ... --es catalog_url <url>`：MainActivity 读取该 extra 写入 `SettingsRepository` 的目录覆盖（release 忽略），用于本地镜像与离线验收。

- [ ] **Step 2: 实现导航与可复用组件**

`AppNav`：`sealed class Screen { Home; Search; Queue; Settings; Sing }`；`current` 状态；`navigate`；`BackHandler`；演唱页隐藏 nav rail。首页布局：左侧 NavRail（首页/已点/设置）、顶部搜索按钮 + 已点数量、内容区 `LazyColumn` 的 `LazyRow`：
- 继续欢唱（`settings.continueSongId` 对应的歌，若有）
- 最新加入（online `addedAt` 倒序）
- 内置金曲（source=BUILTIN）
- 在线曲库（source=ONLINE）
- 我的上传（source=LOCAL）
每个歌卡 240×135dp 封面（`GradientCover` 由 id 哈希生成霓虹渐变 + 首字），标题/歌手/来源徽标/时长。焦点态：`Card`（TV Material）放大 1.06 + 描边 + 辉光；`LaunchedEffect` 首次请求焦点到第一个歌卡。空状态与错误横幅。

- [ ] **Step 3: 构建并安装**

```bash
./gradlew assembleDebug
DEV=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
adb -s "$DEV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n com.boai.baktv/.MainActivity
adb -s "$DEV" exec-out screencap -p > /tmp/baktv-home.png
adb -s "$DEV" logcat -d -t 300 | grep -E "FATAL|AndroidRuntime" || true
```
Expected: 首页出现 8 首内置曲目；方向键可移动焦点；无 FATAL。

- [ ] **Step 4: 验证 WorkManager 注册**

```bash
adb -s "$DEV" shell dumpsys jobscheduler | grep -i baktv | head
```
Expected: 出现 BAKTV 的周期任务（或启动后日志显示已入队）；若系统限制不显示，记录并继续，手动检查更新在 Task 14 验证。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv
git commit -m "feat: 增加应用容器、TV 导航与首页曲库"
```

---

### Task 11: 搜索页与遥控器拼音键盘

**Files:**
- Create: `ui/screens/search/SearchViewModel.kt`、`SearchScreen.kt`、`ui/components/TvKeyboard.kt`
- Modify: `ui/navigation/AppNav.kt`（搜索入口）、`HomeScreen`（搜索按钮）
- Test: 设备验证；搜索逻辑已有 Task 3 单测。

**Interfaces:**
- Consumes: `CatalogRepository.songs`、`SongIndex`、`SearchViewModel`、`AppNav`。
- Produces: 全功能搜索页：输入拼音首字母/全拼/中文/英文，结果显示并可点歌。

- [ ] **Step 1: 实现搜索页**

顶部查询框（只读展示，不触发系统 IME）、提示文案、结果 `LazyVerticalGrid`/`LazyColumn` 歌卡。底部自绘键盘：`A–Z`、`0–9`、`空格`、`⌫`、`清空`、`确定`；D-pad 在键盘内移动，确认输入。`确定` 把焦点移到结果区；`返回` 回首页。根布局 `focusable()` + `FocusRequester`，并加 `Modifier.onPreviewKeyEvent`：当搜索页激活时，收到 `KeyEvent` 的字母/数字直接追加（支持 USB 键盘与 adb `input text` 验证）。
过滤 chips：全部/内置/在线/我的上传；结果为空显示提示。查询变化用 120ms 防抖；结果使用 Task 3 的 `SongIndex.search`。

- [ ] **Step 2: 构建、安装、验证搜索**

```bash
./gradlew assembleDebug
DEV=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
adb -s "$DEV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n com.boai.baktv/.MainActivity
# 用方向键导航到搜索入口并进入；随后注入字母（依赖 Step 1 的 onPreviewKeyEvent）
adb -s "$DEV" shell input text "xxx"
adb -s "$DEV" exec-out screencap -p > /tmp/baktv-search.png
```
Expected: 结果包含《小星星》（标签「一闪一闪亮晶晶」），无崩溃；方向键可在键盘/结果间移动。

- [ ] **Step 3: 提交**

```bash
git add app/src/main/java/com/boai/baktv/ui
git commit -m "feat: 增加遥控器拼音搜索与自绘键盘"
```

---

### Task 12: 已点页、歌曲操作浮层与点歌流程

**Files:**
- Create: `ui/screens/queue/QueueViewModel.kt`、`QueueScreen.kt`、`ui/components/SongActionSheet.kt`
- Modify: `HomeScreen`/`SearchScreen`（点击歌卡打开浮层）、`AppNav`
- Test: 设备验证；队列逻辑已有 Task 4 单测。

**Interfaces:**
- Consumes: `QueueRepository`/`QueueOps`、`CatalogRepository.findById`、`PlayerController`。
- Produces: 点歌/立即演唱/置顶/上移/下移/删除/清空/开始欢唱完整闭环。

- [ ] **Step 1: 实现浮层与已点页**

`SongActionSheet`：全屏 scrim + 居中面板，显示封面/标题/歌手/来源/许可/时长；按钮 `点歌`（`queue.add`，Snackbar「已加入已点」）、`立即演唱`（`player.playSong` + 导航 Sing）、`取消`；`BackHandler` 关闭；打开时请求焦点到「点歌」。
`QueueScreen`：标题「已点 N 首 · 总时长」；列表项显示序号/标题/歌手/时长；聚焦项显示操作按钮 `置顶/上移/下移/删除`；顶部 `开始欢唱`（`player.startQueue()` + 导航 Sing）、`清空`（确认对话框）；空状态引导去曲库。删除/清空后保持焦点合理。
首页/搜索歌卡点击打开浮层，不再直接播放。

- [ ] **Step 2: 构建、安装、验证**

```bash
./gradlew assembleDebug
DEV=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
adb -s "$DEV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n com.boai.baktv/.MainActivity
# 方向键：选中歌卡 -> 确认 -> 点歌；导航到已点页；置顶/删除；开始欢唱
adb -s "$DEV" exec-out screencap -p > /tmp/baktv-queue.png
adb -s "$DEV" logcat -d -t 300 | grep -E "FATAL|AndroidRuntime" || true
```
Expected: 已点数量更新、操作生效、开始欢唱进入演唱页（Task 13 前可先显示占位）；无 FATAL。

- [ ] **Step 3: 提交**

```bash
git add app/src/main/java/com/boai/baktv/ui
git commit -m "feat: 增加已点队列、点歌浮层与演唱入口"
```

---

### Task 13: 演唱页（歌词同步、原唱/伴唱、自动切歌）

**Files:**
- Create: `ui/screens/sing/SingViewModel.kt`、`SingScreen.kt`、`ui/components/LyricsView.kt`
- Modify: `AppNav`（Sing 全屏）、`PlayerController`（如需歌词/倒计时字段）
- Test: 设备验证 + `LrcParser` 单测（Task 3）+ `PlayerController` 单测（Task 7）。

**Interfaces:**
- Consumes: `PlayerController.uiState`、`LrcParser.currentIndex`、`MediaPlayerEngine.exoPlayer`。
- Produces: 完整演唱体验。

- [ ] **Step 1: 实现演唱页**

布局：全屏深色；视频歌曲用 `AndroidView(PlayerView)` 铺底（`useController=false`、`isFocusable=false`），叠加暗色遮罩；音频/内置曲目用动态渐变 + 音波纹理。顶部标题/歌手/来源/许可、播放进度与时间；中部 `LyricsView`：当前行大号高亮（`drawWithContent` 裁剪实现扫光）、上/下一行弱化、无歌词显示「纯音乐 / 暂无歌词」；底部控制：`重唱`、`暂停/继续`、`原唱/伴唱`、`下一首`、`退出`；右侧/底部显示下一首与 8 秒自动播放倒计时 + 取消。媒体曲目没有独立伴唱轨时，原唱/伴唱按钮置灰并提示「该曲目无伴唱音轨」。`BackHandler` 退出到首页。`FLAG_KEEP_SCREEN_ON` + 隐藏系统栏；退出恢复。
错误：播放器 ERROR 显示横幅 + 自动（或按下一首）切歌。

- [ ] **Step 2: 构建、安装、验证内置曲目**

```bash
./gradlew assembleDebug
DEV=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
adb -s "$DEV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n com.boai.baktv/.MainActivity
# 方向键：点歌《小星星》-> 开始欢唱 -> 观察歌词/进度 -> 暂停/继续 -> 原唱/伴唱 -> 下一首
adb -s "$DEV" exec-out screencap -p > /tmp/baktv-sing.png
adb -s "$DEV" shell dumpsys media.audio_flinger | grep -i -A3 "baktv" | head -20 || true
adb -s "$DEV" logcat -d -t 400 | grep -E "FATAL|AndroidRuntime|PlayerController" || true
```
Expected: 演唱页显示歌词并随时间高亮；进度前进；原唱/伴唱切换可听/可见（音量变化）；播完自动下一首或显示结束；无 FATAL。若电视无声音输出，至少确认 `AudioTrack`/播放器状态在 logcat 中前进。

- [ ] **Step 3: 提交**

```bash
git add app/src/main/java/com/boai/baktv/ui
git commit -m "feat: 增加全屏演唱页与同步歌词"
```

---

### Task 14: 设置页、上传页入口与曲库更新 UI

**Files:**
- Create: `ui/screens/settings/SettingsViewModel.kt`、`SettingsScreen.kt`、`ui/components/QrPanel.kt`
- Modify: `AppNav`、`AppContainer`（上传服务生命周期）
- Test: 设备验证 + Mac 端 curl 上传联调。

**Interfaces:**
- Consumes: `CatalogRepository.status/refresh`、`SettingsRepository`、`LocalLibraryRepository`、`UploadServer`、`NetworkUtils`、`QrCode`。
- Produces: 曲库状态/手动更新、上传地址 + 二维码、本地管理/清空、关于/许可。

- [ ] **Step 1: 实现设置页**

分区：
- 曲库：版本/更新时间/数量；`检查更新` 按钮（调用 `catalog.refresh(force=true)`，显示加载/结果/错误）；自动检查开关；目录地址只读。
- 本地曲库：`开启上传服务` 开关；显示 `http://<IP>:<port>/u/<token>` + 二维码（`QrPanel`）；本地歌曲数/占用/清空（确认）；离开页面停止服务。
- 播放：默认原唱/伴唱（写入 settings，演唱页可读取；若时间紧可只存）。
- 关于：版本、开源许可、内置曲目来源（公有领域）、在线曲库许可白名单、GitHub 链接。
错误：无 Wi-Fi 显示提示；端口占用自动换端口并在 UI 反映。

- [ ] **Step 2: 构建、安装，启动上传服务**

```bash
./gradlew assembleDebug
DEV=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
adb -s "$DEV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$DEV" shell am start -n com.boai.baktv/.MainActivity
# 方向键进入设置 -> 开启上传服务；从 logcat 取得 URL（UploadServer 打 debug 日志）
adb -s "$DEV" logcat -d -t 500 | grep -E "UploadServer|FATAL" | tail -20
```
Expected: 显示可访问 URL 与二维码；无 FATAL。

- [ ] **Step 3: Mac 端上传测试**

```bash
IP=$(adb -s "$DEV" shell ip -4 addr show wlan0 | awk '/inet / {print $2}' | cut -d/ -f1 | tr -d '\r')
# TOKEN 从设置页/日志得到，替换 <TOKEN>
python3 - <<'PY'
import wave, math, struct
with wave.open('/tmp/baktv-test.wav','w') as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(22050)
    w.writeframes(b''.join(struct.pack('<h', int(8000*math.sin(2*math.pi*440*t/22050))) for t in range(22050)))
PY
printf '[00:00.00]测试歌词\n[00:01.00]第二行\n' > /tmp/baktv-test.lrc
curl -f -F "media=@/tmp/baktv-test.wav" -F "lrc=@/tmp/baktv-test.lrc" -F "title=测试曲" -F "artist=测试歌手" "http://$IP:<PORT>/u/<TOKEN>/upload"
```
Expected: 返回成功 JSON；电视「我的上传」出现《测试曲》，可播放；删除后消失。若电视与 Mac 不同网段/AP 隔离，记录并改用 `adb reverse` 本机测试。

- [ ] **Step 4: 提交**

```bash
git add app/src/main/java/com/boai/baktv/ui app/src/main/java/com/boai/baktv/di
git commit -m "feat: 增加设置页、曲库更新与局域网上传入口"
```

---

### Task 15: 曲库更新脚本、种子目录与 GitHub Workflows

**Files:**
- Create: `scripts/catalog-lib.mjs`、`scripts/catalog-lib.test.mjs`、`scripts/update-catalog.mjs`、`scripts/verify-catalog.mjs`、`catalog/sources.json`、`catalog/catalog.json`、`catalog/ATTRIBUTIONS.md`
- Create: `.github/workflows/android-build.yml`、`.github/workflows/update-catalog.yml`
- Test: `node --test scripts/catalog-lib.test.mjs`；本地跑更新脚本并校验 JSON。

**Interfaces:**
- Consumes: Internet Archive Advanced Search/Metadata API；`catalog.json` schema（Task 2 `Catalog`）。
- Produces: 可被应用拉取的静态目录；每日自动更新工作流。

- [ ] **Step 1: 写脚本单测**

```js
import test from 'node:test';
import assert from 'node:assert/strict';
import { licenseAllowed, parseArtistTitle, mergeCatalogs } from './catalog-lib.mjs';

test('许可白名单拒绝 NC/ND 与未知', () => {
  assert.equal(licenseAllowed('https://creativecommons.org/licenses/by/3.0/'), true);
  assert.equal(licenseAllowed('https://creativecommons.org/publicdomain/zero/1.0/'), true);
  assert.equal(licenseAllowed('https://creativecommons.org/licenses/by-nc-nd/3.0/'), false);
  assert.equal(licenseAllowed('https://example.com/license'), false);
});
test('文件名解析', () => {
  assert.deepEqual(parseArtistTitle('PKL001A-01 - Bill Haley - Rock Around The Clock.mp4'),
    { artist: 'Bill Haley', title: 'Rock Around The Clock' });
});
test('合并去重且保留旧条目', () => {
  const old = { schemaVersion: 1, version: 3, songs: [{ id: 'a', title: 'A' }] };
  const merged = mergeCatalogs(old, [{ id: 'a', title: 'A2' }, { id: 'b', title: 'B' }], 10);
  assert.equal(merged.version, 4);
  assert.deepEqual(merged.songs.map(s => s.id), ['a', 'b']);
  assert.equal(merged.songs[0].title, 'A');
});
```

- [ ] **Step 2: 实现脚本**

`catalog-lib.mjs`：`DEFAULT_ALLOW`、`DEFAULT_DENY`、`licenseAllowed`、`parseArtistTitle`（去序号、按 ` - ` 分段）、`mergeCatalogs`（按 id 保留旧条目，version+1，`updatedAt` ISO，cap `maxSongs`）、`toSong`。
`update-catalog.mjs`：读取 `sources.json`（`items`、`queries`、`blocked`、`maxSongs`）；对每个条目请求 `https://archive.org/metadata/<id>`，校验 `licenseurl`，枚举 `mp4/ogg/mp3` 文件，优先视频；构建 `Song`（`source: "ONLINE"`、`kind: "VIDEO"/"AUDIO"`、`license`、`sourceUrl`、`addedAt`）；对 query 结果调用 advancedsearch 后逐个 metadata；合并、写 `catalog.json` 与 `ATTRIBUTIONS.md`。默认 `sources.json` 只放人工核验的条目/查询，禁止可疑商业盗录；若没有合格内容，允许生成空 `songs`，但需在 README 说明。
`verify-catalog.mjs`：校验 schema、id 唯一、许可白名单、URL 为 http(s)、`kind` 合法。
Workflows：`android-build.yml`（push/PR + workflow_dispatch；JDK 17；缓存 Gradle；`testDebugUnitTest assembleDebug`；上传 APK artifact）；`update-catalog.yml`（每日 03:17 UTC + workflow_dispatch；Node 24；`node --test`；跑更新脚本；有变化则 `git config` bot 并 commit/push；`permissions: contents: write`、`concurrency`）。

- [ ] **Step 3: 运行测试与生成种子目录**

```bash
node --test scripts/catalog-lib.test.mjs
node scripts/update-catalog.mjs
node scripts/verify-catalog.mjs
node -e "const c=require('./catalog/catalog.json'); console.log(c.version, c.songs.length)"
```
Expected: 测试全过；目录 JSON 合法；条目许可全部在白名单；无 NC/ND。人工检查每个种子条目的标题/作者/许可/直链；不确定的删除。

- [ ] **Step 4: 校验 YAML**

```bash
ruby -e "require 'yaml'; YAML.load_file('.github/workflows/android-build.yml'); YAML.load_file('.github/workflows/update-catalog.yml'); puts 'YAML OK'"
```
Expected: `YAML OK`。

- [ ] **Step 5: 提交**

```bash
git add scripts catalog .github/workflows
git commit -m "feat: 增加曲库更新脚本、种子目录与 CI 工作流"
```

---

### Task 16: 终验、README、截图与 GitHub 推送

**Files:**
- Modify: `README.md`（中文完整说明）、`.gitignore`（补 `.omc/`、APK、截图生成物等）
- Create: `scripts/install-tv.sh`（构建 + 安装到当前 adb 设备，中文注释）、`docs/screenshots/*.png`（首页/搜索/已点/演唱/设置）
- Test: 全量单测、构建、真电视验收清单、Git 推送。

**Interfaces:**
- Consumes: 前面所有任务。
- Produces: 可交付仓库 + 已安装到电视的应用 + GitHub `develop` 分支。

- [ ] **Step 1: 全量测试与构建**

```bash
./gradlew clean testDebugUnitTest assembleDebug
node --test scripts/catalog-lib.test.mjs
node scripts/verify-catalog.mjs
```
Expected: 全部 PASS；APK 生成。

- [ ] **Step 2: 真电视验收**

按设计文档 8.3 逐项验证：
1. 首页 8 首内置、焦点/遥控器正常；
2. 点歌 → 已点 → 置顶/删除 → 开始欢唱；
3. 《小星星》出声/进度/歌词高亮/原唱伴唱/自动下一首；
4. 搜索 `xxx` 命中；
5. 设置页版本/更新时间/检查更新（失败有提示）；
6. 上传测试曲 + LRC → 出现/播放/删除；
7. 离线/失败：用 debug 的 `catalog_url` extra 指向不可用地址，确认保留缓存/内置曲库并显示提示（不关闭电视 Wi-Fi，避免断开 adb）；
8. 无 FATAL/ANR。
记录每项证据（截图/logcat）。若失败，修复并重跑，再提交修复。

- [ ] **Step 3: 截图与 README**

从电视截取 5 张应用内截图到 `docs/screenshots/`（确认不含个人信息）；写 README：功能、截图、安装/构建、遥控器操作、曲库三层与更新机制、许可策略、上传方法、已知限制（无麦克风、Archive 需代理、仓库需公开、开放曲库有限）、隐私、FAQ。README 不写内网 IP/Token。

- [ ] **Step 4: 提交并推送**

```bash
git status --short
git add README.md docs/screenshots scripts/install-tv.sh .gitignore
git commit -m "docs: 完善中文 README、安装脚本与验收截图"
git push git@github.com:boai/BAKTV.git develop
git log --oneline -5
```
Expected: 推送成功；`develop` 更新。若推送失败，报告具体错误，不反复尝试破坏性操作。

- [ ] **Step 5: 交付说明**

向用户说明：
- 如何安装/更新 APK（`scripts/install-tv.sh`）；
- 需要用户在 GitHub 把仓库设为公开，在线目录才能被电视匿名拉取；
- 需要电视开 Clash/代理才能播放 Archive 曲目；
- 每日自动更新需要把 `develop` 合并到 `main`（GitHub 只调度默认分支），否则用 `workflow_dispatch` 或本地脚本；
- 电视无麦克风，本期无评分/录音；本地导入是添加自有歌曲的主路径。

---

## Self-Review

**Spec coverage:** 电视端原生（Task 1/10）、点歌/队列（Task 4/12）、搜歌/拼音（Task 3/11）、K 歌/歌词/原唱伴唱（Task 6/7/13）、内置 PD 曲库（Task 2/6）、在线曲库自动更新（Task 5/15）、本地上传（Task 8/9/14）、无麦克风/无 SAF 约束（设计文档 + Task 13/9）、中文注释/UI（全局）、安装验收/推送（Task 16）。设计文档 8.3/8.4 验收项均已映射。

**Type consistency:** `Song`、`PlaybackState`、`PlayerUiState`、`QueueEntry`、`CatalogStatus`、`LocalEntry`、`LrclibTrack` 在任务间签名一致；`QueueStore` 由 `QueueRepository` 实现，`CatalogRepository.findById` 供控制器使用；`LyricsProvider` 由 `DefaultLyricsProvider` 实现。

**Review Focus tests:** 焦点/导航 → Task 10–14 真机逐屏；离线/网络 → Task 5/7/9/16；上传边界 → Task 8/9/14；队列竞态 → Task 4/7；媒体兼容 → Task 7/13/16。
