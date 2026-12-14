package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongCode
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

private val QueuedColor = Color(0xFF1E9A68)

/**
 * KTV 点歌列表：编号 / 歌名·歌手·画质·来源 / 时长 / 点歌按钮。
 * 按确认整行即点歌；已点的歌按钮实时变为「已点 ✓」或「已点 ×N」。
 */
@Composable
fun SongTable(
    songs: List<Song>,
    onEnqueue: (Song) -> Unit,
    modifier: Modifier = Modifier,
    emptyText: String = "曲库还是空的",
    emptyHint: String? = null,
    firstFocusRequester: FocusRequester? = null,
    showHeader: Boolean = true,
    maxRows: Int = Int.MAX_VALUE,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: ((Song) -> Unit)? = null,
) {
    if (songs.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(emptyText, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BaktvTextPrimary)
                emptyHint?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, fontSize = 13.sp, color = BaktvTextSecondary)
                }
            }
        }
        return
    }

    val queueStatus = LocalQueueStatus.current
    val specs = LocalMediaSpecs.current
    val favoriteWidth = if (onToggleFavorite != null) 34.dp else 0.dp

    Column(modifier.fillMaxWidth()) {
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("编号", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.width(48.dp))
                Text("歌曲 / 歌手 / 规格", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.weight(1f))
                Text("时长", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.width(42.dp))
                Text("点歌", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.width(86.dp))
                if (onToggleFavorite != null) Spacer(Modifier.width(favoriteWidth))
            }
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            itemsIndexed(songs.take(maxRows), key = { _, song -> song.id }) { index, song ->
                val spec = song.effectiveSpec(specs)
                val badge = qualityBadge(spec)
                SongTableRow(
                    song = song,
                    specLabel = spec?.let {
                        formatMediaSpecCompact(it, includeVideo = badge?.kind != QualityBadgeKind.VIDEO)
                    }?.takeIf { it.isNotBlank() },
                    badge = badge,
                    queuedCount = queueStatus.countFor(song.id),
                    playing = queueStatus.isPlaying(song.id),
                    onEnqueue = { onEnqueue(song) },
                    focusRequester = if (index == 0) firstFocusRequester else null,
                    favorite = song.id in favoriteIds,
                    onToggleFavorite = onToggleFavorite?.let { { it(song) } },
                    favoriteWidth = favoriteWidth,
                )
            }
        }
    }
}

@Composable
private fun SongTableRow(
    song: Song,
    specLabel: String?,
    badge: QualityBadge?,
    queuedCount: Int,
    playing: Boolean,
    onEnqueue: () -> Unit,
    focusRequester: FocusRequester?,
    favorite: Boolean,
    onToggleFavorite: (() -> Unit)?,
    favoriteWidth: androidx.compose.ui.unit.Dp,
) {
    val queued = queuedCount > 0
    val containerColor = when {
        queued -> QueuedColor.copy(alpha = 0.13f)
        playing -> NeonCyan.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    FocusableSurface(
        onClick = onEnqueue,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        shape = RoundedCornerShape(10.dp),
        containerColor = containerColor,
        focusedColor = NeonMagenta.copy(alpha = 0.20f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = SongCode.of(song.id),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = BaktvGold,
                modifier = Modifier.width(48.dp),
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BaktvTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (badge != null) {
                        Spacer(Modifier.width(5.dp))
                        QualityBadgeTag(badge)
                    }
                    if (playing) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "● 正在唱",
                            fontSize = 10.sp,
                            color = NeonCyan,
                            modifier = Modifier
                                .background(NeonCyan.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.artist,
                        fontSize = 11.sp,
                        color = BaktvTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = " · ${songSourceLabel(song.source)}",
                        fontSize = 10.sp,
                        color = sourceColor(song.source),
                        maxLines = 1,
                    )
                    if (!specLabel.isNullOrBlank()) {
                        Text(
                            text = " · $specLabel",
                            fontSize = 10.sp,
                            color = BaktvTextSecondary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Text(
                text = song.durationSec?.let { formatSongDuration(it) } ?: "--:--",
                fontSize = 11.sp,
                color = BaktvTextSecondary,
                modifier = Modifier.width(42.dp),
            )
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .background(
                        when {
                            queued -> QueuedColor
                            playing -> NeonCyan.copy(alpha = 0.85f)
                            else -> NeonMagenta.copy(alpha = 0.9f)
                        },
                        RoundedCornerShape(8.dp),
                    )
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = songOrderLabel(queuedCount, playing),
                    fontSize = 12.sp,
                    color = if (playing && !queued) Color(0xFF06131A) else BaktvTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            if (onToggleFavorite != null) {
                Spacer(Modifier.width(5.dp))
                FocusableSurface(
                    onClick = onToggleFavorite,
                    modifier = Modifier.width(favoriteWidth - 5.dp),
                    shape = RoundedCornerShape(7.dp),
                    containerColor = Color.White.copy(alpha = 0.05f),
                    focusedColor = NeonMagenta.copy(alpha = 0.28f),
                    contentPadding = PaddingValues(vertical = 5.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(if (favorite) "♥" else "♡", fontSize = 12.sp, color = if (favorite) NeonMagenta else BaktvTextSecondary)
                    }
                }
            }
        }
    }
}

private fun sourceColor(source: SongSource): Color = when (source) {
    SongSource.NAS -> Color(0xFF34D399)
    SongSource.LOCAL -> BaktvGold
    SongSource.ONLINE -> NeonCyan
    SongSource.BUILTIN -> NeonMagenta
}
