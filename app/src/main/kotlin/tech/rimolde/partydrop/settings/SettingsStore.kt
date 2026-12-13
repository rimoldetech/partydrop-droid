package tech.rimolde.partydrop.settings

import android.content.Context
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.start.StartRequest

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Everything on the Settings screen, kept between launches. */
data class Settings(
    val folder: String = "",
    val tunnel: Boolean = false,
    val localOnly: Boolean = false,
    val port: Int = Constants.DEFAULT_PORT,
    val offline: Boolean = false,
    val copyLogin: Boolean = true,
    val reuseLogin: Boolean = false,
    val downloadUpdates: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val materialYou: Boolean = false,
    val batteryAsked: Boolean = false,
) {
    fun startRequest() = StartRequest(folder, port, tunnel, localOnly, offline, copyLogin, reuseLogin)
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings = Settings(
        folder = prefs.getString("folder", "").orEmpty(),
        tunnel = prefs.getBoolean("tunnel", false),
        localOnly = prefs.getBoolean("localOnly", false),
        port = prefs.getInt("port", Constants.DEFAULT_PORT),
        offline = prefs.getBoolean("offline", false),
        copyLogin = prefs.getBoolean("copyLogin", true),
        reuseLogin = prefs.getBoolean("reuseLogin", false),
        downloadUpdates = prefs.getBoolean("downloadUpdates", false),
        theme = runCatching { ThemeMode.valueOf(prefs.getString("theme", "SYSTEM").orEmpty()) }
            .getOrDefault(ThemeMode.SYSTEM),
        materialYou = prefs.getBoolean("materialYou", false),
        batteryAsked = prefs.getBoolean("batteryAsked", false),
    )

    fun save(s: Settings) {
        prefs.edit()
            .putString("folder", s.folder)
            .putBoolean("tunnel", s.tunnel)
            .putBoolean("localOnly", s.localOnly)
            .putInt("port", s.port)
            .putBoolean("offline", s.offline)
            .putBoolean("copyLogin", s.copyLogin)
            .putBoolean("reuseLogin", s.reuseLogin)
            .putBoolean("downloadUpdates", s.downloadUpdates)
            .putString("theme", s.theme.name)
            .putBoolean("materialYou", s.materialYou)
            .putBoolean("batteryAsked", s.batteryAsked)
            .apply()
    }
}
