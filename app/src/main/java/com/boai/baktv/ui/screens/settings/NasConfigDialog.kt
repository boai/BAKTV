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
import com.boai.baktv.data.nas.NasConfig
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.TvKeyboard
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan

/** 电视端 NAS 配置表单：遥控器用屏幕键盘填 WebDAV 地址/账号/密码，保存后自动扫描。 */
@Composable
fun NasConfigDialog(
    initial: NasConfig,
    onSave: (baseUrl: String, username: String, password: String) -> String?,
    onDismiss: () -> Unit,
) {
    var url by remember { mutableStateOf(initial.baseUrl) }
    var user by remember { mutableStateOf(initial.username) }
    var pass by remember { mutableStateOf(initial.password) }
    var activeField by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val keyboardFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keyboardFocus.requestFocus() } }

    val save = {
        val message = onSave(url, user, pass)
        if (message == null) {
            onDismiss()
        } else {
            error = message
        }
        Unit
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.key == Key.Backspace) {
                        when (activeField) {
                            0 -> url = url.dropLast(1)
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
                                0 -> url += char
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
            Column(
                modifier = Modifier
                    .width(760.dp)
                    .background(BaktvSurface, RoundedCornerShape(22.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                Text("配置 NAS 曲库", fontSize = 26.sp, color = BaktvTextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "用遥控器点下方字段切换输入项，再按屏幕键盘输入。支持群晖/威联通/Nextcloud 的 WebDAV 地址。" +
                        " 也可以回设置页点「手机扫码配置」在手机上填。",
                    fontSize = 11.sp,
                    color = BaktvTextSecondary,
                )
                Spacer(Modifier.height(10.dp))

                NasField(
                    label = "NAS 地址",
                    value = url,
                    placeholder = "http://192.168.1.10:5005/music",
                    masked = false,
                    active = activeField == 0,
                    onClick = { activeField = 0 },
                )
                Spacer(Modifier.height(6.dp))
                NasField(
                    label = "用户名",
                    value = user,
                    placeholder = "可留空",
                    masked = false,
                    active = activeField == 1,
                    onClick = { activeField = 1 },
                )
                Spacer(Modifier.height(6.dp))
                NasField(
                    label = "密码",
                    value = pass,
                    placeholder = "可留空",
                    masked = true,
                    active = activeField == 2,
                    onClick = { activeField = 2 },
                )

                error?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(message, fontSize = 12.sp, color = BaktvGold)
                }
                Spacer(Modifier.height(8.dp))

                TvKeyboard(
                    onKey = { key ->
                        when (activeField) {
                            0 -> url += key
                            1 -> user += key
                            else -> pass += key
                        }
                        error = null
                    },
                    onBackspace = {
                        when (activeField) {
                            0 -> url = url.dropLast(1)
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FocusableButton("保存并扫描", onClick = save)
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
                                0 -> url = ""
                                1 -> user = ""
                                else -> pass = ""
                            }
                            error = null
                        },
                    )
                    FocusableButton("取消", onClick = onDismiss)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "正在输入：" + when (activeField) {
                            0 -> "NAS 地址"
                            1 -> "用户名"
                            else -> "密码"
                        },
                        fontSize = 12.sp,
                        color = NeonCyan,
                    )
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
