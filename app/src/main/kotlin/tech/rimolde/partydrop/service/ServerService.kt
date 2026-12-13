package tech.rimolde.partydrop.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.start.StartRequest
import tech.rimolde.partydrop.start.StartServer
import tech.rimolde.partydrop.storage.AppFiles
import tech.rimolde.partydrop.storage.LogFile
import tech.rimolde.partydrop.storage.ServerState

/**
 * The foreground service that keeps the server alive with the screen off.
 * Runs in its own process (":server"), which ends after every run so the next
 * start gets a fresh Python.
 */
class ServerService : Service() {
    private var run: StartServer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var stopRequested = false
    private var finished = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // A crash on any thread ends this process. Say why in the log and
        // the app before it goes, instead of vanishing.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                val files = AppFiles(this)
                LogFile(files.log).error("Crashed in ${thread.name}: ${e.stackTraceToString()}")
                val s = ServerState.read(files.serverState)
                ServerState.write(
                    files.serverState,
                    s.copy(phase = ServerState.Phase.STOPPED, message = "partydrop hit an error and stopped. The Log has the details."),
                )
            } catch (ignored: Throwable) {
            }
            previous?.uncaughtException(thread, e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(StartRequest.from(intent, Constants.DEFAULT_PORT))
            ACTION_STOP -> stop()
        }
        return START_NOT_STICKY
    }

    private fun start(req: StartRequest) {
        if (run != null) return
        val files = AppFiles(this)
        files.ensure()
        ServerNotification.ensureChannel(this)
        val first = ServerState(ServerState.Phase.STARTING, "Starting", folder = req.folder)
        ServerState.write(files.serverState, first)
        val notification = ServerNotification.build(this, first)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(Constants.NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Constants.NOTIFICATION_ID, notification)
        }
        holdLocks()

        val server = StartServer(
            context = this,
            files = files,
            log = LogFile(files.log),
            publish = { s ->
                ServerState.write(files.serverState, s)
                if (s.active) {
                    getSystemService(NotificationManager::class.java)
                        ?.notify(Constants.NOTIFICATION_ID, ServerNotification.build(this, s))
                }
            },
            copyLogin = { login, tunnelUrl ->
                main.post { LoginClipboard.copy(this, login.user, login.password, tunnelUrl) }
            },
        )
        run = server
        // Python starts on this thread, so it's Python's main thread and
        // copyparty may install its signal handlers.
        Thread({
            try {
                server.run(req)
            } finally {
                main.post { finish() }
            }
        }, "copyparty-main").start()
    }

    private fun stop() {
        val server = run
        if (server == null) {
            finish()
            return
        }
        if (stopRequested) return
        stopRequested = true
        // Stopping calls into Python, which can wait on copyparty; keep that
        // off the main thread.
        Thread({ server.stop() }, "stop").start()
        // If copyparty doesn't stop in time, ending the process stops it.
        // Its own thread, so nothing on the main thread can hold it up.
        Thread({
            Thread.sleep(Constants.STOP_WAIT_SECONDS * 1000L)
            LogFile(AppFiles(this).log)
                .warn("copyparty didn't stop within ${Constants.STOP_WAIT_SECONDS} seconds; ending it.")
            finish()
        }, "stop-backstop").apply { isDaemon = true }.start()
    }

    private fun holdLocks() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "partydrop:server").apply { acquire() }
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "partydrop:server").apply { acquire() }
    }

    /** Ends the run: safe from any thread, and only once. */
    @Synchronized
    private fun finish() {
        if (finished) return
        finished = true
        wakeLock?.takeIf { it.isHeld }?.release()
        wifiLock?.takeIf { it.isHeld }?.release()
        val files = AppFiles(this)
        val s = ServerState.read(files.serverState)
        if (s.active) {
            ServerState.write(files.serverState, s.copy(phase = ServerState.Phase.STOPPED, message = "Stopped."))
        }
        getSystemService(NotificationManager::class.java)?.cancel(Constants.NOTIFICATION_ID)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        // A fresh process, and so a fresh Python, for the next start.
        Process.killProcess(Process.myPid())
    }

    companion object {
        const val ACTION_START = "tech.rimolde.partydrop.START"
        const val ACTION_STOP = "tech.rimolde.partydrop.STOP"
    }
}
