package tech.rimolde.partydrop.update

import android.os.Build
import tech.rimolde.partydrop.BuildConfig
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.core.ReleaseCheck
import tech.rimolde.partydrop.net.GitHub

/** A newer app release, with where to read about it and the APK for this phone. */
data class AppUpdateInfo(val version: String, val pageUrl: String, val apkUrl: String?)

/** The app's own update check. Blocking: call off the UI thread. */
object AppUpdate {
    fun check(): AppUpdateInfo? {
        val latest = try {
            GitHub.latestRelease(Constants.APP_REPO)
        } catch (e: Exception) {
            return null // No release yet, offline or rate-limited: nothing to announce.
        }
        val newer = ReleaseCheck.newerApp(BuildConfig.VERSION_NAME, latest) ?: return null
        val abi = Build.SUPPORTED_ABIS.firstOrNull { it == "arm64-v8a" || it == "x86_64" }
        val apk = abi?.let { latest.apkFor(it)?.url }
        return AppUpdateInfo(newer, "${Constants.APP_REPO_URL}/releases/tag/${latest.tag}", apk)
    }
}
