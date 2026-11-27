package com.boai.baktv.playback

import com.boai.baktv.data.model.Song

/** 根据曲目类型创建播放引擎：内置曲目用合成器，其余用 Media3。 */
fun interface EngineFactory {
    fun create(song: Song): PlaybackEngine
}
