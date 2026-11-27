package com.boai.baktv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.ui.navigation.Screen
import com.boai.baktv.ui.theme.BaktvSurfaceVariant
import com.boai.baktv.ui.theme.BaktvTextPrimary
import com.boai.baktv.ui.theme.BaktvTextSecondary
import com.boai.baktv.ui.theme.NeonMagenta

/** 左侧导航：首页 / 已点 / 设置。 */
@Composable
fun NavRail(
    selected: Screen,
    queueCount: Int,
    onHome: () -> Unit,
    onQueue: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "BAKTV",
            style = MaterialTheme.typography.displayMedium,
            color = NeonMagenta,
        )
        Text(
            text = "电视点歌",
            style = MaterialTheme.typography.bodyMedium,
            color = BaktvTextSecondary,
        )
        Spacer(Modifier.height(24.dp))

        NavItem("首页", selected == Screen.Home, onHome)
        NavItem(
            label = if (queueCount > 0) "已点 ($queueCount)" else "已点",
            selected = selected == Screen.Queue,
            onClick = onQueue,
        )
        NavItem("设置", selected == Screen.Settings, onSettings)

        Spacer(Modifier.weight(1f))
        Text(
            text = "开放曲库 · 离线可唱",
            style = MaterialTheme.typography.bodySmall,
            color = BaktvTextSecondary,
        )
    }
}

@Composable
private fun NavItem(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (selected) NeonMagenta.copy(alpha = 0.16f) else Color.Transparent,
        focusedColor = BaktvSurfaceVariant,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) NeonMagenta else BaktvTextPrimary,
        )
    }
}
