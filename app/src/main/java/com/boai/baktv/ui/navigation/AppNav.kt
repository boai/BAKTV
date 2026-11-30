package com.boai.baktv.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.boai.baktv.data.browse.CategoryKey
import com.boai.baktv.data.browse.LanguageCategory
import com.boai.baktv.data.model.Song
import com.boai.baktv.di.AppContainer
import com.boai.baktv.ui.components.NowPlayingBar
import com.boai.baktv.ui.components.SongActionSheet
import com.boai.baktv.ui.components.TopBar
import com.boai.baktv.ui.components.nowPlayingBarUi
import com.boai.baktv.ui.screens.browse.ArtistListScreen
import com.boai.baktv.ui.screens.browse.ArtistSongsScreen
import com.boai.baktv.ui.screens.browse.BrowseViewModel
import com.boai.baktv.ui.screens.browse.CategorySongsScreen
import com.boai.baktv.ui.screens.browse.FavoritesScreen
import com.boai.baktv.ui.screens.browse.LanguageListScreen
import com.boai.baktv.ui.screens.browse.LanguageSongsScreen
import com.boai.baktv.ui.screens.home.HomeScreen
import com.boai.baktv.ui.screens.home.HomeViewModel
import com.boai.baktv.ui.screens.queue.QueueScreen
import com.boai.baktv.ui.screens.queue.QueueViewModel
import com.boai.baktv.ui.screens.search.SearchScreen
import com.boai.baktv.ui.screens.search.SearchViewModel
import com.boai.baktv.ui.screens.settings.SettingsScreen
import com.boai.baktv.ui.screens.settings.SettingsViewModel
import com.boai.baktv.ui.screens.sing.SingScreen
import com.boai.baktv.ui.screens.sing.SingViewModel
import com.boai.baktv.ui.theme.BaktvBackground
import kotlinx.coroutines.launch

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
    data class CategorySongs(val key: CategoryKey) : Screen()
    object Favorites : Screen()
}

/** 从子页返回时，父页要恢复焦点的条目。 */
private sealed interface FocusReturn {
    data class HomeFocus(val key: String) : FocusReturn
    data class Artist(val artist: String) : FocusReturn
    data class Language(val category: LanguageCategory) : FocusReturn
}

private fun CategoryKey.homeKey(): String = when (this) {
    CategoryKey.Newest -> "newest"
    CategoryKey.Local -> "local"
    CategoryKey.Online -> "online"
    CategoryKey.Builtin -> "builtin"
}

@Composable
fun AppNav(container: AppContainer, initialScreen: Screen = Screen.Home) {
    val backStack = remember { mutableStateListOf<Screen>(initialScreen) }
    var pendingSong by remember { mutableStateOf<Song?>(null) }
    val restoreFocus = remember { mutableStateMapOf<Screen, FocusReturn?>() }
    val current = backStack.last()

    // ViewModel 提升到导航层，切页/去演唱页再返回时保留搜索词、滚动数据与订阅。
    val homeVm = remember { HomeViewModel(container) }
    val searchVm = remember { SearchViewModel(container) }
    val browseVm = remember { BrowseViewModel(container) }
    val queueVm = remember { QueueViewModel(container) }
    val settingsVm = remember { SettingsViewModel(container) }
    val singVm = remember { SingViewModel(container) }

    fun push(screen: Screen, restore: FocusReturn? = null) {
        if (screen == backStack.last()) return
        restoreFocus[backStack.last()] = restore
        backStack.add(screen)
    }

    fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    BackHandler(enabled = pendingSong != null) { pendingSong = null }
    BackHandler(enabled = pendingSong == null && backStack.size > 1) { pop() }

    val playerState by container.player.uiState.collectAsState()
    val queueEntries by container.queue.entries.collectAsState()
    val songs by container.catalog.songs.collectAsState()
    val continueId by container.settings.continueSongId.collectAsState(initial = null)
    val continuePosition by container.settings.continuePositionMs.collectAsState(initial = 0L)
    val favoriteIds by container.favorites.ids.collectAsState(initial = emptyList())
    val continueSong = remember(continueId, songs) { songs.firstOrNull { it.id == continueId } }
    val barUi = nowPlayingBarUi(playerState, queueEntries.size, continueSong, continuePosition)

    val homeFocusKey = (restoreFocus[Screen.Home] as? FocusReturn.HomeFocus)?.key
    val artistFocus = (restoreFocus[Screen.ArtistList] as? FocusReturn.Artist)?.artist
    val languageFocus = (restoreFocus[Screen.LanguageList] as? FocusReturn.Language)?.category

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

    Box(Modifier.fillMaxSize().background(BaktvBackground)) {
        Column(Modifier.fillMaxSize()) {
            if (current != Screen.Sing) {
                TopBar(
                    queueCount = queueEntries.size,
                    onSearch = { push(Screen.Search) },
                    onQueue = { push(Screen.Queue) },
                    onSettings = { push(Screen.Settings) },
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val screen = current) {
                    Screen.Home -> HomeScreen(
                        viewModel = homeVm,
                        onSearch = { push(Screen.Search, FocusReturn.HomeFocus("search")) },
                        onOpenCategory = { key ->
                            push(Screen.CategorySongs(key), FocusReturn.HomeFocus(key.homeKey()))
                        },
                        onOpenArtists = { push(Screen.ArtistList, FocusReturn.HomeFocus("artists")) },
                        onOpenLanguages = { push(Screen.LanguageList, FocusReturn.HomeFocus("languages")) },
                        onOpenFavorites = { push(Screen.Favorites, FocusReturn.HomeFocus("favorites")) },
                        initialFocusKey = homeFocusKey,
                    )

                    Screen.Search -> SearchScreen(
                        viewModel = searchVm,
                        onBack = { pop() },
                        onPlaySong = { song -> pendingSong = song },
                    )

                    Screen.Queue -> QueueScreen(
                        viewModel = queueVm,
                        onBack = { pop() },
                        onStartQueue = {
                            container.player.startQueue()
                            push(Screen.Sing)
                        },
                    )

                    Screen.Settings -> SettingsScreen(
                        viewModel = settingsVm,
                        onBack = { pop() },
                    )

                    Screen.Sing -> SingScreen(
                        viewModel = singVm,
                        onExit = { pop() },
                    )

                    Screen.ArtistList -> ArtistListScreen(
                        viewModel = browseVm,
                        onBack = { pop() },
                        onArtist = { artist ->
                            push(Screen.ArtistSongs(artist), FocusReturn.Artist(artist))
                        },
                        initialFocusArtist = artistFocus,
                    )

                    is Screen.ArtistSongs -> ArtistSongsScreen(
                        artist = screen.artist,
                        viewModel = browseVm,
                        onBack = { pop() },
                        onPlaySong = { song -> pendingSong = song },
                    )

                    Screen.LanguageList -> LanguageListScreen(
                        viewModel = browseVm,
                        onBack = { pop() },
                        onLanguage = { category ->
                            push(Screen.LanguageSongs(category), FocusReturn.Language(category))
                        },
                        initialFocusCategory = languageFocus,
                    )

                    is Screen.LanguageSongs -> LanguageSongsScreen(
                        category = screen.category,
                        viewModel = browseVm,
                        onBack = { pop() },
                        onPlaySong = { song -> pendingSong = song },
                    )

                    is Screen.CategorySongs -> CategorySongsScreen(
                        key = screen.key,
                        viewModel = browseVm,
                        onBack = { pop() },
                        onPlaySong = { song -> pendingSong = song },
                    )

                    Screen.Favorites -> FavoritesScreen(
                        viewModel = browseVm,
                        onBack = { pop() },
                        onPlaySong = { song -> pendingSong = song },
                    )
                }
            }
            if (current != Screen.Sing) {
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
        }

        pendingSong?.let { song ->
            SongActionSheet(
                song = song,
                isFavorite = favoriteIds.contains(song.id),
                onDismiss = { pendingSong = null },
                onAddToQueue = {
                    container.scope.launch { container.queue.add(song.id) }
                    pendingSong = null
                },
                onPlayNow = {
                    container.player.playSong(song)
                    pendingSong = null
                    push(Screen.Sing)
                },
                onToggleFavorite = {
                    container.scope.launch { container.favorites.toggle(song.id) }
                },
            )
        }
    }
}
