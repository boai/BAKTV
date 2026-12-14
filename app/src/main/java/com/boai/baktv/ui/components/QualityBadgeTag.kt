package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.boai.baktv.ui.theme.BaktvGold
import com.boai.baktv.ui.theme.NeonCyan
import com.boai.baktv.ui.theme.NeonMagenta

/** 高音质/高画质专业标签：金色 Hi-Res、青色无损、紫青画质。 */
@Composable
fun QualityBadgeTag(badge: QualityBadge, modifier: Modifier = Modifier) {
    val start: Color
    val end: Color
    val border: Color
    val textColor: Color
    when (badge.kind) {
        QualityBadgeKind.HI_RES -> {
            start = Color(0xFF3B2A08); end = Color(0xFF6B4A12)
            border = BaktvGold; textColor = Color(0xFFFFE3A3)
        }
        QualityBadgeKind.LOSSLESS -> {
            start = Color(0xFF062A33); end = Color(0xFF0B3F4A)
            border = NeonCyan.copy(alpha = 0.75f); textColor = Color(0xFFB8F4FF)
        }
        QualityBadgeKind.VIDEO -> {
            start = Color(0xFF321338); end = Color(0xFF1B2A44)
            border = NeonMagenta.copy(alpha = 0.65f); textColor = Color(0xFFF2D8FF)
        }
    }
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(start, end)), shape)
            .border(1.dp, border.copy(alpha = 0.85f), shape)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = if (badge.kind == QualityBadgeKind.HI_RES) "✦ ${badge.text}" else badge.text,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            letterSpacing = 0.3.sp,
            maxLines = 1,
        )
    }
}
