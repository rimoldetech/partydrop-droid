package tech.rimolde.partydrop.core

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataWarningTest {
    @Test fun noTunnelNoWarning() {
        Connection.entries.forEach { assertNull(DataWarning.text(tunnel = false, connection = it)) }
    }

    @Test fun unmeteredNoWarning() = assertNull(DataWarning.text(tunnel = true, connection = Connection.UNMETERED))

    @Test fun mobileDataWarns() {
        val text = DataWarning.text(tunnel = true, connection = Connection.MOBILE)
        assertNotNull(text)
        assertTrue(text!!.contains("mobile data"))
    }

    @Test fun meteredWifiWarns() = assertNotNull(DataWarning.text(tunnel = true, connection = Connection.METERED_WIFI))
}
