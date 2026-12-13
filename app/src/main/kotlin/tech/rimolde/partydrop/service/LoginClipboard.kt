package tech.rimolde.partydrop.service

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

/** Puts the login on the clipboard in the scripts' format, marked sensitive. */
object LoginClipboard {
    fun text(user: String, password: String, tunnelUrl: String?): String = buildString {
        if (tunnelUrl != null) append("URL:  ").append(tunnelUrl).append('\n')
        append("User: ").append(user).append('\n')
        append("Pass: ").append(password)
    }

    fun copy(context: Context, user: String, password: String, tunnelUrl: String?) {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText("partydrop login", text(user, password, tunnelUrl))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Keeps the password out of Android's clipboard preview.
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
    }
}
