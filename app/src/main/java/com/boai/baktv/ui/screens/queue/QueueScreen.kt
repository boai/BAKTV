package com.boai.baktv.ui.screens.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta
import kotlinx.coroutines.delay

/** 已点队列：置顶/上移/下移/删除/清空 + 开始欢唱。 */
@Composable
fun QueueScreen(
    viewModel: QueueViewModel,
    onBack: () -> Unit,
    onStartQueue: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val startFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(confirmClear) {
        if (confirmClear) {
            delay(3_000L)
            confirmClear = false
        }
    }
    LaunchedEffect(state.items.size) {
        runCatching {
            if (state.items.isNotEmpty()) startFocus.requestFocus() else backFocus.requestFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "已点",
                    style = MaterialTheme.typography.headlineLarge,
                    color = BaktvTextPrimary,
                )
                Text(
                    text = "${state.items.size} 首 · 总时长 ${formatDuration(state.totalDurationSec)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                )
            }
            FocusableButton(
                label = "开始欢唱",
                onClick = { if (state.items.isNotEmpty()) onStartQueue() },
                modifier = Modifier.focusRequester(startFocus),
            )
            Spacer(Modifier.width(10.dp))
            FocusableButton(
                label = if (confirmClear) "再按一次清空" else "清空",
                onClick = {
                    if (confirmClear) {
                        viewModel.clear()
                        confirmClear = false
                    } else {
                        confirmClear = true
                    }
                },
            )
            Spacer(Modifier.width(10.dp))
            FocusableButton(
                label = "返回",
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocus),
            )
        }

        Spacer(Modifier.height(16.dp))

        if (state.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "还没有点歌",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BaktvTextPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "去曲库选一首，按「点歌」加入队列。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = BaktvTextSecondary,
                    )
                    Spacer(Modifier.height(20.dp))
                    FocusableButton("返回曲库", onBack)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(state.items, key = { it.entry.id }) { item ->
                    QueueRow(
                        number = state.items.indexOf(item) + 1,
                        item = item,
                        onTop = { viewModel.top(item.entry.id) },
                        onMoveUp = { viewModel.moveUp(item.entry.id) },
                        onMoveDown = { viewModel.moveDown(item.entry.id) },
                        onRemove = { viewModel.remove(item.entry.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    number: Int,
    item: QueueItem,
    onTop: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BaktvSurface, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "%02d".format(number),
            style = MaterialTheme.typography.titleMedium,
            color = NeonCyan,
            modifier = Modifier.width(38.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = item.song.title,
                style = MaterialTheme.typography.titleMedium,
                color = BaktvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${item.song.artist} · ${sourceLabel(item.song.source)}",
                style = MaterialTheme.typography.bodySmall,
                color = BaktvTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatDuration(item.song.durationSec ?: 0),
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
        Spacer(Modifier.width(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallAction("置顶", onTop)
            SmallAction("上移", onMoveUp)
            SmallAction("下移", onMoveDown)
            SmallAction("删除", onRemove)
        }
    }
}

@Composable
private fun SmallAction(label: String, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.width(64.dp),
        shape = RoundedCornerShape(8.dp),
        containerColor = Color.White.copy(alpha = 0.06f),
        focusedColor = NeonMagenta.copy(alpha = 0.22f),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = BaktvTextPrimary,
            )
        }
    }
}

private fun sourceLabel(source: SongSource): String = when (source) {
    SongSource.BUILTIN -> "内置"
    SongSource.ONLINE -> "在线"
    SongSource.LOCAL -> "本地"
}

private fun formatDuration(seconds: Int): String =
    "%02d:%02d".format(seconds / 60, seconds % 60)
