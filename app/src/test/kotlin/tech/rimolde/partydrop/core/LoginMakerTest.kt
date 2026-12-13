package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class LoginMakerTest {
    @Test fun matchesTheScriptsFormat() {
        repeat(100) {
            val l = LoginMaker.make(Random(it.toLong()))
            assertTrue(l.user, Regex("admin_[a-z0-9]{6}").matches(l.user))
            assertTrue(l.password, Regex("[A-Za-z0-9]{20}").matches(l.password))
        }
    }

    @Test fun savedLineRoundTrips() {
        val l = LoginMaker.make(Random(1))
        assertEquals(l, Login.parse(l.toLine() + "\n"))
    }

    @Test fun rejectsForeignLines() {
        assertNull(Login.parse(""))
        assertNull(Login.parse("root hunter2"))
        assertNull(Login.parse("admin_abc123 short"))
    }
}
