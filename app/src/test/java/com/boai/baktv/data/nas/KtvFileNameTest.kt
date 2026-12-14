package com.boai.baktv.data.nas

import org.junit.Assert.assertEquals
import org.junit.Test

class KtvFileNameTest {

    @Test
    fun `去掉画质与伴奏标记`() {
        assertEquals("周杰伦 - 晴天", KtvFileName.clean("周杰伦 - 晴天 - 伴奏.mkv"))
        assertEquals("陈奕迅 - 富士山下", KtvFileName.clean("【KTV】陈奕迅 - 富士山下(国语).mp4"))
        assertEquals("邓丽君 - 月亮代表我的心", KtvFileName.clean("01 邓丽君 - 月亮代表我的心 1080P.mkv"))
    }

    @Test
    fun `解析歌手与歌名`() {
        assertEquals("晴天", KtvFileName.parse("周杰伦 - 晴天 - 伴奏.mkv").title)
        assertEquals("周杰伦", KtvFileName.parse("周杰伦 - 晴天 - 伴奏.mkv").artist)
        assertEquals("孤勇者", KtvFileName.parse("【KTV】孤勇者(伴奏).mp4").title)
    }
}
