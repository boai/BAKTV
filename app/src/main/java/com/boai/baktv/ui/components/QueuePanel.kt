package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.ui.screens.queue.QueueItem
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta
import kotlinx.coroutines.delay

/** 电视右侧常驻已点面板：一眼看到下一首，支持置顶/删除。 */
@Composable
fun QueuePanel(
    items: List<QueueItem>,
    onTop: (String) -> Unit,
    onRemove: (String) -> Unit,
    onPlay: (QueueItem) -> Unit,
    onOpenQueue: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(confirmClear) {
        if (confirmClear) {
            delay(3_000L)
            confirmClear = false
        }
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(BaktvSurface.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("已点", fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = BaktvTextPrimary)
            Text("  ${items.size} 首", fontSize = 12.sp, color = NeonCyan, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            if (items.isNotEmpty()) {
                SmallTextButton(
                    label = if (confirmClear) "确认清空" else "清空",
                    onClick = {
                        if (confirmClear) {
                            confirmClear = false
                            onClear()
                        } else {
                            confirmClear = true
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("还没有点歌", fontSize = 14.sp, color = BaktvTextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text("左侧选歌，按确认即可", fontSize = 11.sp, color = BaktvTextSecondary.copy(alpha = 0.7f))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                itemsIndexed(items, key = { _, item -> item.entry.id }) { index, item ->
                    QueueMiniRow(
                        index = index + 1,
                        item = item,
                        onTop = { onTop(item.entry.id) },
                        onRemove = { onRemove(item.entry.id) },
                        onPlay = { onPlay(item) },
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        SmallTextButton("管理已点 / 开始欢唱", onOpenQueue, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun QueueMiniRow(
    index: Int,
    item: QueueItem,
    onTop: () -> Unit,
    onRemove: () -> Unit,
    onPlay: () -> Unit,
) {
    FocusableSurface(
        onClick = onPlay,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(9.dp),
        containerColor = Color.Transparent,
        focusedColor = NeonMagenta.copy(alpha = 0.18f),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = index.toString(),
                fontSize = 12.sp,
                color = NeonCyan,
                modifier = Modifier.width(20.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.song.title,
                    fontSize = 13.sp,
                    color = BaktvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.song.artist,
                    fontSize = 10.sp,
                    color = BaktvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                MiniButton("顶", onTop)
                MiniButton("删", onRemove)
            }
        }
    }
}

@Composable
private fun MiniButton(label: String, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.width(30.dp),
        shape = RoundedCornerShape(6.dp),
        containerColor = Color.White.copy(alpha = 0.06f),
        focusedColor = NeonMagenta.copy(alpha = 0.3f),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 10.sp, color = BaktvTextPrimary)
        }
    }
}

@Composable
private fun SmallTextButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        containerColor = Color.White.copy(alpha = 0.06f),
        focusedColor = NeonMagenta.copy(alpha = 0.25f),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 11.sp, color = BaktvTextSecondary)
        }
    }
}
