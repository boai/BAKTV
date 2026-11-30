package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** 歌卡：渐变封面 + 标题/歌手 + 来源/时长徽标。 */
@Composable
fun SongCard(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    isFavorite: Boolean = false,
) {
    val cardModifier = modifier
        .width(240.dp)
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)

    FocusableSurface(
        onClick = onClick,
        modifier = cardModifier,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(135.dp)) {
                GradientCover(
                    seed = song.id,
                    title = song.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    text = songSourceLabel(song.source),
                    style = MaterialTheme.typography.labelSmall,
                    color = BaktvTextPrimary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(sourceColor(song.source).copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                song.durationSec?.let { seconds ->
                    Text(
                        text = formatSongDuration(seconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = BaktvTextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(BaktvTextPrimary.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (isFavorite) {
                    Text(
                        text = "♥",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonMagenta,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    )
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = BaktvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun sourceColor(source: SongSource) = when (source) {
    SongSource.BUILTIN -> NeonMagenta
    SongSource.ONLINE -> NeonCyan
    SongSource.LOCAL -> BaktvGold
}
