package com.boai.baktv.util

import java.net.Inet4Address
import java.net.NetworkInterface

/** 获取电视在局域网中的 IPv4 地址（优先 wlan0）。 */
object NetworkUtils {

    fun lanIp(): String? = runCatching {
        val interfaces = mutableListOf<NetworkInterface>()
        val enumeration = NetworkInterface.getNetworkInterfaces() ?: return null
        while (enumeration.hasMoreElements()) interfaces += enumeration.nextElement()

        val ordered = interfaces.sortedByDescending { it.name.startsWith("wlan") }
        for (networkInterface in ordered) {
            if (!networkInterface.isUp || networkInterface.isLoopback) continue
            val addresses = networkInterface.inetAddresses
            while (addresses.hasMoreElements()) {
                val address = addresses.nextElement()
                if (address is Inet4Address && !address.isLoopbackAddress && address.isSiteLocalAddress) {
                    return address.hostAddress
                }
            }
        }
        null
    }.getOrNull()
}
