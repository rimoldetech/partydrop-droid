package tech.rimolde.partydrop.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.MainActivity
import tech.rimolde.partydrop.R
import tech.rimolde.partydrop.storage.ServerState

/** The permanent notification while the server runs: links, Stop, Copy login. */
object ServerNotification {
    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(Constants.NOTIFICATION_CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(Constants.NOTIFICATION_CHANNEL, "Server", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while partydrop is sharing a folder"
                setShowBadge(false)
            },
        )
    }

    fun build(context: Context, state: ServerState): Notification {
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            context, 1,
            Intent(context, ServerService::class.java).setAction(ServerService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val title = when (state.phase) {
            ServerState.Phase.RUNNING -> "Sharing ${state.folder.substringAfterLast('/')}"
            ServerState.Phase.STOPPING -> "Stopping"
            else -> "Starting"
        }
        val lines = buildList {
            if (state.phase == ServerState.Phase.RUNNING) {
                state.tunnelUrl?.let { add(it) }
                addAll(state.lanUrls)
            } else {
                add(state.message)
            }
        }
        val builder = Notification.Builder(context, Constants.NOTIFICATION_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(lines.firstOrNull().orEmpty())
            .setStyle(Notification.BigTextStyle().bigText(lines.joinToString("\n")))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
        // Android 12+ may hold a new service's notification back 10 seconds; show it now.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        if (state.phase == ServerState.Phase.RUNNING) {
            val copy = PendingIntent.getBroadcast(
                context, 2,
                Intent(context, NotificationActions::class.java).setAction(NotificationActions.ACTION_COPY_LOGIN),
                PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(Notification.Action.Builder(null, "Copy login", copy).build())
        }
        return builder.build()
    }
}
