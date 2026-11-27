package com.boai.baktv.ui.screens.sing

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.playback.PlaybackStatus
import com.boai.baktv.playback.PlayerUiState
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.LyricsView
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/**
 * 全屏演唱页：视频/渐变舞台 + 同步歌词 + 播放控制 + 自动下一首。
 * 内置曲目可切原唱/伴唱；在线/本地媒体没有独立伴唱轨。
 */
@Composable
fun SingScreen(
    viewModel: SingViewModel,
    onExit: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nextSongTitle by viewModel.nextSongTitle.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    val exo = viewModel.exoPlayer()
    val playFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }

    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(state.song?.id) {
        runCatching { playFocus.requestFocus() }
    }
    LaunchedEffect(state.completed) {
        if (state.completed) runCatching { retryFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        StageBackground(state.song, exo)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 44.dp, vertical = 26.dp),
        ) {
            if (state.song == null) {
                EmptySing(onExit)
            } else {
                TopBar(state)
                Spacer(Modifier.weight(0.45f))
                // 视频 Karaoke 通常自带画面歌词，不再叠加“暂无歌词”提示
                if (state.lyrics.isNotEmpty() || state.song?.kind != MediaKind.VIDEO) {
                    LyricsView(
                        lines = state.lyrics,
                        positionMs = state.positionMs,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.weight(0.45f))
                state.error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFFB3B3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF3A1218), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (state.status == PlaybackStatus.PREPARING) {
                    Text(
                        text = if (state.song?.kind == MediaKind.SYNTH) "正在生成伴奏…" else "缓冲中…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BaktvGold,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                ProgressBar(state.positionMs, state.durationMs)
                Spacer(Modifier.height(10.dp))
                state.autoNextRemainingSec?.let { seconds ->
                    AutoNextRow(seconds, nextSongTitle, onCancel = viewModel::cancelAutoNext)
                    Spacer(Modifier.height(8.dp))
                }
                Controls(state, viewModel, playFocus, onExit)
            }
        }

        if (state.completed && state.song != null) {
            CompletedDialog(
                state = state,
                retryFocus = retryFocus,
                onRetry = { viewModel.restart() },
                onExit = onExit,
            )
        }
    }
}

@Composable
private fun StageBackground(song: Song?, exo: ExoPlayer?) {
    if (song?.kind == MediaKind.VIDEO && exo != null) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    player = exo
                }
            },
            update = { view -> view.player = exo },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.78f)),
                    ),
                ),
        )
        return
    }

    val palettes = listOf(
        listOf(Color(0xFF7C3AED), Color(0xFFFF3D81)),
        listOf(Color(0xFF0EA5E9), Color(0xFF22D3EE)),
        listOf(Color(0xFFF59E0B), Color(0xFFFF3D81)),
        listOf(Color(0xFF10B981), Color(0xFF22D3EE)),
    )
    val colors = palettes[Math.floorMod((song?.id ?: "baktv").hashCode(), palettes.size)]
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        colors[0].copy(alpha = 0.55f),
                        Color(0xFF0B0D14),
                        colors[1].copy(alpha = 0.40f),
                    ),
                ),
            ),
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.78f)),
                ),
            ),
    )
}

@Composable
private fun TopBar(state: PlayerUiState) {
    val song = state.song ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.headlineLarge,
                color = BaktvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyLarge,
                    color = BaktvTextPrimary.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = sourceLabel(song.source),
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonCyan,
                )
            }
            song.license?.let { license ->
                Text(
                    text = buildString {
                        append(license.name)
                        license.attribution?.let { append(" · ").append(it) }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextPrimary.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = modeLabel(song, state.melodyEnabled),
                style = MaterialTheme.typography.titleMedium,
                color = BaktvGold,
            )
            Text(
                text = "${formatTime(state.positionMs)} / ${formatTime(state.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = BaktvTextPrimary.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun Controls(
    state: PlayerUiState,
    viewModel: SingViewModel,
    playFocus: FocusRequester,
    onExit: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FocusableButton("重唱", viewModel::restart)
        FocusableButton(
            label = if (state.status == PlaybackStatus.PLAYING) "暂停" else "继续",
            onClick = viewModel::togglePlayPause,
            modifier = Modifier.focusRequester(playFocus),
        )
        FocusableButton(
            label = if (state.song?.kind == MediaKind.SYNTH) {
                if (state.melodyEnabled) "切到伴唱" else "切到原唱"
            } else {
                "无伴唱轨"
            },
            onClick = viewModel::toggleMelody,
            enabled = state.song?.kind == MediaKind.SYNTH,
        )
        FocusableButton("下一首", viewModel::next)
        Spacer(Modifier.weight(1f))
        FocusableButton("退出", onExit)
    }
}

@Composable
private fun ProgressBar(positionMs: Long, durationMs: Long) {
    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(5.dp)
            .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(3.dp)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(5.dp)
                .background(
                    Brush.horizontalGradient(listOf(NeonMagenta, NeonCyan)),
                    RoundedCornerShape(3.dp),
                ),
        )
    }
}

@Composable
private fun AutoNextRow(seconds: Int, nextTitle: String?, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (nextTitle.isNullOrBlank()) {
                "下一首将在 $seconds 秒后自动播放"
            } else {
                "下一首：$nextTitle · $seconds 秒后自动播放"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = BaktvGold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(12.dp))
        FocusableButton("取消自动播放", onCancel)
    }
}

@Composable
private fun EmptySing(onExit: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "没有正在播放的歌曲",
                style = MaterialTheme.typography.headlineMedium,
                color = BaktvTextPrimary,
            )
            Spacer(Modifier.height(16.dp))
            FocusableButton(
                label = "返回曲库",
                onClick = onExit,
                modifier = Modifier.focusRequester(focus),
            )
        }
    }
}

@Composable
private fun CompletedDialog(
    state: PlayerUiState,
    retryFocus: FocusRequester,
    onRetry: () -> Unit,
    onExit: () -> Unit,
) {
    val song = state.song ?: return
    Dialog(
        onDismissRequest = onExit,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        LaunchedEffect(Unit) {
            runCatching { retryFocus.requestFocus() }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.70f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(600.dp)
                    .background(BaktvSurface, RoundedCornerShape(20.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "演唱结束",
                    style = MaterialTheme.typography.displayMedium,
                    color = BaktvTextPrimary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${song.title} · ${song.artist}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BaktvTextSecondary,
                )
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FocusableButton(
                        label = "再唱一次",
                        onClick = onRetry,
                        modifier = Modifier.focusRequester(retryFocus),
                    )
                    FocusableButton("返回曲库", onExit)
                }
            }
        }
    }
}

private fun modeLabel(song: Song, melodyEnabled: Boolean): String = when (song.kind) {
    MediaKind.SYNTH -> if (melodyEnabled) "原唱" else "伴唱"
    MediaKind.VIDEO -> "MV"
    MediaKind.AUDIO -> "音频"
}

private fun sourceLabel(source: SongSource): String = when (source) {
    SongSource.BUILTIN -> "内置"
    SongSource.ONLINE -> "在线"
    SongSource.LOCAL -> "本地"
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
