package com.boai.baktv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.ui.theme.NeonMagenta

/** 应用顶栏：Logo + 搜索/已点/设置。 */
@Composable
fun TopBar(
    queueCount: Int,
    onSearch: () -> Unit,
    onQueue: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "BAKTV",
            style = MaterialTheme.typography.displayMedium,
            color = NeonMagenta,
        )
        Spacer(Modifier.weight(1f))
        FocusableButton(label = "搜索", onClick = onSearch)
        FocusableButton(label = "已点 ($queueCount)", onClick = onQueue)
        FocusableButton(label = "设置", onClick = onSettings)
        Spacer(Modifier.width(4.dp))
    }
}
