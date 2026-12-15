package tech.rimolde.partydrop.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ConfigWriterTest {
    // The same template the app ships, read from its source folder.
    private val template = File("src/main/assets/copyparty.conf.in").readText()
    private val login = Login("admin_abc123", "A".repeat(20))

    private fun render(localOnly: Boolean = false, tunnel: String? = null) =
        ConfigWriter.render(template, ServerConfig(3923, localOnly, login, "/storage/emulated/0/partydrop", tunnel))

    @Test fun fillsEveryPlaceholder() {
        val out = render()
        assertFalse(out, out.contains('@'))
        assertTrue(out.contains("p: 3923"))
        assertTrue(out.contains("i: ::"))
        assertTrue(out.contains("admin_abc123: " + "A".repeat(20)))
        assertTrue(out.contains("\n  /storage/emulated/0/partydrop\n"))
        assertTrue(out.contains("A: admin_abc123"))
        assertTrue(out.contains("# no tunnel"))
        assertFalse(out.contains("u2sz: 1"))
        assertTrue(out.trimEnd().endsWith("% custom.conf"))
    }

    @Test fun localOnlyAndTunnel() {
        val out = render(localOnly = true, tunnel = "https://a-b.trycloudflare.com")
        assertTrue(out.contains("i: 127.0.0.1"))
        assertTrue(out.contains("site: https://a-b.trycloudflare.com/"))
        assertTrue(out.contains("\n  u2sz: 1\n"))
    }
}
