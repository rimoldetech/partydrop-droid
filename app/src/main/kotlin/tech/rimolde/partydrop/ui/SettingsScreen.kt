package tech.rimolde.partydrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.settings.Settings
import tech.rimolde.partydrop.settings.ThemeMode

/** Every script flag as a switch or field, plus the app's own look. */
@Composable
fun SettingsScreen(
    settings: Settings,
    locked: Boolean,
    hasAllFiles: Boolean,
    onChange: (Settings) -> Unit,
    onPickFolder: () -> Unit,
    onGrantAllFiles: () -> Unit,
    onCustomSettings: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (locked) {
            Text(
                "The server is running. Changes apply the next time it starts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        Section("Shared folder")
        Text(settings.folder.ifEmpty { "None picked yet" }, fontFamily = FontFamily.Monospace)
        OutlinedButton(onClick = onPickFolder, enabled = !locked) { Text("Pick folder") }
        Text(
            if (hasAllFiles) "All files access: allowed" else "All files access: not allowed yet",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (!hasAllFiles) OutlinedButton(onClick = onGrantAllFiles) { Text("Allow All files access") }

        Section("Server")
        Toggle(
            "Tunnel",
            "A Cloudflare quick tunnel, so people outside this network get a link too. " + Constants.TERMS_NOTICE,
            settings.tunnel, !locked,
        ) { onChange(settings.copy(tunnel = it)) }
        Toggle(
            "Only this phone",
            "Listen on 127.0.0.1 only. Mainly useful with the tunnel on, to keep the server off the Wi-Fi.",
            settings.localOnly, !locked,
        ) { onChange(settings.copy(localOnly = it)) }
        PortField(settings.port, !locked) { onChange(settings.copy(port = it)) }
        Toggle(
            "Offline",
            "Don't check for a newer copyparty or partydrop. The first start always needs the internet.",
            settings.offline, !locked,
        ) { onChange(settings.copy(offline = it)) }
        Toggle("Copy login when the server starts", null, settings.copyLogin, !locked) {
            onChange(settings.copy(copyLogin = it))
        }
        Toggle("Reuse the last login", null, settings.reuseLogin, !locked) { onChange(settings.copy(reuseLogin = it)) }
        OutlinedButton(onClick = onCustomSettings) { Text("Custom copyparty settings") }

        Section("Updates")
        Toggle(
            "Download and install updates",
            "partydrop always says when a new version is out. With this on, it also offers the APK for this phone. " +
                "Leave it off if you use Obtainium.",
            settings.downloadUpdates, true,
        ) { onChange(settings.copy(downloadUpdates = it)) }

        Section("Look")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
            modes.forEachIndexed { i, (mode, label) ->
                SegmentedButton(
                    selected = settings.theme == mode,
                    onClick = { onChange(settings.copy(theme = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                ) { Text(label) }
            }
        }
        Toggle(
            "Material You colors",
            "Take the accent colors from the wallpaper (Android 12 and newer).",
            settings.materialYou, true,
        ) { onChange(settings.copy(materialYou = it)) }
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider()
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Toggle(title: String, detail: String?, value: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = value, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun PortField(port: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    var text by remember(port) { mutableStateOf(port.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in Constants.MIN_PORT..Constants.MAX_PORT
    OutlinedTextField(
        value = text,
        onValueChange = { new ->
            text = new.filter { it.isDigit() }.take(5)
            text.toIntOrNull()?.takeIf { it in Constants.MIN_PORT..Constants.MAX_PORT }?.let(onChange)
        },
        label = { Text("Port") },
        supportingText = { Text(if (valid) "Default ${Constants.DEFAULT_PORT}" else "${Constants.MIN_PORT} to ${Constants.MAX_PORT}") },
        isError = !valid,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}
