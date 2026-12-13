package tech.rimolde.partydrop.core

import java.io.File
import java.security.MessageDigest

/** Checks downloads against the SHA256 GitHub lists for each release file. */
object DigestCheck {
    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** True when [file] matches GitHub's digest, written "sha256:<hex>". */
    fun matches(file: File, digest: String): Boolean {
        val want = digest.removePrefix("sha256:").lowercase()
        return want.length == 64 && sha256(file) == want
    }
}
