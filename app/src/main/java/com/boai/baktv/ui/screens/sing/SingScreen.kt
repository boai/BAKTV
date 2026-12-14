package com.boai.baktv.ui.screens.sing

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.boai.baktv.playback.PlaybackStatus
import com.boai.baktv.playback.PlayerUiState
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.KtvControlIcon
import com.boai.baktv.ui.components.KtvControlIconButton
import com.boai.baktv.ui.components.KtvProgressBar
import com.boai.baktv.ui.components.LyricsView
import com.boai.baktv.ui.components.QualityBadgeTag
import com.boai.baktv.ui.components.qualityBadge
import com.boai.baktv.ui.components.formatMediaSpec
import com.boai.baktv.ui.components.formatSongDurationMs
import com.boai.baktv.ui.components.songSourceLabel
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 全屏演唱页：视频/渐变舞台 + 同步歌词 + 播放控制 + 自动下一首。
 * 多音轨 MV 切换音轨；单音轨 MV/音频用中置人声消音切原唱/伴唱。
 */
@Composable
fun SingScreen(
    viewModel: SingViewModel,
    onExit: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nextSongTitle by viewModel.nextSongTitle.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    var showQueue by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var pendingRefocus by remember { mutableStateOf(false) }
    var revealKey by remember { mutableStateOf<Key?>(null) }
    val activity = LocalContext.current as? Activity
    val exo = viewModel.exoPlayer()
    val playFocus = remember { FocusRequester() }
    val rootFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }

    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(state.song?.id) {
        runCatching { if (controlsVisible) playFocus.requestFocus() else rootFocus.requestFocus() }
    }
    LaunchedEffect(state.completed) {
        if (state.completed) runCatching { retryFocus.requestFocus() }
    }
    LaunchedEffect(controlsVisible, interactionTick) {
        if (controlsVisible) {
            delay(5_000L)
            controlsVisible = false
        }
    }
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            if (pendingRefocus) {
                pendingRefocus = false
                runCatching { playFocus.requestFocus() }
            }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }
    LaunchedEffect(showQueue) {
        if (!showQueue && state.song != null) {
            runCatching { if (controlsVisible) playFocus.requestFocus() else rootFocus.requestFocus() }
        }
    }

    // 系统返回键统一走 OnBackPressedDispatcher：隐藏时先唤出工具栏，再按才退出演唱页。
    // 这样在预测式返回设备上返回键不经过按键分发时也能响应。
    BackHandler {
        when {
            showQueue -> showQueue = false
            !controlsVisible -> {
                controlsVisible = true
                pendingRefocus = true
            }
            else -> onExit()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    interactionTick += 1
                    if (!controlsVisible) {
                        // 返回键交给 BackHandler 处理（显示工具栏），其余按键直接唤出工具栏。
                        if (event.key == Key.Back) return@onPreviewKeyEvent false
                        controlsVisible = true
                        pendingRefocus = true
                        revealKey = event.key
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyUp) {
                    val pending = revealKey
                    if (pending != null) {
                        revealKey = null
                        if (event.key == pending) return@onPreviewKeyEvent true
                    }
                }
                false
            },
    ) {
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
                if (state.lyrics.isNotEmpty() || state.plainLyrics.isNotEmpty() || state.song?.kind != MediaKind.VIDEO) {
                    LyricsView(
                        lines = state.lyrics,
                        positionMs = state.positionMs,
                        modifier = Modifier.fillMaxWidth(),
                        plainLines = state.plainLyrics,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = formatSongDurationMs(state.positionMs),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.width(40.dp),
                    )
                    KtvProgressBar(
                        progress = if (state.durationMs > 0L) {
                            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatSongDurationMs(state.durationMs),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.width(40.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                }
                Spacer(Modifier.height(8.dp))
                state.autoNextRemainingSec?.let { seconds ->
                    AutoNextRow(seconds, nextSongTitle, onCancel = viewModel::cancelAutoNext)
                    Spacer(Modifier.height(8.dp))
                }
                if (controlsVisible) {
                    Box(Modifier.fillMaxWidth()) {
                        Controls(
                            state = state,
                            viewModel = viewModel,
                            playFocus = playFocus,
                            queueCount = queue.size,
                            onQueue = { showQueue = true },
                            onExit = onExit,
                        )
                    }
                }
            }
        }

        if (showQueue) {
            QueuePanel(
                items = queue,
                onPlay = { item ->
                    viewModel.playQueueItem(item)
                    showQueue = false
                },
                onClose = { showQueue = false },
            )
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
                    isFocusable = false
                    isFocusableInTouchMode = false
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
    val transition = rememberInfiniteTransition(label = "stage")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 14000, easing = LinearEasing)),
        label = "phase",
    )
    Canvas(Modifier.fillMaxSize()) {
        for (i in 0..2) {
            val cx = size.width * (0.3f + 0.22f * sin(phase + i * 2.1f))
            val cy = size.height * (0.35f + 0.18f * cos(phase * 0.8f + i))
            val radius = size.minDimension * (0.36f + 0.05f * i)
            val center = Offset(cx, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors[i % colors.size].copy(alpha = 0.42f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
    }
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
                    text = songSourceLabel(song.source),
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
            if (song.kind == MediaKind.SYNTH) {
                Text(
                    text = "合成伴奏 · 电子引导旋律（非真人原声）",
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvGold,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            qualityBadge(state.mediaSpec)?.let { badge ->
                QualityBadgeTag(badge)
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = modeLabel(song, state.melodyEnabled, state.audioTracks.size),
                style = MaterialTheme.typography.titleMedium,
                color = BaktvGold,
            )
            state.mediaSpec?.let { spec ->
                val specText = formatMediaSpec(spec)
                if (specText.isNotBlank()) {
                    Text(
                        text = specText,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Controls(
    state: PlayerUiState,
    viewModel: SingViewModel,
    playFocus: FocusRequester,
    queueCount: Int,
    onQueue: () -> Unit,
    onExit: () -> Unit,
) {
    val multiAudio = state.audioTracks.size > 1
    val melodyLabel = when {
        multiAudio -> "音轨 ${state.audioTrackIndex + 1}/${state.audioTracks.size}"
        state.melodyEnabled -> "原唱"
        else -> "伴唱"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                ),
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KtvControlIconButton(
            icon = KtvControlIcon.RESTART,
            label = "重唱",
            onClick = viewModel::restart,
        )
        KtvControlIconButton(
            icon = if (state.status == PlaybackStatus.PLAYING) KtvControlIcon.PAUSE else KtvControlIcon.PLAY,
            label = if (state.status == PlaybackStatus.PLAYING) "暂停" else "继续",
            onClick = viewModel::togglePlayPause,
            focusRequester = playFocus,
        )
        KtvControlIconButton(
            icon = KtvControlIcon.MIC,
            label = melodyLabel,
            onClick = viewModel::toggleMelody,
            active = !state.melodyEnabled || (multiAudio && state.audioTrackIndex != 0),
        )
        KtvControlIconButton(
            icon = KtvControlIcon.NEXT,
            label = "切歌",
            onClick = viewModel::next,
        )
        Spacer(Modifier.weight(1f))
        KtvControlIconButton(
            icon = KtvControlIcon.LIST,
            label = "已点",
            onClick = onQueue,
            badgeCount = queueCount,
        )
        KtvControlIconButton(
            icon = KtvControlIcon.BACK,
            label = "返回",
            onClick = onExit,
        )
    }
}

@Composable
private fun QueuePanel(
    items: List<SingQueueItem>,
    onPlay: (SingQueueItem) -> Unit,
    onClose: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(items.size) {
        val target = if (items.isEmpty()) closeFocus else firstFocus
        runCatching { target.requestFocus() }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            Modifier
                .width(440.dp)
                .fillMaxHeight()
                .background(BaktvSurface)
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已点 (${items.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BaktvTextPrimary,
                    modifier = Modifier.weight(1f),
                )
                FocusableButton(
                    label = "关闭",
                    onClick = onClose,
                    modifier = Modifier.focusRequester(closeFocus),
                )
            }
            Spacer(Modifier.height(12.dp))
            if (items.isEmpty()) {
                Text(
                    text = "还没有点歌",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BaktvTextSecondary,
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(items, key = { _, item -> item.entryId }) { index, item ->
                        FocusableSurface(
                            onClick = { onPlay(item) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = item.song.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BaktvTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.song.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BaktvTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "切歌",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NeonMagenta,
                                )
                            }
                        }
                    }
                }
            }
        }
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

private fun modeLabel(song: Song, melodyEnabled: Boolean, audioTrackCount: Int): String = when (song.kind) {
    MediaKind.SYNTH -> if (melodyEnabled) "原唱" else "伴唱"
    MediaKind.VIDEO -> when {
        audioTrackCount > 1 -> "MV · 原伴唱"
        melodyEnabled -> "MV · 原唱"
        else -> "MV · 伴唱（消音）"
    }
    MediaKind.AUDIO -> if (melodyEnabled) "音频 · 原唱" else "音频 · 伴唱（消音）"
}
