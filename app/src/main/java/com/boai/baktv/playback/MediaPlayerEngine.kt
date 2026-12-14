package com.boai.baktv.playback

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.boai.baktv.data.model.MediaSpec
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.codecLabel
import com.boai.baktv.data.model.SongSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Media3 播放引擎：在线 URL、NAS WebDAV 与本地文件共用。
 *
 * [headerProvider] 按请求地址与当前歌曲 id 提供请求头：
 * - NAS 主机才附加 Basic Auth，不会把 NAS 密码发给在线曲库；
 * - B 站在线视频附加浏览器 UA 与站内 Referer，否则 CDN 会返回 403。
 */
class MediaPlayerEngine(
    context: Context,
    private val headerProvider: (String, String?) -> Map<String, String> = { _, _ -> emptyMap() },
    private val sftpSourceFactory: (() -> DataSource)? = null,
) : PlaybackEngine {

    private val appContext = context.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackState())
    override val state = _state.asStateFlow()

    @Volatile
    private var currentSongId: String? = null

    @Volatile
    private var melodyEnabled: Boolean = true
    private val vocalProcessor = VocalSuppressProcessor()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request()
            val headers = headerProvider(request.url.toString(), currentSongId)
            val next = request.newBuilder()
            val hasUserAgent = headers.keys.any { it.equals("User-Agent", ignoreCase = true) }
            if (!hasUserAgent) next.header("User-Agent", "BAKTV/2.0 (Android TV)")
            headers.forEach { (name, value) -> next.header(name, value) }
            chain.proceed(next.build())
        }
        .build()

    private var player: ExoPlayer? = null
    private var pollJob: Job? = null
    private var audioGroups: List<Tracks.Group> = emptyList()
    private data class AudioOption(val group: Int, val track: Int, val label: String)
    private var audioOptions: List<AudioOption> = emptyList()

    val exoPlayer: ExoPlayer get() = ensurePlayer()

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val baseFactory = DefaultDataSource.Factory(appContext, OkHttpDataSource.Factory(httpClient))
        val dataSourceFactory = object : DataSource.Factory {
            override fun createDataSource(): DataSource {
                val base = baseFactory.createDataSource()
                return RoutingDataSource(base, sftpSourceFactory)
            }
        }
        val renderersFactory = object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(vocalProcessor))
                .build()
        }
        val exo = ExoPlayer.Builder(appContext, DefaultMediaSourceFactory(dataSourceFactory))
            .setRenderersFactory(renderersFactory)
            .build()
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val status = when (playbackState) {
                    Player.STATE_IDLE -> PlaybackStatus.IDLE
                    Player.STATE_BUFFERING -> PlaybackStatus.PREPARING
                    Player.STATE_READY -> PlaybackStatus.READY
                    Player.STATE_ENDED -> PlaybackStatus.ENDED
                    else -> PlaybackStatus.IDLE
                }
                val duration = exo.duration.coerceAtLeast(0L)
                _state.update { current ->
                    current.copy(
                        status = if (status == PlaybackStatus.READY && current.status == PlaybackStatus.PLAYING) {
                            PlaybackStatus.PLAYING
                        } else {
                            status
                        },
                        durationMs = if (duration > 0L) duration else current.durationMs,
                    )
                }
                if (playbackState == Player.STATE_READY) {
                    refreshAudioTracks(exo)
                    startPolling()
                }
                if (playbackState == Player.STATE_ENDED) stopPolling()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    _state.update { it.copy(status = PlaybackStatus.PLAYING) }
                    startPolling()
                } else if (_state.value.status == PlaybackStatus.PLAYING) {
                    if (exo.playbackState == Player.STATE_BUFFERING) {
                        _state.update { it.copy(status = PlaybackStatus.PREPARING) }
                    } else {
                        _state.update { it.copy(status = PlaybackStatus.PAUSED) }
                        stopPolling()
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshAudioTracks(exo, tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                stopPolling()
                _state.update {
                    it.copy(
                        status = PlaybackStatus.ERROR,
                        error = "播放失败：${error.message ?: "未知错误"}",
                    )
                }
            }
        })
        player = exo
        return exo
    }

    override suspend fun prepare(song: Song) {
        kotlinx.coroutines.withContext(Dispatchers.Main) {
            val exo = ensurePlayer()
            val uri = when {
                song.source == SongSource.LOCAL && !song.localPath.isNullOrBlank() ->
                    Uri.fromFile(File(song.localPath))
                !song.mediaUrl.isNullOrBlank() -> Uri.parse(song.mediaUrl)
                else -> throw IllegalArgumentException("缺少播放地址：${song.title}")
            }
            audioGroups = emptyList()
            audioOptions = emptyList()
            currentSongId = song.id
            _state.value = PlaybackState(
                song = song,
                status = PlaybackStatus.PREPARING,
                durationMs = (song.durationSec ?: 0) * 1000L,
                melodyEnabled = melodyEnabled,
            )
            exo.setMediaItem(MediaItem.fromUri(uri))
            exo.prepare()
        }
    }

    override fun play() {
        mainScope.launch { ensurePlayer().play() }
    }

    override fun pause() {
        mainScope.launch { player?.pause() }
    }

    override fun seekTo(positionMs: Long) {
        mainScope.launch { player?.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    override fun setMelodyEnabled(enabled: Boolean) {
        melodyEnabled = enabled
        // 单音轨媒体切到伴唱时对中置人声做消除；多音轨视频走下面的 selectAudioTrack。
        vocalProcessor.suppressed = !enabled
        _state.update { it.copy(melodyEnabled = enabled) }
    }

    override fun audioTracks(): List<String> = audioOptions.map { it.label }

    override fun selectAudioTrack(index: Int) {
        val option = audioOptions.getOrNull(index) ?: return
        val group = audioGroups.getOrNull(option.group) ?: return
        mainScope.launch {
            val exo = ensurePlayer()
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.track))
                .build()
            _state.update { it.copy(audioTrackIndex = index) }
        }
    }

    private fun refreshAudioTracks(exo: ExoPlayer, tracks: Tracks = exo.currentTracks) {
        audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
        val options = buildList {
            audioGroups.forEachIndexed { groupIndex, group ->
                for (trackIndex in 0 until group.length) {
                    val format = runCatching { group.getTrackFormat(trackIndex) }.getOrNull()
                    val label = format?.label?.takeIf { it.isNotBlank() }
                        ?: format?.language?.takeIf { it.isNotBlank() }
                        ?: if (group.length > 1) "音轨 ${trackIndex + 1}" else "音轨 ${groupIndex + 1}"
                    add(AudioOption(groupIndex, trackIndex, label))
                }
            }
        }
        audioOptions = options
        val spec = extractMediaSpec(tracks)
        _state.update { current ->
            current.copy(
                audioTracks = options.map { it.label },
                audioTrackIndex = current.audioTrackIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
                mediaSpec = spec ?: current.mediaSpec,
            )
        }
    }

    private fun extractMediaSpec(tracks: Tracks): MediaSpec? {
        val audioFormat = tracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.length > 0 }
            ?.let { group -> runCatching { group.getTrackFormat(0) }.getOrNull() }
        val videoFormat = tracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }
            ?.let { group -> runCatching { group.getTrackFormat(0) }.getOrNull() }
        if (audioFormat == null && videoFormat == null) return null
        val audioCodec = codecLabel(audioFormat?.sampleMimeType)
        val bitrate = audioFormat?.let {
            listOf(it.bitrate, it.averageBitrate, it.peakBitrate).firstOrNull { b -> b > 0 }
        }
        val bitDepth = when {
            audioFormat == null -> null
            audioFormat.pcmEncoding == C.ENCODING_PCM_24BIT -> 24
            audioFormat.pcmEncoding == C.ENCODING_PCM_32BIT || audioFormat.pcmEncoding == C.ENCODING_PCM_FLOAT -> 32
            audioFormat.pcmEncoding == C.ENCODING_PCM_8BIT -> 8
            audioCodec == "FLAC" -> flacBitDepth(audioFormat.initializationData)
            else -> 16
        }
        return MediaSpec(
            audioCodec = audioCodec,
            audioBitrateKbps = bitrate?.let { (it / 1000).takeIf { kbps -> kbps > 0 } },
            sampleRateHz = audioFormat?.sampleRate?.takeIf { it > 0 },
            bitDepth = bitDepth,
            channels = audioFormat?.channelCount?.takeIf { it > 0 },
            videoCodec = codecLabel(videoFormat?.sampleMimeType),
            width = videoFormat?.width?.takeIf { it > 0 },
            height = videoFormat?.height?.takeIf { it > 0 },
            frameRate = videoFormat?.frameRate?.takeIf { it > 0.1f },
        )
    }

    private fun flacBitDepth(data: List<ByteArray>): Int? {
        val bytes = data.firstOrNull() ?: return null
        val offset = when {
            bytes.size >= 42 && bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() -> 8
            bytes.size >= 34 -> 0
            else -> return null
        }
        if (offset + 14 > bytes.size) return null
        val b12 = bytes[offset + 12].toInt() and 0xFF
        val b13 = bytes[offset + 13].toInt() and 0xFF
        val bits = (((b12 and 0x01) shl 4) or (b13 shr 4)) + 1
        return bits.takeIf { it in 4..32 }
    }

    override fun release() {
        stopPolling()
        currentSongId = null
        val exo = player
        player = null
        if (Looper.myLooper() == Looper.getMainLooper()) {
            exo?.release()
        } else {
            mainScope.launch { exo?.release() }
        }
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = mainScope.launch {
            while (isActive) {
                player?.let { exo ->
                    val duration = exo.duration.coerceAtLeast(0L)
                    val position = exo.currentPosition.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            positionMs = position,
                            durationMs = if (duration > 0L) duration else it.durationMs,
                        )
                    }
                }
                delay(200L)
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }
}

/** 按 URI 协议分流：http/本地走 OkHttp/默认数据源，sftp:// 走局域网 NAS 数据源。 */
private class RoutingDataSource(
    private val base: DataSource,
    private val sftpSourceFactory: (() -> DataSource)?,
) : DataSource {

    private val listeners = mutableListOf<TransferListener>()
    private var delegate: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
        base.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        val target = if (dataSpec.uri.scheme.equals("sftp", ignoreCase = true) && sftpSourceFactory != null) {
            sftpSourceFactory.invoke().also { source ->
                listeners.forEach { source.addTransferListener(it) }
            }
        } else {
            base
        }
        delegate = target
        return target.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        delegate?.read(buffer, offset, length) ?: -1

    override fun getUri(): Uri? = delegate?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        delegate?.responseHeaders ?: emptyMap()

    override fun close() {
        val current = delegate
        delegate = null
        if (current != null && current !== base) runCatching { current.close() }
        runCatching { base.close() }
    }
}
