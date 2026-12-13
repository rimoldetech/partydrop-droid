package tech.rimolde.partydrop.start

import android.content.Intent

/** Everything one start needs, carried from the screens to the server process. */
data class StartRequest(
    val folder: String,
    val port: Int,
    val tunnel: Boolean,
    val localOnly: Boolean,
    val offline: Boolean,
    val copyLogin: Boolean,
    val reuseLogin: Boolean,
) {
    fun putInto(intent: Intent): Intent = intent.apply {
        putExtra(FOLDER, folder)
        putExtra(PORT, port)
        putExtra(TUNNEL, tunnel)
        putExtra(LOCAL_ONLY, localOnly)
        putExtra(OFFLINE, offline)
        putExtra(COPY_LOGIN, copyLogin)
        putExtra(REUSE_LOGIN, reuseLogin)
    }

    companion object {
        private const val FOLDER = "folder"
        private const val PORT = "port"
        private const val TUNNEL = "tunnel"
        private const val LOCAL_ONLY = "localOnly"
        private const val OFFLINE = "offline"
        private const val COPY_LOGIN = "copyLogin"
        private const val REUSE_LOGIN = "reuseLogin"

        fun from(intent: Intent, defaultPort: Int): StartRequest = StartRequest(
            folder = intent.getStringExtra(FOLDER).orEmpty(),
            port = intent.getIntExtra(PORT, defaultPort),
            tunnel = intent.getBooleanExtra(TUNNEL, false),
            localOnly = intent.getBooleanExtra(LOCAL_ONLY, false),
            offline = intent.getBooleanExtra(OFFLINE, false),
            copyLogin = intent.getBooleanExtra(COPY_LOGIN, true),
            reuseLogin = intent.getBooleanExtra(REUSE_LOGIN, false),
        )
    }
}
