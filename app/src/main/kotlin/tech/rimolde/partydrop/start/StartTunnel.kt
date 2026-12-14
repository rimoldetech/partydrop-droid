package tech.rimolde.partydrop.start

import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.storage.AppFiles
import tech.rimolde.partydrop.storage.LogFile
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Starts cloudflared's quick tunnel with the same arguments as the scripts. */
class StartTunnel(private val files: AppFiles, private val log: LogFile) {
    sealed class Result {
        data class Up(val url: String) : Result()
        data class Failed(val why: String) : Result()
    }

    @Volatile
    private var process: Process? = null

    fun run(port: Int): Result {
        log.info(Constants.TERMS_NOTICE)
        val bin = files.cloudflared
        if (!bin.isFile) return Result.Failed("cloudflared isn't in this build of the app.")
        // HTTP/2 over TCP, not cloudflared's default QUIC over UDP. On phones,
        // QUIC through the tunnel stalls under load (Android won't let an app
        // raise its UDP buffers, and mobile networks are hard on UDP), and
        // browsers then drop upload chunks part way.
        files.cloudflaredConfig.writeText("no-autoupdate: true\nprotocol: http2\n")

        val pb = ProcessBuilder(
            bin.path, "tunnel",
            "--config", files.cloudflaredConfig.path,
            "--no-autoupdate",
            "--url", "http://127.0.0.1:$port",
        ).redirectErrorStream(true)
        pb.environment()["HOME"] = files.state.path
        val p = try {
            pb.start()
        } catch (e: Exception) {
            return Result.Failed("cloudflared didn't start: ${e.message}")
        }
        process = p

        var url: String? = null
        var failure: String? = null
        val done = CountDownLatch(1)
        val urlPattern = Regex("""https://[a-z0-9-]+\.trycloudflare\.com""")
        Thread({
            try {
                p.inputStream.bufferedReader().forEachLine { line ->
                    log.raw("cloudflared: $line")
                    if (url == null) urlPattern.find(line)?.let { url = it.value }
                    when {
                        line.contains("Registered tunnel connection") && url != null -> done.countDown()
                        line.contains("status 429") || line.contains("Too Many Requests") -> {
                            failure = "Cloudflare is rate-limiting quick tunnels from this network (429). Try again in a while."
                            done.countDown()
                        }
                        line.contains("failed to request quick Tunnel") -> {
                            failure = "Cloudflare didn't give out a tunnel: " + line.substringAfter("failed to request quick Tunnel").trim(' ', ':')
                            done.countDown()
                        }
                    }
                }
            } catch (e: IOException) {
                // Stopping the tunnel closes this stream: the normal end.
            }
            if (done.count > 0) {
                failure = failure ?: "cloudflared stopped before the tunnel was up."
                done.countDown()
            }
        }, "cloudflared-output").apply { isDaemon = true }.start()

        val inTime = done.await(Constants.TUNNEL_WAIT_SECONDS.toLong(), TimeUnit.SECONDS)
        val up = url
        val why = failure
        return when {
            why != null -> { stop(); Result.Failed(why) }
            !inTime || up == null -> { stop(); Result.Failed("The tunnel wasn't up after ${Constants.TUNNEL_WAIT_SECONDS} seconds.") }
            else -> Result.Up(up)
        }
    }

    fun stop() {
        process?.destroy()
        process = null
    }
}
