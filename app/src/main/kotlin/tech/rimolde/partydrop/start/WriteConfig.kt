package tech.rimolde.partydrop.start

import tech.rimolde.partydrop.core.ConfigWriter
import tech.rimolde.partydrop.core.ServerConfig
import tech.rimolde.partydrop.storage.AppFiles

/** Writes copyparty.conf for this start, and custom.conf if it's missing. */
class WriteConfig(private val files: AppFiles) {
    fun run(config: ServerConfig) {
        files.customText()
        val text = ConfigWriter.render(files.configTemplate(), config)
        val tmp = java.io.File(files.pdd, files.config.name + ".tmp")
        tmp.writeText(text)
        tmp.renameTo(files.config)
    }
}
