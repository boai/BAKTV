package com.boai.baktv.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.browse.CategoryKey
import com.boai.baktv.data.browse.songsForCategory
import com.boai.baktv.ui.components.CategoryGlyph
import com.boai.baktv.ui.components.CategoryTile
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvTextSecondary

/** 首页：Hero + 2×2 小卡 + 底部一排，KTV 风格。 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSearch: () -> Unit,
    onOpenCategory: (CategoryKey) -> Unit,
    onOpenArtists: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenFavorites: () -> Unit,
    initialFocusKey: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val initialFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(state.allSongs.isNotEmpty(), initialFocusKey) {
        if (!initialFocusApplied && state.allSongs.isNotEmpty()) {
            initialFocusApplied = true
            val target = if (initialFocusKey != null) returnFocus else initialFocus
            runCatching { target.requestFocus() }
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
    val hero = HomeTile(
        key = "newest",
        title = "热歌新歌",
        subtitle = "$newestCount 首 · 最新加入",
        colors = newestColors,
        glyph = CategoryGlyph.Mic,
        onClick = { onOpenCategory(CategoryKey.Newest) },
    )
    val rightTop = listOf(
        HomeTile("artists", "歌手点歌", "${state.artists.size} 位歌手", artistColors, CategoryGlyph.Person, onOpenArtists),
        HomeTile("search", "歌名点歌", "按歌名查找", searchColors, CategoryGlyph.Search, onSearch),
    )
    val rightBottom = listOf(
        HomeTile("languages", "语种点歌", "中文/英文/纯音乐/在线", languageColors, CategoryGlyph.Globe, onOpenLanguages),
        HomeTile("favorites", "我的收藏", "${state.favoriteIds.size} 首", favoriteColors, CategoryGlyph.Heart, onOpenFavorites),
    )
    val bottom = listOf(
        HomeTile("local", "本地媒体", "${state.local.size} 首", localColors, CategoryGlyph.Folder) {
            onOpenCategory(CategoryKey.Local)
        },
        HomeTile("online", "在线曲库", "${state.online.size} 首", onlineColors, CategoryGlyph.Cloud) {
            onOpenCategory(CategoryKey.Online)
        },
        HomeTile("builtin", "内置金曲", "${state.builtin.size} 首", builtinColors, CategoryGlyph.Disc) {
            onOpenCategory(CategoryKey.Builtin)
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
        state.catalogStatus.error?.let { message ->
            Spacer(Modifier.height(6.dp))
            ErrorBanner(message)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomeTileCard(
                tile = hero,
                modifier = Modifier.weight(1.05f),
                focusRequester = when {
                    initialFocusKey == "newest" -> returnFocus
                    initialFocusKey == null -> initialFocus
                    else -> null
                },
                height = 212.dp,
                emphasis = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rightTop.forEach { tile ->
                        HomeTileCard(
                            tile,
                            Modifier.weight(1f),
                            focusRequester = if (tile.key == initialFocusKey) returnFocus else null,
                            height = 100.dp,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rightBottom.forEach { tile ->
                        HomeTileCard(
                            tile,
                            Modifier.weight(1f),
                            focusRequester = if (tile.key == initialFocusKey) returnFocus else null,
                            height = 100.dp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            bottom.forEach { tile ->
                HomeTileCard(
                    tile,
                    Modifier.weight(1f),
                    focusRequester = if (tile.key == initialFocusKey) returnFocus else null,
                    height = 100.dp,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private data class HomeTile(
    val key: String,
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val glyph: CategoryGlyph,
    val onClick: () -> Unit,
)

@Composable
private fun HomeTileCard(
    tile: HomeTile,
    modifier: Modifier,
    focusRequester: FocusRequester? = null,
    height: Dp = 102.dp,
    emphasis: Boolean = false,
) {
    CategoryTile(
        title = tile.title,
        subtitle = tile.subtitle,
        colors = tile.colors,
        glyph = tile.glyph,
        onClick = tile.onClick,
        modifier = modifier,
        focusRequester = focusRequester,
        height = height,
        emphasis = emphasis,
    )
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
            .padding(10.dp),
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
