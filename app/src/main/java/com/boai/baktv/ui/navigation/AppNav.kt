package com.boai.baktv.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.boai.baktv.data.model.Song
import com.boai.baktv.di.AppContainer
import com.boai.baktv.ui.components.SongActionSheet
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
import kotlinx.coroutines.launch

/** 简单状态导航；演唱页全屏，返回键回首页。 */
sealed class Screen {
    object Home : Screen()
    object Search : Screen()
    object Queue : Screen()
    object Settings : Screen()
    object Sing : Screen()
}

@Composable
fun AppNav(container: AppContainer, initialScreen: Screen = Screen.Home) {
    var screen by remember { mutableStateOf(initialScreen) }
    var pendingSong by remember { mutableStateOf<Song?>(null) }

    BackHandler(enabled = screen != Screen.Home && pendingSong == null) {
        if (screen == Screen.Sing) container.player.stop()
        screen = Screen.Home
    }
    BackHandler(enabled = pendingSong != null) {
        pendingSong = null
    }

    Box(Modifier.fillMaxSize()) {
        when (screen) {
            Screen.Home -> HomeScreen(
                viewModel = remember { HomeViewModel(container) },
                onSearch = { screen = Screen.Search },
                onQueue = { screen = Screen.Queue },
                onSettings = { screen = Screen.Settings },
                onPlaySong = { song -> pendingSong = song },
                onContinue = { song, position ->
                    container.player.resumeContinue(song, position)
                    screen = Screen.Sing
                },
            )

            Screen.Search -> SearchScreen(
                viewModel = remember { SearchViewModel(container) },
                onBack = { screen = Screen.Home },
                onPlaySong = { song -> pendingSong = song },
            )

            Screen.Queue -> QueueScreen(
                viewModel = remember { QueueViewModel(container) },
                onBack = { screen = Screen.Home },
                onStartQueue = {
                    container.player.startQueue()
                    screen = Screen.Sing
                },
            )

            Screen.Settings -> SettingsScreen(
                viewModel = remember { SettingsViewModel(container) },
                onBack = { screen = Screen.Home },
            )

            Screen.Sing -> SingScreen(
                viewModel = remember { SingViewModel(container) },
                onExit = {
                    container.player.stop()
                    screen = Screen.Home
                },
            )
        }

        pendingSong?.let { song ->
            SongActionSheet(
                song = song,
                onDismiss = { pendingSong = null },
                onAddToQueue = {
                    container.scope.launch { container.queue.add(song.id) }
                    pendingSong = null
                },
                onPlayNow = {
                    container.player.playSong(song)
                    pendingSong = null
                    screen = Screen.Sing
                },
            )
        }
    }
}
