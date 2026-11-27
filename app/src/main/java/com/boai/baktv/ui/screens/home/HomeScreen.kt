package com.boai.baktv.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.NavRail
import com.boai.baktv.ui.components.SectionRow
import com.boai.baktv.ui.navigation.Screen
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** 首页/曲库：继续欢唱、最新加入、内置、在线、我的上传。 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSearch: () -> Unit,
    onQueue: () -> Unit,
    onSettings: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onContinue: (Song, Long) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val initialFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var revealedTop by remember { mutableStateOf(false) }
    var initialFocusApplied by remember { mutableStateOf(false) }
    val focusKey = state.continueSong?.id
        ?: state.newest.firstOrNull()?.id
        ?: state.builtin.firstOrNull()?.id

    LaunchedEffect(focusKey) {
        if (!initialFocusApplied && focusKey != null) {
            initialFocusApplied = true
            runCatching { initialFocus.requestFocus() }
        }
    }

    // 在线数据可能在首帧之后才到达；插入新行时滚回顶部，避免把“最新加入”顶到屏幕外
    LaunchedEffect(state.newest.size, state.continueSong?.id) {
        if (!revealedTop && (state.newest.isNotEmpty() || state.continueSong != null)) {
            revealedTop = true
            runCatching { listState.scrollToItem(0) }
            runCatching { initialFocus.requestFocus() }
        }
    }

    val statusText = when {
        state.catalogStatus.isUpdating -> "正在更新曲库…"
        state.catalogStatus.version > 0 -> buildString {
            append("曲库 v")
            append(state.catalogStatus.version)
            state.catalogStatus.updatedAt?.take(10)?.let { append(" · ").append(it) }
            append(" · ").append(state.catalogStatus.count).append(" 首")
        }
        else -> "内置曲库 · 离线可唱"
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(horizontal = 32.dp, vertical = 30.dp),
    ) {
        NavRail(
            selected = Screen.Home,
            queueCount = state.queueCount,
            onHome = {},
            onQueue = onQueue,
            onSettings = onSettings,
            modifier = Modifier.width(200.dp).fillMaxHeight(),
        )
        Spacer(Modifier.width(36.dp))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "曲库",
                        style = MaterialTheme.typography.headlineLarge,
                        color = BaktvTextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = BaktvTextSecondary,
                    )
                }
                FocusableButton("搜索", onSearch)
                Spacer(Modifier.width(12.dp))
                FocusableButton("已点 (${state.queueCount})", onQueue)
            }

            Spacer(Modifier.height(14.dp))
            state.catalogStatus.error?.let { message ->
                ErrorBanner(message)
                Spacer(Modifier.height(10.dp))
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                state.continueSong?.let { song ->
                    item("continue") {
                        ContinueCard(
                            song = song,
                            positionMs = state.continuePositionMs,
                            onContinue = onContinue,
                            focusRequester = initialFocus,
                        )
                    }
                }
                if (state.newest.isNotEmpty()) {
                    item("newest") {
                        SectionRow(
                            title = "最新加入",
                            songs = state.newest,
                            onSongClick = onPlaySong,
                            firstFocusRequester = if (state.continueSong == null) initialFocus else null,
                        )
                    }
                }
                item("builtin") {
                    SectionRow(
                        title = "内置金曲",
                        songs = state.builtin,
                        onSongClick = onPlaySong,
                        firstFocusRequester = if (state.continueSong == null && state.newest.isEmpty()) {
                            initialFocus
                        } else {
                            null
                        },
                    )
                }
                if (state.online.isNotEmpty()) {
                    item("online") {
                        SectionRow("在线曲库", state.online, onPlaySong)
                    }
                }
                if (state.local.isNotEmpty()) {
                    item("local") {
                        SectionRow("我的上传", state.local, onPlaySong)
                    }
                }
                if (state.online.isEmpty() && state.local.isEmpty()) {
                    item("hint") {
                        Text(
                            text = "在线曲库暂不可用：请检查网络/代理，或在设置页用手机上传自己的歌曲。内置曲库仍可正常演唱。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BaktvTextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueCard(
    song: Song,
    positionMs: Long,
    onContinue: (Song, Long) -> Unit,
    focusRequester: FocusRequester? = null,
) {
    FocusableSurface(
        onClick = { onContinue(song, positionMs) },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "继续欢唱",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonCyan,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${song.title} · ${song.artist}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BaktvTextPrimary,
                )
            }
            Text(
                text = formatPosition(positionMs),
                style = MaterialTheme.typography.bodyMedium,
                color = BaktvTextSecondary,
            )
            Spacer(Modifier.width(20.dp))
            Text(
                text = "继续 ▶",
                style = MaterialTheme.typography.titleMedium,
                color = NeonMagenta,
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Text(
        text = "$message（内置与本地曲库不受影响）",
        style = MaterialTheme.typography.bodySmall,
        color = BaktvGold,
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF3A2A12), RoundedCornerShape(10.dp))
            .padding(12.dp),
    )
}

private fun formatPosition(positionMs: Long): String {
    val totalSeconds = (positionMs / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
