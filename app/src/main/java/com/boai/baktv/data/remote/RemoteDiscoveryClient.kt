package com.boai.baktv.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class DiscoveredTv(
    val name: String,
    val ip: String,
    val port: Int,
    val token: String,
) {
    val url: String get() = "http://$ip:$port/r/$token/"
}

/** 手机端 UDP 广播发现同一 Wi-Fi 下的电视。 */
object RemoteDiscoveryClient {

    suspend fun discover(timeoutMs: Int = 2_200): List<DiscoveredTv> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, DiscoveredTv>()
        val socket = runCatching {
            DatagramSocket().apply {
                broadcast = true
                soTimeout = 400
            }
        }.getOrNull() ?: return@withContext emptyList()
        try {
            val payload = "BAKTV_DISCOVER".toByteArray(Charsets.UTF_8)
            val targets = buildList {
                add(InetAddress.getByName("255.255.255.255"))
                runCatching {
                    val local = java.net.NetworkInterface.getNetworkInterfaces().toList()
                        .flatMap { it.inetAddresses.toList() }
                        .firstOrNull { !it.isLoopbackAddress && it is java.net.Inet4Address }
                    val bytes = local?.address
                    if (bytes != null && bytes.size == 4) {
                        add(InetAddress.getByAddress(byteArrayOf(bytes[0], bytes[1], bytes[2], -1)))
                    }
                }
            }.distinct()
            targets.forEach { address ->
                runCatching {
                    socket.send(DatagramPacket(payload, payload.size, address, RemoteServer.DISCOVERY_PORT))
                }
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            val buffer = ByteArray(1024)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val raw = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val json = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                    val ip = json.optString("ip").ifBlank { packet.address.hostAddress }
                    val port = json.optInt("port", 0)
                    val token = json.optString("token")
                    if (port <= 0 || token.isBlank()) continue
                    val item = DiscoveredTv(json.optString("name", "BAKTV"), ip, port, token)
                    found[item.url] = item
                } catch (_: SocketTimeoutException) {
                    // 继续等到总超时
                }
            }
        } finally {
            runCatching { socket.close() }
        }
        found.values.toList()
    }
}
