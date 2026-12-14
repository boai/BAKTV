package com.boai.baktv.ui.screens.home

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.SongTable
import com.boai.baktv.ui.screens.online.OnlineBrowse
import com.boai.baktv.ui.screens.online.OnlineViewModel
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

private enum class HomeTab(val label: String, val filter: LibraryFilter?) {
    Hot("热门在线", null),
    All("全部", LibraryFilter.All),
    Nas("NAS", LibraryFilter.Nas),
    Local("本机", LibraryFilter.Local),
    Favorite("收藏", LibraryFilter.Favorite),
    Builtin("内置", LibraryFilter.Builtin),
}

/** KTV 点歌台：热门在线与本地/NAS 曲库合并在一页，整行确认即点歌，按钮实时显示已点状态。 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onlineViewModel: OnlineViewModel,
    onSearch: () -> Unit,
    onEnqueue: (Song) -> Unit,
    initialFocusKey: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onlineState by onlineViewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(HomeTab.Hot) }
    val firstRowFocus = remember { FocusRequester() }
    var focusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onlineViewModel.loadDefault() }

    val all = state.allSongs
    val filter = tab.filter
    val songs = if (filter == null) {
        onlineState.results
    } else {
        filterLibrary(all, filter, state.favoriteIds)
    }

    LaunchedEffect(tab, songs.size) {
        if (!focusApplied && songs.isNotEmpty()) {
            focusApplied = true
            runCatching { firstRowFocus.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("点歌台", fontSize = 24.sp, fontWeight = FontWeight.Black, color = BaktvTextPrimary)
            Spacer(Modifier.width(12.dp))
            Text(
                "共 ${all.size} 首 · 在线 ${all.count { it.source == SongSource.ONLINE }} · " +
                    "NAS ${all.count { it.source == SongSource.NAS }} · " +
                    "本机 ${all.count { it.source == SongSource.LOCAL }} · " +
                    "已点 ${state.queueCount} 首",
                fontSize = 11.sp,
                color = BaktvTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))

        FocusableSurface(
            onClick = onSearch,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(11.dp),
            containerColor = BaktvSurface,
            focusedColor = NeonMagenta.copy(alpha = 0.2f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔍", fontSize = 16.sp)
                Text(
                    "  搜歌名 / 歌手 / 拼音（如 qingtian） / 5 位编号",
                    fontSize = 13.sp,
                    color = BaktvTextSecondary,
                )
                Spacer(Modifier.weight(1f))
                Text("按确认搜索", fontSize = 11.sp, color = NeonMagenta)
            }
        }

        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HomeTab.entries.forEach { item ->
                val label = if (item == HomeTab.Hot) {
                    item.label
                } else {
                    val count = libraryFilterCount(item.filter!!, all, state.favoriteIds)
                    "${item.label} $count"
                }
                HomeTabChip(
                    label = label,
                    selected = tab == item,
                    onClick = { tab = item },
                )
            }
        }

        if (tab == HomeTab.Hot) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OnlineBrowse.HOT_QUERIES.take(6).forEach { term ->
                    HotQueryChip(
                        label = term,
                        selected = onlineState.activeQuery == term,
                        onClick = { onlineViewModel.search(term) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val statusText = when {
                onlineState.loading -> "正在联网搜索「${onlineState.activeQuery}」…"
                onlineState.error != null -> onlineState.error!!
                else -> "在线热门 · ${onlineState.keyword ?: onlineState.activeQuery} · ${onlineState.results.size} 首"
            }
            Text(
                text = statusText,
                fontSize = 11.sp,
                color = if (onlineState.error != null) BaktvGold else NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(5.dp))
        Box(Modifier.weight(1f)) {
            SongTable(
                songs = songs,
                onEnqueue = onEnqueue,
                firstFocusRequester = if (initialFocusKey == null) firstRowFocus else null,
                emptyText = when (tab) {
                    HomeTab.Hot -> if (onlineState.loading) "正在搜索在线 KTV…" else "没有在线歌曲"
                    HomeTab.All -> "曲库还是空的"
                    HomeTab.Nas -> "NAS 曲库还没有歌"
                    HomeTab.Local -> "本机还没有导入歌曲"
                    HomeTab.Favorite -> "还没有收藏"
                    HomeTab.Builtin -> "没有内置曲目"
                },
                emptyHint = when (tab) {
                    HomeTab.Hot -> if (onlineState.loading) {
                        "正在连接在线曲库，请稍候…"
                    } else {
                        "点上方搜索框按歌名/拼音搜歌，或换一个热门分类试试。"
                    }
                    HomeTab.Nas -> "在「设置 → NAS 曲库 → 修改 NAS 配置」中浏览选择 NAS 文件夹。"
                    else -> "点上方搜索框按歌名、歌手或拼音找歌。"
                },
                favoriteIds = state.favoriteIds.toSet(),
                onToggleFavorite = { song -> viewModel.toggleFavorite(song.id) },
            )
        }
    }
}

@Composable
private fun HomeTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        containerColor = if (selected) NeonMagenta else BaktvSurface.copy(alpha = 0.75f),
        focusedColor = if (selected) NeonMagenta.copy(alpha = 0.92f) else NeonMagenta.copy(alpha = 0.28f),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else BaktvTextSecondary,
        )
    }
}

@Composable
private fun HotQueryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        containerColor = if (selected) NeonCyan.copy(alpha = 0.18f) else BaktvSurface.copy(alpha = 0.65f),
        focusedColor = NeonCyan.copy(alpha = 0.30f),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NeonCyan else BaktvTextPrimary,
        )
    }
}
