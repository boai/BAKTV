package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import com.boai.baktv.data.remote.RemoteServiceState
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.util.QrCode

/** 电视上的手机点歌二维码：扫码即用，不需要装 App。 */
@Composable
fun RemoteQrDialog(
    state: RemoteServiceState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { closeFocus.requestFocus() } }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(720.dp)
                    .background(BaktvSurface, RoundedCornerShape(22.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("手机点歌", fontSize = 30.sp, color = BaktvTextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "手机和电视连同一个 Wi-Fi，扫下面的码；也可以直接用浏览器打开网址。",
                    fontSize = 12.sp,
                    color = BaktvTextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                val url = state.url
                if (state.running && url != null) {
                    val matrix = remember(url) { runCatching { QrCode.matrix(url, 512) }.getOrNull() }
                    if (matrix != null) {
                        QrPanel(
                            matrix = matrix,
                            modifier = Modifier
                                .size(230.dp)
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(url, fontSize = 15.sp, color = NeonCyan)
                    Text(
                        "配对码：${state.token.orEmpty()}",
                        fontSize = 22.sp,
                        color = BaktvGold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                } else {
                    Text(
                        state.error ?: "手机点歌服务未启动",
                        fontSize = 14.sp,
                        color = if (state.error != null) BaktvGold else BaktvTextSecondary,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.running) {
                        FocusableButton("停止服务", onStop)
                    } else {
                        FocusableButton("启动服务", onStart)
                    }
                    Spacer(Modifier.width(4.dp))
                    FocusableButton(
                        label = "关闭",
                        onClick = onClose,
                        modifier = Modifier.focusRequester(closeFocus),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "手机即使不装 APK 也能点歌；装了 BAKTV 的手机版会同一局域网自动发现电视。",
                    fontSize = 11.sp,
                    color = BaktvTextSecondary,
                )
            }
        }
    }
}
