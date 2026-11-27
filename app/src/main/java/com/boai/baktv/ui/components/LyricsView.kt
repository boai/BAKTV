package com.boai.baktv.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.data.lyrics.LrcLine
import com.boai.baktv.data.lyrics.LrcParser
import com.boai.baktv.ui.theme.BaktvTextSecondary

/**
 * 同步歌词：上一行/当前行/下一行；当前行按行内进度做扫光。
 * 没有歌词时显示跟唱提示。
 */
@Composable
fun LyricsView(
    lines: List<LrcLine>,
    positionMs: Long,
    modifier: Modifier = Modifier,
) {
    if (lines.isEmpty()) {
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "纯音乐 / 暂无歌词",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White.copy(alpha = 0.86f),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "跟着伴奏唱起来吧",
                style = MaterialTheme.typography.bodyLarge,
                color = BaktvTextSecondary,
            )
        }
        return
    }

    val index = LrcParser.currentIndex(lines, positionMs)
    val start = if (index < 0) 0 else (index - 1).coerceAtLeast(0)
    val end = if (index < 0) minOf(2, lines.lastIndex) else (index + 2).coerceAtMost(lines.lastIndex)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        for (i in start..end) {
            val line = lines[i]
            if (i == index) {
                val nextStart = lines.getOrNull(i + 1)?.startMs ?: (line.startMs + 5_000L)
                val progress = ((positionMs - line.startMs).toFloat() /
                    (nextStart - line.startMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                CurrentLyricLine(line.text, progress)
            } else {
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White.copy(alpha = 0.38f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun CurrentLyricLine(text: String, progress: Float) {
    val style = MaterialTheme.typography.headlineLarge.copy(
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
    )
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = style,
            color = Color.White.copy(alpha = 0.30f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = text,
            style = style,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.drawWithContent {
                clipRect(right = size.width * progress) {
                    this@drawWithContent.drawContent()
                }
            },
        )
    }
}
