package tech.rimolde.partydrop.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import tech.rimolde.partydrop.core.Connection

/** Reads what Android says about the connection the phone is using now. */
object ConnectionType {
    fun current(context: Context): Connection {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return Connection.UNMETERED
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return Connection.UNMETERED
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Connection.MOBILE
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) -> Connection.METERED_WIFI
            else -> Connection.UNMETERED
        }
    }
}
