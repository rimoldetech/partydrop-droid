package tech.rimolde.partydrop.storage

import android.net.Uri
import android.provider.DocumentsContract

/**
 * Android's folder picker hands back a document address. copyparty needs a
 * path, and with All files access the app can use one, so this turns the
 * address back into a path: internal storage or an SD card by its volume ID.
 */
object FolderPath {
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    /** The path for a picked folder, or null when it isn't on this phone's storage. */
    fun fromTreeUri(uri: Uri): String? {
        if (uri.authority != EXTERNAL_STORAGE_AUTHORITY) return null
        val docId = try {
            DocumentsContract.getTreeDocumentId(uri)
        } catch (e: IllegalArgumentException) {
            return null
        }
        return fromDocumentId(docId)
    }

    /** "primary:Download/partydrop" -> /storage/emulated/0/Download/partydrop. */
    fun fromDocumentId(docId: String): String? {
        val colon = docId.indexOf(':')
        if (colon <= 0) return null
        val volume = docId.substring(0, colon)
        val rel = docId.substring(colon + 1).trim('/')
        val root = when {
            volume == "primary" -> "/storage/emulated/0"
            Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}").matches(volume) -> "/storage/$volume"
            else -> return null
        }
        return if (rel.isEmpty()) root else "$root/$rel"
    }
}
