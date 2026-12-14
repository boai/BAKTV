package com.boai.baktv.ui.components

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.playback.PlaybackStatus
import com.boai.baktv.playback.PlayerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingBarStateTest {

    private fun song(id: String = "s", kind: MediaKind = MediaKind.SYNTH) = Song(
        id = id,
        title = "歌名",
        artist = "歌手",
        kind = kind,
    )

    @Test
    fun `空闲无继续无队列时不显示`() {
        val ui = nowPlayingBarUi(PlayerUiState(), queueCount = 0, continueSong = null, continuePositionMs = 0L)
        assertFalse(ui.visible)
        assertNull(ui.title)
    }

    @Test
    fun `空闲有继续欢唱时显示继续入口`() {
        val ui = nowPlayingBarUi(
            PlayerUiState(),
            queueCount = 0,
            continueSong = song(),
            continuePositionMs = 23_000L,
        )
        assertTrue(ui.visible)
        assertEquals("歌名", ui.idleContinueTitle)
        assertEquals(23_000L, ui.idleContinuePositionMs)
    }

    @Test
    fun `播放中显示歌名进度和原唱开关`() {
        val ui = nowPlayingBarUi(
            PlayerUiState(
                song = song(),
                status = PlaybackStatus.PLAYING,
                positionMs = 30_000L,
                durationMs = 60_000L,
                melodyEnabled = true,
            ),
            queueCount = 2,
            continueSong = null,
            continuePositionMs = 0L,
        )
        assertTrue(ui.visible)
        assertEquals("歌名", ui.title)
        assertEquals("歌手", ui.artist)
        assertEquals(0.5f, ui.progress, 0.001f)
        assertTrue(ui.isPlaying)
        assertTrue(ui.canToggleMelody)
        assertTrue(ui.melodyEnabled)
        assertEquals(2, ui.queueCount)
        assertFalse(ui.ended)
    }

    @Test
    fun `单音轨视频也能切换原唱与伴唱消音且按钮文案随状态变化`() {
        val original = nowPlayingBarUi(
            PlayerUiState(song = song(kind = MediaKind.VIDEO), status = PlaybackStatus.PLAYING, melodyEnabled = true),
            queueCount = 0,
            continueSong = null,
            continuePositionMs = 0L,
        )
        assertTrue(original.canToggleMelody)
        assertTrue(original.melodyEnabled)
        assertEquals("切到伴唱", original.melodyActionLabel)

        val accompaniment = nowPlayingBarUi(
            PlayerUiState(song = song(kind = MediaKind.VIDEO), status = PlaybackStatus.PLAYING, melodyEnabled = false),
            queueCount = 0,
            continueSong = null,
            continuePositionMs = 0L,
        )
        assertTrue(accompaniment.canToggleMelody)
        assertFalse(accompaniment.melodyEnabled)
        assertEquals("切到原唱", accompaniment.melodyActionLabel)
    }

    @Test
    fun `多音轨视频按钮显示当前音轨`() {
        val ui = nowPlayingBarUi(
            PlayerUiState(
                song = song(kind = MediaKind.VIDEO),
                status = PlaybackStatus.PLAYING,
                audioTracks = listOf("原唱", "伴唱"),
                audioTrackIndex = 1,
            ),
            queueCount = 0,
            continueSong = null,
            continuePositionMs = 0L,
        )
        assertTrue(ui.canToggleMelody)
        assertEquals("音轨 2/2", ui.melodyActionLabel)
    }

    @Test
    fun `结束态标记 ended 且进度不越界`() {
        val ui = nowPlayingBarUi(
            PlayerUiState(
                song = song(),
                status = PlaybackStatus.ENDED,
                positionMs = 70_000L,
                durationMs = 60_000L,
            ),
            queueCount = 0,
            continueSong = null,
            continuePositionMs = 0L,
        )
        assertTrue(ui.ended)
        assertFalse(ui.isPlaying)
        assertEquals(1f, ui.progress, 0.001f)
    }
}
