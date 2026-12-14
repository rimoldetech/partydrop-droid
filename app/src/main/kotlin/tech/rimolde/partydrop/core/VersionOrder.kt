package tech.rimolde.partydrop.core

/**
 * Release order: 1.1.0.0 > 1.1.0.0-rc2 > 1.1.0.0-rc1 > 1.0.0.1 > 1.0.0.0,
 * rc10 after rc9. The fourth part counts cloudflared-only releases; a
 * three-part version counts as .0, the way the partydrop scripts number
 * theirs. A leading v is ignored.
 */
object VersionOrder {
    private val SHAPE = Regex("""^v?(\d+)\.(\d+)\.(\d+)(?:\.(\d+))?(?:-(.+))?$""")
    private val LABEL = Regex("""^([^0-9]*)([0-9]+)$""")

    private class Parsed(val parts: List<Long>, val pre: String)

    private fun parse(text: String): Parsed? {
        val m = SHAPE.matchEntire(text.trim()) ?: return null
        val parts = (1..3).map { m.groupValues[it].toLongOrNull() ?: return null } +
            (m.groupValues[4].ifEmpty { "0" }.toLongOrNull() ?: return null)
        return Parsed(parts, m.groupValues[5])
    }

    /** True when [candidate] is newer than [current]; false when either is unreadable. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parse(candidate) ?: return false
        val b = parse(current) ?: return false
        for (i in 0..3) {
            if (a.parts[i] != b.parts[i]) return a.parts[i] > b.parts[i]
        }
        if (a.pre.isEmpty()) return b.pre.isNotEmpty()
        if (b.pre.isEmpty()) return false
        val la = LABEL.matchEntire(a.pre)
        val lb = LABEL.matchEntire(b.pre)
        if (la != null && lb != null && la.groupValues[1] == lb.groupValues[1]) {
            return la.groupValues[2].toBigInteger() > lb.groupValues[2].toBigInteger()
        }
        return a.pre > b.pre
    }

    /** The version without a build-type suffix such as -test. */
    fun release(name: String): String = name.removeSuffix("-test")
}
