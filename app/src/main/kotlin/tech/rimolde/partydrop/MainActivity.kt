package tech.rimolde.partydrop

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.core.content.FileProvider
import tech.rimolde.partydrop.core.AnsiText
import tech.rimolde.partydrop.core.ClipboardText
import tech.rimolde.partydrop.storage.LogExport
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import tech.rimolde.partydrop.core.Connection
import tech.rimolde.partydrop.core.DataWarning
import tech.rimolde.partydrop.net.ConnectionType
import tech.rimolde.partydrop.service.LoginClipboard
import tech.rimolde.partydrop.service.ServerService
import tech.rimolde.partydrop.settings.Settings
import tech.rimolde.partydrop.settings.SettingsStore
import tech.rimolde.partydrop.storage.AppFiles
import tech.rimolde.partydrop.storage.LogFile
import tech.rimolde.partydrop.storage.StorageRoots
import tech.rimolde.partydrop.storage.ServerState
import tech.rimolde.partydrop.ui.AboutScreen
import tech.rimolde.partydrop.ui.CustomSettingsScreen
import tech.rimolde.partydrop.ui.FolderPickerScreen
import tech.rimolde.partydrop.ui.LogScreen
import tech.rimolde.partydrop.ui.MainActions
import tech.rimolde.partydrop.ui.MainScreen
import tech.rimolde.partydrop.ui.PartydropTheme
import tech.rimolde.partydrop.ui.SettingsScreen
import tech.rimolde.partydrop.update.AppUpdate
import tech.rimolde.partydrop.update.AppUpdateInfo

private enum class Screen { HOME, LOG, SETTINGS, ABOUT, CUSTOM, FOLDER }

@OptIn(ExperimentalLayoutApi::class)
class MainActivity : ComponentActivity() {
    private lateinit var files: AppFiles
    private lateinit var store: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        files = AppFiles(this)
        store = SettingsStore(this)
        setContent { App() }
    }

    @Composable
    private fun App() {
        var settings by remember { mutableStateOf(store.load()) }
        var screen by remember { mutableStateOf(Screen.HOME) }
        var state by remember { mutableStateOf(ServerState()) }
        var hasAllFiles by remember { mutableStateOf(Environment.isExternalStorageManager()) }
        var update by remember { mutableStateOf<AppUpdateInfo?>(null) }
        var copypartyVersion by remember { mutableStateOf<String?>(null) }
        var startedOnce by remember { mutableStateOf(false) }
        var connection by remember { mutableStateOf(Connection.UNMETERED) }
        val log = remember { LogFile(files.log) }

        fun change(s: Settings) {
            settings = s
            store.save(s)
        }

        LifecycleResumeEffect(Unit) {
            hasAllFiles = Environment.isExternalStorageManager()
            onPauseOrDispose { }
        }
        LaunchedEffect(Unit) {
            while (true) {
                state = withContext(Dispatchers.IO) { ServerState.current(this@MainActivity, files.serverState) }
                if (state.phase == ServerState.Phase.RUNNING) startedOnce = true
                connection = ConnectionType.current(this@MainActivity)
                copypartyVersion = withContext(Dispatchers.IO) { files.copypartyTag() }
                delay(1000)
            }
        }
        LaunchedEffect(settings.offline) {
            if (!settings.offline) update = withContext(Dispatchers.IO) { AppUpdate.check() }
        }

        val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        // The app's own picker, so it can offer folders Android's picker refuses.
        var pickerReturn by remember { mutableStateOf(Screen.HOME) }
        val openPicker = {
            pickerReturn = if (screen == Screen.SETTINGS) Screen.SETTINGS else Screen.HOME
            screen = Screen.FOLDER
        }

        val actions = MainActions(
            start = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                startServer(settings)
            },
            updateAndStart = { startServer(settings, updateCopyparty = true) },
            stop = { stopServer() },
            pickFolder = openPicker,
            grantAllFiles = { openAllFilesSettings() },
            copyLogin = { LoginClipboard.copy(this, state.user, state.password, state.tunnelUrl) },
            copyText = { copyText(it) },
            share = { share(it) },
            openUrl = { openUrl(it) },
            askBattery = {
                change(settings.copy(batteryAsked = true))
                askIgnoreBatteryOptimization()
            },
            dismissBattery = { change(settings.copy(batteryAsked = true)) },
        )

        PartydropTheme(settings.theme, settings.materialYou) {
            BackHandler(enabled = screen != Screen.HOME) {
                screen = when (screen) {
                    Screen.CUSTOM -> Screen.SETTINGS
                    Screen.FOLDER -> pickerReturn
                    else -> Screen.HOME
                }
            }
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        NavItem(screen, Screen.HOME, "Home", Icons.Filled.Home) { screen = it }
                        NavItem(screen, Screen.LOG, "Log", Icons.AutoMirrored.Filled.List) { screen = it }
                        NavItem(screen, Screen.SETTINGS, "Settings", Icons.Filled.Settings) { screen = it }
                        NavItem(screen, Screen.ABOUT, "About", Icons.Filled.Info) { screen = it }
                    }
                },
            ) { padding ->
                // Room for the keyboard, so the line being typed stays in view.
                Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
                    when (screen) {
                        Screen.HOME -> MainScreen(
                            state = state,
                            folder = if (state.active) state.folder else settings.folder,
                            hasAllFiles = hasAllFiles,
                            showBatteryCard = startedOnce && !settings.batteryAsked && !ignoringBatteryOptimization(),
                            update = update,
                            offerInstall = settings.downloadUpdates,
                            // While running, whether it got a tunnel; otherwise the setting.
                            dataWarning = DataWarning.text(
                                tunnel = if (state.phase == ServerState.Phase.RUNNING) state.tunnelUrl != null else settings.tunnel,
                                connection = connection,
                            ),
                            actions = actions,
                        )
                        Screen.LOG -> LogScreen(log, ::copyLog, ::shareLog)
                        Screen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            locked = state.active,
                            hasAllFiles = hasAllFiles,
                            onChange = ::change,
                            onPickFolder = openPicker,
                            onGrantAllFiles = { openAllFilesSettings() },
                            onCustomSettings = { screen = Screen.CUSTOM },
                        )
                        Screen.ABOUT -> AboutScreen(copypartyVersion, state.pythonVersion.ifEmpty { null }, ::openUrl)
                        Screen.CUSTOM -> CustomSettingsScreen(files) { screen = Screen.SETTINGS }
                        Screen.FOLDER -> FolderPickerScreen(
                            roots = remember { StorageRoots.find(this@MainActivity) },
                            start = settings.folder.ifEmpty { null },
                            hasAllFiles = hasAllFiles,
                            privateDirs = files.privateDirs,
                            onGrantAllFiles = { openAllFilesSettings() },
                            onPick = { path ->
                                change(settings.copy(folder = path))
                                screen = pickerReturn
                            },
                            onCancel = { screen = pickerReturn },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun androidx.compose.foundation.layout.RowScope.NavItem(
        current: Screen,
        target: Screen,
        label: String,
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        go: (Screen) -> Unit,
    ) {
        val selected = current == target || (target == Screen.SETTINGS && current == Screen.CUSTOM)
        NavigationBarItem(
            selected = selected,
            onClick = { go(target) },
            icon = { Icon(icon, contentDescription = null) },
            label = { Text(label) },
        )
    }

    private fun startServer(settings: Settings, updateCopyparty: Boolean = false) {
        val intent = Intent(this, ServerService::class.java).setAction(ServerService.ACTION_START)
        startForegroundService(settings.startRequest().copy(updateCopyparty = updateCopyparty).putInto(intent))
    }

    private fun stopServer() {
        startService(Intent(this, ServerService::class.java).setAction(ServerService.ACTION_STOP))
    }

    private fun openAllFilesSettings() {
        val app = Intent(AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
        try {
            startActivity(app)
        } catch (e: Exception) {
            startActivity(Intent(AndroidSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }

    private fun ignoringBatteryOptimization(): Boolean =
        getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true

    @SuppressLint("BatteryLife")
    private fun askIgnoreBatteryOptimization() {
        try {
            startActivity(
                Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")),
            )
        } catch (e: Exception) {
            openUrl(Constants.DONT_KILL_MY_APP_URL)
        }
    }

    private fun copyText(text: String) {
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("partydrop", text))
    }

    /** Off the main thread: the log can be megabytes. */
    private fun copyLog() {
        Thread {
            val all = AnsiText.strip(LogFile(files.log).tail(Int.MAX_VALUE).joinToString("\n"))
            val (text, cut) = ClipboardText.lastChars(all)
            runOnUiThread {
                copyText(text)
                if (cut) {
                    toast("Copied the newest part of the log; it's too long to copy whole. Share sends all of it as a file.")
                }
            }
        }.start()
    }

    private fun shareLog() {
        Thread {
            val file = LogExport.toFile(this, files.log)
            val uri = FileProvider.getUriForFile(this, "$packageName.logs", file)
            runOnUiThread {
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_SUBJECT, file.name)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = ClipData.newRawUri(file.name, uri)
                startActivity(Intent.createChooser(send, null))
            }
        }.start()
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, null))
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            toast("No app to open $url")
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
}
