package tech.rimolde.partydrop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import tech.rimolde.partydrop.R
import tech.rimolde.partydrop.core.SharePathRules
import tech.rimolde.partydrop.storage.FolderList
import tech.rimolde.partydrop.storage.StorageRoot
import tech.rimolde.partydrop.storage.StorageRoots
import java.io.File

/**
 * The app's own folder picker. [start] is where it opens; null shows the list
 * of storage roots. Needs All files access to list anything.
 */
@Composable
fun FolderPickerScreen(
    roots: List<StorageRoot>,
    start: String?,
    hasAllFiles: Boolean,
    privateDirs: List<String>,
    onGrantAllFiles: () -> Unit,
    onPick: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var current by remember {
        mutableStateOf(start?.let { File(it) }?.takeIf { it.isDirectory && StorageRoots.rootOf(roots, it.path) != null })
    }
    // Bumped after making a folder, so the list is read again.
    var reload by remember { mutableIntStateOf(0) }
    var askName by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pick the folder to share", style = MaterialTheme.typography.titleLarge)

        if (!hasAllFiles) {
            Text("The app needs All files access to show your folders.")
            Button(onClick = onGrantAllFiles) { Text("Allow All files access") }
            TextButton(onClick = onCancel) { Text("Cancel") }
            return@Column
        }

        val dir = current
        if (dir == null) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(roots) { root ->
                    PickerRow(root.label, root.dir.path, isRoot = true) { current = root.dir }
                }
            }
            TextButton(onClick = onCancel) { Text("Cancel") }
            return@Column
        }

        val root = StorageRoots.rootOf(roots, dir.path)
        val shown = root?.let { r -> r.label + dir.path.removePrefix(r.dir.path) } ?: dir.path
        Text(shown, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
        val folders = remember(dir, reload) { FolderList.subfolders(dir) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                current = if (root == null || dir.path == root.dir.path) null else dir.parentFile
            }) { Text("Up") }
            OutlinedButton(onClick = { askName = true }, enabled = folders != null) { Text("New folder") }
        }
        HorizontalDivider()
        if (folders == null) {
            Text("Android doesn't let apps look inside this folder.", Modifier.weight(1f))
        } else if (folders.isEmpty()) {
            Text("No folders in here.", Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(folders, key = { it.path }) { f ->
                    PickerRow(f.name, null, isRoot = false) { current = f }
                }
            }
        }
        HorizontalDivider()
        val problem = SharePathRules.problem(dir.path, privateDirs) ?: if (folders == null) {
            "Android doesn't let apps share this folder."
        } else {
            null
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { onPick(dir.path) }, enabled = problem == null) { Text("Share this folder") }
            TextButton(onClick = onCancel) { Text("Cancel") }
        }

        if (askName) {
            NewFolderDialog(
                parent = dir,
                onDone = { made ->
                    askName = false
                    if (made != null) {
                        reload++
                        current = made
                    }
                },
            )
        }
    }
}

@Composable
private fun PickerRow(name: String, detail: String?, isRoot: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(if (isRoot) R.drawable.ic_storage else R.drawable.ic_folder), contentDescription = null)
        Column {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
        }
    }
}

/** Asks for a name and makes the folder; [onDone] gets it, or null when cancelled. */
@Composable
private fun NewFolderDialog(parent: File, onDone: (File?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("New folder") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; error = null },
                label = { Text("Name") },
                singleLine = true,
                isError = error != null,
                supportingText = { error?.let { Text(it) } },
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val problem = FolderList.newFolderProblem(name, parent)
                if (problem != null) {
                    error = problem
                    return@TextButton
                }
                val made = File(parent, name)
                if (made.mkdir()) onDone(made) else error = "Couldn't make the folder here."
            }) { Text("Make it") }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}
