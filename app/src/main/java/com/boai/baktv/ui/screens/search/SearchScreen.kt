package com.boai.baktv.ui.screens.search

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.SongTable
import com.boai.baktv.ui.components.TvKeyboard
import com.boai.baktv.ui.screens.online.OnlineBrowse
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** 搜索点歌：上方实时结果、下方屏幕键盘，并内置热门搜索；点歌后按钮实时显示「已点 ✓」。 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onEnqueue: (Song) -> Unit,
    queueCount: Int = 0,
    onOpenQueue: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyboardFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { keyboardFocus.requestFocus() }
    }

    val confirm = {
        if (state.results.isNotEmpty()) runCatching { resultsFocus.requestFocus() }
        Unit
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = event.utf16CodePoint
                when {
                    code in 'a'.code..'z'.code ||
                        code in 'A'.code..'Z'.code ||
                        code in '0'.code..'9'.code -> {
                        viewModel.append(code.toChar().lowercaseChar().toString())
                        true
                    }
                    event.key == Key.Backspace -> {
                        viewModel.backspace()
                        true
                    }
                    event.key == Key.Spacebar -> {
                        viewModel.append(" ")
                        true
                    }
                    else -> false
                }
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("搜索点歌", fontSize = 22.sp, fontWeight = FontWeight.Black, color = BaktvTextPrimary)
            Spacer(Modifier.padding(horizontal = 5.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .background(BaktvSurface, RoundedCornerShape(10.dp))
                    .border(1.dp, NeonMagenta.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = state.query.ifBlank { "输入歌名 / 歌手 / 拼音（如 qingtian） / 5 位编号" },
                    fontSize = 14.sp,
                    color = if (state.query.isBlank()) BaktvTextSecondary else BaktvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.padding(horizontal = 3.dp))
            FocusableButton("清空", onClick = viewModel::clear)
            Spacer(Modifier.padding(horizontal = 2.dp))
            FocusableButton("已点 ($queueCount)", onClick = onOpenQueue)
            Spacer(Modifier.padding(horizontal = 2.dp))
            FocusableButton("返回", onClick = onBack)
        }

        Spacer(Modifier.height(7.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("热门：", fontSize = 11.sp, color = BaktvTextSecondary)
            OnlineBrowse.HOT_QUERIES.take(6).forEach { term ->
                val selected = state.query.trim() == term
                FocusableSurface(
                    onClick = { viewModel.setQuery(term) },
                    shape = RoundedCornerShape(999.dp),
                    containerColor = if (selected) NeonCyan.copy(alpha = 0.18f) else BaktvSurface.copy(alpha = 0.7f),
                    focusedColor = NeonCyan.copy(alpha = 0.30f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        term,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) NeonCyan else BaktvTextPrimary,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${state.results.size} 个结果", fontSize = 11.sp, color = BaktvTextSecondary)
            if (state.onlineLoading) {
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("正在搜索在线曲库…", fontSize = 11.sp, color = NeonCyan)
            } else if (state.onlineKeyword != null && state.onlineCount > 0) {
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(
                    "在线：${state.onlineKeyword} · ${state.onlineCount} 首",
                    fontSize = 11.sp,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            Text("按键盘「确定」把焦点移到结果", fontSize = 10.sp, color = BaktvTextSecondary)
        }
        state.onlineError?.let { message ->
            Text(message, fontSize = 11.sp, color = BaktvGold)
        }
        Spacer(Modifier.height(4.dp))

        Box(Modifier.weight(1f)) {
            if (state.results.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (state.onlineLoading) "正在搜索在线曲库…" else "输入关键词或点上方热门搜索",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = BaktvTextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "按遥控器方向键选字，或直接点热门歌手/分类",
                        fontSize = 12.sp,
                        color = BaktvTextSecondary,
                    )
                }
            } else {
                SongTable(
                    songs = state.results,
                    onEnqueue = onEnqueue,
                    firstFocusRequester = resultsFocus,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TvKeyboard(
                onKey = viewModel::append,
                onBackspace = viewModel::backspace,
                onConfirm = { confirm() },
                firstFocusRequester = keyboardFocus,
            )
        }
    }
}
