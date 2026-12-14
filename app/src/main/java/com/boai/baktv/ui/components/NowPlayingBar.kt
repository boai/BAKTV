package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.ui.theme.BaktvSurfaceVariant
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan

/** 底部常驻播放条：空闲/播放/结束三态。 */
@Composable
fun NowPlayingBar(
    ui: NowPlayingBarUi,
    onTogglePlay: () -> Unit,
    onToggleMelody: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onQueue: () -> Unit,
    onOpenSing: () -> Unit,
    onResumeContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!ui.visible) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BaktvSurfaceVariant)
            .padding(horizontal = 32.dp, vertical = 8.dp),
    ) {
        if (ui.title != null) {
            KtvProgressBar(progress = ui.progress)
            Spacer(Modifier.height(8.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                val title = ui.title ?: ui.idleContinueTitle
                if (title != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = BaktvTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ui.qualityBadge?.let { badge ->
                            Spacer(Modifier.width(6.dp))
                            QualityBadgeTag(badge)
                        }
                    }
                }
                Text(
                    text = subtitle(ui),
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (ui.title == null) {
                if (ui.idleContinueTitle != null) {
                    FocusableButton(label = "继续", onClick = onResumeContinue)
                }
                FocusableButton(label = "已点 (${ui.queueCount})", onClick = onQueue)
            } else if (ui.ended) {
                FocusableButton(label = "重唱", onClick = onTogglePlay)
                FocusableButton(label = "下一首", onClick = onNext)
                FocusableButton(label = "停止", onClick = onStop)
            } else {
                FocusableButton(label = if (ui.isPlaying) "暂停" else "继续", onClick = onTogglePlay)
                if (ui.canToggleMelody) {
                    FocusableButton(
                        label = ui.melodyActionLabel,
                        onClick = onToggleMelody,
                    )
                }
                FocusableButton(label = "下一首", onClick = onNext)
                FocusableButton(label = "停止", onClick = onStop)
                FocusableButton(label = "已点 (${ui.queueCount})", onClick = onQueue)
                FocusableButton(label = "进入演唱", onClick = onOpenSing)
            }
        }
    }
}

private fun subtitle(ui: NowPlayingBarUi): String = when {
    ui.title != null -> listOfNotNull(
        ui.artist,
        ui.specLabel?.takeIf { it.isNotBlank() },
        ui.statusLabel.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    ui.idleContinueTitle != null -> "上次唱到 ${formatSongDurationMs(ui.idleContinuePositionMs)} · 已点 ${ui.queueCount} 首"
    else -> "已点 ${ui.queueCount} 首"
}
