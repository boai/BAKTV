# BAKTV 内置中文公版民歌实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在内置曲库新增 10 首公版中文民歌，并让它们出现在首页「最新加入」。

**Architecture:** 沿用现有数据驱动结构：`BuiltinSongs.songs` 增加 `Song` 元数据与 LRC，
`BuiltinCharts.charts` 增加对应的 `SynthSong`（旋律/和弦/鼓点/BPM）。
首页 `HomeViewModel` 把带 `addedAt` 的内置歌并入 `newest`。

**Tech Stack:** Kotlin 2.0.21、Gradle 8.9、JUnit4、Compose for TV、Media3（不改动）。

**Spec:** `docs/superpowers/specs/2026-11-30-baktv-chinese-builtin-songs-design.md`

## Global Constraints

- 只收公有领域/传统佚名作品；发现现代作者或改编者（如《太湖船》慎芝词、《采茶扑蝶》1950 年代改编版）一律替换。
- 10 首歌固定为：无锡景、紫竹调、凤阳花鼓、放马山歌、孟姜女、小白菜、兰花花、杨柳青、绣荷包、小放牛。
- 每首 `id = "builtin:<slug>"`、`source = SongSource.BUILTIN`、`kind = MediaKind.SYNTH`、`language = "zh"`、`addedAt = "2026-11-30"`。
- 许可统一为 `LicenseInfo("公有领域", attribution = "<地区>民歌，传统（佚名）")`。
- 旋律用 C 大调/五声，一个歌词音节对应一个 `NoteEvent`，句尾用长音；不得使用现代改编版旋律。
- LRC 首行必须是 `[00:00.00]`；每行时间 = 乐句起始拍 × 60 / BPM（保留两位小数）；末行时间必须小于曲长。
- `song.durationSec` 与 `chart.totalBeats * 60.0 / chart.bpm` 误差 ≤ 1.5 秒。
- 不新增依赖、不改播放器/合成器、不打包音频；原有 8 首曲目数据不动。
- README 的内置曲库表必须列出新增 10 首。

## Review Focus

1. **歌词首行晚于 00:00** → 开唱时歌词迟到；测试断言首行 `startMs == 0`。
2. **末行歌词晚于曲终** → 最后一句被截断；测试断言末行 `startMs < durationSec*1000`。
3. **新歌缺 `addedAt`** → 首页「最新加入」看不到；测试断言 10 首都有日期并出现在 `newestSongs`。
4. **标题/id 重复** → 搜索、点歌、队列混淆；`BuiltinSongsTest` 断言 18 首 id/标题唯一。
5. **缺「民歌」标签或地区** → 搜「民歌」找不到；每首测试断言 `tags.contains("民歌")`，README 列出地区。

---

### Task 1: 放宽内置曲目数量断言，为增量加歌做准备

**Files:**
- Modify: `app/src/test/java/com/boai/baktv/data/builtin/BuiltinSongsTest.kt:15-33`

**Interfaces:**
- Consumes: `BuiltinSongs.songs`
- Produces: 数量断言从精确 8 改为 `>= 8`，其余唯一性/许可断言保留。

- [ ] **Step 1: 修改测试**

把 `八首内置曲目 id 唯一且有许可信息` 改为 `内置曲目 id 唯一且有许可信息`，并把：

```kotlin
assertEquals(8, BuiltinSongs.songs.size)
```

改为：

```kotlin
assertTrue(BuiltinSongs.songs.size >= 8)
```

第二个测试的 `assertEquals(8, BuiltinSongs.songs.map { it.title }.toSet().size)` 改为
`assertEquals(BuiltinSongs.songs.size, BuiltinSongs.songs.map { it.title }.toSet().size)`。

- [ ] **Step 2: 运行测试确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinSongsTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: 提交**

```bash
git add app/src/test/java/com/boai/baktv/data/builtin/BuiltinSongsTest.kt
git commit -m "test: 放宽内置曲库数量断言以支持增量加歌"
```

---

### Task 2: 新增《无锡景》（试点，建立编曲与测试模式）

**Files:**
- Modify: `app/src/main/java/com/boai/baktv/data/builtin/BuiltinSongs.kt`（在 `jasmine` 之后插入）
- Modify: `app/src/main/java/com/boai/baktv/data/builtin/BuiltinCharts.kt`（新增旋律/进行/chart）
- Create: `app/src/test/java/com/boai/baktv/data/builtin/BuiltinChineseSongsTest.kt`

**Interfaces:**
- Produces：`Song(id = "builtin:wuxijing", synthId = "wuxijing")`；
  测试辅助方法 `assertPlayable(id, title, artist)`，后续 9 首复用。
- 参数：BPM 84、4/4、`totalBeats = 64`、`durationSec = 46`；和弦进行 C–Am–F–G（循环）；
  鼓点 kick 0/2、snare 1/3、hat 0.5。

**传统歌词（LRC）：**

```text
[00:00.00]我有一段情呀 唱拨拉诸公听
[00:11.43]诸公各位 静呀静静心呀
[00:22.86]让我来唱一段 无锡景呀
[00:34.29]细细呀到到呀 唱拨拉诸公听
```

- [ ] **Step 1: 写失败测试**

创建 `BuiltinChineseSongsTest.kt`：

```kotlin
package com.boai.baktv.data.builtin

import com.boai.baktv.data.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-11-30 新增的 10 首中文公版歌：元数据、歌词与编曲完整性。 */
class BuiltinChineseSongsTest {

    private fun song(id: String) = BuiltinSongs.songs.firstOrNull { it.id == id }

    private fun assertPlayable(id: String, title: String, artist: String) {
        val song = song(id)
        assertNotNull("缺少曲目：$title", song)
        song!!
        assertEquals(title, song.title)
        assertEquals(artist, song.artist)
        assertEquals("2026-11-30", song.addedAt)
        assertEquals("zh", song.language)
        assertTrue("缺少民歌标签：$title", song.tags.contains("民歌"))
        assertNotNull("缺少歌词：$title", song.lrc)
        val chart = BuiltinSongs.chartFor(song.synthId)
        assertNotNull("缺少编曲：$title", chart)
        chart!!
        assertTrue("旋律为空：$title", chart.melody.isNotEmpty())
        assertTrue("和弦为空：$title", chart.chords.isNotEmpty())
        assertEquals(
            "时长不一致：$title",
            song.durationSec!!.toDouble(),
            chart.totalBeats * 60.0 / chart.bpm,
            1.5,
        )
        val lines = LrcParser.parse(song.lrc!!)
        assertTrue("歌词为空：$title", lines.isNotEmpty())
        assertEquals("首行歌词不在 00:00：$title", 0L, lines.first().startMs)
        assertTrue(
            "末行歌词超出曲长：$title",
            lines.last().startMs < song.durationSec!! * 1000L,
        )
    }

    @Test
    fun `无锡景已内置且歌词与编曲有效`() {
        assertPlayable("builtin:wuxijing", "无锡景", "江苏民歌")
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：无锡景`

- [ ] **Step 3: 实现数据**

在 `BuiltinSongs.kt` 的 `jasmine` 条目后插入（歌词用上面 4 行）：

```kotlin
Song(
    id = "builtin:wuxijing",
    title = "无锡景",
    artist = "江苏民歌",
    language = "zh",
    tags = listOf("民歌", "江苏", "江南"),
    durationSec = 46,
    kind = MediaKind.SYNTH,
    synthId = "wuxijing",
    license = LicenseInfo(PD, attribution = "江苏民歌，传统（佚名）"),
    source = SongSource.BUILTIN,
    addedAt = "2026-11-30",
    lrc = """
        [00:00.00]我有一段情呀 唱拨拉诸公听
        [00:11.43]诸公各位 静呀静静心呀
        [00:22.86]让我来唱一段 无锡景呀
        [00:34.29]细细呀到到呀 唱拨拉诸公听
    """.trimIndent(),
),
```

在 `BuiltinCharts.kt` 新增：

```kotlin
// 无锡景：C 大调五声，传统江南小调；每句 8 拍，4 句共 32 拍，唱两遍
private val wuxijingA = listOf(
    // 前两句，共 16 拍
)
private val wuxijingB = listOf(
    // 后两句，共 16 拍（若旋律与前两句相同，可省略，改用 repeatAt(wuxijingA, 16.0)）
)

private val wuxijingProgression = listOf(
    major(60), minor(57), major(65), major(67),
    major(60), minor(57), major(67), major(60),
)
```

并在 `charts` map 中加：

```kotlin
"wuxijing" to SynthSong(
    id = "wuxijing",
    bpm = 84,
    beatsPerBar = 4,
    totalBeats = 64,
    melody = wuxijingA + wuxijingB +
        repeatAt(wuxijingA + wuxijingB, 32.0),
    chords = chordBars(wuxijingProgression, 4, 64),
    drumPattern = drumPattern(64, 4, listOf(0, 2), listOf(1, 3)),
),
```

旋律按传统《无锡景》简谱转写（可查 jianpu.info / 简谱之家），4 句各 8 拍、整段 32 拍唱两遍；
一个音节一个音符，句尾长音；不得使用现代改编版。

- [ ] **Step 4: 运行测试确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《无锡景》"
```

---

### Task 3: 新增《紫竹调》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`
- Modify: `BuiltinChineseSongsTest.kt`（加一个测试）

**Interfaces:**
- `Song(id = "builtin:zizhudiao", synthId = "zizhudiao")`
- BPM 92、4/4、`totalBeats = 64`、`durationSec = 42`；C 大调五声。

**传统歌词（LRC）：**

```text
[00:00.00]一根紫竹直苗苗
[00:05.22]送与哥哥做管箫
[00:10.43]箫儿对着口 口儿对着箫
[00:15.65]箫中吹出鲜花调
[00:20.87]问哥哥呀
[00:26.09]这管箫儿好不好
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `紫竹调已内置且歌词与编曲有效`() {
    assertPlayable("builtin:zizhudiao", "紫竹调", "江南民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：紫竹调`

- [ ] **Step 3: 实现**

在 `BuiltinSongs.kt` 加条目（`tags = listOf("民歌", "江南", "沪剧")`，许可
`"江南民歌（沪剧曲牌），传统（佚名）"`），在 `BuiltinCharts.kt` 加 `zizhudiao` 旋律与
chart（旋律按传统《紫竹调》简谱；和弦用 `major(60), minor(57), major(65), major(67)` 循环）。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《紫竹调》"
```

---

### Task 4: 新增《凤阳花鼓》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:fengyang", synthId = "fengyang")`
- BPM 96、4/4、`totalBeats = 64`、`durationSec = 40`；C 大调五声。

**传统歌词（LRC，8 行，每行 8 拍 = 5 秒）：**

```text
[00:00.00]说凤阳 道凤阳
[00:05.00]凤阳本是好地方
[00:10.00]自从出了朱皇帝
[00:15.00]十年倒有九年荒
[00:20.00]大户人家卖骡马
[00:25.00]小户人家卖儿郎
[00:30.00]奴家没有儿郎卖
[00:35.00]身背花鼓走四方
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `凤阳花鼓已内置且歌词与编曲有效`() {
    assertPlayable("builtin:fengyang", "凤阳花鼓", "安徽民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：凤阳花鼓`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "安徽", "花鼓")`，许可 `"安徽民歌，传统（佚名）"`；
旋律按传统《凤阳花鼓》简谱；和弦 `major(60), major(67), major(60), major(67)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《凤阳花鼓》"
```

---

### Task 5: 新增《放马山歌》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:fangma", synthId = "fangma")`
- BPM 88、4/4、`totalBeats = 64`、`durationSec = 44`；C 大调五声。

**传统歌词（LRC）：**

```text
[00:00.00]正月放马喔噜噜的正月正哟
[00:08.18]赶起马来登路程
[00:13.64]哟哦 登路程
[00:19.09]二月放马喔噜噜的百草发哟
[00:27.27]小马吃草顺山爬
[00:32.73]哟哦 顺山爬
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `放马山歌已内置且歌词与编曲有效`() {
    assertPlayable("builtin:fangma", "放马山歌", "云南民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：放马山歌`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "云南", "山歌")`，许可 `"云南民歌，传统（佚名）"`；
旋律按传统《放马山歌》简谱；和弦 `major(60), major(65), major(67), major(60)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《放马山歌》"
```

---

### Task 6: 新增《孟姜女》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:mengjiangnv", synthId = "mengjiangnv")`
- BPM 72、4/4、`totalBeats = 64`、`durationSec = 53`；C 大调五声。

**传统歌词（LRC，8 行，每行 8 拍 = 6.67 秒）：**

```text
[00:00.00]正月里来是新春
[00:06.67]家家户户点红灯
[00:13.33]别人家家团圆聚
[00:20.00]孟姜女丈夫造长城
[00:26.67]二月里来暖洋洋
[00:33.33]燕子双双到南方
[00:40.00]燕窝造在画梁上
[00:46.67]孟姜女丈夫在何方
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `孟姜女已内置且歌词与编曲有效`() {
    assertPlayable("builtin:mengjiangnv", "孟姜女", "江苏民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：孟姜女`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "江苏", "春调")`，许可 `"江苏民歌（春调），传统（佚名）"`；
旋律按传统《孟姜女》春调简谱；和弦 `major(60), minor(57), major(65), major(67)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《孟姜女》"
```

---

### Task 7: 新增《小白菜》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:xiaobaicai", synthId = "xiaobaicai")`
- BPM 66、4/4、`totalBeats = 48`、`durationSec = 44`；C 大调五声。

**传统歌词（LRC，4 行）：**

```text
[00:00.00]小白菜呀 地里黄呀
[00:10.91]三两岁呀 没了娘呀
[00:21.82]跟着爹爹 还好过呀
[00:32.73]就怕爹爹 娶后娘呀
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `小白菜已内置且歌词与编曲有效`() {
    assertPlayable("builtin:xiaobaicai", "小白菜", "河北民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：小白菜`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "河北", "儿歌")`，许可 `"河北民歌，传统（佚名）"`；
旋律按传统《小白菜》简谱；和弦 `minor(57), major(60), minor(57), major(60)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《小白菜》"
```

---

### Task 8: 新增《兰花花》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:lanhuahua", synthId = "lanhuahua")`
- BPM 76、4/4、`totalBeats = 64`、`durationSec = 51`；C 大调五声。

**传统歌词（LRC，4 行，每行 16 拍 = 12.63 秒）：**

```text
[00:00.00]青线线那个蓝线线 蓝格英英的彩
[00:12.63]生下一个兰花花 实实的爱死人
[00:25.26]五谷里那个田苗子 数上高粱高
[00:37.89]一十三省的女儿哟 数上兰花花好
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `兰花花已内置且歌词与编曲有效`() {
    assertPlayable("builtin:lanhuahua", "兰花花", "陕北民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：兰花花`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "陕北")`，许可 `"陕北民歌，传统（佚名）"`；
旋律按传统《兰花花》简谱；和弦 `major(60), major(65), major(67), minor(57)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《兰花花》"
```

---

### Task 9: 新增《杨柳青》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:yangliuqing", synthId = "yangliuqing")`
- BPM 100、4/4、`totalBeats = 64`、`durationSec = 38`；C 大调五声。

**传统歌词（LRC，取传统第一段，忽略现代填词段落）：**

```text
[00:00.00]早啊晨 下啊田 露啊水多㖸 嗬嗬依嗬嗬
[00:07.20]点点露水润麦苗啊
[00:14.40]杨柳叶子青啊㖸 七搭七呢嘣啊㖸
[00:21.60]杨柳石子松啊㖸
[00:26.40]松又松㖸 嘣又嘣㖸
[00:31.20]松松么青又青㖸 哥哥杨柳叶子青啊㖸
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `杨柳青已内置且歌词与编曲有效`() {
    assertPlayable("builtin:yangliuqing", "杨柳青", "扬州民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：杨柳青`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "江苏", "扬州")`，许可 `"扬州民歌，传统（佚名）"`；
旋律按传统《杨柳青》简谱（衬词可简化）；和弦 `major(60), major(65), major(67), major(60)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《杨柳青》"
```

---

### Task 10: 新增《绣荷包》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:xiuhebao", synthId = "xiuhebao")`
- BPM 80、4/4、`totalBeats = 64`、`durationSec = 48`；C 大调五声。

**传统歌词（LRC，取前两段 4 行）：**

```text
[00:00.00]初一到十五 十五的月儿高
[00:12.00]那春风摆动 杨呀杨柳梢
[00:24.00]三月桃花开 情人捎书来
[00:36.00]捎书书带信信 要一个荷包袋
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `绣荷包已内置且歌词与编曲有效`() {
    assertPlayable("builtin:xiuhebao", "绣荷包", "山西民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：绣荷包`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "山西")`，许可 `"山西民歌，传统（佚名）"`；
旋律按传统《绣荷包》简谱；和弦 `major(60), minor(57), major(65), major(67)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《绣荷包》"
```

---

### Task 11: 新增《小放牛》

**Files:**
- Modify: `BuiltinSongs.kt`、`BuiltinCharts.kt`、`BuiltinChineseSongsTest.kt`

**Interfaces:**
- `Song(id = "builtin:xiaofangniu", synthId = "xiaofangniu")`
- BPM 100、4/4、`totalBeats = 64`、`durationSec = 38`；C 大调五声。

**传统歌词（LRC，8 行，每行 8 拍 = 4.8 秒）：**

```text
[00:00.00]天上的桫椤什么人来栽
[00:04.80]地上的黄河什么人来开
[00:09.60]什么人把守三关口
[00:14.40]什么人出家一去没回来
[00:19.20]天上的桫椤王母娘娘栽
[00:24.00]地上的黄河老龙王来开
[00:28.80]杨六郎把守三关口
[00:33.60]韩湘子出家一去没回来
```

- [ ] **Step 1: 加失败测试**

```kotlin
@Test
fun `小放牛已内置且歌词与编曲有效`() {
    assertPlayable("builtin:xiaofangniu", "小放牛", "河北民歌")
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest`
Expected: FAIL，`缺少曲目：小放牛`

- [ ] **Step 3: 实现**

`tags = listOf("民歌", "河北", "对唱")`，许可 `"河北民歌，传统（佚名）"`；
旋律按传统《小放牛》简谱（取适合独唱的问句/答句段）；和弦
`major(60), major(67), major(65), major(60)` 循环。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew testDebugUnitTest --tests BuiltinChineseSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/data/builtin/ app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 增加内置中文民歌《小放牛》"
```

---

### Task 12: 首页「最新加入」并入带日期的内置歌

**Files:**
- Modify: `app/src/main/java/com/boai/baktv/ui/screens/home/HomeViewModel.kt`
- Create: `app/src/test/java/com/boai/baktv/ui/screens/home/NewestSongsTest.kt`
- Modify: `app/src/test/java/com/boai/baktv/data/builtin/BuiltinSongsTest.kt`（恢复精确数量 18）
- Modify: `app/src/test/java/com/boai/baktv/data/builtin/BuiltinChineseSongsTest.kt`（加聚合测试）

**Interfaces:**
- Produces: `internal fun newestSongs(builtin: List<Song>, online: List<Song>, limit: Int = 20): List<Song>`
- `HomeUiState.newest` 使用该函数；只纳入 `addedAt` 非空的内置歌。

- [ ] **Step 1: 写失败测试**

创建 `NewestSongsTest.kt`：

```kotlin
package com.boai.baktv.ui.screens.home

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Test

class NewestSongsTest {

    private fun song(id: String, source: SongSource, addedAt: String?) =
        Song(id = id, title = id, artist = "t", source = source, addedAt = addedAt)

    @Test
    fun `最新加入只含有日期的内置歌并按日期倒序`() {
        val oldBuiltin = song("builtin:old", SongSource.BUILTIN, null)
        val newBuiltin = song("builtin:new", SongSource.BUILTIN, "2026-11-30")
        val online = song("ia:one", SongSource.ONLINE, "2026-11-27")

        val newest = newestSongs(listOf(oldBuiltin, newBuiltin), listOf(online))

        assertEquals(listOf("builtin:new", "ia:one"), newest.map { it.id })
    }

    @Test
    fun `最新加入最多取 20 首`() {
        val online = (1..30).map { song("ia:$it", SongSource.ONLINE, "2026-11-27") }
        assertEquals(20, newestSongs(emptyList(), online).size)
    }
}
```

在 `BuiltinChineseSongsTest.kt` 加：

```kotlin
@Test
fun `本批共 10 首且全部有日期与歌词`() {
    val ids = listOf(
        "builtin:wuxijing", "builtin:zizhudiao", "builtin:fengyang",
        "builtin:fangma", "builtin:mengjiangnv", "builtin:xiaobaicai",
        "builtin:lanhuahua", "builtin:yangliuqing", "builtin:xiuhebao",
        "builtin:xiaofangniu",
    )
    ids.forEach { id ->
        val song = song(id)
        assertNotNull("缺少曲目：$id", song)
        assertEquals("缺少日期：$id", "2026-11-30", song!!.addedAt)
        assertNotNull("缺少歌词：$id", song.lrc)
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew testDebugUnitTest --tests NewestSongsTest`
Expected: FAIL，`unresolved reference: newestSongs`

- [ ] **Step 3: 实现**

在 `HomeViewModel.kt` 加顶层函数：

```kotlin
internal fun newestSongs(
    builtin: List<Song>,
    online: List<Song>,
    limit: Int = 20,
): List<Song> = (online + builtin.filter { !it.addedAt.isNullOrBlank() })
    .sortedByDescending { it.addedAt ?: "" }
    .take(limit)
```

并把 combine 块改为：

```kotlin
val builtin = songs.filter { it.source == SongSource.BUILTIN }
val online = songs
    .filter { it.source == SongSource.ONLINE }
    .sortedByDescending { it.addedAt ?: "" }
HomeUiState(
    builtin = builtin,
    online = online,
    local = songs.filter { it.source == SongSource.LOCAL },
    newest = newestSongs(builtin, online),
    continueSong = songs.firstOrNull { it.id == continueId },
    continuePositionMs = continuePosition,
    queueCount = queue.size,
    catalogStatus = status,
)
```

- [ ] **Step 4: 恢复精确数量断言并运行**

`BuiltinSongsTest.kt` 中把 `assertTrue(BuiltinSongs.songs.size >= 8)` 改为
`assertEquals(18, BuiltinSongs.songs.size)`，标题同步为 `18 首内置曲目...`。

Run: `./gradlew testDebugUnitTest --tests NewestSongsTest --tests BuiltinChineseSongsTest --tests BuiltinSongsTest --tests BuiltinSongsChartTest`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/boai/baktv/ui/screens/home/HomeViewModel.kt app/src/test/java/com/boai/baktv/ui/screens/home/NewestSongsTest.kt app/src/test/java/com/boai/baktv/data/builtin/
git commit -m "feat: 首页最新加入并入带日期的内置曲目"
```

---

### Task 13: README 与全量验证

**Files:**
- Modify: `README.md`（内置曲库表、说明段落）

**Interfaces:**
- Consumes: 前 12 个任务完成后的 18 首内置曲目。
- Produces: 文档与全量构建证据。

- [ ] **Step 1: 更新 README**

在内置曲库表增加 10 行（曲目 | 说明）：

```markdown
| 无锡景、紫竹调 | 江南传统小调，旋律/歌词佚名 |
| 凤阳花鼓 | 安徽民歌，传统 |
| 放马山歌 | 云南民歌，传统 |
| 孟姜女 | 江苏民歌（春调），传统 |
| 小白菜 | 河北民歌，传统 |
| 兰花花 | 陕北民歌，传统 |
| 杨柳青 | 扬州民歌，传统 |
| 绣荷包 | 山西民歌，传统 |
| 小放牛 | 河北民歌，传统 |
```

并在表下加一句：现代流行歌有版权，内置不收；请用设置页的本地上传添加自己的歌曲。

- [ ] **Step 2: 全量测试与构建**

Run:

```bash
./gradlew testDebugUnitTest assembleDebug
node --test scripts/catalog-lib.test.mjs
```

Expected: 两项均成功（BUILD SUCCESSFUL / # pass）。

- [ ] **Step 3: 提交**

```bash
git add README.md
git commit -m "docs: 补充内置中文民歌说明"
```

---

### Task 14: 电视验收

**Files:** 无代码改动；记录验收结果。

**Interfaces:**
- Consumes: APK 与 18 首内置曲目。
- Produces: 真机证据（截图/日志）。

- [ ] **Step 1: 安装并启动**

Run:

```bash
./scripts/install-tv.sh
```

启动 BAKTV，首页截图应看到「最新加入」里出现中文歌。

- [ ] **Step 2: 逐项验收**

至少验证：

1. 首页「最新加入」出现《无锡景》等新歌；
2. 进入《孟姜女》演唱页，歌词从 00:00 开始滚动，旋律能跟唱；
3. 搜索拼音 `wxj` / `zjd` 能找到对应新歌；
4. 队列中可以点播新歌，播放/暂停/退出正常；
5. logcat 无 FATAL。

- [ ] **Step 3: 记录**

把验收结果写入 `.superpowers/sdd/2026-11-30-baktv-chinese-builtin-songs/progress.md`（新建 ledger）。

---

## Self-Review

- 规格覆盖：10 首新增、首页最新加入、测试、README、TV 验收均有对应任务。
- 步骤扫描：每首单曲任务都有“失败测试 → 实现 → 通过”的独立闭环。
- 类型一致：`newestSongs` 签名在 Task 12 定义并被测试使用；`assertPlayable` 在 Task 2 定义，Task 3–11 复用。
- Review Focus：首行/末行歌词、addedAt、唯一性、标签均有测试覆盖；标题过长交给现有 UI 省略号与真机验收。
- 比例：计划以数据与测试为主，旋律转写留给实现者按传统简谱完成，不复述代码。
