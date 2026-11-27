package com.boai.baktv.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.GradientCover
import com.boai.baktv.ui.components.TvKeyboard
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonMagenta

/** 搜索页：遥控器键盘 + 外接键盘输入，拼音首字母/全拼/歌名/歌手/标签。 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyboardFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { keyboardFocus.requestFocus() }
    }
    LaunchedEffect(state.results.isEmpty()) {
        if (state.results.isEmpty()) {
            runCatching { keyboardFocus.requestFocus() }
        }
    }

    val confirm = {
        if (state.results.isNotEmpty()) runCatching { resultsFocus.requestFocus() }
        Unit
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(24.dp)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = event.utf16CodePoint
                when {
                    code in 'a'.code..'z'.code ||
                        code in 'A'.code..'Z'.code ||
                        code in '0'.code..'9'.code -> {
                        viewModel.append(code.toChar().lowercaseChar().toString())
                        true
                    }
                    event.key == Key.Backspace -> {
                        viewModel.backspace()
                        true
                    }
                    else -> false
                }
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "搜索",
                    style = MaterialTheme.typography.headlineLarge,
                    color = BaktvTextPrimary,
                )
                Text(
                    text = "拼音首字母/全拼/歌名/歌手；例如 xxx = 小星星",
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                )
            }
            FocusableButton("清空", onClick = viewModel::clear)
            Spacer(Modifier.width(10.dp))
            FocusableButton("返回", onBack)
        }

        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(BaktvSurface, RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = state.query.ifBlank { "输入关键词或拼音首字母…" },
                style = MaterialTheme.typography.headlineMedium,
                color = if (state.query.isBlank()) BaktvTextSecondary else BaktvTextPrimary,
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip("全部", state.filter == null) { viewModel.setFilter(null) }
            FilterChip("内置", state.filter == SongSource.BUILTIN) { viewModel.setFilter(SongSource.BUILTIN) }
            FilterChip("在线", state.filter == SongSource.ONLINE) { viewModel.setFilter(SongSource.ONLINE) }
            FilterChip("本地", state.filter == SongSource.LOCAL) { viewModel.setFilter(SongSource.LOCAL) }
            Spacer(Modifier.weight(1f))
            Text(
                text = "${state.results.size} 个结果",
                style = MaterialTheme.typography.bodySmall,
                color = BaktvTextSecondary,
            )
        }

        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (state.results.isEmpty()) {
                Text(
                    text = "没有找到歌曲。试试更短的关键词，或清空后浏览全部曲库。",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BaktvTextSecondary,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(state.results, key = { _, song -> song.id }) { index, song ->
                        ResultCard(
                            song = song,
                            onClick = { onPlaySong(song) },
                            focusRequester = if (index == 0) resultsFocus else null,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        TvKeyboard(
            onKey = viewModel::append,
            onBackspace = viewModel::backspace,
            onConfirm = { confirm() },
            firstFocusRequester = keyboardFocus,
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.width(84.dp),
        shape = RoundedCornerShape(10.dp),
        containerColor = if (selected) NeonMagenta.copy(alpha = 0.18f) else BaktvSurface,
        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) NeonMagenta else BaktvTextPrimary,
            )
        }
    }
}

@Composable
private fun ResultCard(
    song: Song,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientCover(
                seed = song.id,
                title = song.title,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = BaktvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${song.artist} · ${sourceLabel(song.source)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            song.durationSec?.let { seconds ->
                Text(
                    text = "%02d:%02d".format(seconds / 60, seconds % 60),
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                )
            }
        }
    }
}

private fun sourceLabel(source: SongSource): String = when (source) {
    SongSource.BUILTIN -> "内置"
    SongSource.ONLINE -> "在线"
    SongSource.LOCAL -> "本地"
}
