# BAKTV KTV 大屏界面重做实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 BAKTV 改造成原创的 KTV 大屏体验：分类网格首页、歌手/语种/收藏浏览、重做的搜索点歌流程、底部常驻播放条。

**Architecture:** 保持单 Activity + `AppNav` 状态导航，改为带返回栈的壳；新增 `TopBar`、`NowPlayingBar`、`CategoryTile` 等原创组件；数据层新增收藏仓储和浏览纯函数；播放器与曲库内部不改。

**Tech Stack:** Kotlin 2.0.21、Compose for TV (`androidx.tv.material3`)、DataStore、JUnit4、Gradle 8.9。

**Spec:** `docs/superpowers/specs/2026-11-30-baktv-ktv-ui-redesign-design.md`

## Global Constraints

- **禁止复制**电视上第三方 KTV 应用的图片、图标、布局细节、`song.db` 或曲库；只做原创设计。
- 不新增图片资产；分类卡/图标用 Compose 渐变、Canvas/VectorPath、文字。
- 不新增第三方依赖；不打包音频；不改播放器/合成器内部（`PlayerController` 只加 UI 需要的观察/停止调用）。
- 遥控器可完成全部操作；每个页面有明确的初始焦点与返回行为。
- 保持离线可用：内置 18 首 + 本地 + 在线缓存；网络失败不影响 UI。
- 现有测试必须保持通过；新增纯逻辑必须有单测。
- 所有页面内容底部预留 `NowPlayingBar` 高度（约 96dp + 间距），避免遮挡。

## Review Focus

1. **返回栈/焦点丢失**：ArtistSongs → ArtistList → Home、CategorySongs → Home 等层级返回后焦点回到来源卡片，不能丢焦点。
2. **离页继续播放的边界**：离开演唱页继续播；按 Home/切到其他应用（ON_STOP）必须停止，避免后台隐形出声；停止按钮清空当前播放态但不清队列。
3. **播放条遮挡**：首页/搜索/已点/设置的最后一行不能被底部播放条挡住。
4. **收藏顺序/脏数据**：收藏按最新在前、去重；歌曲 id 不存在时忽略且不崩溃。
5. **空分类**：歌手/语种/在线/本地数量为 0 时显示空状态而不是空白页或崩溃。

---

### Task 1: 收藏仓储（有序 id 列表）

**Files:**
- Create: `app/src/main/java/com/boai/baktv/data/favorites/FavoritesRepository.kt`
- Create: `app/src/test/java/com/boai/baktv/data/favorites/FavoritesRepositoryTest.kt`
- Modify: `app/src/main/java/com/boai/baktv/di/AppContainer.kt`（新增 `val favorites = FavoritesRepository(appContext.settingsDataStore)`）

**Interfaces:**
- Produces:
  - `class FavoritesRepository(private val dataStore: DataStore<Preferences>)`
  - `val ids: Flow<List<String>>`（最新收藏在前）
  - `suspend fun toggle(songId: String)`
  - `suspend fun remove(songId: String)`
  - 纯函数 `fun toggleFavoriteIds(current: List<String>, songId: String): List<String>`（去重、最新在前）
  - 纯函数 `fun removeFavoriteId(current: List<String>, songId: String): List<String>`

- [ ] **Step 1: 写失败测试**

`FavoritesRepositoryTest.kt`：

```kotlin
class FavoritesRepositoryTest {

    @Test
    fun `toggle 把新收藏放最前并去重`() {
        assertEquals(listOf("b", "a"), toggleFavoriteIds(listOf("a"), "b"))
        assertEquals(emptyList<String>(), toggleFavoriteIds(listOf("a"), "a"))
    }

    @Test
    fun `remove 只删指定 id`() {
        assertEquals(listOf("b"), removeFavoriteId(listOf("a", "b"), "a"))
        assertEquals(listOf("a", "b"), removeFavoriteId(listOf("a", "b"), "x"))
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests FavoritesRepositoryTest`
Expected: FAIL（函数未定义）

- [ ] **Step 3: 实现**

- 纯函数 `toggleFavoriteIds` / `removeFavoriteId`。
- DataStore 用 `stringPreferencesKey("favorite_song_ids")` 存 JSON 数组（`kotlinx.serialization` 或 `Json.encodeToString(ListSerializer(String.serializer()), ids)`）。
- `ids = dataStore.data.map { decode(it[key]) }`；`toggle` 读-改-写。
- 解析失败时回退空列表，不抛异常。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests FavoritesRepositoryTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/favorites/ app/src/main/java/com/boai/baktv/di/AppContainer.kt app/src/test/java/com/boai/baktv/data/favorites/
git commit -m "feat: 增加本地收藏仓储"
```

---

### Task 2: 浏览纯逻辑（歌手/语种/分类）

**Files:**
- Create: `app/src/main/java/com/boai/baktv/data/browse/BrowseLogic.kt`
- Create: `app/src/test/java/com/boai/baktv/data/browse/BrowseLogicTest.kt`

**Interfaces:**
- `data class ArtistGroup(val artist: String, val songs: List<Song>)`
- `fun artistGroups(songs: List<Song>): List<ArtistGroup>`（按歌曲数降序、同数按名称）
- `fun songsByArtist(songs: List<Song>, artist: String): List<Song>`
- `enum class LanguageCategory(val label: String, val language: String?)`：
  `Chinese("中文","zh")`、`English("英文","en")`、`Instrumental("纯音乐","纯音乐")`、`Online("在线", null)`
- `fun songsForLanguage(songs: List<Song>, category: LanguageCategory): List<Song>`
- `enum class CategoryKey { Newest, Local, Online, Builtin }`
- `fun songsForCategory(songs: List<Song>, key: CategoryKey): List<Song>`（Newest = 在线 + 带 addedAt 的内置 + 本地，按 addedAt 倒序；其余按 source）

- [ ] **Step 1: 写失败测试**

覆盖：分组排序、按歌手过滤、四个语种过滤（在线单独）、CategoryKey 过滤与 Newest 排序、空列表。

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BrowseLogicTest`

- [ ] **Step 3: 实现**（纯函数，无 Android 依赖）

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BrowseLogicTest`

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/browse/ app/src/test/java/com/boai/baktv/data/browse/
git commit -m "feat: 增加歌手/语种/分类浏览逻辑"
```

---

### Task 3: 播放条状态映射

**Files:**
- Create: `app/src/main/java/com/boai/baktv/ui/components/NowPlayingBarState.kt`
- Create: `app/src/test/java/com/boai/baktv/ui/components/NowPlayingBarStateTest.kt`

**Interfaces:**
- `data class NowPlayingBarUi(...)` 字段：`visible`、`title`、`artist`、`statusLabel`、
  `progress`（0..1）、`isPlaying`、`canToggleMelody`、`melodyEnabled`、`queueCount`、
  `idleContinueTitle`、`idleContinuePositionMs`、`ended`
- `fun nowPlayingBarUi(player: PlayerUiState, queueCount: Int, continueSong: Song?, continuePositionMs: Long): NowPlayingBarUi`
- 规则：
  - `player.song == null` → 空闲；`visible = queueCount > 0 || continueSong != null`；
  - `status PREPARING/PLAYING/PAUSED/READY` → 显示歌名/进度/控制；`canToggleMelody = kind==SYNTH`；
  - `status ENDED` → `ended = true`，显示重唱/下一首/返回曲库；
  - `progress = position/duration`，duration 为 0 时为 0。

- [ ] **Step 1: 写失败测试**（空闲有继续/无继续、播放、结束、队列数）
- [ ] **Step 2: 运行确认失败**
- [ ] **Step 3: 实现**
- [ ] **Step 4: 运行确认通过**
- [ ] **Step 5: 提交** `feat: 增加播放条状态映射`

---

### Task 4: 应用壳（返回栈 + 顶栏 + 播放条槽位）

**Files:**
- Modify: `app/src/main/java/com/boai/baktv/ui/navigation/AppNav.kt`
- Create: `app/src/main/java/com/boai/baktv/ui/components/TopBar.kt`
- Create: `app/src/main/java/com/boai/baktv/ui/components/NowPlayingBar.kt`（Task 5 实现主体，本任务先放骨架）
- Modify: `app/src/main/java/com/boai/baktv/MainActivity.kt`（如需生命周期停止）

**Interfaces:**
- `Screen` 增加：`ArtistList`、`data class ArtistSongs(val artist: String)`、
  `LanguageList`、`data class CategorySongs(val key: CategoryKey)`、`Favorites`。
- 返回栈：`val stack = mutableListOf<Screen>(initial)`；`push(screen)`、`pop()`；
  Back：`pop()`，Home 时退出；Sing 退出 `pop()` 且**不**调用 `player.stop()`。
- 壳：`Column { TopBar(...); Box(weight=1f) { screenContent }; NowPlayingBar(...) }`；
  Sing 页不显示 TopBar/播放条。
- 生命周期：`LifecycleEventObserver` 在 `ON_STOP` 调 `player.stop()`（切走应用停止）。

- [ ] **Step 1: 改导航与壳**（编译通过）
- [ ] **Step 2: 构建**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: 真机验证返回/焦点/离页继续播**

手动：Home → 搜索 → 返回；播放中离开演唱页音乐继续；按 Home 键切走音乐停止。

- [ ] **Step 4: 提交** `feat: 改造 KTV 应用壳与导航返回栈`

---

### Task 5: 底部播放条

**Files:**
- Modify: `app/src/main/java/com/boai/baktv/ui/components/NowPlayingBar.kt`
- Modify: `app/src/main/java/com/boai/baktv/ui/navigation/AppNav.kt`

**Interfaces:**
- `NowPlayingBar(ui: NowPlayingBarUi, onTogglePlay, onToggleMelody, onNext, onStop, onQueue, onOpenSing, onResumeContinue)`。
- 从 `container.player.uiState` + `queue.entries` + catalog + settings.continue* 计算 `NowPlayingBarUi`。
- 控制：暂停/继续、原唱/伴唱（仅 SYNTH）、下一首、停止、已点、进入演唱；
  空闲：继续欢唱（如有）+ 已点 N 首。
- 高度 96dp，固定在底部；内容区预留 padding。

- [ ] **Step 1: 实现组件并接入壳**（编译）
- [ ] **Step 2: 构建** `./gradlew assembleDebug`
- [ ] **Step 3: 真机验证各状态**：空闲/播放/暂停/结束/继续欢唱/停止/下一首。
- [ ] **Step 4: 提交** `feat: 增加底部常驻播放条`

---

### Task 6: 首页分类网格 + 继续欢唱条

**Files:**
- Create: `app/src/main/java/com/boai/baktv/ui/components/CategoryTile.kt`
- Rewrite: `app/src/main/java/com/boai/baktv/ui/screens/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/boai/baktv/ui/screens/home/HomeViewModel.kt`
- Modify: `app/src/main/java/com/boai/baktv/ui/navigation/AppNav.kt`

**Interfaces:**
- `CategoryTile(title, subtitle, gradient: List<Color>, icon: CategoryIcon, onClick, modifier)`。
- `CategoryIcon` 枚举 + Canvas 绘制：Mic、Person、Search、Globe、Heart、Folder、Cloud、Disc。
- HomeUiState 增加：`artists: List<ArtistGroup>`、`favoriteIds: List<String>`、`counts: Map<CategoryKey, Int>`。
- Home 网格 2×4：热歌新歌(Newest)、歌手点歌(ArtistList)、歌名点歌(Search)、语种点歌(LanguageList)、
  我的收藏(Favorites)、本地媒体(CategorySongs(Local))、在线曲库(CategorySongs(Online))、
  内置金曲(CategorySongs(Builtin))。
- 网格上方 `ContinueStrip`（continueSong != null）：歌名 + 位置，确认恢复播放并进演唱页。
- 删除 NavRail 使用（保留文件不影响）。

- [ ] **Step 1: 实现组件与首页**（编译）
- [ ] **Step 2: 构建** `./gradlew assembleDebug`
- [ ] **Step 3: 真机验证**：2×4 焦点、每张卡进入正确页面、继续欢唱恢复。
- [ ] **Step 4: 提交** `feat: 重做 KTV 分类网格首页`

---

### Task 7: 歌手列表/歌手歌曲页

**Files:**
- Create: `app/src/main/java/com/boai/baktv/ui/screens/artist/ArtistListScreen.kt`
- Create: `app/src/main/java/com/boai/baktv/ui/screens/artist/ArtistSongsScreen.kt`
- Create: `app/src/main/java/com/boai/baktv/ui/screens/browse/BrowseViewModel.kt`
- Modify: `AppNav.kt`

**Interfaces:**
- `BrowseViewModel(container)`：`songs: StateFlow<List<Song>>`、`artists: StateFlow<List<ArtistGroup>>`、
  `favoriteIds`、`toggleFavorite(id)`。
- `ArtistListScreen(artists, onBack, onArtist)`：垂直列表行，初始焦点第一行，空状态“暂无歌手”。
- `ArtistSongsScreen(artist, songs, onBack, onPlaySong)`：复用 SongCard 网格；返回 ArtistList。

- [ ] **Step 1: 实现并接入导航**（编译）
- [ ] **Step 2: 构建**
- [ ] **Step 3: 真机验证**：歌手行焦点、进入歌手歌单、返回焦点回到该歌手。
- [ ] **Step 4: 提交** `feat: 增加歌手浏览`

---

### Task 8: 语种/分类/收藏页

**Files:**
- Create: `app/src/main/java/com/boai/baktv/ui/screens/browse/LanguageListScreen.kt`
- Create: `app/src/main/java/com/boai/baktv/ui/screens/browse/CategorySongsScreen.kt`
- Create: `app/src/main/java/com/boai/baktv/ui/screens/favorites/FavoritesScreen.kt`
- Modify: `AppNav.kt`

**Interfaces:**
- `LanguageListScreen(onBack, onLanguage)`：中文/英文/纯音乐/在线 四行，显示数量，空分类置灰。
- `CategorySongsScreen(title, songs, onBack, onPlaySong)`：SongCard 网格；空状态“该分类暂无歌曲”。
- `FavoritesScreen(favoriteIds, songs, onBack, onPlaySong)`：按收藏顺序过滤；空状态“还没有收藏…”。

- [ ] **Step 1: 实现并接入导航**（编译）
- [ ] **Step 2: 构建**
- [ ] **Step 3: 真机验证**：四个语种、分类页、收藏空态/有数据、返回焦点。
- [ ] **Step 4: 提交** `feat: 增加语种/分类/收藏页面`

---

### Task 9: 收藏入口与歌卡角标

**Files:**
- Modify: `app/src/main/java/com/boai/baktv/ui/components/SongActionSheet.kt`
- Modify: `app/src/main/java/com/boai/baktv/ui/components/SongCard.kt`
- Modify: `AppNav.kt`（浮层传入 isFavorite/onToggleFavorite）

**Interfaces:**
- `SongActionSheet(song, isFavorite, onToggleFavorite, onAddToQueue, onPlayNow, onDismiss)`；
  新增“收藏/取消收藏”按钮，焦点顺序：点歌 → 立即演唱 → 收藏 → 取消。
- `SongCard(song, onClick, modifier, focusRequester, isFavorite: Boolean = false)`；
  已收藏时右上角画小爱心。

- [ ] **Step 1: 实现**（编译）
- [ ] **Step 2: 构建**
- [ ] **Step 3: 真机验证**：收藏/取消、收藏页顺序、歌卡角标。
- [ ] **Step 4: 提交** `feat: 增加收藏入口与歌卡角标`

---

### Task 10: 搜索与已点页重做

**Files:**
- Modify: `app/src/main/java/com/boai/baktv/ui/screens/search/SearchScreen.kt`
- Modify: `app/src/main/java/com/boai/baktv/ui/screens/queue/QueueScreen.kt`
- Modify: 对应 ViewModel（如需空状态/焦点状态）

**Interfaces:**
- Search：输入框 + TvKeyboard + 筛选（全部/内置/在线/本地）；空结果文案
  “没有找到歌曲，试试更短的关键词”；“确定”把焦点移到结果；结果确认打开浮层。
- Queue：列表行 + 置顶/上移/下移/删除；开始欢唱；清空；底部播放条常驻。
- 两页内容底部预留播放条高度。

- [ ] **Step 1: 实现**（编译）
- [ ] **Step 2: 构建**
- [ ] **Step 3: 真机验证**：搜索 wxj/zzd/空结果、点歌、已点操作、开始欢唱。
- [ ] **Step 4: 提交** `feat: 重做搜索与已点页面`

---

### Task 11: 演唱页与设置页适配

**Files:**
- Modify: `app/src/main/java/com/boai/baktv/ui/screens/sing/SingScreen.kt`
- Modify: `app/src/main/java/com/boai/baktv/ui/screens/settings/SettingsScreen.kt`
- Modify: `AppNav.kt`（Sing 退出语义）

**Interfaces:**
- Sing：控制条改为重唱/暂停/原唱伴唱/下一首/**返回**；“返回”离开演唱页但播放继续；
  不再调用 `player.stop()`；全屏隐藏播放条。
- Settings：视觉与新样式一致；保留二维码/上传/检查更新；底部预留播放条。

- [ ] **Step 1: 实现**（编译）
- [ ] **Step 2: 构建**
- [ ] **Step 3: 真机验证**：演唱页返回后音乐继续、播放条控制、设置页上传/二维码。
- [ ] **Step 4: 提交** `feat: 演唱页与设置页适配 KTV 壳`

---

### Task 12: 全量测试与电视验收

**Files:** 无代码改动（记录验收）。

- [ ] **Step 1: 全量测试与构建**

```bash
./gradlew testDebugUnitTest assembleDebug
node --test scripts/catalog-lib.test.mjs
```

Expected: 全部成功。

- [ ] **Step 2: 电视逐项验收**

首页 2×4 网格（焦点/每张卡）、歌手/语种/收藏、搜索点歌、已点、播放条各状态、
离页继续播、停止、自动下一首、演唱页返回、设置上传；截图记录；无 FATAL。

- [ ] **Step 3: 记录 ledger 并提交**

```bash
git add docs/superpowers/specs/2026-11-30-baktv-ktv-ui-redesign-design.md docs/superpowers/plans/2026-11-30-baktv-ktv-ui-redesign.md
git commit -m "docs: 增加 KTV 界面重做设计与计划"
```

---

## Self-Review

- 规格覆盖：首页网格、歌手、语种、收藏、搜索/已点、播放条、视觉、离页继续播均有任务。
- 步骤扫描：纯逻辑任务有 RED→GREEN；UI 任务以构建 + 真机验收为门禁（Compose TV 无现成 UI 测试框架）。
- 类型一致：`ArtistGroup`/`LanguageCategory`/`CategoryKey`/`NowPlayingBarUi` 在 Task 2/3 定义并在后续使用。
- Review Focus：返回栈/焦点、离页播放边界、播放条遮挡、收藏脏数据、空分类均有对应任务/验收。
- 比例：计划以接口和验收为主，不预写 Compose 布局代码。
