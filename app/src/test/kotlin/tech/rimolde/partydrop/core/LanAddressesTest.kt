package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LanAddressesTest {
    @Test fun wifiFirstThenHotspot() {
        val found = listOf("rmnet0" to "10.1.2.3", "ap0" to "192.168.43.1", "wlan0" to "192.168.1.20")
        assertEquals(listOf("192.168.1.20", "192.168.43.1", "10.1.2.3"), LanAddresses.order(found))
    }

    @Test fun urls() = assertEquals(listOf("http://1.2.3.4:3923"), LanAddresses.urls(3923, listOf("1.2.3.4")))
}
