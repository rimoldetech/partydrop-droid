package tech.rimolde.partydrop.core

/** A GitHub release as far as the app cares: its tag and its files. */
data class Release(val tag: String, val assets: List<Asset>) {
    data class Asset(val name: String, val url: String, val digest: String)

    fun asset(name: String): Asset? = assets.firstOrNull { it.name == name }

    /** The APK for this phone's CPU, named partydrop-<version>-<abi>.apk. */
    fun apkFor(abi: String): Asset? = assets.firstOrNull { it.name.endsWith("-$abi.apk") }
}

/** Compares what's installed with what's out. */
object ReleaseCheck {
    /** True when copyparty should be downloaded: missing, or a different release. */
    fun copypartyNeedsDownload(installedTag: String?, haveFile: Boolean, latest: Release): Boolean =
        !haveFile || installedTag != latest.tag

    /** The newer app version to announce, or null. */
    fun newerApp(currentVersion: String, latest: Release): String? {
        val tag = latest.tag.removePrefix("v")
        return if (VersionOrder.isNewer(tag, VersionOrder.release(currentVersion))) tag else null
    }
}
