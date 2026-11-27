package com.boai.baktv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

/** 无封面图时按歌曲 id 生成稳定的霓虹渐变封面。 */
@Composable
fun GradientCover(
    seed: String,
    title: String,
    modifier: Modifier = Modifier,
) {
    val palettes = listOf(
        listOf(Color(0xFF7C3AED), Color(0xFFFF3D81)),
        listOf(Color(0xFF0EA5E9), Color(0xFF22D3EE)),
        listOf(Color(0xFFF59E0B), Color(0xFFFF3D81)),
        listOf(Color(0xFF10B981), Color(0xFF22D3EE)),
        listOf(Color(0xFF6366F1), Color(0xFFEC4899)),
    )
    val colors = palettes[Math.floorMod(seed.hashCode(), palettes.size)]
    Box(
        modifier = modifier.background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title.take(1),
            style = MaterialTheme.typography.displayMedium,
            color = Color.White.copy(alpha = 0.92f),
        )
    }
}
