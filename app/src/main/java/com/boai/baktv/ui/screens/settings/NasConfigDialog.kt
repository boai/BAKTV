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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import com.boai.baktv.data.nas.DavEntry
import com.boai.baktv.data.nas.NasConfig
import com.boai.baktv.data.nas.SftpLocation
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.TvKeyboard
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan

private data class PickerState(
    val host: String,
    val username: String,
    val password: String,
    val currentPath: String,
)

/**
 * 电视端 NAS 配置表单：直接使用局域网 NAS 地址（IP/主机名）+ 用户名 + 密码（可留空用已配置密钥），
 * 点「浏览文件夹」在 NAS 上逐级选择曲库目录，不涉及 WebDAV。
 */
@Composable
fun NasConfigDialog(
    initial: NasConfig,
    onSave: (host: String, folderPath: String, username: String, password: String) -> String?,
    onListFolders: suspend (
        host: String,
        username: String,
        password: String,
        folderPath: String,
    ) -> Result<List<DavEntry>>,
    onDismiss: () -> Unit,
) {
    var host by remember { mutableStateOf(if (initial.isSftp) initial.sftpHost else "") }
    var folderPath by remember { mutableStateOf(if (initial.isSftp) initial.sftpPath else "") }
    var user by remember { mutableStateOf(initial.username) }
    var pass by remember { mutableStateOf(initial.password) }
    var activeField by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf<PickerState?>(null) }
    var folderEntries by remember { mutableStateOf<List<DavEntry>>(emptyList()) }
    var folderLoading by remember { mutableStateOf(false) }
    var folderError by remember { mutableStateOf<String?>(null) }
    val keyboardFocus = remember { FocusRequester() }
    val pickerFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { keyboardFocus.requestFocus() } }
    LaunchedEffect(picker != null) {
        if (picker != null) {
            runCatching { pickerFocus.requestFocus() }
        } else {
            runCatching { keyboardFocus.requestFocus() }
        }
    }
    LaunchedEffect(picker?.currentPath) {
        val target = picker ?: return@LaunchedEffect
        folderLoading = true
        folderError = null
        folderEntries = emptyList()
        val result = onListFolders(target.host, target.username, target.password, target.currentPath)
        if (picker != target) return@LaunchedEffect
        result.onSuccess { entries ->
            folderEntries = entries
            folderLoading = false
        }.onFailure { failure ->
            folderError = "读取文件夹失败：${failure.message ?: "未知错误"}"
            folderLoading = false
        }
    }

    val save = {
        val message = onSave(host, folderPath, user, pass)
        if (message == null) {
            onDismiss()
        } else {
            error = message
        }
        Unit
    }

    val startBrowse = {
        val cleanHost = host.trim().removePrefix("sftp://").substringBefore('/').trim()
        when {
            cleanHost.isEmpty() -> error = "请输入 NAS 局域网地址，例如 192.168.1.25"
            user.trim().isEmpty() -> error = "请输入 NAS 用户名"
            else -> {
                error = null
                folderEntries = emptyList()
                folderError = null
                picker = PickerState(
                    host = cleanHost,
                    username = user.trim(),
                    password = pass,
                    currentPath = folderPath.ifBlank { "/" },
                )
            }
        }
        Unit
    }

    Dialog(
        onDismissRequest = {
            // 文件夹选择时按返回键回到配置表单，而不是直接关闭整个配置弹窗。
            if (picker != null) picker = null else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .onPreviewKeyEvent { event ->
                    if (picker != null) return@onPreviewKeyEvent false
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.key == Key.Backspace) {
                        when (activeField) {
                            0 -> host = host.dropLast(1)
                            1 -> user = user.dropLast(1)
                            else -> pass = pass.dropLast(1)
                        }
                        error = null
                        true
                    } else {
                        val code = event.utf16CodePoint
                        if (code >= 32 && code != 127 && code != '\n'.code && code != '\r'.code) {
                            val char = String(Character.toChars(code))
                            when (activeField) {
                                0 -> host += char
                                1 -> user += char
                                else -> pass += char
                            }
                            error = null
                            true
                        } else {
                            false
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val activePicker = picker
            if (activePicker != null) {
                FolderPickerContent(
                    picker = activePicker,
                    entries = folderEntries,
                    loading = folderLoading,
                    error = folderError,
                    selectFocus = pickerFocus,
                    onOpen = { entry ->
                        val nextPath = SftpLocation.parse(entry.url)?.second
                            ?: SftpLocation.join(activePicker.currentPath, entry.name)
                        picker = activePicker.copy(currentPath = nextPath)
                    },
                    onUp = {
                        SftpLocation.parentPath(activePicker.currentPath)?.let { parent ->
                            picker = activePicker.copy(currentPath = parent)
                        }
                    },
                    onSelect = {
                        folderPath = activePicker.currentPath
                        error = null
                        picker = null
                    },
                    onBack = { picker = null },
                )
            } else {
                Column(
                    modifier = Modifier
                        .width(820.dp)
                        .background(BaktvSurface, RoundedCornerShape(22.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                ) {
                    Text("配置 NAS 曲库", fontSize = 26.sp, color = BaktvTextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "直接连接局域网 NAS（SSH/SFTP）：填 NAS 地址和用户名（密码可留空，使用已配置的 SSH 密钥），" +
                            "再点「浏览文件夹」选择曲库目录。",
                        fontSize = 11.sp,
                        color = BaktvTextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))

                    NasField(
                        label = "NAS 地址",
                        value = host,
                        placeholder = "192.168.1.25",
                        masked = false,
                        active = activeField == 0,
                        onClick = { activeField = 0 },
                    )
                    Spacer(Modifier.height(6.dp))
                    NasField(
                        label = "用户名",
                        value = user,
                        placeholder = "如 boai",
                        masked = false,
                        active = activeField == 1,
                        onClick = { activeField = 1 },
                    )
                    Spacer(Modifier.height(6.dp))
                    NasField(
                        label = "密码",
                        value = pass,
                        placeholder = "可留空（使用已配置的 SSH 密钥）",
                        masked = true,
                        active = activeField == 2,
                        onClick = { activeField = 2 },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "NAS 文件夹：" + folderPath.ifBlank { "未选择（点「浏览文件夹」选择）" },
                        fontSize = 12.sp,
                        color = if (folderPath.isBlank()) BaktvGold else NeonCyan,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    error?.let { message ->
                        Spacer(Modifier.height(6.dp))
                        Text(message, fontSize = 12.sp, color = BaktvGold)
                    }
                    Spacer(Modifier.height(8.dp))

                    TvKeyboard(
                        onKey = { key ->
                            when (activeField) {
                                0 -> host += key
                                1 -> user += key
                                else -> pass += key
                            }
                            error = null
                        },
                        onBackspace = {
                            when (activeField) {
                                0 -> host = host.dropLast(1)
                                1 -> user = user.dropLast(1)
                                else -> pass = pass.dropLast(1)
                            }
                            error = null
                        },
                        onConfirm = { save() },
                        firstFocusRequester = keyboardFocus,
                        showSymbols = true,
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FocusableButton("保存并扫描", onClick = save)
                        FocusableButton("浏览文件夹", onClick = startBrowse)
                        FocusableButton(
                            "下个字段：" + when ((activeField + 1) % 3) {
                                0 -> "地址"
                                1 -> "用户名"
                                else -> "密码"
                            },
                            onClick = {
                                activeField = (activeField + 1) % 3
                                error = null
                            },
                        )
                        FocusableButton(
                            "清空字段",
                            onClick = {
                                when (activeField) {
                                    0 -> host = ""
                                    1 -> user = ""
                                    else -> pass = ""
                                }
                                error = null
                            },
                        )
                        FocusableButton("取消", onClick = onDismiss)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "输入：" + when (activeField) {
                                0 -> "地址"
                                1 -> "用户名"
                                else -> "密码"
                            },
                            fontSize = 11.sp,
                            color = NeonCyan,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPickerContent(
    picker: PickerState,
    entries: List<DavEntry>,
    loading: Boolean,
    error: String?,
    selectFocus: FocusRequester,
    onOpen: (DavEntry) -> Unit,
    onUp: () -> Unit,
    onSelect: () -> Unit,
    onBack: () -> Unit,
) {
    val parent = remember(picker.currentPath) { SftpLocation.parentPath(picker.currentPath) }
    Column(
        modifier = Modifier
            .width(820.dp)
            .background(BaktvSurface, RoundedCornerShape(22.dp))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Text("选择 NAS 文件夹", fontSize = 26.sp, color = BaktvTextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "NAS：${picker.host} · 账号：${picker.username.ifBlank { "（无用户名）" }}。点文件夹进入下一级；选好后点「选择当前文件夹」。",
            fontSize = 11.sp,
            color = BaktvTextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "当前文件夹：${picker.currentPath}",
            fontSize = 12.sp,
            color = NeonCyan,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FocusableButton(
                label = "选择当前文件夹",
                onClick = onSelect,
                modifier = Modifier.focusRequester(selectFocus),
            )
            FocusableButton(
                label = "上一级",
                onClick = onUp,
                enabled = parent != null,
            )
            FocusableButton(label = "返回配置", onClick = onBack)
            Spacer(Modifier.weight(1f))
            Text(
                if (loading) "正在读取…" else "共 ${entries.size} 个文件夹",
                fontSize = 12.sp,
                color = BaktvTextSecondary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(330.dp)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("正在读取文件夹…", fontSize = 14.sp, color = BaktvTextSecondary)
                }
                error != null -> Text(error, fontSize = 13.sp, color = BaktvGold)
                entries.isEmpty() -> Text(
                    "这个文件夹下没有子文件夹。可以点「选择当前文件夹」，或点「上一级」换个目录。",
                    fontSize = 13.sp,
                    color = BaktvTextSecondary,
                )
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    itemsIndexed(entries, key = { _, entry -> entry.url }) { _, entry ->
                        FocusableSurface(
                            onClick = { onOpen(entry) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            containerColor = Color.White.copy(alpha = 0.04f),
                            focusedColor = NeonCyan.copy(alpha = 0.22f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("📁", fontSize = 16.sp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = entry.name,
                                    fontSize = 15.sp,
                                    color = BaktvTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("进入 ›", fontSize = 11.sp, color = BaktvTextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NasField(
    label: String,
    value: String,
    placeholder: String,
    masked: Boolean,
    active: Boolean,
    onClick: () -> Unit,
) {
    val shown = when {
        value.isEmpty() -> placeholder
        masked -> "•".repeat(value.length.coerceAtMost(24))
        else -> value
    }
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        containerColor = if (active) NeonCyan.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.04f),
        focusedColor = NeonCyan.copy(alpha = 0.22f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (active) "● $label" else label,
                fontSize = 11.sp,
                color = if (active) NeonCyan else BaktvTextSecondary,
                modifier = Modifier.width(84.dp),
            )
            Text(
                text = shown,
                fontSize = 14.sp,
                color = if (value.isEmpty()) BaktvTextSecondary else BaktvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
