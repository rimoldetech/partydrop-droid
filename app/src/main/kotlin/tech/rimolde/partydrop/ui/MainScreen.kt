package tech.rimolde.partydrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tech.rimolde.partydrop.storage.ServerState
import tech.rimolde.partydrop.storage.ServerState.Phase
import tech.rimolde.partydrop.update.AppUpdateInfo

/** What the main screen can ask the activity to do. */
class MainActions(
    val start: () -> Unit,
    /** Start once with a newer copyparty, after a security advisory stop. */
    val updateAndStart: () -> Unit,
    val stop: () -> Unit,
    val pickFolder: () -> Unit,
    val grantAllFiles: () -> Unit,
    val copyLogin: () -> Unit,
    val copyText: (String) -> Unit,
    val share: (String) -> Unit,
    val openUrl: (String) -> Unit,
    val askBattery: () -> Unit,
    val dismissBattery: () -> Unit,
)

@Composable
fun MainScreen(
    state: ServerState,
    folder: String,
    hasAllFiles: Boolean,
    showBatteryCard: Boolean,
    update: AppUpdateInfo?,
    offerInstall: Boolean,
    dataWarning: String?,
    actions: MainActions,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        update?.let { UpdateBanner(it, offerInstall, actions.openUrl) }

        if (!hasAllFiles) {
            Notice(
                title = "All files access needed",
                body = "copyparty works with ordinary file paths, which Android only allows with All files access. " +
                    "Without it partydrop can't share a folder.",
                button = "Allow",
                onClick = actions.grantAllFiles,
            )
        }

        dataWarning?.let { DataCard(it) }

        StatusCard(state, folder, hasAllFiles, actions)

        if (state.phase == Phase.RUNNING) {
            LoginCard(state, actions.copyLogin)
            LinksCard(state, actions)
        }

        if (showBatteryCard) {
            Notice(
                title = "Keep it running with the screen off",
                body = "Some phones stop background apps to save battery, even ones showing a notification. " +
                    "Allowing partydrop to ignore battery optimization helps.",
                button = "Allow",
                onClick = actions.askBattery,
                secondary = "Not now",
                onSecondary = actions.dismissBattery,
            )
        }
    }
}

@Composable
private fun StatusCard(state: ServerState, folder: String, hasAllFiles: Boolean, actions: MainActions) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.phase == Phase.STARTING || state.phase == Phase.STOPPING) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp), strokeWidth = 2.dp)
                }
                Text(
                    text = when (state.phase) {
                        Phase.RUNNING -> "Running"
                        Phase.STARTING -> state.message.ifEmpty { "Starting" }
                        Phase.STOPPING -> "Stopping"
                        Phase.STOPPED -> "Stopped"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            if (state.phase == Phase.STOPPED && state.message.isNotEmpty() && state.message != "Stopped.") {
                Text(state.message, style = MaterialTheme.typography.bodyMedium)
            }
            state.advisoryUrl?.let { url ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.phase == Phase.STOPPED) {
                        Button(onClick = actions.updateAndStart, enabled = folder.isNotEmpty() && hasAllFiles) {
                            Text("Update and start")
                        }
                    }
                    TextButton(onClick = { actions.openUrl(url) }) { Text("Read the advisory") }
                }
            }

            Text("Shared folder", style = MaterialTheme.typography.labelLarge)
            if (folder.isEmpty()) {
                Text(
                    "No folder picked yet. Tip: tap Pick folder, then New folder at the top of internal storage, " +
                        "name it partydrop, and share that.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(folder, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state.phase) {
                    Phase.STOPPED -> {
                        Button(onClick = actions.start, enabled = folder.isNotEmpty() && hasAllFiles) { Text("Start") }
                        OutlinedButton(onClick = actions.pickFolder) {
                            Text(if (folder.isEmpty()) "Pick folder" else "Change folder")
                        }
                    }
                    Phase.STARTING, Phase.RUNNING -> Button(onClick = actions.stop) { Text("Stop") }
                    Phase.STOPPING -> Button(onClick = {}, enabled = false) { Text("Stopping") }
                }
            }
        }
    }
}

@Composable
private fun LoginCard(state: ServerState, copyLogin: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Login", style = MaterialTheme.typography.labelLarge)
            SelectionContainer {
                Column {
                    Text("User: ${state.user}", fontFamily = FontFamily.Monospace)
                    Text("Pass: ${state.password}", fontFamily = FontFamily.Monospace)
                }
            }
            FilledTonalButton(onClick = copyLogin) { Text("Copy login") }
        }
    }
}

@Composable
private fun LinksCard(state: ServerState, actions: MainActions) {
    val choices = buildList {
        state.tunnelUrl?.let { add("Tunnel" to it) }
        state.lanUrls.firstOrNull()?.let { add("This network" to it) }
    }
    var picked by remember { mutableStateOf(0) }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors()) {
        Column(
            Modifier.padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (choices.isEmpty()) {
                Text("No network address found. Is the phone on Wi-Fi or sharing a hotspot?")
                return@Column
            }
            if (choices.size > 1) {
                // Full width, one line each: squeezed, "This network" wrapped
                // and the two halves came out different heights.
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    choices.forEachIndexed { i, (label, _) ->
                        SegmentedButton(
                            selected = picked == i,
                            onClick = { picked = i },
                            shape = SegmentedButtonDefaults.itemShape(i, choices.size),
                        ) { Text(label, maxLines = 1, softWrap = false) }
                    }
                }
            }
            val (_, url) = choices[picked.coerceIn(0, choices.lastIndex)]
            QrCode(url, 200.dp)
            SelectionContainer { Text(url, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { actions.copyText(url) }) { Text("Copy") }
                FilledTonalButton(onClick = { actions.share(url) }) { Text("Share") }
            }
            if (state.lanUrls.size > 1) {
                Text("Also on: " + state.lanUrls.drop(1).joinToString(", "), style = MaterialTheme.typography.bodySmall)
            }
            state.tunnelProblem?.let {
                Text("No tunnel: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun DataCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Watch your data", style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun UpdateBanner(update: AppUpdateInfo, offerInstall: Boolean, openUrl: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("partydrop ${update.version} is out", modifier = Modifier.weight(1f))
            TextButton(onClick = { openUrl(update.pageUrl) }) { Text("What's new") }
            if (offerInstall && update.apkUrl != null) {
                TextButton(onClick = { openUrl(update.apkUrl) }) { Text("Update") }
            }
        }
    }
}

@Composable
private fun Notice(
    title: String,
    body: String,
    button: String,
    onClick: () -> Unit,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = onClick) { Text(button) }
                secondary?.let { TextButton(onClick = onSecondary) { Text(it) } }
            }
        }
    }
}
