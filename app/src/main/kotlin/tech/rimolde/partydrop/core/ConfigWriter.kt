package tech.rimolde.partydrop.core

/** What goes into copyparty.conf on one start. */
data class ServerConfig(
    val port: Int,
    val localOnly: Boolean,
    val login: Login,
    val sharePath: String,
    val tunnelUrl: String?,
)

/**
 * Fills in copyparty.conf.in, the same template the partydrop scripts use.
 * The app keeps its own files outside the shared folder, so there's nothing
 * to hide and no mask lines.
 */
object ConfigWriter {
    fun render(template: String, c: ServerConfig): String {
        val bind = if (c.localOnly) "127.0.0.1" else "::"
        val out = StringBuilder()
        for (raw in template.lines()) {
            val line = raw
                .replace("@PORT@", c.port.toString())
                .replace("@BIND@", bind)
                .replace("@USERNAME@", c.login.user)
                .replace("@PASSWORD@", c.login.password)
            when {
                line.contains("@SITE_LINE@") -> {
                    val indent = line.substringBefore("@SITE_LINE@")
                    out.append(indent)
                    out.append(if (c.tunnelUrl != null) "site: ${c.tunnelUrl}/" else "# no tunnel")
                }
                // 1 MiB upload requests through the tunnel; the template says why.
                line.contains("@UPLOAD_LINE@") -> {
                    out.append(line.substringBefore("@UPLOAD_LINE@"))
                    out.append(if (c.tunnelUrl != null) "u2sz: 1" else "# no tunnel: copyparty's default upload request size")
                }
                line.contains("@SHARE@") -> out.append(line.substringBefore("@SHARE@")).append(c.sharePath)
                line.trim() == "@MASK_LINES@" -> continue
                else -> out.append(line)
            }
            out.append('\n')
        }
        return out.toString().trimEnd('\n') + "\n"
    }
}
