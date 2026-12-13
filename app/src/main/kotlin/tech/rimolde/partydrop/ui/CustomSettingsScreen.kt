package tech.rimolde.partydrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.rimolde.partydrop.storage.AppFiles

/** A plain text editor for custom.conf, which copyparty.conf includes at the end. */
@Composable
fun CustomSettingsScreen(files: AppFiles, onBack: () -> Unit) {
    var text by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload) {
        val t = withContext(Dispatchers.IO) { files.customText() }
        text = t
        saved = t
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Your own copyparty settings, added on top of partydrop's on every start. Relative paths start " +
                "from the app's private folder.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = text != null && text != saved,
                onClick = {
                    val t = text ?: return@Button
                    files.ensure()
                    files.custom.writeText(t)
                    saved = t
                },
            ) { Text("Save") }
            OutlinedButton(onClick = {
                files.resetCustom()
                reload++
            }) { Text("Reset to default") }
            TextButton(onClick = onBack) { Text("Back") }
        }
        val t = text
        if (t != null) {
            OutlinedTextField(
                value = t,
                onValueChange = { text = it },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}
