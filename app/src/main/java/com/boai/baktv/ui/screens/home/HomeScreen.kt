package com.boai.baktv.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.SongTable
import com.boai.baktv.ui.components.TvKeyboard
import com.boai.baktv.ui.screens.online.OnlineBrowse
import com.boai.baktv.ui.screens.online.OnlineViewModel
import com.boai.baktv.ui.screens.search.SearchViewModel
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
}

/**
 * KTV 点歌台：热门在线与本地/NAS 曲库合并在一页，整行确认即点歌，按钮实时显示已点状态。
 * 顶部搜索框可直接进入点歌台内快捷搜索（按歌名/歌手/拼音），结果实时刷新。
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onlineViewModel: OnlineViewModel,
    searchViewModel: SearchViewModel,
    onEnqueue: (Song) -> Unit,
    initialFocusKey: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onlineState by onlineViewModel.state.collectAsStateWithLifecycle()
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(HomeTab.Hot) }
    var quickActive by remember { mutableStateOf(false) }
    val firstRowFocus = remember { FocusRequester() }
    val searchBoxFocus = remember { FocusRequester() }
    val keyboardFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }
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
        if (!quickActive && !focusApplied && songs.isNotEmpty()) {
            focusApplied = true
            runCatching { firstRowFocus.requestFocus() }
        }
    }

    LaunchedEffect(quickActive) {
        if (quickActive) {
            searchViewModel.clear()
            runCatching { keyboardFocus.requestFocus() }
        } else {
            runCatching { searchBoxFocus.requestFocus() }
        }
    }

    BackHandler(enabled = quickActive) {
        quickActive = false
        searchViewModel.clear()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .then(
                if (quickActive) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val code = event.utf16CodePoint
                        when {
                            code in 'a'.code..'z'.code ||
                                code in 'A'.code..'Z'.code ||
                                code in '0'.code..'9'.code -> {
                                searchViewModel.append(code.toChar().lowercaseChar().toString())
                                true
                            }
                            event.key == Key.Backspace -> {
                                searchViewModel.backspace()
                                true
                            }
                            event.key == Key.Spacebar -> {
                                searchViewModel.append(" ")
                                true
                            }
                            else -> false
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        if (quickActive) {
            QuickSearchContent(
                state = searchState,
                viewModel = searchViewModel,
                onEnqueue = onEnqueue,
                onClose = {
                    quickActive = false
                    searchViewModel.clear()
                },
                favoriteIds = state.favoriteIds.toSet(),
                onToggleFavorite = { song -> viewModel.toggleFavorite(song.id) },
                keyboardFocus = keyboardFocus,
                resultsFocus = resultsFocus,
            )
        } else {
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
                onClick = { quickActive = true },
                modifier = Modifier.fillMaxWidth().focusRequester(searchBoxFocus),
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
                    Text("按确认快捷搜索", fontSize = 11.sp, color = NeonMagenta)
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
}

@Composable
private fun ColumnScope.QuickSearchContent(
    state: com.boai.baktv.ui.screens.search.SearchUiState,
    viewModel: SearchViewModel,
    onEnqueue: (Song) -> Unit,
    onClose: () -> Unit,
    favoriteIds: Set<String>,
    onToggleFavorite: (Song) -> Unit,
    keyboardFocus: FocusRequester,
    resultsFocus: FocusRequester,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("快捷搜索", fontSize = 20.sp, fontWeight = FontWeight.Black, color = BaktvTextPrimary)
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .background(BaktvSurface, RoundedCornerShape(10.dp))
                .border(1.dp, NeonMagenta.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = state.query.ifBlank { "输入歌名或歌手（拼音，如 qingtian）" },
                fontSize = 14.sp,
                color = if (state.query.isBlank()) BaktvTextSecondary else BaktvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        FocusableButton("清空", onClick = viewModel::clear)
        Spacer(Modifier.width(4.dp))
        FocusableButton("返回", onClick = onClose)
    }

    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${state.results.size} 个结果", fontSize = 11.sp, color = BaktvTextSecondary)
        if (state.onlineLoading) {
            Spacer(Modifier.width(6.dp))
            Text("正在搜索在线曲库…", fontSize = 11.sp, color = NeonCyan)
        } else if (state.onlineKeyword != null && state.onlineCount > 0) {
            Spacer(Modifier.width(6.dp))
            Text(
                "在线：${state.onlineKeyword} · ${state.onlineCount} 首",
                fontSize = 11.sp,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.weight(1f))
        Text("按键盘「确定」把焦点移到结果", fontSize = 10.sp, color = BaktvTextSecondary)
    }
    state.onlineError?.let { message ->
        Text(message, fontSize = 11.sp, color = BaktvGold)
    }
    Spacer(Modifier.height(4.dp))

    Box(Modifier.weight(1f)) {
        if (state.results.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (state.onlineLoading) "正在搜索在线曲库…" else "输入歌名或歌手开始搜索",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = BaktvTextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "例如 qingtian / zhourunfa，支持拼音全拼与首字母",
                    fontSize = 12.sp,
                    color = BaktvTextSecondary,
                )
            }
        } else {
            SongTable(
                songs = state.results,
                onEnqueue = onEnqueue,
                firstFocusRequester = resultsFocus,
                modifier = Modifier.fillMaxSize(),
                favoriteIds = favoriteIds,
                onToggleFavorite = { song -> onToggleFavorite(song) },
            )
        }
    }

    Spacer(Modifier.height(5.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TvKeyboard(
            onKey = viewModel::append,
            onBackspace = viewModel::backspace,
            onConfirm = {
                if (state.results.isNotEmpty()) runCatching { resultsFocus.requestFocus() }
            },
            firstFocusRequester = keyboardFocus,
        )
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
