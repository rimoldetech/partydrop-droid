package tech.rimolde.partydrop

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import tech.rimolde.partydrop.service.ServerService
import tech.rimolde.partydrop.start.StartRequest

/**
 * Test builds only. CI starts and stops the server with
 *   adb shell am start -n <package>/tech.rimolde.partydrop.DebugControlActivity --es action start --es folder /sdcard/x
 * and the same with --es action stop.
 */
class DebugControlActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val service = Intent(this, ServerService::class.java)
        when (intent.getStringExtra("action")) {
            "start" -> {
                val req = StartRequest(
                    folder = intent.getStringExtra("folder").orEmpty(),
                    port = intent.getIntExtra("port", Constants.DEFAULT_PORT),
                    tunnel = intent.getBooleanExtra("tunnel", false),
                    localOnly = intent.getBooleanExtra("localOnly", false),
                    offline = intent.getBooleanExtra("offline", false),
                    copyLogin = false,
                    reuseLogin = intent.getBooleanExtra("reuseLogin", false),
                    updateCopyparty = intent.getBooleanExtra("updateCopyparty", false),
                )
                startForegroundService(req.putInto(service.setAction(ServerService.ACTION_START)))
            }
            "stop" -> startService(service.setAction(ServerService.ACTION_STOP))
        }
        finish()
    }
}
