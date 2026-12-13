package tech.rimolde.partydrop.storage

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File

/** A place the folder picker starts from: internal storage or an SD card or USB drive. */
data class StorageRoot(val label: String, val dir: File)

object StorageRoots {
    fun find(context: Context): List<StorageRoot> {
        val sm = context.getSystemService(StorageManager::class.java)
        val roots = sm?.storageVolumes.orEmpty().mapNotNull { v ->
            if (v.state != Environment.MEDIA_MOUNTED) return@mapNotNull null
            val dir = v.directory ?: return@mapNotNull null
            StorageRoot(v.getDescription(context), dir)
        }
        return roots.ifEmpty {
            @Suppress("DEPRECATION")
            listOf(StorageRoot("Internal storage", Environment.getExternalStorageDirectory()))
        }
    }

    /** The root that holds [path], so the picker can offer a way back up to the list of roots. */
    fun rootOf(roots: List<StorageRoot>, path: String): StorageRoot? =
        roots.firstOrNull { path == it.dir.path || path.startsWith(it.dir.path + "/") }
}
