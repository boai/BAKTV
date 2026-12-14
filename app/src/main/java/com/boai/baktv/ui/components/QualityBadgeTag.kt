package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.boai.baktv.ui.theme.NeonCyan

private data class BadgePalette(
    val background: List<Color>,
    val border: List<Color>,
    val text: Color,
    val mark: String?,
)

private val GoldBadgePalette = BadgePalette(
    background = listOf(Color(0xFF4A3508), Color(0xFF231602), Color(0xFF3A2907)),
    border = listOf(Color(0xFFFFF3C4), Color(0xFFD9A93F), Color(0xFF8C6215), Color(0xFFFFE28F)),
    text = Color(0xFFFFE7A8),
    mark = "✦",
)

private val SilverBadgePalette = BadgePalette(
    background = listOf(Color(0xFF3A434F), Color(0xFF181D24), Color(0xFF2C343E)),
    border = listOf(Color(0xFFF7FBFF), Color(0xFFBFCAD6), Color(0xFF75818F), Color(0xFFE4ECF3)),
    text = Color(0xFFEDF3F9),
    mark = "◆",
)

private val BronzeBadgePalette = BadgePalette(
    background = listOf(Color(0xFF452B19), Color(0xFF1E120A), Color(0xFF352014)),
    border = listOf(Color(0xFFFFD3AA), Color(0xFFCE8C58), Color(0xFF7E512C), Color(0xFFF2B27E)),
    text = Color(0xFFFFD3AE),
    mark = "▲",
)

private val LosslessBadgePalette = BadgePalette(
    background = listOf(Color(0xFF062A33), Color(0xFF0B3F4A)),
    border = listOf(NeonCyan.copy(alpha = 0.85f), NeonCyan.copy(alpha = 0.55f)),
    text = Color(0xFFB8F4FF),
    mark = null,
)

private fun paletteFor(badge: QualityBadge): BadgePalette = when (badge.kind) {
    QualityBadgeKind.HI_RES -> GoldBadgePalette.copy(
        mark = "✦",
    )
    QualityBadgeKind.LOSSLESS -> LosslessBadgePalette
    QualityBadgeKind.VIDEO -> when (badge.tier) {
        QualityBadgeTier.GOLD -> GoldBadgePalette.copy(mark = "★")
        QualityBadgeTier.BRONZE -> BronzeBadgePalette
        QualityBadgeTier.SILVER, null -> SilverBadgePalette
    }
}

/** 高音质/高画质专业徽章：金标 Hi-Res、青色无损、视频按帧率分金银铜标。 */
@Composable
fun QualityBadgeTag(badge: QualityBadge, modifier: Modifier = Modifier) {
    val palette = paletteFor(badge)
    val shape = RoundedCornerShape(5.dp)
    val isGold = badge.kind == QualityBadgeKind.HI_RES || badge.tier == QualityBadgeTier.GOLD
    val borderWidth = if (isGold) 1.2.dp else 1.dp
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(palette.background), shape)
            .border(borderWidth, Brush.linearGradient(palette.border), shape)
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            palette.mark?.let { mark ->
                Text(
                    text = mark,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black,
                    color = palette.text,
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = badge.text,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
