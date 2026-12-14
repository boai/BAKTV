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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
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

/**
 * KTV 歌单：编号 / 歌名 / 歌手 / 来源 / 时长，整行确认即点歌。
 * 不再弹“加入队列/立即演唱”的中间浮层，遥控器一次确认就能点歌。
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

    Column(modifier.fillMaxWidth()) {
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("编号", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.width(64.dp))
                Text("歌曲 / 歌手", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.weight(1f))
                Text("来源", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.width(52.dp))
                Text("时长", fontSize = 11.sp, color = BaktvTextSecondary, modifier = Modifier.width(52.dp))
                Spacer(Modifier.width(64.dp))
            }
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            itemsIndexed(songs.take(maxRows), key = { _, song -> song.id }) { index, song ->
                SongTableRow(
                    song = song,
                    onEnqueue = { onEnqueue(song) },
                    focusRequester = if (index == 0) firstFocusRequester else null,
                    highlight = index == 0,
                    favorite = song.id in favoriteIds,
                    onToggleFavorite = onToggleFavorite?.let { { it(song) } },
                )
            }
        }
    }
}

@Composable
private fun SongTableRow(
    song: Song,
    onEnqueue: () -> Unit,
    focusRequester: FocusRequester?,
    highlight: Boolean,
    favorite: Boolean,
    onToggleFavorite: (() -> Unit)?,
) {
    FocusableSurface(
        onClick = onEnqueue,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        shape = RoundedCornerShape(10.dp),
        containerColor = if (highlight) BaktvSurface.copy(alpha = 0.75f) else Color.Transparent,
        focusedColor = NeonMagenta.copy(alpha = 0.18f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = SongCode.of(song.id),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = BaktvGold,
                modifier = Modifier.width(64.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BaktvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    fontSize = 12.sp,
                    color = BaktvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = songSourceLabel(song.source),
                fontSize = 11.sp,
                color = sourceColor(song.source),
                modifier = Modifier.width(52.dp),
            )
            Text(
                text = song.durationSec?.let { formatSongDuration(it) } ?: "--:--",
                fontSize = 12.sp,
                color = BaktvTextSecondary,
                modifier = Modifier.width(52.dp),
            )
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .background(NeonMagenta.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("点歌", fontSize = 12.sp, color = BaktvTextPrimary, fontWeight = FontWeight.Bold)
            }
            if (onToggleFavorite != null) {
                Spacer(Modifier.width(5.dp))
                FocusableSurface(
                    onClick = onToggleFavorite,
                    modifier = Modifier.width(28.dp),
                    shape = RoundedCornerShape(7.dp),
                    containerColor = Color.White.copy(alpha = 0.05f),
                    focusedColor = NeonMagenta.copy(alpha = 0.28f),
                    contentPadding = PaddingValues(vertical = 6.dp),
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
