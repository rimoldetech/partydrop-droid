package tech.rimolde.partydrop.storage

import android.app.ActivityManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * What the server is doing, written by the server process and read by the
 * screens, which run in a different process. A small JSON file in pdd/.
 */
data class ServerState(
    val phase: Phase = Phase.STOPPED,
    val message: String = "",
    val lanUrls: List<String> = emptyList(),
    val tunnelUrl: String? = null,
    val tunnelProblem: String? = null,
    val user: String = "",
    val password: String = "",
    val folder: String = "",
    val advisoryUrl: String? = null,
    val pythonVersion: String = "",
) {
    enum class Phase { STARTING, RUNNING, STOPPING, STOPPED }

    val active: Boolean get() = phase != Phase.STOPPED

    fun toJson(): String = JSONObject().apply {
        put("phase", phase.name)
        put("message", message)
        put("lanUrls", JSONArray(lanUrls))
        put("tunnelUrl", tunnelUrl ?: JSONObject.NULL)
        put("tunnelProblem", tunnelProblem ?: JSONObject.NULL)
        put("user", user)
        put("password", password)
        put("folder", folder)
        put("advisoryUrl", advisoryUrl ?: JSONObject.NULL)
        put("pythonVersion", pythonVersion)
    }.toString()

    companion object {
        private const val SERVER_PROCESS_SUFFIX = ":server"

        fun read(file: File): ServerState {
            if (!file.isFile) return ServerState()
            return try {
                val j = JSONObject(file.readText())
                val urls = j.optJSONArray("lanUrls")
                ServerState(
                    phase = runCatching { Phase.valueOf(j.optString("phase")) }.getOrDefault(Phase.STOPPED),
                    message = j.optString("message"),
                    lanUrls = if (urls == null) emptyList() else List(urls.length()) { urls.getString(it) },
                    tunnelUrl = j.optString("tunnelUrl").takeIf { !j.isNull("tunnelUrl") && it.isNotEmpty() },
                    tunnelProblem = j.optString("tunnelProblem").takeIf { !j.isNull("tunnelProblem") && it.isNotEmpty() },
                    user = j.optString("user"),
                    password = j.optString("password"),
                    folder = j.optString("folder"),
                    advisoryUrl = j.optString("advisoryUrl").takeIf { !j.isNull("advisoryUrl") && it.isNotEmpty() },
                    pythonVersion = j.optString("pythonVersion"),
                )
            } catch (e: Exception) {
                ServerState()
            }
        }

        /** Written to a temporary file and moved into place, so a reader never sees half a file. */
        fun write(file: File, state: ServerState) {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(state.toJson())
            tmp.renameTo(file)
        }

        /**
         * The state as the screens should show it: if the file says the server
         * is up but its process is gone (Android killed it), it's stopped.
         */
        fun current(context: Context, file: File): ServerState {
            val s = read(file)
            if (s.active && !serverProcessAlive(context)) {
                return s.copy(
                    phase = Phase.STOPPED,
                    message = "The server was stopped by Android. See dontkillmyapp.com if this keeps happening.",
                    lanUrls = emptyList(),
                    tunnelUrl = null,
                )
            }
            return s
        }

        fun serverProcessAlive(context: Context): Boolean {
            val am = context.getSystemService(ActivityManager::class.java) ?: return false
            val name = context.packageName + SERVER_PROCESS_SUFFIX
            return am.runningAppProcesses.orEmpty().any { it.processName == name }
        }
    }
}
