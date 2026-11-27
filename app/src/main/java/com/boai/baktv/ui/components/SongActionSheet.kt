package com.boai.baktv.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** 歌曲操作浮层：点歌 / 立即演唱 / 取消。用 Dialog 保证焦点不会跑到底层页面。 */
@Composable
fun SongActionSheet(
    song: Song,
    onDismiss: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNow: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(760.dp)
                    .background(BaktvSurface, RoundedCornerShape(22.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                    .padding(28.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradientCover(
                        seed = song.id,
                        title = song.title,
                        modifier = Modifier.size(120.dp),
                    )
                    Spacer(Modifier.width(22.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = BaktvTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = BaktvTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${sourceLabel(song.source)} · ${songDuration(song)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan,
                        )
                        song.license?.let { license ->
                            Text(
                                text = buildString {
                                    append(license.name)
                                    license.attribution?.let { append(" · ").append(it) }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = BaktvTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (song.tags.isNotEmpty()) {
                            Text(
                                text = song.tags.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = BaktvTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FocusableButton(
                        label = "点歌",
                        onClick = onAddToQueue,
                        modifier = Modifier.focusRequester(focus),
                    )
                    Spacer(Modifier.width(12.dp))
                    FocusableButton("立即演唱", onPlayNow)
                    Spacer(Modifier.width(12.dp))
                    FocusableButton("取消", onDismiss)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "点歌后到「已点」列表开始欢唱",
                        style = MaterialTheme.typography.bodySmall,
                        color = BaktvTextSecondary,
                    )
                }
            }
        }
    }
}

private fun sourceLabel(source: SongSource): String = when (source) {
    SongSource.BUILTIN -> "内置"
    SongSource.ONLINE -> "在线"
    SongSource.LOCAL -> "本地"
}

private fun songDuration(song: Song): String {
    val seconds = song.durationSec ?: return "时长未知"
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}
