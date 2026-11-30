package com.boai.baktv.ui.screens.browse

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as columnItemsIndexed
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.browse.ArtistGroup
import com.boai.baktv.data.browse.CategoryKey
import com.boai.baktv.data.browse.LanguageCategory
import com.boai.baktv.data.browse.songsByArtist
import com.boai.baktv.data.browse.songsForCategory
import com.boai.baktv.data.browse.songsForLanguage
import com.boai.baktv.data.model.Song
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.GradientCover
import com.boai.baktv.ui.components.SongCard
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary

@Composable
fun ArtistListScreen(
    viewModel: BrowseViewModel,
    onBack: () -> Unit,
    onArtist: (String) -> Unit,
    initialFocusArtist: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val firstFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    var applied by remember { mutableStateOf(false) }
    LaunchedEffect(state.artists.isNotEmpty(), initialFocusArtist) {
        if (!applied && state.artists.isNotEmpty()) {
            applied = true
            val target = if (initialFocusArtist != null) returnFocus else firstFocus
            runCatching { target.requestFocus() }
        }
    }
    BrowseScaffold(title = "歌手点歌", subtitle = "${state.artists.size} 位歌手", onBack = onBack) {
        if (state.artists.isEmpty()) {
            EmptyHint("暂无歌手")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                columnItemsIndexed(state.artists, key = { _, group -> group.artist }) { index, group ->
                    ArtistRow(
                        group = group,
                        onArtist = onArtist,
                        focusRequester = when {
                            group.artist == initialFocusArtist -> returnFocus
                            index == 0 && initialFocusArtist == null -> firstFocus
                            else -> null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistRow(
    group: ArtistGroup,
    onArtist: (String) -> Unit,
    focusRequester: FocusRequester?,
) {
    FocusableSurface(
        onClick = { onArtist(group.artist) },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GradientCover(
                seed = group.artist,
                title = group.artist.take(1),
                modifier = Modifier.size(52.dp),
            )
            Spacer(Modifier.size(16.dp))
            Text(
                text = group.artist,
                style = MaterialTheme.typography.titleLarge,
                color = BaktvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${group.songs.size} 首",
                style = MaterialTheme.typography.bodyMedium,
                color = BaktvTextSecondary,
            )
        }
    }
}

@Composable
fun ArtistSongsScreen(
    artist: String,
    viewModel: BrowseViewModel,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val songs = remember(state.songs, artist) { songsByArtist(state.songs, artist) }
    BrowseScaffold(title = artist, subtitle = "${songs.size} 首", onBack = onBack) {
        SongGrid(
            songs = songs,
            onPlaySong = onPlaySong,
            emptyText = "该歌手暂无歌曲",
            favoriteIds = state.favoriteIds.toSet(),
        )
    }
}

@Composable
fun LanguageListScreen(
    viewModel: BrowseViewModel,
    onBack: () -> Unit,
    onLanguage: (LanguageCategory) -> Unit,
    initialFocusCategory: LanguageCategory? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val counts = remember(state.songs) {
        LanguageCategory.entries.associateWith { songsForLanguage(state.songs, it).size }
    }
    val firstEnabledIndex = LanguageCategory.entries.indexOfFirst { (counts[it] ?: 0) > 0 }
    val firstFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    var applied by remember { mutableStateOf(false) }
    LaunchedEffect(state.songs.isNotEmpty(), initialFocusCategory) {
        if (!applied && state.songs.isNotEmpty()) {
            applied = true
            val target = if (initialFocusCategory != null) returnFocus else firstFocus
            runCatching { target.requestFocus() }
        }
    }
    BrowseScaffold(title = "语种点歌", subtitle = "中文 / 英文 / 纯音乐 / 在线", onBack = onBack) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            columnItemsIndexed(LanguageCategory.entries, key = { _, category -> category.name }) { index, category ->
                val count = counts[category] ?: 0
                LanguageRow(
                    label = category.label,
                    count = count,
                    enabled = count > 0,
                    onClick = { onLanguage(category) },
                    focusRequester = when {
                        category == initialFocusCategory -> returnFocus
                        index == firstEnabledIndex && initialFocusCategory == null -> firstFocus
                        else -> null
                    },
                )
            }
        }
    }
}

@Composable
private fun LanguageRow(
    label: String,
    count: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
) {
    if (!enabled) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = BaktvTextSecondary.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$count 首",
                style = MaterialTheme.typography.bodyMedium,
                color = BaktvTextSecondary.copy(alpha = 0.5f),
            )
        }
        return
    }
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = BaktvTextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$count 首",
                style = MaterialTheme.typography.bodyMedium,
                color = BaktvTextSecondary,
            )
        }
    }
}

@Composable
fun LanguageSongsScreen(
    category: LanguageCategory,
    viewModel: BrowseViewModel,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val songs = remember(state.songs, category) { songsForLanguage(state.songs, category) }
    BrowseScaffold(title = category.label, subtitle = "${songs.size} 首", onBack = onBack) {
        SongGrid(
            songs = songs,
            onPlaySong = onPlaySong,
            emptyText = "该分类暂无歌曲",
            favoriteIds = state.favoriteIds.toSet(),
        )
    }
}

@Composable
fun CategorySongsScreen(
    key: CategoryKey,
    viewModel: BrowseViewModel,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val songs = remember(state.songs, key) { songsForCategory(state.songs, key) }
    val title = when (key) {
        CategoryKey.Newest -> "热歌新歌"
        CategoryKey.Local -> "本地媒体"
        CategoryKey.Online -> "在线曲库"
        CategoryKey.Builtin -> "内置金曲"
    }
    BrowseScaffold(title = title, subtitle = "${songs.size} 首", onBack = onBack) {
        SongGrid(
            songs = songs,
            onPlaySong = onPlaySong,
            emptyText = "该分类暂无歌曲",
            favoriteIds = state.favoriteIds.toSet(),
        )
    }
}

@Composable
fun FavoritesScreen(
    viewModel: BrowseViewModel,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val songs = remember(state.favoriteIds, state.songs) {
        val byId = state.songs.associateBy { it.id }
        state.favoriteIds.distinct().mapNotNull { byId[it] }
    }
    BrowseScaffold(title = "我的收藏", subtitle = "${songs.size} 首", onBack = onBack) {
        SongGrid(
            songs = songs,
            onPlaySong = onPlaySong,
            emptyText = "还没有收藏，按歌曲浮层的爱心加入",
            favoriteIds = state.favoriteIds.toSet(),
        )
    }
}

@Composable
private fun BrowseScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(horizontal = 32.dp, vertical = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = BaktvTextPrimary,
                )
                subtitle?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = BaktvTextSecondary,
                    )
                }
            }
            FocusableButton(label = "返回", onClick = onBack)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun SongGrid(
    songs: List<Song>,
    onPlaySong: (Song) -> Unit,
    emptyText: String,
    favoriteIds: Set<String> = emptySet(),
) {
    if (songs.isEmpty()) {
        EmptyHint(emptyText)
        return
    }
    val firstFocus = remember { FocusRequester() }
    var applied by remember { mutableStateOf(false) }
    LaunchedEffect(songs.isNotEmpty()) {
        if (!applied && songs.isNotEmpty()) {
            applied = true
            runCatching { firstFocus.requestFocus() }
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 260.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            SongCard(
                song = song,
                onClick = { onPlaySong(song) },
                focusRequester = if (index == 0) firstFocus else null,
                isFavorite = song.id in favoriteIds,
            )
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = BaktvTextSecondary,
        modifier = Modifier.padding(24.dp),
    )
}
