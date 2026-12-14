package com.boai.baktv.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteActivityGateTest {

    @Test
    fun `新旧 Activity 交叠时不会误停手机点歌服务`() {
        var starts = 0
        var stops = 0
        val gate = RemoteActivityGate(onStart = { starts++ }, onStop = { stops++ })

        gate.attach()
        gate.attach() // 新 Activity 先创建
        gate.detach() // 旧 Activity 后销毁
        assertEquals(1, starts)
        assertEquals(0, stops)

        gate.detach()
        assertEquals(1, starts)
        assertEquals(1, stops)
    }

    @Test
    fun `完全退出再进入会重新启动服务`() {
        var starts = 0
        var stops = 0
        val gate = RemoteActivityGate(onStart = { starts++ }, onStop = { stops++ })

        gate.attach()
        gate.detach()
        gate.attach()
        gate.detach()

        assertEquals(2, starts)
        assertEquals(2, stops)
    }

    @Test
    fun `多余的 detach 不会让计数变负`() {
        var starts = 0
        var stops = 0
        val gate = RemoteActivityGate(onStart = { starts++ }, onStop = { stops++ })

        gate.detach()
        gate.attach()
        gate.detach()
        gate.detach()

        assertEquals(1, starts)
        assertEquals(1, stops)
    }
}
