package com.boai.baktv.ui.screens.settings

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.remote.RemoteServiceState
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.QrPanel
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta
import com.boai.baktv.util.QrCode
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 设置：NAS 配置、曲库更新、本地导入/上传服务、默认播放模式、关于。 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenRemote: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refreshFocus = remember { FocusRequester() }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmClearNas by remember { mutableStateOf(false) }
    var showNasConfig by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    if (showNasConfig) {
        NasConfigDialog(
            initial = state.nasConfig,
            onSave = viewModel::saveNasConfig,
            onListFolders = viewModel::listNasFolders,
            onDismiss = { showNasConfig = false },
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.stopUploadServer()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopUploadServer()
        }
    }
    LaunchedEffect(Unit) {
        runCatching { refreshFocus.requestFocus() }
    }
    LaunchedEffect(confirmClear) {
        if (confirmClear) {
            delay(3_000L)
            confirmClear = false
        }
    }
    LaunchedEffect(confirmClearNas) {
        if (confirmClearNas) {
            delay(3_000L)
            confirmClearNas = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "设置",
                    style = MaterialTheme.typography.headlineLarge,
                    color = BaktvTextPrimary,
                )
                Text(
                    text = "曲库、本地导入与播放",
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                )
            }
            FocusableButton("返回", onBack)
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item("nas") {
                NasSection(
                    state = state,
                    focusRequester = refreshFocus,
                    onConfigure = { showNasConfig = true },
                    onOpenRemote = onOpenRemote,
                    onScan = viewModel::scanNas,
                    onToggleAuto = viewModel::toggleNasAutoScan,
                    clearArmed = confirmClearNas,
                    onClear = {
                        if (confirmClearNas) {
                            viewModel.clearNas()
                            confirmClearNas = false
                        } else {
                            confirmClearNas = true
                        }
                    },
                )
            }
            item("remote") {
                RemoteSection(
                    remote = state.remote,
                    onStart = viewModel::startRemote,
                    onStop = viewModel::stopRemote,
                )
            }
            item("catalog") {
                CatalogSection(
                    state = state,
                    onRefresh = viewModel::refreshCatalog,
                    onToggleAutoCheck = viewModel::toggleAutoCheck,
                    onClearOverride = viewModel::clearCatalogUrlOverride,
                )
            }
            item("local") {
                LocalSection(
                    state = state,
                    confirmClear = confirmClear,
                    onStartServer = viewModel::startUploadServer,
                    onStopServer = viewModel::stopUploadServer,
                    onDeleteLocal = viewModel::deleteLocal,
                    onClearLocal = {
                        if (confirmClear) {
                            viewModel.clearLocal()
                            confirmClear = false
                        } else {
                            confirmClear = true
                        }
                    },
                )
            }
            item("play") {
                PlaySection(state = state, onToggleDefaultMelody = viewModel::toggleDefaultMelody)
            }
            item("about") {
                AboutSection()
            }
        }
    }
}

@Composable
private fun NasSection(
    state: SettingsUiState,
    focusRequester: FocusRequester,
    onConfigure: () -> Unit,
    onOpenRemote: () -> Unit,
    onScan: () -> Unit,
    onToggleAuto: () -> Unit,
    clearArmed: Boolean,
    onClear: () -> Unit,
) {
    SectionTitle("NAS 曲库")
    val nas = state.nasStatus
    val statusText = when {
        nas.scanning -> "正在扫描：${nas.directories} 个目录，已发现 ${nas.found} 首"
        nas.probing -> "已识别 ${nas.found} 首 · 正在读取歌曲时长 ${nas.probeDone}/${nas.probeTotal}"
        nas.error != null -> "扫描失败：${nas.error}"
        nas.found > 0 -> "已识别 ${nas.found} 首" + (formatScanTime(nas.scannedAt)?.let { " · $it" } ?: "")
        state.nasConfig.configured -> "已配置 ${state.nasConfig.displayHost()}，尚未扫描"
        else -> "未配置。点下面「配置 NAS」用遥控器填写，或「手机扫码配置」在手机上填。"
    }
    Text(statusText, fontSize = 13.sp, color = if (nas.error != null) BaktvGold else BaktvTextSecondary)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FocusableButton(
            label = if (state.nasConfig.configured) "修改 NAS 配置" else "配置 NAS",
            onClick = onConfigure,
            modifier = Modifier.focusRequester(focusRequester),
        )
        FocusableButton("手机扫码配置", onClick = onOpenRemote)
        FocusableButton(
            label = if (nas.scanning) "扫描中…" else "重新扫描",
            onClick = onScan,
            enabled = state.nasConfig.configured && !nas.scanning,
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FocusableButton(
            label = "自动扫描：${if (state.nasConfig.autoScan) "开" else "关"}",
            onClick = onToggleAuto,
            enabled = state.nasConfig.configured,
        )
        FocusableButton(
            label = if (clearArmed) "再按一次清除 NAS" else "清除 NAS",
            onClick = onClear,
            enabled = state.nasConfig.configured,
        )
    }
    Spacer(Modifier.height(6.dp))
    Text(
        "电视端：点「配置 NAS」填局域网 NAS 地址和用户名（密码可留空，使用已配置的 SSH 密钥），再点「浏览文件夹」选择曲库目录并保存。" +
            " 手机端：点「手机扫码配置」→ 手机页面底部「曲库/NAS」。不需要 WebDAV。",
        fontSize = 11.sp,
        color = BaktvTextSecondary,
    )
    if (nas.error != null) {
        Text(nas.error, fontSize = 11.sp, color = BaktvGold)
    }
}

@Composable
private fun RemoteSection(
    remote: RemoteServiceState,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    SectionTitle("手机点歌")
    if (remote.running && remote.url != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val matrix = remember(remote.url) { runCatching { QrCode.matrix(remote.url, 512) }.getOrNull() }
            if (matrix != null) {
                QrPanel(
                    matrix = matrix,
                    modifier = Modifier
                        .size(120.dp)
                        .background(Color.White, RoundedCornerShape(10.dp))
                        .padding(7.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("手机扫码即可点歌", fontSize = 13.sp, color = NeonCyan)
                Text(remote.url, fontSize = 12.sp, color = BaktvTextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("配对码 ${remote.token.orEmpty()}", fontSize = 12.sp, color = BaktvGold)
                Spacer(Modifier.height(6.dp))
                FocusableButton("停止手机点歌服务", onStop)
            }
        }
    } else {
        Text(remote.error ?: "未启动。启动后手机扫码即可点歌，无需安装 App。", fontSize = 13.sp, color = if (remote.error != null) BaktvGold else BaktvTextSecondary)
        Spacer(Modifier.height(8.dp))
        FocusableButton("启动手机点歌服务", onStart)
    }
    Spacer(Modifier.height(6.dp))
    Text(
        "手机与电视同一 Wi-Fi；装了 BAKTV 手机版会自动发现电视。网页端也可配置 NAS、点歌、切歌。",
        fontSize = 11.sp,
        color = BaktvTextSecondary,
    )
}

@Composable
private fun CatalogSection(
    state: SettingsUiState,
    onRefresh: () -> Unit,
    onToggleAutoCheck: () -> Unit,
    onClearOverride: () -> Unit,
) {
    SectionTitle("曲库")
    val status = state.catalogStatus
    val statusText = when {
        status.isUpdating -> "正在检查更新…"
        status.error != null -> "更新失败：${status.error}"
        status.version > 0 -> buildString {
            append("v").append(status.version)
            status.updatedAt?.take(10)?.let { append(" · ").append(it) }
            append(" · ").append(status.count).append(" 首")
        }
        else -> "尚未获取在线曲库"
    }
    Text(statusText, style = MaterialTheme.typography.bodyMedium, color = if (status.error != null) BaktvGold else BaktvTextSecondary)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FocusableButton(
            label = "检查更新",
            onClick = onRefresh,
        )
        FocusableButton(
            label = "自动检查：${if (state.autoCheck) "开" else "关"}",
            onClick = onToggleAutoCheck,
        )
    }
    if (status.error != null) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = "提示：在线曲库需要仓库公开且电视网络可访问 GitHub；播放 Archive 曲目需要代理。",
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
    }
    state.catalogUrlOverride?.let { overrideUrl ->
        Spacer(Modifier.height(6.dp))
        Text(
            text = "当前使用自定义目录（调试）：$overrideUrl",
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FocusableButton("清除目录覆盖", onClearOverride)
    }
}

@Composable
private fun LocalSection(
    state: SettingsUiState,
    confirmClear: Boolean,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onDeleteLocal: (String) -> Unit,
    onClearLocal: () -> Unit,
) {
    SectionTitle("本地曲库")
    val fallbackFocus = remember { FocusRequester() }
    var previousLocalCount by remember { mutableIntStateOf(state.localCount) }
    LaunchedEffect(state.localCount) {
        if (state.localCount < previousLocalCount) {
            runCatching { fallbackFocus.requestFocus() }
        }
        previousLocalCount = state.localCount
    }
    Text(
        text = "${state.localCount} 首 · 占用 ${formatBytes(state.localBytes)}",
        style = MaterialTheme.typography.bodyMedium,
        color = BaktvTextSecondary,
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FocusableButton(
            label = if (state.upload.running) "停止上传服务" else "开启上传服务",
            onClick = if (state.upload.running) onStopServer else onStartServer,
            modifier = Modifier.focusRequester(fallbackFocus),
        )
        FocusableButton(
            label = if (confirmClear) "再按一次清空" else "清空本地曲库",
            onClick = onClearLocal,
        )
    }

    state.upload.error?.let { message ->
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodySmall, color = BaktvGold)
    }

    val uploadUrl = state.upload.url
    if (state.upload.running && uploadUrl != null) {
        val matrix = remember(uploadUrl) { QrCode.matrix(uploadUrl, 512) }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            QrPanel(
                matrix = matrix,
                modifier = Modifier
                    .size(140.dp)
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .padding(8.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text("手机/电脑扫码或访问：", style = MaterialTheme.typography.bodySmall, color = BaktvTextSecondary)
                Text(
                    text = uploadUrl,
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "手机与电视需在同一 Wi-Fi；离开本页会自动停止服务。",
                    style = MaterialTheme.typography.bodySmall,
                    color = BaktvTextSecondary,
                )
            }
        }
    } else {
        Spacer(Modifier.height(6.dp))
        Text(
            text = "开启后，手机/电脑可上传音频/MV 与 LRC；文件名建议「歌手 - 歌名」。",
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
    }

    if (state.localSongs.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text("已导入：", style = MaterialTheme.typography.bodySmall, color = BaktvTextSecondary)
        state.localSongs.take(8).forEach { song ->
            LocalSongRow(song, onDelete = { onDeleteLocal(song.id) })
        }
        if (state.localSongs.size > 8) {
            Text(
                text = "共 ${state.localSongs.size} 首，更多请在上传页管理。",
                style = MaterialTheme.typography.bodySmall,
                color = BaktvTextSecondary,
            )
        }
    }
}

@Composable
private fun LocalSongRow(song: Song, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(BaktvSurface, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                color = BaktvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = BaktvTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FocusableButton("删除", onDelete)
    }
}

@Composable
private fun PlaySection(state: SettingsUiState, onToggleDefaultMelody: () -> Unit) {
    SectionTitle("播放")
    Text(
        text = "默认模式：${if (state.defaultMelody) "原唱" else "伴唱"}",
        style = MaterialTheme.typography.bodyMedium,
        color = BaktvTextSecondary,
    )
    Spacer(Modifier.height(8.dp))
    FocusableButton(
        label = if (state.defaultMelody) "默认切到伴唱" else "默认切到原唱",
        onClick = onToggleDefaultMelody,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "演唱页可随时切换原唱/伴唱：多音轨 MV 切换音轨，单音轨 MV/音频做中置人声消音。",
        style = MaterialTheme.typography.bodySmall,
        color = BaktvTextSecondary,
    )
}

@Composable
private fun AboutSection() {
    SectionTitle("关于")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("BAKTV 2.0.0 · 电视 + 手机 + NAS 点歌", style = MaterialTheme.typography.bodyMedium, color = BaktvTextPrimary)
        Text(
            "在线曲库仅收录 PD / CC0 / CC BY / CC BY-SA，并展示来源与许可。",
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
        Text(
            "本地导入内容由用户自行负责版权；应用只做播放与局域网传输。",
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
        Text(
            "在线目录地址：raw.githubusercontent.com/boai/BAKTV（仓库需公开）。",
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
        Text(
            "https://github.com/boai/BAKTV",
            style = MaterialTheme.typography.bodySmall,
            color = NeonMagenta,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = BaktvTextPrimary,
    )
    Spacer(Modifier.height(6.dp))
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes.toDouble() / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes.toDouble() / 1024.0)
    else -> "$bytes B"
}

private val scanTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun formatScanTime(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return runCatching {
        LocalDateTime.ofInstant(Instant.parse(iso), ZoneId.systemDefault()).format(scanTimeFormatter)
    }.getOrElse {
        iso.take(16).replace("T", " ")
    }
}
