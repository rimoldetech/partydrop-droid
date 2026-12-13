package tech.rimolde.partydrop.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tech.rimolde.partydrop.storage.AppFiles
import tech.rimolde.partydrop.storage.ServerState

/** The notification's Copy login button. */
class NotificationActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COPY_LOGIN) return
        val s = ServerState.read(AppFiles(context).serverState)
        if (s.user.isNotEmpty()) LoginClipboard.copy(context, s.user, s.password, s.tunnelUrl)
    }

    companion object {
        const val ACTION_COPY_LOGIN = "tech.rimolde.partydrop.COPY_LOGIN"
    }
}
