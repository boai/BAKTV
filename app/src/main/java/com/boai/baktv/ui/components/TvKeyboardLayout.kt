package com.boai.baktv.ui.components

/** 遥控器键盘布局：完整 A–Z、0–9，加退格/空格/确定。 */
object TvKeyboardLayout {
    const val BACKSPACE = "⌫"
    const val SPACE = "空格"
    const val CONFIRM = "确定"

    val rows: List<List<String>> = listOf(
        listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
        listOf("A", "S", "D", "F", "G", "H", "J", "K", "L", BACKSPACE),
        listOf("Z", "X", "C", "V", "B", "N", "M", "1", "2", "3"),
        listOf("4", "5", "6", "7", "8", "9", "0", SPACE, CONFIRM),
    )

    /** URL/账号密码等表单额外需要的符号键。 */
    val SYMBOL_KEYS: List<String> = listOf(":", "/", ".", "-", "_", "@", "?", "=", "&", "#")
}
