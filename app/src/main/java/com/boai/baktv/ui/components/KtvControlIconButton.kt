package com.boai.baktv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

enum class KtvControlIcon { RESTART, PLAY, PAUSE, MIC, NEXT, LIST, BACK }

/** 专业 KTV 风格底部工具按钮：圆形线框图标 + 下方文字，聚焦时霓虹描边。 */
@Composable
fun KtvControlIconButton(
    icon: KtvControlIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    active: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, label = "ktvControlScale")
    val accent = if (active) NeonCyan else NeonMagenta

    Column(
        modifier = modifier
            .width(88.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (focused) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.07f))
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = when {
                            focused -> accent
                            active -> NeonCyan.copy(alpha = 0.65f)
                            else -> Color.White.copy(alpha = 0.42f)
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(24.dp)) {
                    drawKtvIcon(icon, if (focused) Color.White else Color.White.copy(alpha = 0.92f))
                }
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-2).dp, y = 0.dp)
                        .background(Color(0xFFFF3B30), CircleShape)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            color = when {
                focused -> Color.White
                active -> NeonCyan
                else -> Color.White.copy(alpha = 0.82f)
            },
            maxLines = 1,
        )
    }
}

private fun DrawScope.drawKtvIcon(icon: KtvControlIcon, color: Color) {
    val stroke = 2.2.dp.toPx()
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val line = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (icon) {
        KtvControlIcon.RESTART -> {
            drawArc(
                color = color,
                startAngle = -55f,
                sweepAngle = 285f,
                useCenter = false,
                topLeft = Offset(w * 0.16f, h * 0.16f),
                size = Size(w * 0.68f, h * 0.68f),
                style = line,
            )
            val tip = Path().apply {
                moveTo(w * 0.68f, h * 0.10f)
                lineTo(w * 0.84f, h * 0.26f)
                lineTo(w * 0.63f, h * 0.30f)
            }
            drawPath(tip, color = color, style = line)
        }
        KtvControlIcon.PLAY -> {
            val path = Path().apply {
                moveTo(w * 0.32f, h * 0.18f)
                lineTo(w * 0.82f, h * 0.50f)
                lineTo(w * 0.32f, h * 0.82f)
                close()
            }
            drawPath(path, color = color)
        }
        KtvControlIcon.PAUSE -> {
            drawLine(color, Offset(w * 0.36f, h * 0.22f), Offset(w * 0.36f, h * 0.78f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.64f, h * 0.22f), Offset(w * 0.64f, h * 0.78f), stroke, StrokeCap.Round)
        }
        KtvControlIcon.MIC -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.36f, h * 0.10f),
                size = Size(w * 0.28f, h * 0.44f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f),
                style = line,
            )
            drawArc(
                color = color,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.24f, h * 0.30f),
                size = Size(w * 0.52f, h * 0.42f),
                style = line,
            )
            drawLine(color, Offset(cx, h * 0.72f), Offset(cx, h * 0.86f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), stroke, StrokeCap.Round)
        }
        KtvControlIcon.NEXT -> {
            val path = Path().apply {
                moveTo(w * 0.16f, h * 0.22f)
                lineTo(w * 0.60f, h * 0.50f)
                lineTo(w * 0.16f, h * 0.78f)
                close()
            }
            drawPath(path, color = color)
            drawLine(color, Offset(w * 0.80f, h * 0.20f), Offset(w * 0.80f, h * 0.80f), stroke, StrokeCap.Round)
        }
        KtvControlIcon.LIST -> {
            for (i in 0..2) {
                val y = h * (0.28f + i * 0.22f)
                drawCircle(color, radius = stroke * 0.55f, center = Offset(w * 0.18f, y))
                drawLine(color, Offset(w * 0.34f, y), Offset(w * 0.84f, y), stroke, StrokeCap.Round)
            }
        }
        KtvControlIcon.BACK -> {
            drawLine(color, Offset(w * 0.20f, cy), Offset(w * 0.84f, cy), stroke, StrokeCap.Round)
            val path = Path().apply {
                moveTo(w * 0.44f, h * 0.28f)
                lineTo(w * 0.20f, cy)
                lineTo(w * 0.44f, h * 0.72f)
            }
            drawPath(path, color = color, style = line)
        }
    }
}
