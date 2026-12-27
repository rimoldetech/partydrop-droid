package tech.rimolde.partydrop.net

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

class PortCheckTest {
    @Test
    fun `an app on loopback only counts`() {
        val other = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        other.use { assertTrue(PortCheck.inUse(it.localPort)) }
        assertFalse(PortCheck.inUse(other.localPort))
    }

    @Test
    fun `an app on every address counts`() {
        val other = ServerSocket(0)
        other.use { assertTrue(PortCheck.inUse(it.localPort)) }
        assertFalse(PortCheck.inUse(other.localPort))
    }

    @Test
    fun `connections left over from the last run don't count`() {
        // The side that closes first keeps the port in TIME_WAIT for a while.
        // Stop followed by Start has to work in that time.
        val port = ServerSocket().use { server ->
            server.reuseAddress = true
            server.bind(InetSocketAddress("127.0.0.1", 0))
            Socket("127.0.0.1", server.localPort).use { client ->
                server.accept().close()
                client.getInputStream().read()
            }
            server.localPort
        }
        assertFalse(PortCheck.inUse(port))
    }
}
