package tech.rimolde.partydrop.start

import android.content.Context
import tech.rimolde.partydrop.BuildConfig
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.core.DataWarning
import tech.rimolde.partydrop.net.ConnectionType
import tech.rimolde.partydrop.net.PortCheck
import tech.rimolde.partydrop.core.LanAddresses
import tech.rimolde.partydrop.core.Login
import tech.rimolde.partydrop.core.LoginMaker
import tech.rimolde.partydrop.core.ServerConfig
import tech.rimolde.partydrop.core.SharePathRules
import tech.rimolde.partydrop.storage.AppFiles
import tech.rimolde.partydrop.storage.LogFile
import tech.rimolde.partydrop.storage.ServerState
import tech.rimolde.partydrop.storage.ServerState.Phase
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * One run of the server, start to stop. Owns the order of the steps, the way
 * the scripts' main section does: folder, copyparty, login, tunnel, config,
 * then copyparty until it stops. Runs on the server process's main Python
 * thread and blocks.
 */
class StartServer(
    private val context: Context,
    private val files: AppFiles,
    private val log: LogFile,
    private val publish: (ServerState) -> Unit,
    private val copyLogin: (Login, String?) -> Unit,
) {
    private val tunnel = StartTunnel(files, log)
    private val copyparty = RunCopyparty(context, files)

    @Volatile
    private var stopping = false

    @Volatile
    private var state = ServerState()

    @Synchronized
    private fun set(s: ServerState) {
        state = s
        publish(s)
    }

    fun run(req: StartRequest) {
        files.ensure()
        log.clear()
        log.info("partydrop ${BuildConfig.VERSION_NAME} for Android, cloudflared ${BuildConfig.CLOUDFLARED_VERSION}")
        set(ServerState(Phase.STARTING, "Checking the folder", folder = req.folder))

        (SharePathRules.problem(req.folder, files.privateDirs) ?: folderProblem(req.folder))?.let {
            return fail(it)
        }
        portProblem(req.port)?.let { return fail(it) }

        set(
            state.copy(
                message = if (req.offline && !req.updateCopyparty) "Using the copyparty already downloaded" else "Checking for a newer copyparty",
            ),
        )
        CheckCopyparty(files, log).run(req.offline, mustUpdate = req.updateCopyparty)?.let { return fail(it) }
        if (stopping) return stopped("Stopped.")

        val login = loginFor(req.reuseLogin)
        set(state.copy(message = "Starting Python"))
        val python = try {
            copyparty.startPython()
        } catch (e: Throwable) {
            return fail("Python didn't start: ${e.message}")
        }
        log.info("Python $python")

        // Again, since the download may have taken a while.
        portProblem(req.port)?.let { return if (stopping) stopped("Stopped.") else fail(it) }

        var tunnelUrl: String? = null
        var tunnelProblem: String? = null
        if (req.tunnel) {
            DataWarning.text(tunnel = true, connection = ConnectionType.current(context))?.let { log.warn(it) }
            set(state.copy(message = "Starting the tunnel"))
            when (val r = tunnel.run(req.port)) {
                is StartTunnel.Result.Up -> {
                    tunnelUrl = r.url
                    log.ok("Tunnel up: ${r.url}")
                }
                is StartTunnel.Result.Failed -> {
                    tunnelProblem = r.why
                    log.warn("No tunnel: ${r.why} Carrying on without one.")
                }
            }
        }
        if (stopping) {
            tunnel.stop()
            return stopped("Stopped.")
        }

        WriteConfig(files).run(ServerConfig(req.port, req.localOnly, login, req.folder, tunnelUrl))
        val lan = if (req.localOnly) {
            listOf("http://127.0.0.1:${req.port}")
        } else {
            LanAddresses.urls(req.port, LanAddresses.find())
        }
        set(
            state.copy(
                message = "Starting copyparty",
                lanUrls = lan,
                tunnelUrl = tunnelUrl,
                tunnelProblem = tunnelProblem,
                user = login.user,
                password = login.password,
                pythonVersion = python,
            ),
        )
        watchForListening(req.port, req.copyLogin, login, tunnelUrl)

        log.info("Starting copyparty, sharing ${req.folder}")
        val code = try {
            copyparty.run()
        } catch (e: Throwable) {
            log.error("copyparty crashed: ${e.message}")
            1
        }
        tunnel.stop()
        if (code == 0) log.info("copyparty stopped (exit code 0).") else log.warn("copyparty stopped (exit code $code).")

        when {
            // Only the exit code says there's an advisory. copyparty keeps a
            // vuln_advisory.json after every check, safe or not.
            code == Constants.ADVISORY_EXIT_CODE -> set(
                ServerState(
                    Phase.STOPPED,
                    "copyparty stopped itself: ${files.copypartyTag() ?: "this version"} has a known security " +
                        "problem. Update and start downloads the fixed version." +
                        if (req.offline) " Offline is on, so Start on its own won't update it." else "",
                    folder = req.folder,
                    advisoryUrl = Constants.COPYPARTY_ADVISORIES_URL,
                ),
            )
            stopping || code == 0 -> stopped("Stopped.")
            else -> fail("copyparty stopped unexpectedly (exit code $code). The Log has the details.")
        }
    }

    fun stop() {
        stopping = true
        set(state.copy(phase = Phase.STOPPING, message = "Stopping"))
        log.info("Stopping.")
        // Tunnel first: its open connections can keep copyparty waiting.
        tunnel.stop()
        copyparty.stop()
    }

    private fun folderProblem(path: String): String? {
        val dir = File(path)
        return when {
            !dir.isDirectory -> "The shared folder doesn't exist any more: $path"
            !dir.canRead() -> "The app can't open $path. Check that All files access is allowed."
            else -> null
        }
    }

    private fun portProblem(port: Int): String? =
        if (PortCheck.inUse(port)) {
            "Port $port is already in use by another app. Stop that app, or pick another port in Settings."
        } else {
            null
        }

    private fun loginFor(reuse: Boolean): Login {
        if (reuse && files.login.isFile) {
            val saved = Login.parse(files.login.readText())
            if (saved != null) {
                log.info("Reusing the login from the last run.")
                return saved
            }
            log.info("No usable saved login, so making a new one.")
        }
        val login = LoginMaker.make()
        files.login.writeText(login.toLine() + "\n")
        return login
    }

    /** Marks the server Running once copyparty answers on its port. */
    private fun watchForListening(port: Int, copy: Boolean, login: Login, tunnelUrl: String?) {
        Thread({
            val deadline = System.currentTimeMillis() + 180_000
            while (System.currentTimeMillis() < deadline && !stopping) {
                val up = try {
                    Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 500) }
                    true
                } catch (e: Exception) {
                    false
                }
                if (up) {
                    if (state.phase == Phase.STARTING) {
                        set(state.copy(phase = Phase.RUNNING, message = "Running"))
                        log.ok("Ready: copyparty is answering on port $port.")
                    }
                    if (copy) {
                        copyLogin(login, tunnelUrl)
                        log.ok("Login copied to the clipboard.")
                    }
                    return@Thread
                }
                Thread.sleep(500)
            }
        }, "listen-watch").apply { isDaemon = true }.start()
    }

    private fun fail(why: String) {
        log.error(why)
        set(ServerState(Phase.STOPPED, why, folder = state.folder))
    }

    private fun stopped(message: String) {
        log.info(message)
        set(ServerState(Phase.STOPPED, message, folder = state.folder))
    }
}
