package tech.rimolde.partydrop.net

import java.io.IOException
import java.net.BindException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * Tells whether another app already has a port. Checked before the tunnel
 * starts, since the tunnel would otherwise put that app on the internet until
 * copyparty gives up on the port.
 */
object PortCheck {
    fun inUse(port: Int): Boolean = answers("127.0.0.1", port) || answers("::1", port) || taken(port)

    private fun answers(host: String, port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), 500) }
        true
    } catch (e: IOException) {
        false
    }

    /** Catches an app that only listens on one of the phone's other addresses. */
    private fun taken(port: Int): Boolean = try {
        ServerSocket().use {
            it.reuseAddress = true
            it.bind(InetSocketAddress(port))
        }
        false
    } catch (e: BindException) {
        // Not for "permission denied", which copyparty explains itself.
        e.message.orEmpty().contains("in use")
    } catch (e: IOException) {
        false
    }
}
