package tech.rimolde.partydrop.start

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import tech.rimolde.partydrop.storage.AppFiles

/**
 * Runs copyparty in the app's Python, on the calling thread, until it stops.
 * Python has to be started on that same thread so copyparty may install its
 * signal handlers; the server process is ended after every run, so each run
 * gets a fresh Python.
 */
class RunCopyparty(private val context: Context, private val files: AppFiles) {
    private fun module() = Python.getInstance().getModule("copyparty_runner")

    /** Starts Python here if this process hasn't yet, and returns its version. */
    fun startPython(): String {
        if (!Python.isStarted()) Python.start(AndroidPlatform(context))
        return module().callAttr("python_version").toString()
    }

    /** Blocks until copyparty exits and returns its exit code. */
    fun run(): Int {
        // The same containment as the scripts: everything copyparty writes
        // goes into pdd/.
        val env = listOf(
            "HOME", files.state.path,
            "XDG_CONFIG_HOME", files.state.path,
            "TMPDIR", files.tmp.path,
            "TEMP", files.tmp.path,
            "TMP", files.tmp.path,
            "PRTY_XD", files.sfxUnpack.path,
            // Plain text: the Log screen isn't a terminal.
            "NO_COLOR", "1",
        )
        val argv = listOf("-c", files.config.path)
        return module().callAttr(
            "run", files.sfx.path, argv.toTypedArray(), env.toTypedArray(), files.log.path, files.pdd.path,
        ).toInt()
    }

    /** Asks copyparty to shut down; safe to call from any thread. */
    fun stop() {
        if (Python.isStarted()) module().callAttr("stop")
    }
}
