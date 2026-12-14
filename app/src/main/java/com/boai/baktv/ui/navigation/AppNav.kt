package com.boai.baktv.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.boai.baktv.data.browse.LanguageCategory
import com.boai.baktv.data.model.Song
import com.boai.baktv.di.AppContainer
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.LocalMediaSpecs
import com.boai.baktv.ui.components.LocalQueueStatus
import com.boai.baktv.ui.components.QueueUiStatus
import com.boai.baktv.ui.components.NowPlayingBar
import com.boai.baktv.ui.components.QueuePanel
import com.boai.baktv.ui.components.RemoteQrDialog
import com.boai.baktv.ui.components.nowPlayingBarUi
import com.boai.baktv.ui.components.queueCounts
import com.boai.baktv.ui.screens.browse.ArtistListScreen
import com.boai.baktv.ui.screens.browse.ArtistSongsScreen
import com.boai.baktv.ui.screens.browse.BrowseViewModel
import com.boai.baktv.ui.screens.browse.FavoritesScreen
import com.boai.baktv.ui.screens.browse.LanguageListScreen
import com.boai.baktv.ui.screens.browse.LanguageSongsScreen
import com.boai.baktv.ui.screens.home.HomeScreen
import com.boai.baktv.ui.screens.home.HomeViewModel
import com.boai.baktv.ui.screens.online.OnlineViewModel
import com.boai.baktv.ui.screens.queue.QueueScreen
import com.boai.baktv.ui.screens.queue.QueueViewModel
import com.boai.baktv.ui.screens.search.SearchScreen
import com.boai.baktv.ui.screens.search.SearchViewModel
import com.boai.baktv.ui.screens.settings.SettingsScreen
import com.boai.baktv.ui.screens.settings.SettingsViewModel
import com.boai.baktv.ui.screens.sing.SingScreen
import com.boai.baktv.ui.screens.sing.SingViewModel
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** 页面栈；演唱页全屏，离开时继续播放。 */
sealed class Screen {
    object Home : Screen()
    object Search : Screen()
    object Queue : Screen()
    object Settings : Screen()
    object Sing : Screen()
    object ArtistList : Screen()
    data class ArtistSongs(val artist: String) : Screen()
    object LanguageList : Screen()
    data class LanguageSongs(val category: LanguageCategory) : Screen()
    object Favorites : Screen()
}

@Composable
fun AppNav(container: AppContainer, initialScreen: Screen = Screen.Home) {
    val backStack = remember { mutableStateListOf<Screen>(initialScreen) }
    val current = backStack.last()
    var showRemote by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }

    val homeVm = remember { HomeViewModel(container) }
    val onlineVm = remember { OnlineViewModel(container) }
    val searchVm = remember { SearchViewModel(container) }
    val browseVm = remember { BrowseViewModel(container) }
    val queueVm = remember { QueueViewModel(container) }
    val settingsVm = remember { SettingsViewModel(container) }
    val singVm = remember { SingViewModel(container) }

    fun push(screen: Screen) {
        if (screen == backStack.last()) return
        backStack.add(screen)
    }

    fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun enqueue(song: Song) {
        container.ktv.enqueue(song)
        toast = "已点：${song.title}"
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(1_600)
            toast = null
        }
    }

    BackHandler(enabled = backStack.size > 1) { pop() }

    val playerState by container.player.uiState.collectAsState()
    val queueEntries by container.queue.entries.collectAsState()
    val queueUi by queueVm.state.collectAsState()
    val songs by container.catalog.songs.collectAsState()
    val continueId by container.settings.continueSongId.collectAsState(initial = null)
    val continuePosition by container.settings.continuePositionMs.collectAsState(initial = 0L)
    val remoteState by container.remote.state.collectAsState()
    val mediaSpecs by container.mediaSpecCache.collectAsState()
    val continueSong = remember(continueId, songs) { songs.firstOrNull { it.id == continueId } }
    val barUi = nowPlayingBarUi(playerState, queueEntries.size, continueSong, continuePosition)
    val queueStatus = QueueUiStatus(
        counts = remember(queueEntries) { queueCounts(queueEntries) },
        nowPlayingId = playerState.song?.id,
    )

    val openSing: () -> Unit = {
        if (playerState.song != null) {
            push(Screen.Sing)
        } else {
            continueSong?.let { song ->
                container.player.resumeContinue(song, continuePosition)
                push(Screen.Sing)
            }
        }
    }

    if (showRemote) {
        RemoteQrDialog(
            state = remoteState,
            onStart = { container.remote.start() },
            onStop = { container.remote.stop() },
            onClose = { showRemote = false },
        )
    }

    CompositionLocalProvider(
        LocalQueueStatus provides queueStatus,
        LocalMediaSpecs provides mediaSpecs,
    ) {
    if (current == Screen.Sing) {
        Box(Modifier.fillMaxSize().background(BaktvBackground)) {
            SingScreen(viewModel = singVm, onExit = { pop() })
            KtvToast(toast)
        }
        return@CompositionLocalProvider
    }

    // 搜索是全屏页：上方结果 + 下方键盘；点歌按钮通过 LocalQueueStatus 实时显示已点。
    if (current == Screen.Search) {
        Box(Modifier.fillMaxSize().background(BaktvBackground)) {
            SearchScreen(
                viewModel = searchVm,
                onBack = { pop() },
                onEnqueue = ::enqueue,
                queueCount = queueEntries.size,
                onOpenQueue = { push(Screen.Queue) },
            )
            KtvToast(toast)
        }
        return@CompositionLocalProvider
    }

    Box(Modifier.fillMaxSize().background(BaktvBackground)) {
        Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            KtvRail(
                current = current,
                queueCount = queueEntries.size,
                onHome = { backStack.clear(); backStack.add(Screen.Home) },
                onSearch = { push(Screen.Search) },
                onArtists = { push(Screen.ArtistList) },
                onFavorites = { push(Screen.Favorites) },
                onQueue = { push(Screen.Queue) },
                onSettings = { push(Screen.Settings) },
            )
            Column(Modifier.weight(1f).fillMaxHeight()) {
                KtvTopBar(
                    current = current,
                    remoteRunning = remoteState.running,
                    queueCount = queueEntries.size,
                    onRemote = { showRemote = true },
                    onSearch = { push(Screen.Search) },
                    onQueue = { push(Screen.Queue) },
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (val screen = current) {
                        Screen.Home -> HomeScreen(
                            viewModel = homeVm,
                            onlineViewModel = onlineVm,
                            onSearch = { push(Screen.Search) },
                            onEnqueue = ::enqueue,
                        )

                        Screen.Search -> SearchScreen(
                            viewModel = searchVm,
                            onBack = { pop() },
                            onEnqueue = ::enqueue,
                            queueCount = queueEntries.size,
                            onOpenQueue = { push(Screen.Queue) },
                        )

                        Screen.Queue -> QueueScreen(
                            viewModel = queueVm,
                            onBack = { pop() },
                            onStartQueue = {
                                container.player.startQueue()
                                push(Screen.Sing)
                            },
                            onPlayItem = { item ->
                                container.ktv.playFromQueue(item.entry.id, item.song)
                                push(Screen.Sing)
                            },
                        )

                        Screen.Settings -> SettingsScreen(
                            viewModel = settingsVm,
                            onBack = { pop() },
                            onOpenRemote = { showRemote = true },
                        )

                        Screen.ArtistList -> ArtistListScreen(
                            viewModel = browseVm,
                            onBack = { pop() },
                            onArtist = { artist -> push(Screen.ArtistSongs(artist)) },
                        )

                        is Screen.ArtistSongs -> ArtistSongsScreen(
                            artist = screen.artist,
                            viewModel = browseVm,
                            onBack = { pop() },
                            onPlaySong = ::enqueue,
                        )

                        Screen.LanguageList -> LanguageListScreen(
                            viewModel = browseVm,
                            onBack = { pop() },
                            onLanguage = { category -> push(Screen.LanguageSongs(category)) },
                        )

                        is Screen.LanguageSongs -> LanguageSongsScreen(
                            category = screen.category,
                            viewModel = browseVm,
                            onBack = { pop() },
                            onPlaySong = ::enqueue,
                        )

                        Screen.Favorites -> FavoritesScreen(
                            viewModel = browseVm,
                            onBack = { pop() },
                            onPlaySong = ::enqueue,
                        )

                        Screen.Sing -> Unit
                    }
                }
            }
            if (showSideQueue(current)) {
                QueuePanel(
                    items = queueUi.items,
                    onTop = { container.ktv.top(it) },
                    onRemove = { container.ktv.remove(it) },
                    onPlay = { item ->
                        container.ktv.playFromQueue(item.entry.id, item.song)
                        push(Screen.Sing)
                    },
                    onOpenQueue = { push(Screen.Queue) },
                    onClear = { container.ktv.clear() },
                    modifier = Modifier.width(236.dp),
                )
            }
        }

        NowPlayingBar(
            ui = barUi,
            onTogglePlay = { container.player.togglePlayPause() },
            onToggleMelody = { container.player.toggleMelody() },
            onNext = { container.player.next() },
            onStop = { container.player.stop() },
            onQueue = { push(Screen.Queue) },
            onOpenSing = openSing,
            onResumeContinue = openSing,
        )
        }
        KtvToast(toast)
    }
    }
}

@Composable
private fun KtvToast(message: String?) {
    if (message == null) return
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Text(
            text = message,
            fontSize = 14.sp,
            color = BaktvTextPrimary,
            modifier = Modifier
                .padding(bottom = 118.dp)
                .background(NeonMagenta.copy(alpha = 0.92f), RoundedCornerShape(999.dp))
                .padding(horizontal = 18.dp, vertical = 9.dp),
        )
    }
}

private fun showSideQueue(screen: Screen): Boolean = when (screen) {
    Screen.Home, Screen.ArtistList, Screen.Favorites,
    Screen.LanguageList, is Screen.ArtistSongs, is Screen.LanguageSongs -> true
    else -> false
}

@Composable
private fun KtvRail(
    current: Screen,
    queueCount: Int,
    onHome: () -> Unit,
    onSearch: () -> Unit,
    onArtists: () -> Unit,
    onFavorites: () -> Unit,
    onQueue: () -> Unit,
    onSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .fillMaxHeight()
            .background(Color(0xFF0E111B))
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text("BAKTV", fontSize = 21.sp, fontWeight = FontWeight.Black, color = NeonMagenta)
        Text("家庭 KTV", fontSize = 9.sp, color = BaktvTextSecondary)
        Spacer(Modifier.height(14.dp))
        RailItem("点歌", current == Screen.Home, onHome)
        RailItem("歌手", current == Screen.ArtistList || current is Screen.ArtistSongs, onArtists)
        RailItem("搜索", current == Screen.Search, onSearch)
        RailItem("已点 ${if (queueCount > 0) queueCount else ""}", current == Screen.Queue, onQueue)
        RailItem("收藏", current == Screen.Favorites, onFavorites)
        Spacer(Modifier.weight(1f))
        RailItem("设置", current == Screen.Settings, onSettings)
    }
}

@Composable
private fun RailItem(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        containerColor = if (selected) NeonMagenta.copy(alpha = 0.16f) else Color.Transparent,
        focusedColor = NeonMagenta.copy(alpha = 0.26f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NeonMagenta else BaktvTextPrimary,
        )
    }
}

@Composable
private fun KtvTopBar(
    current: Screen,
    remoteRunning: Boolean,
    queueCount: Int,
    onRemote: () -> Unit,
    onSearch: () -> Unit,
    onQueue: () -> Unit,
) {
    var clock by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            clock = LocalTime.now()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(pageTitle(current), fontSize = 15.sp, color = BaktvTextSecondary)
        Spacer(Modifier.weight(1f))
        FocusableSurface(
            onClick = onRemote,
            shape = RoundedCornerShape(999.dp),
            containerColor = if (remoteRunning) NeonCyan.copy(alpha = 0.12f) else BaktvSurface,
            focusedColor = NeonCyan.copy(alpha = 0.3f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = if (remoteRunning) "📱 手机点歌 · 已就绪" else "📱 手机点歌",
                fontSize = 12.sp,
                color = if (remoteRunning) NeonCyan else BaktvTextSecondary,
            )
        }
        Spacer(Modifier.width(8.dp))
        FocusableSurface(
            onClick = onSearch,
            shape = RoundedCornerShape(999.dp),
            containerColor = BaktvSurface,
            focusedColor = NeonMagenta.copy(alpha = 0.25f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) { Text("搜索", fontSize = 12.sp, color = BaktvTextPrimary) }
        Spacer(Modifier.width(8.dp))
        Text(clock.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 18.sp, color = BaktvTextPrimary)
    }
}

private fun pageTitle(screen: Screen): String = when (screen) {
    Screen.Home -> "点歌台"
    Screen.Search -> "搜索点歌"
    Screen.Queue -> "已点"
    Screen.Settings -> "设置"
    Screen.Sing -> "演唱"
    Screen.ArtistList -> "歌手点歌"
    is Screen.ArtistSongs -> screen.artist
    Screen.LanguageList -> "分类点歌"
    is Screen.LanguageSongs -> screen.category.label
    Screen.Favorites -> "我的收藏"
}
