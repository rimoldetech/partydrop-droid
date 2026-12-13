package tech.rimolde.partydrop.core

/** What the shared folder may not be, like the scripts' -d checks. */
object SharePathRules {
    private val ANDROID_PRIVATE = Regex("""/Android/(data|obb)(/|$)""")

    /**
     * Why [path] can't be shared, or null when it can. [privateDirs] are the
     * app's own storage folders, which hold the login.
     */
    fun problem(path: String, privateDirs: List<String>): String? {
        if (path.isBlank()) return "No folder picked yet."
        if (!path.startsWith("/")) return "That isn't a folder on this phone: $path"
        val clean = path.trimEnd('/').ifEmpty { "/" }
        for (dir in privateDirs) {
            val own = dir.trimEnd('/')
            if (clean == own || clean.startsWith("$own/")) {
                return "That's the app's own storage, where the login is kept. Pick another folder."
            }
        }
        if (ANDROID_PRIVATE.containsMatchIn(clean)) {
            return "Android doesn't let apps share Android/data or Android/obb. Pick another folder."
        }
        if (!ConfigSafe.isSafe(path)) {
            return "copyparty can't read this folder's path from its config (it has two spaces " +
                "before a #, a \${, or ends in a space). Rename the folder or pick another."
        }
        return null
    }
}

/** Whether copyparty reads a value back from its config exactly as written. */
object ConfigSafe {
    // copyparty cuts a line at "  #" (a comment), strips trailing spaces, and
    // treats ${...} in a volume path as a per-user placeholder.
    fun isSafe(text: String): Boolean =
        !text.contains("  #") && !text.contains("\${") && !text.contains('\n') &&
            !text.contains('\r') && text == text.trimEnd()
}
