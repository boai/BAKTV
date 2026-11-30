package com.boai.baktv.data.builtin

import com.boai.baktv.data.model.LicenseInfo
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.playback.synth.SynthSong

/**
 * 内置曲库：全部为公有领域/传统作品，由应用内合成器实时生成伴奏与引导旋律。
 * 歌词只使用传统/佚名/公有领域文本；纯音乐不提供歌词。
 * 编曲数据在 Task 6 的 SynthSong 中补充。
 */
object BuiltinSongs {

    private const val PD = "公有领域"

    val songs: List<Song> = listOf(
        Song(
            id = "builtin:twinkle",
            title = "小星星",
            artist = "传统儿歌",
            language = "zh",
            tags = listOf("儿歌", "经典", "一闪一闪亮晶晶"),
            durationSec = 58,
            kind = MediaKind.SYNTH,
            synthId = "twinkle",
            license = LicenseInfo(PD, attribution = "旋律：传统法国民谣；中文词：传统佚名"),
            source = SongSource.BUILTIN,
            lrc = """
                [00:00.00]一闪一闪亮晶晶
                [00:04.80]满天都是小星星
                [00:09.60]挂在天上放光明
                [00:14.40]好像许多小眼睛
                [00:19.20]一闪一闪亮晶晶
                [00:24.00]满天都是小星星
                [00:28.80]一闪一闪亮晶晶
                [00:33.60]满天都是小星星
                [00:38.40]挂在天上放光明
                [00:43.20]好像许多小眼睛
                [00:48.00]一闪一闪亮晶晶
                [00:52.80]满天都是小星星
            """.trimIndent(),
        ),
        Song(
            id = "builtin:two_tigers",
            title = "两只老虎",
            artist = "传统儿歌",
            language = "zh",
            tags = listOf("儿歌", "经典"),
            durationSec = 35,
            kind = MediaKind.SYNTH,
            synthId = "two_tigers",
            license = LicenseInfo(PD, attribution = "旋律：传统法国民谣；中文词：传统佚名"),
            source = SongSource.BUILTIN,
            lrc = """
                [00:00.00]两只老虎，两只老虎
                [00:04.36]跑得快，跑得快
                [00:08.73]一只没有眼睛，一只没有尾巴
                [00:13.09]真奇怪，真奇怪
                [00:17.45]两只老虎，两只老虎
                [00:21.82]跑得快，跑得快
                [00:26.18]一只没有眼睛，一只没有尾巴
                [00:30.55]真奇怪，真奇怪
            """.trimIndent(),
        ),
        Song(
            id = "builtin:happy_birthday",
            title = "生日快乐",
            artist = "传统",
            language = "zh",
            tags = listOf("儿歌", "生日"),
            durationSec = 24,
            kind = MediaKind.SYNTH,
            synthId = "happy_birthday",
            license = LicenseInfo(PD, attribution = "旋律：传统；歌词：通用祝福语"),
            source = SongSource.BUILTIN,
            lrc = """
                [00:00.00]祝你生日快乐
                [00:04.00]祝你生日快乐
                [00:08.00]祝你生日快乐
                [00:12.00]祝你生日快乐
            """.trimIndent(),
        ),
        Song(
            id = "builtin:farewell",
            title = "送别",
            artist = "李叔同",
            language = "zh",
            tags = listOf("经典", "学堂乐歌"),
            durationSec = 60,
            kind = MediaKind.SYNTH,
            synthId = "farewell",
            license = LicenseInfo(PD, attribution = "旋律：John P. Ordway；词：李叔同"),
            source = SongSource.BUILTIN,
            lrc = """
                [00:00.00]长亭外，古道边，芳草碧连天
                [00:10.00]晚风拂柳笛声残，夕阳山外山
                [00:20.00]天之涯，地之角，知交半零落
                [00:30.00]人生难得是欢聚，唯有别离多
                [00:40.00]长亭外，古道边，芳草碧连天
                [00:50.00]问君此去几时还，来时莫徘徊
            """.trimIndent(),
        ),
        Song(
            id = "builtin:jasmine",
            title = "茉莉花",
            artist = "江苏民歌",
            language = "zh",
            tags = listOf("民歌", "经典"),
            durationSec = 60,
            kind = MediaKind.SYNTH,
            synthId = "jasmine",
            license = LicenseInfo(PD, attribution = "江苏民歌，传统"),
            source = SongSource.BUILTIN,
            lrc = """
                [00:00.00]好一朵美丽的茉莉花
                [00:08.57]好一朵美丽的茉莉花
                [00:17.14]芬芳美丽满枝桠
                [00:25.71]又香又白人人夸
                [00:34.29]让我来将你摘下
                [00:42.86]送给别人家
                [00:51.43]茉莉花呀茉莉花
            """.trimIndent(),
        ),
        Song(
            id = "builtin:wuxijing",
            title = "无锡景",
            artist = "江苏民歌",
            language = "zh",
            tags = listOf("民歌", "江苏", "江南"),
            durationSec = 57,
            kind = MediaKind.SYNTH,
            synthId = "wuxijing",
            license = LicenseInfo(PD, attribution = "江苏民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]我有一段情呀 唱拨拉诸公听
                [00:05.71]诸公各位 静呀静静心呀
                [00:11.43]让我来唱一段 无锡景呀
                [00:17.14]细细呀到到呀 唱拨拉诸公听
                [00:28.57]我有一段情呀 唱拨拉诸公听
                [00:34.29]诸公各位 静呀静静心呀
                [00:40.00]让我来唱一段 无锡景呀
                [00:45.71]细细呀到到呀 唱拨拉诸公听
            """.trimIndent(),
        ),
        Song(
            id = "builtin:zizhudiao",
            title = "紫竹调",
            artist = "江南民歌",
            language = "zh",
            tags = listOf("民歌", "江南", "沪剧"),
            durationSec = 57,
            kind = MediaKind.SYNTH,
            synthId = "zizhudiao",
            license = LicenseInfo(PD, attribution = "江南民歌（沪剧曲牌），传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]一根紫竹直苗苗
                [00:02.86]送与哥哥做管箫
                [00:05.71]箫儿对着口 口儿对着箫
                [00:08.57]箫中吹出鲜花调
                [00:11.43]问哥哥呀
                [00:17.14]这管箫儿好不好
                [00:28.57]一根紫竹直苗苗
                [00:31.43]送与哥哥做管箫
                [00:34.29]箫儿对着口 口儿对着箫
                [00:37.14]箫中吹出鲜花调
                [00:40.00]问哥哥呀
                [00:45.71]这管箫儿好不好
            """.trimIndent(),
        ),
        Song(
            id = "builtin:fengyang",
            title = "凤阳花鼓",
            artist = "安徽民歌",
            language = "zh",
            tags = listOf("民歌", "安徽", "花鼓"),
            durationSec = 40,
            kind = MediaKind.SYNTH,
            synthId = "fengyang",
            license = LicenseInfo(PD, attribution = "安徽民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]说凤阳 道凤阳
                [00:05.00]凤阳本是好地方
                [00:10.00]自从出了朱皇帝
                [00:15.00]十年倒有九年荒
                [00:20.00]大户人家卖骡马
                [00:25.00]小户人家卖儿郎
                [00:30.00]奴家没有儿郎卖
                [00:35.00]身背花鼓走四方
            """.trimIndent(),
        ),
        Song(
            id = "builtin:fangma",
            title = "放马山歌",
            artist = "云南民歌",
            language = "zh",
            tags = listOf("民歌", "云南", "山歌"),
            durationSec = 33,
            kind = MediaKind.SYNTH,
            synthId = "fangma",
            license = LicenseInfo(PD, attribution = "云南民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]正月放马喔噜噜的正月正哟
                [00:02.73]赶起马来登路程
                [00:05.45]哟哦 登路程
                [00:08.18]二月放马喔噜噜的百草发哟
                [00:10.91]小马吃草顺山爬
                [00:13.64]哟哦 顺山爬
                [00:16.36]正月放马喔噜噜的正月正哟
                [00:19.09]赶起马来登路程
                [00:21.82]哟哦 登路程
                [00:24.55]二月放马喔噜噜的百草发哟
                [00:27.27]小马吃草顺山爬
                [00:30.00]哟哦 顺山爬
            """.trimIndent(),
        ),
        Song(
            id = "builtin:mengjiangnv",
            title = "孟姜女",
            artist = "江苏民歌",
            language = "zh",
            tags = listOf("民歌", "江苏", "春调"),
            durationSec = 64,
            kind = MediaKind.SYNTH,
            synthId = "mengjiangnv",
            license = LicenseInfo(PD, attribution = "江苏民歌（春调），传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]正月里来是新春
                [00:08.00]家家户户点红灯
                [00:16.00]别人家家团圆聚
                [00:24.00]孟姜女丈夫造长城
                [00:32.00]二月里来暖洋洋
                [00:40.00]燕子双双到南方
                [00:48.00]燕窝造在画梁上
                [00:56.00]孟姜女丈夫在何方
            """.trimIndent(),
        ),
        Song(
            id = "builtin:xiaobaicai",
            title = "小白菜",
            artist = "河北民歌",
            language = "zh",
            tags = listOf("民歌", "河北", "儿歌"),
            durationSec = 40,
            kind = MediaKind.SYNTH,
            synthId = "xiaobaicai",
            license = LicenseInfo(PD, attribution = "河北民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]小白菜呀 地里黄呀
                [00:10.00]三两岁呀 没了娘呀
                [00:20.00]跟着爹爹 还好过呀
                [00:30.00]就怕爹爹 娶后娘呀
            """.trimIndent(),
        ),
        Song(
            id = "builtin:lanhuahua",
            title = "兰花花",
            artist = "陕北民歌",
            language = "zh",
            tags = listOf("民歌", "陕北"),
            durationSec = 51,
            kind = MediaKind.SYNTH,
            synthId = "lanhuahua",
            license = LicenseInfo(PD, attribution = "陕北民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]青线线那个蓝线线 蓝格英英的彩
                [00:06.32]生下一个兰花花 实实的爱死人
                [00:12.63]五谷里那个田苗子 数上高粱高
                [00:18.95]一十三省的女儿哟 数上兰花花好
                [00:25.26]青线线那个蓝线线 蓝格英英的彩
                [00:31.58]生下一个兰花花 实实的爱死人
                [00:37.89]五谷里那个田苗子 数上高粱高
                [00:44.21]一十三省的女儿哟 数上兰花花好
            """.trimIndent(),
        ),
        Song(
            id = "builtin:yangliuqing",
            title = "杨柳青",
            artist = "扬州民歌",
            language = "zh",
            tags = listOf("民歌", "江苏", "扬州"),
            durationSec = 38,
            kind = MediaKind.SYNTH,
            synthId = "yangliuqing",
            license = LicenseInfo(PD, attribution = "扬州民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]早啊晨 下啊田 露啊水多㖸
                [00:02.40]嗬嗬依嗬嗬
                [00:04.80]点点露水润麦苗啊
                [00:07.20]杨柳叶子青啊㖸
                [00:09.60]七搭七呢嘣啊㖸 杨柳石子松啊㖸
                [00:14.40]松又松㖸 嘣又嘣㖸 松松么青又青㖸
                [00:19.20]早啊晨 下啊田 露啊水多㖸
                [00:21.60]嗬嗬依嗬嗬
                [00:24.00]点点露水润麦苗啊
                [00:26.40]杨柳叶子青啊㖸
                [00:28.80]七搭七呢嘣啊㖸 杨柳石子松啊㖸
                [00:33.60]松又松㖸 嘣又嘣㖸 松松么青又青㖸
            """.trimIndent(),
        ),
        Song(
            id = "builtin:xiuhebao",
            title = "绣荷包",
            artist = "山西民歌",
            language = "zh",
            tags = listOf("民歌", "山西"),
            durationSec = 48,
            kind = MediaKind.SYNTH,
            synthId = "xiuhebao",
            license = LicenseInfo(PD, attribution = "山西民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]初一到十五
                [00:03.00]十五的月儿高
                [00:06.00]那春风摆动
                [00:09.00]杨呀杨柳梢
                [00:12.00]三月桃花开
                [00:15.00]情人捎书来
                [00:18.00]捎书书带信信
                [00:21.00]要一个荷包袋
                [00:24.00]初一到十五
                [00:27.00]十五的月儿高
                [00:30.00]那春风摆动
                [00:33.00]杨呀杨柳梢
                [00:36.00]三月桃花开
                [00:39.00]情人捎书来
                [00:42.00]捎书书带信信
                [00:45.00]要一个荷包袋
            """.trimIndent(),
        ),
        Song(
            id = "builtin:xiaofangniu",
            title = "小放牛",
            artist = "河北民歌",
            language = "zh",
            tags = listOf("民歌", "河北", "对唱"),
            durationSec = 38,
            kind = MediaKind.SYNTH,
            synthId = "xiaofangniu",
            license = LicenseInfo(PD, attribution = "河北民歌，传统（佚名）"),
            source = SongSource.BUILTIN,
            addedAt = "2026-11-30",
            lrc = """
                [00:00.00]天上的桫椤什么人来栽
                [00:02.40]地上的黄河什么人来开
                [00:04.80]什么人把守三关口
                [00:07.20]什么人出家一去没回来
                [00:09.60]天上的桫椤王母娘娘栽
                [00:12.00]地上的黄河老龙王来开
                [00:14.40]杨六郎把守三关口
                [00:16.80]韩湘子出家一去没回来
                [00:19.20]天上的桫椤什么人来栽
                [00:21.60]地上的黄河什么人来开
                [00:24.00]什么人把守三关口
                [00:26.40]什么人出家一去没回来
                [00:28.80]天上的桫椤王母娘娘栽
                [00:31.20]地上的黄河老龙王来开
                [00:33.60]杨六郎把守三关口
                [00:36.00]韩湘子出家一去没回来
            """.trimIndent(),
        ),
        Song(
            id = "builtin:jingle_bells",
            title = "Jingle Bells",
            artist = "James Lord Pierpont",
            language = "en",
            tags = listOf("儿歌", "英文", "圣诞"),
            durationSec = 48,
            kind = MediaKind.SYNTH,
            synthId = "jingle_bells",
            license = LicenseInfo(PD, attribution = "词曲：James Lord Pierpont（1857）"),
            source = SongSource.BUILTIN,
            lrc = """
                [00:00.00]Jingle bells, jingle bells, jingle all the way
                [00:12.00]Oh what fun it is to ride in a one-horse open sleigh
                [00:24.00]Jingle bells, jingle bells, jingle all the way
                [00:36.00]Oh what fun it is to ride in a one-horse open sleigh
            """.trimIndent(),
        ),
        Song(
            id = "builtin:ode_to_joy",
            title = "欢乐颂",
            artist = "贝多芬",
            language = "纯音乐",
            tags = listOf("纯音乐", "古典"),
            durationSec = 40,
            kind = MediaKind.SYNTH,
            synthId = "ode_to_joy",
            license = LicenseInfo(PD, attribution = "曲：贝多芬《第九交响曲》第四乐章主题"),
            source = SongSource.BUILTIN,
            lrc = null,
        ),
        Song(
            id = "builtin:greensleeves",
            title = "绿袖子",
            artist = "英国传统",
            language = "纯音乐",
            tags = listOf("纯音乐", "英文", "古典"),
            durationSec = 45,
            kind = MediaKind.SYNTH,
            synthId = "greensleeves",
            license = LicenseInfo(PD, attribution = "英国传统民谣"),
            source = SongSource.BUILTIN,
            lrc = null,
        ),
    )

    /** 按 synthId 取编曲数据；未知 id 返回 null。 */
    fun chartFor(synthId: String?): SynthSong? = synthId?.let { BuiltinCharts.charts[it] }
}
