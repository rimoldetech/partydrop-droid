package tech.rimolde.partydrop.storage

import android.content.Context
import tech.rimolde.partydrop.Constants
import java.io.File

/**
 * The app's own folder in private storage, the scripts' pdd/ in all but
 * location. Both the screens and the server process use it.
 */
class AppFiles(context: Context) {
    private val app = context.applicationContext

    val pdd: File = File(app.filesDir, Constants.DATA_DIR)
    val state: File = File(pdd, "state")
    val tmp: File = File(pdd, "tmp")
    val sfxUnpack: File = File(tmp, "sfx")

    val sfx: File get() = File(pdd, Constants.SFX_FILE)
    val versions: File get() = File(pdd, Constants.VERSIONS_FILE)
    val config: File get() = File(pdd, Constants.CONFIG_FILE)
    val custom: File get() = File(pdd, Constants.CUSTOM_FILE)
    val login: File get() = File(pdd, Constants.LOGIN_FILE)
    val serverState: File get() = File(pdd, Constants.STATE_FILE)
    val log: File get() = File(pdd, Constants.LOG_FILE)
    val cloudflaredConfig: File get() = File(pdd, Constants.CLOUDFLARED_CONFIG_FILE)
    val advisory: File get() = File(pdd, Constants.ADVISORY_FILE)
    val cloudflared: File get() = File(app.applicationInfo.nativeLibraryDir, Constants.CLOUDFLARED_LIB)

    /** Folders that must never be shared, since they hold the login. */
    val privateDirs: List<String>
        get() = listOfNotNull(app.filesDir.parentFile?.path, app.filesDir.path, app.cacheDir.path) +
            listOfNotNull(app.getExternalFilesDir(null)?.parentFile?.path)

    fun ensure() {
        for (dir in listOf(pdd, state, tmp)) dir.mkdirs()
    }

    /** The copyparty release tag recorded in versions.txt, or null. */
    fun copypartyTag(): String? = readVersions()["copyparty"]

    fun setCopypartyTag(tag: String) {
        val v = readVersions().toMutableMap()
        v["copyparty"] = tag
        versions.writeText(v.entries.joinToString("") { "${it.key}=${it.value}\n" })
    }

    private fun readVersions(): Map<String, String> {
        if (!versions.isFile) return emptyMap()
        return versions.readLines().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i > 0) line.substring(0, i) to line.substring(i + 1) else null
        }.toMap()
    }

    /** custom.conf, created from the template the first time. */
    fun customText(): String {
        ensure()
        if (!custom.isFile) resetCustom()
        return custom.readText()
    }

    fun resetCustom() {
        ensure()
        custom.writeText(app.assets.open(Constants.CUSTOM_TEMPLATE_ASSET).bufferedReader().use { it.readText() })
    }

    fun configTemplate(): String =
        app.assets.open(Constants.CONFIG_TEMPLATE_ASSET).bufferedReader().use { it.readText() }
}
