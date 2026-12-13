package tech.rimolde.partydrop.core

import java.io.File

/**
 * When copyparty stops itself over a security advisory it writes
 * vuln_advisory.json: the advisory's URL on the first line, then JSON.
 */
object AdvisoryResult {
    /** The advisory's URL, or null when there's no advisory file. */
    fun url(file: File): String? {
        if (!file.isFile) return null
        val first = file.useLines { it.firstOrNull() }?.trim().orEmpty()
        return first.ifEmpty { null }
    }
}
