package com.boai.baktv.di

import android.content.Context
import com.boai.baktv.data.catalog.CatalogCache
import com.boai.baktv.data.catalog.CatalogRepository
import com.boai.baktv.data.catalog.HttpCatalogRemote
import com.boai.baktv.data.favorites.FavoritesRepository
import com.boai.baktv.data.local.AndroidMediaMetadataReader
import com.boai.baktv.data.local.ImportRepository
import com.boai.baktv.data.local.LocalLibraryRepository
import com.boai.baktv.data.local.UploadServer
import com.boai.baktv.data.ktv.KtvController
import com.boai.baktv.data.lyrics.DefaultLyricsProvider
import com.boai.baktv.data.lyrics.LyricsRepository
import com.boai.baktv.data.nas.NasRepository
import com.boai.baktv.data.nas.SftpNasClient
import com.boai.baktv.data.nas.WebDavClient
import com.boai.baktv.data.model.Catalog
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.MediaSpec
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.data.online.BilibiliSource
import com.boai.baktv.data.online.OnlineMediaHeaders
import com.boai.baktv.data.online.OnlineSearchRepository
import com.boai.baktv.data.queue.QueueRepository
import com.boai.baktv.data.remote.RemoteController
import com.boai.baktv.data.settings.SettingsRepository
import com.boai.baktv.data.settings.settingsDataStore
import com.boai.baktv.playback.EngineFactory
import com.boai.baktv.playback.SftpDataSource
import com.boai.baktv.playback.MediaPlayerEngine
import com.boai.baktv.playback.PlayerController
import com.boai.baktv.playback.synth.SynthPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 手动依赖容器：Application 启动时创建一次，贯穿单 Activity。
 * 启动后异步加载队列/本地曲库/在线目录；目录失败不影响内置与本地曲库。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val settings = SettingsRepository(appContext.settingsDataStore)
    val favorites = FavoritesRepository(appContext.settingsDataStore)
    val queue = QueueRepository(File(appContext.filesDir, "queue.json"), json)
    val localLibrary = LocalLibraryRepository(
        directory = File(appContext.filesDir, "songs"),
        reader = AndroidMediaMetadataReader(),
        json = json,
        indexFile = File(appContext.filesDir, "local-library.json"),
    )
    val lyrics = LyricsRepository(
        client = client,
        json = json,
        cacheFile = File(appContext.filesDir, "lyrics-cache.json"),
    )
    val importQueue = ImportRepository(
        client = client,
        library = localLibrary,
        scope = scope,
        cacheDir = File(appContext.cacheDir, "imports"),
    )
    val sftpNas = SftpNasClient(
        keyFile = File(appContext.filesDir, "nas_key.pem"),
    )
    val nas = NasRepository(
        settings = settings,
        dav = WebDavClient(client),
        json = json,
        indexFile = File(appContext.filesDir, "nas-library.json"),
        sftp = sftpNas,
        scope = scope,
    )
    val onlineSearch = OnlineSearchRepository(
        source = BilibiliSource(
            client = client.newBuilder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build(),
        ),
        json = json,
        file = File(appContext.filesDir, "online-discovered.json"),
    )
    val catalog = CatalogRepository(
        builtin = emptyList(),
        localSongs = localLibrary.songs,
        nasSongs = nas.songs,
        discoveredOnline = onlineSearch.songs,
        remote = HttpCatalogRemote(client, json),
        cache = CatalogCache(File(appContext.filesDir, "catalog.json"), json),
        settings = settings,
        seed = readAssetCatalog(),
        scope = scope,
    )

    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engineFactory = EngineFactory { song ->
        if (song.kind == MediaKind.SYNTH) {
            SynthPlayer(appContext)
        } else {
            MediaPlayerEngine(
                context = appContext,
                headerProvider = { url, songId ->
                    buildMap {
                        nas.authHeaderFor(url)?.let { put("Authorization", it) }
                        putAll(OnlineMediaHeaders.forRequest(url, songId))
                    }
                },
                sftpSourceFactory = { SftpDataSource(nas, sftpNas) },
            )
        }
    }

    val player = PlayerController(
        queue = queue,
        catalog = catalog,
        engineFactory = engineFactory,
        lyricsProvider = DefaultLyricsProvider(lyrics, nas),
        settings = settings,
        scope = playerScope,
        songResolver = { song ->
            if (song.source == SongSource.ONLINE && song.mediaUrl.isNullOrBlank()) {
                onlineSearch.resolve(song).getOrThrow()
            } else {
                song
            }
        },
    )

    private val specCacheFile = File(appContext.filesDir, "media-specs.json")

    /** 播放时识别到的歌曲技术规格缓存，列表可立即显示专业参数；持久化后重启仍保留标签。 */
    val mediaSpecCache = MutableStateFlow<Map<String, MediaSpec>>(emptyMap())

    val ktv = KtvController(queue, player, scope)

    val remote = RemoteController(
        context = appContext,
        catalog = catalog,
        queue = queue,
        player = player,
        ktv = ktv,
        nas = nas,
        imports = importQueue,
        onlineSearch = onlineSearch,
        settings = settings,
        scope = scope,
    )

    init {
        runCatching {
            if (specCacheFile.isFile) {
                mediaSpecCache.value = json.decodeFromString<Map<String, MediaSpec>>(specCacheFile.readText())
            }
        }
        scope.launch {
            queue.load()
            onlineSearch.load()
            localLibrary.load()
            nas.load()
            catalog.load()
            val nasConfig = settings.nasConfig.first()
            if (nasConfig.configured && nasConfig.autoScan) {
                launch { nas.scan(nasConfig) }
            }
            catalog.refreshIfStale()
        }
        scope.launch {
            player.uiState.collect { state ->
                val id = state.song?.id
                val spec = state.mediaSpec
                if (id != null && spec != null && mediaSpecCache.value[id] != spec) {
                    val updated = mediaSpecCache.value + (id to spec)
                    mediaSpecCache.value = updated
                    runCatching {
                        specCacheFile.writeText(json.encodeToString(updated))
                    }
                }
            }
        }
    }

    /** 每次进入设置页创建新的上传服务（新 token/端口），离开时 stop。 */
    fun newUploadServer(): UploadServer = UploadServer(localLibrary, lyrics)

    private fun readAssetCatalog(): Catalog? = runCatching {
        appContext.assets.open("catalog.json").bufferedReader().use { reader ->
            json.decodeFromString<Catalog>(reader.readText())
        }
    }.getOrNull()
}
