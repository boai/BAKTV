package com.boai.baktv.ui.screens.home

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.SongTable
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** KTV 点歌台：搜索入口 + 来源筛选 + 整行点歌。 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSearch: () -> Unit,
    onOnline: () -> Unit,
    onQueue: () -> Unit,
    onSettings: () -> Unit,
    onOpenRemote: () -> Unit,
    onEnqueue: (Song) -> Unit,
    initialFocusKey: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(LibraryFilter.All) }
    val firstRowFocus = remember { FocusRequester() }
    var focusApplied by remember { mutableStateOf(false) }

    val all = state.allSongs
    val filtered = filterLibrary(all, filter, state.favoriteIds)

    LaunchedEffect(all.size, filter, filtered.size) {
        if (!focusApplied && filtered.isNotEmpty()) {
            focusApplied = true
            runCatching { firstRowFocus.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("点歌台", fontSize = 30.sp, fontWeight = FontWeight.Black, color = BaktvTextPrimary)
                Text(
                    "共 ${all.size} 首 · 在线 ${all.count { it.source == SongSource.ONLINE }} · " +
                        "NAS ${all.count { it.source == SongSource.NAS }} · " +
                        "本机 ${all.count { it.source == SongSource.LOCAL }} · " +
                        "已点 ${state.queueCount} 首",
                    fontSize = 12.sp,
                    color = BaktvTextSecondary,
                )
            }
            SmallPill("手机点歌", NeonCyan, onOpenRemote)
            Spacer(Modifier.width(8.dp))
            SmallPill("已点 (${state.queueCount})", NeonMagenta, onQueue)
            Spacer(Modifier.width(8.dp))
            SmallPill("设置", BaktvGold, onSettings)
        }

        Spacer(Modifier.height(10.dp))

        FocusableSurface(
            onClick = onSearch,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            containerColor = BaktvSurface,
            focusedColor = NeonMagenta.copy(alpha = 0.2f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔍", fontSize = 18.sp)
                Text(
                    "  搜歌名 / 歌手 / 拼音首字母 / 在线搜歌（如 qingtian）",
                    fontSize = 15.sp,
                    color = BaktvTextSecondary,
                )
                Spacer(Modifier.weight(1f))
                Text("按确认进入搜索", fontSize = 11.sp, color = NeonMagenta)
            }
        }

        Spacer(Modifier.height(8.dp))

        FocusableSurface(
            onClick = onOnline,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            containerColor = NeonCyan.copy(alpha = 0.08f),
            focusedColor = NeonCyan.copy(alpha = 0.22f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🌐", fontSize = 17.sp)
                Text(
                    "  在线点歌：打开就能看到联网 KTV 歌曲（经典老歌 / 歌手 / 拼音搜索）",
                    fontSize = 14.sp,
                    color = NeonCyan,
                )
                Spacer(Modifier.weight(1f))
                Text("按确认进入", fontSize = 11.sp, color = NeonCyan)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            LibraryFilter.entries.forEach { item ->
                FilterChip(
                    label = "${item.label} ${libraryFilterCount(item, all, state.favoriteIds)}",
                    selected = filter == item,
                    onClick = {
                        filter = item
                        focusApplied = false
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        state.catalogStatus.error?.let { message ->
            Text(
                text = "$message（NAS / 本机曲库不受影响）",
                fontSize = 11.sp,
                color = BaktvGold,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF3A2A12), RoundedCornerShape(8.dp))
                    .padding(8.dp),
            )
            Spacer(Modifier.height(6.dp))
        }

        Box(Modifier.weight(1f)) {
            SongTable(
                songs = filtered,
                onEnqueue = onEnqueue,
                firstFocusRequester = if (initialFocusKey == null) firstRowFocus else null,
                emptyText = when (filter) {
                    LibraryFilter.Nas -> "NAS 曲库还没有歌"
                    LibraryFilter.Local -> "本机还没有导入歌曲"
                    LibraryFilter.Online -> "在线开放曲库为空"
                    LibraryFilter.Favorite -> "还没有收藏"
                    LibraryFilter.Builtin -> "没有内置曲目"
                    LibraryFilter.All -> "曲库还是空的"
                },
                emptyHint = when (filter) {
                    LibraryFilter.Nas ->
                        "点右上角「手机点歌」，用手机扫码打开后进入「曲库/NAS」填写 WebDAV 地址。"
                    LibraryFilter.Online -> "点上方搜索框，输入歌名或拼音在线搜 KTV（如 qingtian / hktk）。"
                    else ->
                        "把 KTV MV 放到 NAS，或在手机点歌页配置 NAS WebDAV；也可以直接在线搜索点歌。"
                },
                favoriteIds = state.favoriteIds.toSet(),
                onToggleFavorite = { song -> viewModel.toggleFavorite(song.id) },
            )
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        containerColor = if (selected) NeonMagenta.copy(alpha = 0.16f) else BaktvSurface.copy(alpha = 0.7f),
        focusedColor = NeonMagenta.copy(alpha = 0.28f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(label, fontSize = 12.sp, color = if (selected) NeonMagenta else BaktvTextSecondary)
    }
}

@Composable
private fun SmallPill(label: String, color: Color, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        containerColor = color.copy(alpha = 0.12f),
        focusedColor = color.copy(alpha = 0.3f),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
    ) {
        Text(label, fontSize = 12.sp, color = color, fontWeight = FontWeight.Bold)
    }
}
