package com.boai.baktv.ui.phone

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.remote.DiscoveredTv
import com.boai.baktv.data.remote.RemoteDiscoveryClient
import com.boai.baktv.di.AppContainer
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta
import kotlinx.coroutines.launch

private const val PREFS = "phone_remote"
private const val KEY_URL = "tv_url"

/** 手机端：发现电视 → 内嵌手机点歌网页。电视端不需要登录/账号。 */
@Composable
fun PhoneRemoteApp(container: AppContainer) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var target by remember { mutableStateOf(prefs.getString(KEY_URL, null)) }

    if (target.isNullOrBlank()) {
        ConnectScreen(
            onConnected = { url ->
                prefs.edit().putString(KEY_URL, url).apply()
                target = url
            },
        )
    } else {
        RemoteWebScreen(
            url = target.orEmpty(),
            onDisconnect = {
                prefs.edit().remove(KEY_URL).apply()
                target = null
            },
        )
    }
}

@Composable
private fun ConnectScreen(onConnected: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var discovered by remember { mutableStateOf<List<DiscoveredTv>>(emptyList()) }
    var discovering by remember { mutableStateOf(true) }
    var address by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun discover() {
        discovered = emptyList()
        error = null
        discovering = true
        scope.launch {
            val result = runCatching { RemoteDiscoveryClient.discover() }.getOrDefault(emptyList())
            discovered = result
            discovering = false
            if (result.isEmpty()) error = "没有自动发现电视。确认手机与电视在同一 Wi-Fi，或在下面手动输入。"
        }
    }

    LaunchedEffect(Unit) { discover() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 30.dp),
    ) {
        Text("BAKTV", style = MaterialTheme.typography.displayMedium, color = NeonMagenta)
        Text("手机点歌台", fontSize = 15.sp, color = BaktvTextSecondary)
        Spacer(Modifier.height(22.dp))
        Text("连接客厅电视", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BaktvTextPrimary)
        Text(
            "电视打开 BAKTV 后，会自动广播。手机和电视连同一个 Wi-Fi 即可。",
            fontSize = 13.sp,
            color = BaktvTextSecondary,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(16.dp))

        if (discovering) {
            Text("正在查找电视…", fontSize = 14.sp, color = NeonCyan)
        } else if (discovered.isNotEmpty()) {
            discovered.forEach { tv ->
                FocusableSurface(
                    onClick = { onConnected(tv.url) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                    containerColor = BaktvSurface,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("📺", fontSize = 22.sp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(tv.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BaktvTextPrimary)
                            Text("${tv.ip}:${tv.port}", fontSize = 12.sp, color = BaktvTextSecondary)
                        }
                        Text("连接", fontSize = 14.sp, color = NeonMagenta)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        FocusableButton(label = if (discovering) "搜索中…" else "重新搜索", onClick = { discover() }, enabled = !discovering)

        Spacer(Modifier.height(28.dp))
        Text("手动连接", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BaktvTextPrimary)
        Text(
            "电视「设置 → 手机点歌」会显示 6 位配对码；也可以把电视上的完整地址粘贴到第一栏。",
            fontSize = 12.sp,
            color = BaktvTextSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(10.dp))
        InputField(label = "电视地址（IP 或完整网址）", value = address, onValueChange = { address = it })
        InputField(label = "配对码（6 位，可留空）", value = code, onValueChange = { code = it })
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, fontSize = 12.sp, color = BaktvGold)
        }
        Spacer(Modifier.height(10.dp))
        FocusableButton(
            label = "连接电视",
            onClick = {
                val url = buildUrl(address, code)
                if (url == null) {
                    error = "请输入电视 IP（例如 192.168.1.20）和配对码，或完整网址"
                } else {
                    onConnected(url)
                }
            },
        )
        Spacer(Modifier.height(26.dp))
        Text(
            "提示：手机也可以直接用浏览器打开电视上显示的网址，无需安装。",
            fontSize = 11.sp,
            color = BaktvTextSecondary,
        )
    }
}

private fun buildUrl(address: String, code: String): String? {
    val raw = address.trim()
    if (raw.isBlank()) return null
    if (raw.startsWith("http://") || raw.startsWith("https://")) {
        return raw.trimEnd('/') + "/"
    }
    if (code.trim().length < 4) return null
    return "http://${raw.trimEnd('/')}:8787/r/${code.trim()}/"
}

@Composable
private fun InputField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, fontSize = 11.sp, color = BaktvTextSecondary)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = BaktvTextPrimary, fontSize = 16.sp),
            modifier = Modifier
                .fillMaxWidth()
                .background(BaktvSurface, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp),
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun RemoteWebScreen(url: String, onDisconnect: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    var webView by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else activity?.finish()
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webView = null
        }
    }

    Column(Modifier.fillMaxSize().background(BaktvBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("BAKTV", fontSize = 18.sp, fontWeight = FontWeight.Black, color = NeonMagenta)
            Text(" 手机点歌", fontSize = 12.sp, color = BaktvTextSecondary)
            Spacer(Modifier.weight(1f))
            FocusableButton(label = "断开", onClick = onDisconnect)
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(AndroidColor.parseColor("#0b0d14"))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.textZoom = 100
                    webViewClient = WebViewClient()
                    loadUrl(url)
                    webView = this
                }
            },
        )
    }
}
