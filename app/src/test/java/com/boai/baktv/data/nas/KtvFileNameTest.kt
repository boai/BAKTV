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
    fun `无空格连字符的歌库文件名也能解析歌手与歌名`() {
        val blind = KtvFileName.parse("于文文-盲听.mp4")
        assertEquals("于文文", blind.artist)
        assertEquals("盲听", blind.title)

        val snow = KtvFileName.parse("周深-雪花落下 (《冰糖炖雪梨》电视剧主题曲).mp4")
        assertEquals("周深", snow.artist)
        assertEquals("雪花落下 (《冰糖炖雪梨》电视剧主题曲)", snow.title)

        val live = KtvFileName.parse("毛不易-像我这样的人(Live).mp4")
        assertEquals("毛不易", live.artist)
        assertEquals("像我这样的人(Live)", live.title)

        val duo = KtvFileName.parse("张碧晨&毛不易-黑月光.mp4")
        assertEquals("张碧晨&毛不易", duo.artist)
        assertEquals("黑月光", duo.title)

        val unknown = KtvFileName.parse("goodTime.mp4")
        assertEquals("未知", unknown.artist)
        assertEquals("goodTime", unknown.title)
    }

    @Test
    fun `去掉四位序号与十倍音质标签`() {
        val parsed = KtvFileName.parse("0217.邓寓君(等什么君)-辞九门回忆【十倍音质】.mp3")
        assertEquals("邓寓君(等什么君)", parsed.artist)
        assertEquals("辞九门回忆", parsed.title)

        val spaced = KtvFileName.parse("0061.告五人 - 带我去找夜生活【十倍音质】.mp3")
        assertEquals("告五人", spaced.artist)
        assertEquals("带我去找夜生活", spaced.title)

        val compact = KtvFileName.parse("0685魏佳艺-掌心之中DJ沈念舞动版【十倍音质】.mp3")
        assertEquals("魏佳艺", compact.artist)
        assertEquals("掌心之中DJ沈念舞动版", compact.title)

        val topic = KtvFileName.parse("03【父亲节专辑】迪克牛仔&弦子-老爹.mp3")
        assertEquals("迪克牛仔&弦子", topic.artist)
        assertEquals("老爹", topic.title)
    }

    @Test
    fun `下划线编号合集按歌名 - 歌手解析`() {
        val dj = KtvFileName.parse("0711_Andy(DJ小帽版) - 半吨兄弟【十倍音质】.mp3")
        assertEquals("半吨兄弟", dj.artist)
        assertEquals("Andy(DJ小帽版)", dj.title)

        val words = KtvFileName.parse("0976_What Are Words(俄式比心) - 南社长【十倍音质】.mp3")
        assertEquals("南社长", words.artist)
        assertEquals("What Are Words(俄式比心)", words.title)

        val duo = KtvFileName.parse("0810_一口烟一口酒(DJ HEST版) - 两个大叔、小钢炮【十倍音质】.mp3")
        assertEquals("两个大叔、小钢炮", duo.artist)
        assertEquals("一口烟一口酒(DJ HEST版)", duo.title)
    }

    @Test
    fun `解析歌手与歌名`() {
        assertEquals("晴天", KtvFileName.parse("周杰伦 - 晴天 - 伴奏.mkv").title)
        assertEquals("周杰伦", KtvFileName.parse("周杰伦 - 晴天 - 伴奏.mkv").artist)
        assertEquals("孤勇者", KtvFileName.parse("【KTV】孤勇者(伴奏).mp4").title)
    }
}
