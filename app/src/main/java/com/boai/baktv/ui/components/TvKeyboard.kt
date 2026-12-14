package com.boai.baktv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.boai.baktv.ui.theme.BaktvTextPrimary

/**
 * 遥控器/外接键盘可操作的完整 QWERTY 键盘（A–Z、0–9）。
 * 输入拼音首字母或英文关键词；中文歌名由搜索结果展示。
 */
@Composable
fun TvKeyboard(
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onConfirm: () -> Unit,
    firstFocusRequester: FocusRequester? = null,
    showSymbols: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val rows = if (showSymbols) TvKeyboardLayout.rows + listOf(TvKeyboardLayout.SYMBOL_KEYS) else TvKeyboardLayout.rows
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { colIndex, label ->
                    KeyButton(
                        label = label,
                        focusRequester = if (rowIndex == 0 && colIndex == 0) firstFocusRequester else null,
                        onClick = {
                            when (label) {
                                TvKeyboardLayout.SPACE -> onKey(" ")
                                TvKeyboardLayout.BACKSPACE -> onBackspace()
                                TvKeyboardLayout.CONFIRM -> onConfirm()
                                else -> onKey(label.lowercase())
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    label: String,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier
            .width(48.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = BaktvTextPrimary,
            )
        }
    }
}
