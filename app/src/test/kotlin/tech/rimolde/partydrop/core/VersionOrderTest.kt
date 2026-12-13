package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionOrderTest {
    private fun check(a: String, b: String, want: Boolean) =
        assertEquals("$a newer than $b", want, VersionOrder.isNewer(a, b))

    @Test fun ordersReleases() {
        check("1.3.0", "1.2.0", true)
        check("1.2.0", "1.3.0", false)
        check("1.3.0", "1.3.0", false)
        check("v1.3.1", "1.3.0", true)
        check("2.0.0", "1.9.9", true)
        check("1.10.0", "1.9.0", true)
        check("1.2.10", "1.2.9", true)
    }

    @Test fun releaseBeatsItsCandidates() {
        check("1.3.0", "1.3.0-rc2", true)
        check("1.3.0-rc2", "1.3.0", false)
        check("1.3.0-rc2", "1.3.0-rc1", true)
        check("1.3.0-rc10", "1.3.0-rc9", true)
        check("1.3.0-rc1", "1.2.0", true)
        check("1.3.0-beta1", "1.3.0-alpha2", true)
    }

    @Test fun unreadableIsNeverNewer() {
        check("1.3", "1.2.0", false)
        check("1.3.0.1", "1.2.0", false)
        check("latest", "1.2.0", false)
        check("1.3.0", "junk", false)
    }

    @Test fun stripsTestSuffix() = assertEquals("0.1.0", VersionOrder.release("0.1.0-test"))
}
