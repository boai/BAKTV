package com.boai.baktv.playback

import com.boai.baktv.data.catalog.SongLookup
import com.boai.baktv.data.lyrics.LrcLine
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.data.queue.QueueEntry
import com.boai.baktv.data.queue.QueueStore
import com.boai.baktv.data.settings.PlayerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerControllerTest {

    private fun song(id: String) = Song(
        id = id,
        title = "歌曲$id",
        artist = "测试",
        source = SongSource.BUILTIN,
        kind = MediaKind.SYNTH,
        synthId = "twinkle",
    )

    private fun entry(songId: String) = QueueEntry(
        id = UUID.randomUUID().toString(),
        songId = songId,
        addedAt = 0L,
    )

    private class FakeEngine(private val failSongId: String? = null) : PlaybackEngine {
        override val state = MutableStateFlow(PlaybackState())
        val prepareCounts = mutableMapOf<String, Int>()

        override suspend fun prepare(song: Song) {
            if (song.id == failSongId) error("prepare failed")
            prepareCounts[song.id] = (prepareCounts[song.id] ?: 0) + 1
            state.value = PlaybackState(
                song = song,
                status = PlaybackStatus.READY,
                durationMs = 1000L,
                melodyEnabled = state.value.melodyEnabled,
            )
        }

        override fun play() = state.update { it.copy(status = PlaybackStatus.PLAYING) }
        override fun pause() = state.update { it.copy(status = PlaybackStatus.PAUSED) }
        override fun seekTo(positionMs: Long) = state.update { it.copy(positionMs = positionMs) }
        override fun setMelodyEnabled(enabled: Boolean) = state.update { it.copy(melodyEnabled = enabled) }
        override fun release() = Unit
        fun finish() = state.update { it.copy(status = PlaybackStatus.ENDED, positionMs = it.durationMs) }
    }

    private class FakeQueue(initial: List<QueueEntry> = emptyList()) : QueueStore {
        private val _entries = MutableStateFlow(initial)
        override val entries: StateFlow<List<QueueEntry>> = _entries.asStateFlow()

        override suspend fun load() = Unit
        override suspend fun add(songId: String) {
            _entries.update { it + QueueEntry(UUID.randomUUID().toString(), songId, 0L) }
        }

        override suspend fun popNext(): QueueEntry? {
            val first = _entries.value.firstOrNull() ?: return null
            _entries.update { it.drop(1) }
            return first
        }

        override suspend fun remove(entryId: String) = _entries.update { list -> list.filterNot { it.id == entryId } }
        override suspend fun top(entryId: String) = _entries.update { list ->
            val item = list.find { it.id == entryId } ?: return@update list
            listOf(item) + list.filterNot { it.id == entryId }
        }

        override suspend fun moveUp(entryId: String) = move(entryId, -1)
        override suspend fun moveDown(entryId: String) = move(entryId, 1)
        override suspend fun clear() = _entries.update { emptyList() }

        private fun move(entryId: String, delta: Int) = _entries.update { list ->
            val index = list.indexOfFirst { it.id == entryId }
            val target = index + delta
            if (index < 0 || target !in list.indices) return@update list
            val mutable = list.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            mutable
        }
    }

    private class FakeLookup(private val songs: List<Song>) : SongLookup {
        override fun findById(id: String): Song? = songs.find { it.id == id }
    }

    private class FakeLyrics : LyricsProvider {
        override suspend fun lyricsFor(song: Song): List<LrcLine> = emptyList()
    }

    private class FakeSettings : PlayerSettings {
        override val defaultMelody = MutableStateFlow(true)
        override suspend fun setContinue(songId: String?, positionMs: Long) = Unit
    }

    private fun controller(
        engine: FakeEngine,
        queue: FakeQueue,
        scope: CoroutineScope,
        songs: List<Song> = listOf(song("s1"), song("s2"), song("s3")),
    ) = PlayerController(
        queue = queue,
        catalog = FakeLookup(songs),
        engineFactory = { engine },
        lyricsProvider = FakeLyrics(),
        settings = FakeSettings(),
        scope = scope,
        autoNextDelayMs = 1_000L,
    )

    @Test
    fun `播放结束且有队列时倒计时后自动下一首`() = runTest {
        val engine = FakeEngine()
        val queue = FakeQueue(listOf(entry("s2")))
        val controller = controller(engine, queue, backgroundScope)

        controller.playSong(song("s1"))
        runCurrent()
        assertEquals("s1", controller.uiState.value.song?.id)
        assertEquals(PlaybackStatus.PLAYING, controller.uiState.value.status)

        engine.finish()
        runCurrent()
        assertEquals(1, controller.uiState.value.autoNextRemainingSec)

        advanceTimeBy(1_100)
        runCurrent()
        assertEquals("s2", controller.uiState.value.song?.id)
        assertEquals(PlaybackStatus.PLAYING, controller.uiState.value.status)
        assertEquals(1, engine.prepareCounts["s2"])
    }

    @Test
    fun `队列为空时结束并标记 completed`() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine, FakeQueue(), backgroundScope)

        controller.playSong(song("s1"))
        runCurrent()
        engine.finish()
        runCurrent()

        assertTrue(controller.uiState.value.completed)
        assertEquals(PlaybackStatus.ENDED, controller.uiState.value.status)
    }

    @Test
    fun `连按下一首不会重复播放`() = runTest {
        val engine = FakeEngine()
        val queue = FakeQueue(listOf(entry("s2"), entry("s3")))
        val controller = controller(engine, queue, backgroundScope)

        controller.playSong(song("s1"))
        runCurrent()
        controller.next()
        runCurrent()
        assertEquals("s2", controller.uiState.value.song?.id)

        controller.next()
        runCurrent()
        assertEquals("s3", controller.uiState.value.song?.id)
        assertEquals(1, engine.prepareCounts["s3"])
    }

    @Test
    fun `开始欢唱弹出队首并从下一首继续`() = runTest {
        val engine = FakeEngine()
        val queue = FakeQueue(listOf(entry("s1"), entry("s2")))
        val controller = controller(engine, queue, backgroundScope)

        controller.startQueue()
        runCurrent()
        assertEquals("s1", controller.uiState.value.song?.id)
        assertEquals(listOf("s2"), queue.entries.value.map { it.songId })
    }

    @Test
    fun `原唱伴唱切换会传给引擎`() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine, FakeQueue(), backgroundScope)

        controller.playSong(song("s1"))
        runCurrent()
        assertTrue(controller.uiState.value.melodyEnabled)

        controller.toggleMelody()
        assertFalse(controller.uiState.value.melodyEnabled)
        assertFalse(engine.state.value.melodyEnabled)
    }

    @Test
    fun `播放失败会记录错误且可按下一首恢复`() = runTest {
        val engine = FakeEngine(failSongId = "s1")
        val queue = FakeQueue(listOf(entry("s2")))
        val controller = controller(engine, queue, backgroundScope)

        controller.playSong(song("s1"))
        runCurrent()
        assertEquals(PlaybackStatus.ERROR, controller.uiState.value.status)
        assertNotNull(controller.uiState.value.error)

        controller.next()
        runCurrent()
        assertEquals("s2", controller.uiState.value.song?.id)
        assertEquals(PlaybackStatus.PLAYING, controller.uiState.value.status)
    }

    @Test
    fun `手动下一首会取消自动倒计时`() = runTest {
        val engine = FakeEngine()
        val queue = FakeQueue(listOf(entry("s2"), entry("s3")))
        val controller = controller(engine, queue, backgroundScope)

        controller.playSong(song("s1"))
        runCurrent()
        engine.finish()
        runCurrent()
        assertNotNull(controller.uiState.value.autoNextRemainingSec)

        controller.next()
        runCurrent()
        assertEquals("s2", controller.uiState.value.song?.id)
        assertEquals(null, controller.uiState.value.autoNextRemainingSec)
    }
}
