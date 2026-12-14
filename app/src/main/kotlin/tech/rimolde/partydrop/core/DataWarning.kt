package tech.rimolde.partydrop.core

/** What the phone's internet connection costs, as far as Android knows. */
enum class Connection { UNMETERED, METERED_WIFI, MOBILE }

/**
 * Whether to warn about data use. Only the tunnel goes over the internet
 * connection: sharing on Wi-Fi or on the phone's own hotspot without the
 * tunnel stays on the local network and costs nothing.
 */
object DataWarning {
    fun text(tunnel: Boolean, connection: Connection): String? = when {
        !tunnel || connection == Connection.UNMETERED -> null
        connection == Connection.MOBILE ->
            "You're on mobile data. Everything that goes through the tunnel counts against your data plan, " +
                "both ways: someone uploading 1 GB to this phone uses 1 GB of it. Connect to Wi-Fi, " +
                "or turn the tunnel off in Settings, to avoid that."
        else ->
            "This Wi-Fi is marked as metered. Everything that goes through the tunnel counts against it, both ways."
    }
}
