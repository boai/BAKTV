package com.boai.baktv.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.boai.baktv.data.browse.CategoryKey
import com.boai.baktv.data.browse.songsForCategory
import com.boai.baktv.data.model.Song
import com.boai.baktv.ui.components.CategoryGlyph
import com.boai.baktv.ui.components.CategoryTile
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.formatSongDurationMs
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** 首页：KTV 分类网格 + 继续欢唱。 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSearch: () -> Unit,
    onOpenCategory: (CategoryKey) -> Unit,
    onOpenArtists: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenFavorites: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val initialFocus = remember { FocusRequester() }
    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(state.allSongs.isNotEmpty(), state.continueSong?.id) {
        if (!initialFocusApplied && state.allSongs.isNotEmpty()) {
            initialFocusApplied = true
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

    val newestCount = songsForCategory(state.allSongs, CategoryKey.Newest).size
    val tiles = listOf(
        HomeTile("热歌新歌", "$newestCount 首", newestColors, CategoryGlyph.Mic) {
            onOpenCategory(CategoryKey.Newest)
        },
        HomeTile("歌手点歌", "${state.artists.size} 位歌手", artistColors, CategoryGlyph.Person, onOpenArtists),
        HomeTile("歌名点歌", "按歌名查找", searchColors, CategoryGlyph.Search, onSearch),
        HomeTile("语种点歌", "中文/英文/纯音乐/在线", languageColors, CategoryGlyph.Globe, onOpenLanguages),
        HomeTile("我的收藏", "${state.favoriteIds.size} 首", favoriteColors, CategoryGlyph.Heart, onOpenFavorites),
        HomeTile("本地媒体", "${state.local.size} 首", localColors, CategoryGlyph.Folder) {
            onOpenCategory(CategoryKey.Local)
        },
        HomeTile("在线曲库", "${state.online.size} 首", onlineColors, CategoryGlyph.Cloud) {
            onOpenCategory(CategoryKey.Online)
        },
        HomeTile("内置金曲", "${state.builtin.size} 首", builtinColors, CategoryGlyph.Disc) {
            onOpenCategory(CategoryKey.Builtin)
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 12.dp),
    ) {
        Text(
            text = "曲库",
            style = MaterialTheme.typography.headlineMedium,
            color = BaktvTextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
        state.catalogStatus.error?.let { message ->
            Spacer(Modifier.height(10.dp))
            ErrorBanner(message)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            tiles.take(4).forEachIndexed { index, tile ->
                CategoryTile(
                    title = tile.title,
                    subtitle = tile.subtitle,
                    colors = tile.colors,
                    glyph = tile.glyph,
                    onClick = tile.onClick,
                    modifier = Modifier.weight(1f),
                    focusRequester = if (index == 0) initialFocus else null,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            tiles.drop(4).forEach { tile ->
                CategoryTile(
                    title = tile.title,
                    subtitle = tile.subtitle,
                    colors = tile.colors,
                    glyph = tile.glyph,
                    onClick = tile.onClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private data class HomeTile(
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val glyph: CategoryGlyph,
    val onClick: () -> Unit,
)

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

private val newestColors = listOf(Color(0xFFFF3D81), Color(0xFF7C4DFF))
private val artistColors = listOf(Color(0xFF22D3EE), Color(0xFF2563EB))
private val searchColors = listOf(Color(0xFFFFD166), Color(0xFFFF7A18))
private val languageColors = listOf(Color(0xFF34D399), Color(0xFF059669))
private val favoriteColors = listOf(Color(0xFFF472B6), Color(0xFFDB2777))
private val localColors = listOf(Color(0xFFA78BFA), Color(0xFF6D28D9))
private val onlineColors = listOf(Color(0xFF38BDF8), Color(0xFF0EA5E9))
private val builtinColors = listOf(Color(0xFFFB7185), Color(0xFFE11D48))
