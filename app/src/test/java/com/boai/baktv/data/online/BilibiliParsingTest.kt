package com.boai.baktv.data.online

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.SongSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BilibiliParsingTest {

    @Test
    fun `parseDuration 支持分秒和时分秒`() {
        assertEquals(296, BilibiliParser.parseDuration("4:56"))
        assertEquals(3723, BilibiliParser.parseDuration("1:02:03"))
        assertEquals(42, BilibiliParser.parseDuration("0:42"))
        assertNull(BilibiliParser.parseDuration("bad"))
        assertNull(BilibiliParser.parseDuration(null))
    }

    @Test
    fun `stripHtml 去掉高亮标签并还原实体`() {
        assertEquals(
            "周杰伦《晴天》KTV & MV",
            BilibiliParser.stripHtml("""<em class="keyword">周杰伦</em>《晴天》KTV &amp; MV"""),
        )
        assertEquals("A < B > C", BilibiliParser.stripHtml("A &lt; B &gt; C"))
    }

    @Test
    fun `parseSearch 把视频条目映射成在线歌曲`() {
        val json = """{"code":0,"data":{"result":[
          {"type":"video","bvid":"BV1zZ4y1P78r","title":"<em class=\"keyword\">周杰伦</em>《晴天》(KTV自制版)","author":"曾庆波","duration":"4:56","pic":"//i1.hdslb.com/a.jpg","play":13798},
          {"type":"video","bvid":"BV1sg4y1q7WD","title":"周杰伦-晴天 KTV 伴奏","author":"yxy","duration":"5:15","pic":"//i2.hdslb.com/b.jpg"},
          {"type":"video","title":"没有 bvid 的条目"}
        ]}}"""

        val songs = BilibiliParser.parseSearch(json)

        assertEquals(2, songs.size)
        val first = songs[0]
        assertEquals("bili:BV1zZ4y1P78r", first.id)
        assertEquals("周杰伦《晴天》(KTV自制版)", first.title)
        assertEquals("曾庆波", first.artist)
        assertEquals(296, first.durationSec)
        assertEquals("https://i1.hdslb.com/a.jpg", first.coverUrl)
        assertEquals(MediaKind.VIDEO, first.kind)
        assertEquals(SongSource.ONLINE, first.source)
        assertEquals("https://www.bilibili.com/video/BV1zZ4y1P78r/", first.sourceUrl)
        assertEquals("BV1zZ4y1P78r", BilibiliParser.bvidOf(first.id))
    }

    @Test
    fun `parseSearch 过滤 KTV 现场互动和教学类噪声视频`() {
        val json = """{"code":0,"data":{"result":[
          {"type":"video","bvid":"BV1good","title":"周杰伦《晴天》(KTV自制版)","author":"KTV","duration":"4:56"},
          {"type":"video","bvid":"BV1skip1","title":"一个人去KTV 《晴天》","author":"loner","duration":"5:13"},
          {"type":"video","bvid":"BV1skip2","title":"099 学简谱《海阔天空》大六度与下滑音","author":"百声乐器","duration":"3:53"},
          {"type":"video","bvid":"BV1skip3","title":"自己在家做MIDI伴奏《海阔天空》05live伴奏扒带","author":"纯野生音符","duration":"6:05"},
          {"type":"video","bvid":"BV1skip4","title":"KTV一直想点却唱不上去的海阔天空，这次勉强顶上去了","author":"林不时","duration":"5:18"}
        ]}}"""

        val songs = BilibiliParser.parseSearch(json)

        assertEquals(listOf("bili:BV1good"), songs.map { it.id })
    }

    @Test
    fun `parseSearch 过滤超长合集与教程类视频`() {
        val json = """{"code":0,"data":{"result":[
          {"type":"video","bvid":"BV1good","title":"草蜢《半点心》(KTV高清自制版)","author":"KTV","duration":"3:54"},
          {"type":"video","bvid":"BV1long","title":"KTV点唱最多的100首粤语歌曲排行榜","author":"合集号","duration":"416:53"},
          {"type":"video","bvid":"BV1comp","title":"华语经典老歌合集 1200 首","author":"合集号","duration":"5:10"},
          {"type":"video","bvid":"BV1tutorial","title":"KTV麦霸速成：这套流行歌曲情感处理教程","author":"教学号","duration":"8:00"},
          {"type":"video","bvid":"BV1nodur","title":"没有时长的可疑视频","author":"x"}
        ]}}"""

        val songs = BilibiliParser.parseSearch(json)

        assertEquals(listOf("bili:BV1good"), songs.map { it.id })
    }

    @Test
    fun `parseSearch 对非法或报错响应返回空列表`() {
        assertTrue(BilibiliParser.parseSearch("not json").isEmpty())
        assertTrue(BilibiliParser.parseSearch("""{"code":-412,"message":"blocked"}""").isEmpty())
    }

    @Test
    fun `parseViewCid 与 parseViewDuration 解析视频信息`() {
        val json = """{"code":0,"data":{"cid":1458856656,"duration":296,"pages":[{"cid":1458856656}]}}"""
        assertEquals(1458856656L, BilibiliParser.parseViewCid(json))
        assertEquals(296, BilibiliParser.parseViewDuration(json))
        assertNull(BilibiliParser.parseViewCid("""{"code":-404}"""))
    }

    @Test
    fun `parsePlayUrl 取第一条 durl 地址`() {
        val json = """{"code":0,"data":{"quality":64,"durl":[{"url":"https://upos.bilivideo.com/v.mp4","size":123}]}}"""
        assertEquals("https://upos.bilivideo.com/v.mp4", BilibiliParser.parsePlayUrl(json))
        assertNull(BilibiliParser.parsePlayUrl("""{"code":0,"data":{"durl":[]}}"""))
        assertNull(BilibiliParser.parsePlayUrl("""{"code":-404,"message":"啥都木有"}"""))
    }

    @Test
    fun `parseSuggest 提取候选词`() {
        val json = """{"code":0,"result":{"tag":[{"value":"晴天","term":"晴天"},{"value":"晴天小猪","term":"晴天小猪"}]}}"""
        assertEquals(listOf("晴天", "晴天小猪"), BilibiliParser.parseSuggest(json))
    }

    @Test
    fun `pickSuggestion 优先最短中文候选并保持原顺序`() {
        assertEquals("周杰伦", OnlineQuery.pickSuggestion(listOf("周杰伦歌曲全集", "周杰伦", "周杰伦个人资料")))
        assertEquals("晴天", OnlineQuery.pickSuggestion(listOf("擎天柱", "晴天", "晴天小猪")))
        assertNull(OnlineQuery.pickSuggestion(listOf("qtscrapy", "qt")))
        assertEquals("晴天", OnlineQuery.pickSuggestion(listOf("晴天", "蜻蜓")))
    }

    @Test
    fun `convertPinyin 逐词转中文并保留已有中文`() = runBlocking {
        val mapped = OnlineQuery.convertPinyin("zhoujielun qingtian") { token ->
            when (token) {
                "zhoujielun" -> listOf("周杰伦歌曲全集", "周杰伦")
                "qingtian" -> listOf("擎天柱", "晴天")
                else -> emptyList()
            }
        }
        assertEquals("周杰伦 晴天", mapped)
        assertEquals("海阔天空 伴奏", OnlineQuery.convertPinyin("海阔天空 伴奏") { emptyList() })
    }

    @Test
    fun `withKtvSuffix 只在用户未指定类型时补 KTV`() {
        assertEquals("周杰伦 晴天 KTV", OnlineQuery.withKtvSuffix("周杰伦 晴天"))
        assertEquals("晴天 KTV", OnlineQuery.withKtvSuffix("晴天 KTV"))
        assertEquals("晴天 伴奏", OnlineQuery.withKtvSuffix("晴天 伴奏"))
        assertEquals("晴天 karaoke", OnlineQuery.withKtvSuffix("晴天 karaoke"))
    }

    @Test
    fun `shouldSearchOnline 跳过空串和数字编号`() {
        assertEquals(false, OnlineQuery.shouldSearchOnline(""))
        assertEquals(false, OnlineQuery.shouldSearchOnline("   "))
        assertEquals(false, OnlineQuery.shouldSearchOnline("21146"))
        assertEquals(false, OnlineQuery.shouldSearchOnline("q"))
        assertEquals(true, OnlineQuery.shouldSearchOnline("晴"))
        assertEquals(true, OnlineQuery.shouldSearchOnline("qt"))
        assertEquals(true, OnlineQuery.shouldSearchOnline("zhoujielun"))
    }
}
