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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.NeonMagenta

/** 首页分类卡图标（全部用 Canvas 绘制，不使用第三方图片）。 */
enum class CategoryGlyph { Mic, Person, Search, Globe, Heart, Folder, Cloud, Disc }

@Composable
fun CategoryTile(
    title: String,
    subtitle: String,
    colors: List<Color>,
    glyph: CategoryGlyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    height: Dp = 120.dp,
    emphasis: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "tileScale")

    Box(
        modifier = modifier
            .height(height)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(colors))
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) NeonMagenta else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(22.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(if (emphasis) 20.dp else 12.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            CategoryIcon(
                glyph = glyph,
                modifier = Modifier.size(if (emphasis) 56.dp else 28.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = title,
                style = if (emphasis) {
                    MaterialTheme.typography.headlineLarge
                } else {
                    MaterialTheme.typography.titleMedium
                },
                color = BaktvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (focused) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(8.dp)
                    .background(NeonMagenta, RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun CategoryIcon(glyph: CategoryGlyph, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val color = Color.White.copy(alpha = 0.92f)
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        when (glyph) {
            CategoryGlyph.Mic -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.38f, h * 0.08f),
                    size = Size(w * 0.24f, h * 0.46f),
                    cornerRadius = CornerRadius(w * 0.12f),
                )
                drawArc(
                    color = color,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.25f, h * 0.34f),
                    size = Size(w * 0.5f, h * 0.34f),
                    style = Stroke(width = stroke),
                )
                drawLine(color, Offset(w * 0.5f, h * 0.68f), Offset(w * 0.5f, h * 0.88f), stroke)
                drawLine(color, Offset(w * 0.34f, h * 0.9f), Offset(w * 0.66f, h * 0.9f), stroke)
            }

            CategoryGlyph.Person -> {
                drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.28f))
                drawArc(
                    color = color,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.2f, h * 0.48f),
                    size = Size(w * 0.6f, h * 0.46f),
                    style = Stroke(width = stroke),
                )
            }

            CategoryGlyph.Search -> {
                drawCircle(
                    color = color,
                    radius = w * 0.24f,
                    center = Offset(w * 0.44f, h * 0.42f),
                    style = Stroke(width = stroke),
                )
                drawLine(color, Offset(w * 0.62f, h * 0.60f), Offset(w * 0.82f, h * 0.82f), stroke)
            }

            CategoryGlyph.Globe -> {
                drawCircle(
                    color = color,
                    radius = w * 0.32f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = stroke * 0.8f),
                )
                drawLine(color, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.82f, h * 0.5f), stroke * 0.6f)
                drawOval(
                    color = color,
                    topLeft = Offset(w * 0.32f, h * 0.18f),
                    size = Size(w * 0.36f, h * 0.64f),
                    style = Stroke(width = stroke * 0.6f),
                )
            }

            CategoryGlyph.Heart -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.82f)
                    cubicTo(w * 0.12f, h * 0.58f, w * 0.18f, h * 0.22f, w * 0.5f, h * 0.40f)
                    cubicTo(w * 0.82f, h * 0.22f, w * 0.88f, h * 0.58f, w * 0.5f, h * 0.82f)
                    close()
                }
                drawPath(path, color)
            }

            CategoryGlyph.Folder -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.12f, h * 0.36f),
                    size = Size(w * 0.76f, h * 0.46f),
                    cornerRadius = CornerRadius(w * 0.06f),
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.12f, h * 0.26f),
                    size = Size(w * 0.34f, h * 0.16f),
                    cornerRadius = CornerRadius(w * 0.05f),
                )
            }

            CategoryGlyph.Cloud -> {
                drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.32f, h * 0.58f))
                drawCircle(color, radius = w * 0.22f, center = Offset(w * 0.52f, h * 0.48f))
                drawCircle(color, radius = w * 0.16f, center = Offset(w * 0.7f, h * 0.58f))
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.22f, h * 0.58f),
                    size = Size(w * 0.58f, h * 0.18f),
                    cornerRadius = CornerRadius(h * 0.09f),
                )
            }

            CategoryGlyph.Disc -> {
                drawCircle(
                    color = color,
                    radius = w * 0.36f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = stroke * 1.1f),
                )
                drawCircle(
                    color = color,
                    radius = w * 0.12f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = stroke * 0.8f),
                )
            }
        }
    }
}
