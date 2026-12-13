package tech.rimolde.partydrop.storage

import java.io.File

/**
 * Folder listing for the app's own folder picker. It uses plain file paths,
 * which All files access allows, so it can open places Android's picker
 * refuses (the top of storage, Download, an SD card's top).
 */
object FolderList {
    /** The folders inside [dir], A to Z, or null when Android won't let the app look. */
    fun subfolders(dir: File): List<File>? {
        val entries = dir.listFiles() ?: return null
        return entries.filter { it.isDirectory }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    /** Why [name] can't be a new folder's name, or null when it can. */
    fun newFolderProblem(name: String, parent: File): String? = when {
        name.isBlank() -> "Type a name."
        name == "." || name == ".." -> "That name is taken by the system."
        name.contains('/') || name.contains('\u0000') -> "A name can't have a slash in it."
        name != name.trim() -> "A name can't start or end with a space."
        File(parent, name).exists() -> "There's already something named $name here."
        else -> null
    }
}
