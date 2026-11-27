package com.boai.baktv.util

import net.sourceforge.pinyin4j.PinyinHelper

/**
 * 中文拼音工具：用于搜索的全拼与首字母。
 * 非中文的字母/数字保留并转小写；空格与标点忽略。
 */
object Pinyin {

    fun full(text: String): String = buildString {
        text.forEach { char ->
            val pinyin = pinyinOf(char)
            when {
                pinyin != null -> append(pinyin)
                char.isLetterOrDigit() -> append(char.lowercaseChar())
            }
        }
    }

    fun initials(text: String): String = buildString {
        text.forEach { char ->
            val pinyin = pinyinOf(char)
            when {
                pinyin != null && pinyin.isNotEmpty() -> append(pinyin.first())
                char.isLetterOrDigit() -> append(char.lowercaseChar())
            }
        }
    }

    private fun pinyinOf(char: Char): String? {
        val candidates = runCatching { PinyinHelper.toHanyuPinyinStringArray(char) }.getOrNull()
            ?: return null
        return candidates.firstOrNull()
            ?.filter { it.isLetter() }
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
    }
}
