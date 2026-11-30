package com.boai.baktv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.ui.components.FocusableButton
import com.boai.baktv.ui.theme.BaktvTextPrimary

/** 新页面实现前的占位页，后续任务替换。 */
@Composable
fun PlaceholderScreen(title: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium,
            color = BaktvTextPrimary,
        )
        FocusableButton(label = "返回", onClick = onBack)
    }
}
