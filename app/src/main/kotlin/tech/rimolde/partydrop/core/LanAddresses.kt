package tech.rimolde.partydrop.core

import java.net.Inet4Address
import java.net.NetworkInterface

/** The phone's own addresses that people on the same network can reach. */
object LanAddresses {
    /** IPv4 addresses of interfaces that are up, Wi-Fi first, then hotspot. */
    fun find(): List<String> {
        val found = mutableListOf<Pair<String, String>>()
        val interfaces = try {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        } catch (e: Exception) {
            emptyList()
        }
        for (nif in interfaces) {
            val usable = try { nif.isUp && !nif.isLoopback } catch (e: Exception) { false }
            if (!usable) continue
            for (addr in nif.inetAddresses.toList()) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    addr.hostAddress?.let { found += nif.name to it }
                }
            }
        }
        return order(found)
    }

    /** Wi-Fi (wlan) first, hotspot (ap, swlan) next, mobile data and the rest last. */
    fun order(found: List<Pair<String, String>>): List<String> {
        fun rank(name: String) = when {
            name.startsWith("wlan") -> 0
            name.startsWith("ap") || name.startsWith("swlan") -> 1
            name.startsWith("eth") -> 2
            else -> 3
        }
        return found.sortedBy { rank(it.first) }.map { it.second }.distinct()
    }

    fun urls(port: Int, addresses: List<String>): List<String> = addresses.map { "http://$it:$port" }
}
