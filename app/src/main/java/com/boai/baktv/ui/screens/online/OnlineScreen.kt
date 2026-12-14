package com.boai.baktv.ui.screens.online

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.boai.baktv.data.model.Song
import com.boai.baktv.ui.components.FocusableSurface
import com.boai.baktv.ui.components.SongTable
import com.boai.baktv.ui.theme.BaktvBackground
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.BaktvSurface
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** 电视「在线点歌」页：打开即显示联网 KTV 曲目，可点热门歌手/分类或进搜索页按拼音搜。 */
@Composable
fun OnlineScreen(
    viewModel: OnlineViewModel,
    onSearch: () -> Unit,
    onEnqueue: (Song) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.loadDefault() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaktvBackground)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("在线点歌", fontSize = 30.sp, fontWeight = FontWeight.Black, color = BaktvTextPrimary)
                Text(
                    "联网搜 KTV · 点歌即播 · 自动存入在线曲库",
                    fontSize = 12.sp,
                    color = BaktvTextSecondary,
                )
            }
            FocusableSurface(
                onClick = onSearch,
                modifier = Modifier.width(360.dp),
                shape = RoundedCornerShape(12.dp),
                containerColor = BaktvSurface,
                focusedColor = NeonMagenta.copy(alpha = 0.2f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔍", fontSize = 16.sp)
                    Text(
                        "  搜在线 KTV（支持拼音 qingtian）",
                        fontSize = 13.sp,
                        color = BaktvTextSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OnlineBrowse.HOT_QUERIES.chunked(5).forEach { rowTerms ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowTerms.forEach { term ->
                    QueryChip(
                        label = term,
                        selected = state.activeQuery == term,
                        onClick = { viewModel.search(term) },
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
        }

        Spacer(Modifier.height(2.dp))
        val statusText = when {
            state.loading -> "正在联网搜索「${state.activeQuery}」…"
            state.error != null -> state.error!!
            else -> "在线搜索：${state.keyword ?: state.activeQuery} · ${state.results.size} 首"
        }
        Text(
            text = statusText,
            fontSize = 12.sp,
            color = if (state.error != null) BaktvGold else NeonCyan,
        )
        Spacer(Modifier.height(6.dp))

        Box(Modifier.weight(1f)) {
            SongTable(
                songs = state.results,
                onEnqueue = onEnqueue,
                emptyText = if (state.loading) "正在搜索在线 KTV…" else "没有找到相关 KTV 视频",
                emptyHint = if (state.loading) {
                    "正在连接在线曲库，请稍候…"
                } else {
                    "点上方搜索框输入歌名或拼音；也可以换一个热门歌手/分类试试。"
                },
            )
        }
    }
}

@Composable
private fun QueryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        containerColor = if (selected) NeonCyan.copy(alpha = 0.16f) else BaktvSurface.copy(alpha = 0.7f),
        focusedColor = NeonCyan.copy(alpha = 0.28f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            fontSize = 13.sp,
            color = if (selected) NeonCyan else BaktvTextPrimary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
