package com.boai.baktv.data.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NasConfigFactoryTest {

    @Test
    fun `合法 http 地址会去掉首尾空白和结尾斜杠`() {
        val config = NasConfigFactory.create("  http://192.168.1.10:5005/music/  ", " ktv ", "secret").getOrThrow()
        assertEquals("http://192.168.1.10:5005/music", config.baseUrl)
        assertEquals("ktv", config.username)
        assertEquals("secret", config.password)
        assertTrue(config.configured)
    }

    @Test
    fun `缺失协议或空地址给出明确错误`() {
        assertTrue(NasConfigFactory.create("192.168.1.10:5005/music", "", "").isFailure)
        assertTrue(NasConfigFactory.create("", "", "").isFailure)
        assertTrue(NasConfigFactory.create("ftp://nas/music", "", "").isFailure)
        assertTrue(NasConfigFactory.create("http://", "", "").isFailure)
    }
}
